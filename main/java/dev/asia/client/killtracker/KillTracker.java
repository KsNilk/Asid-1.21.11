package dev.asia.client.killtracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.asia.client.AsiaClient;
import dev.asia.client.hud.ScoreboardHud;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Language;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public final class KillTracker {
    private static final Pattern SIDEBAR_FORMATTING = Pattern.compile("(?i)\u00A7[0-9a-fk-orx]");
    private static final Pattern SIDEBAR_SEPARATORS = Pattern.compile("[^A-Za-z0-9_]+");
    private static final Pattern MATCH_START = Pattern.compile("^The match will begin (?:shortly|in [0-9]+ seconds?)\\.$");
    private static final Pattern ROYALE_START = Pattern.compile(
        "^(?:You have been put on the .+ Team\\.|Landing Phase(?: PVP is on! Jump off your dragon.*)?)$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern MATCH_END = Pattern.compile(
        "^(?:The match has been cancelled\\.|WINNERS?!|.+ Team wins the game!)$", Pattern.CASE_INSENSITIVE);
    private static final String ACTIVE_GAME_REJOIN = "Click here to rejoin your active Battle Royale game!";
    private static final Comparator<ScoreboardEntry> SIDEBAR_ORDER = Comparator.comparingInt(ScoreboardEntry::value)
        .reversed().thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long CACHE_MAX_AGE_MS = 6L * 60 * 60 * 1000;
    private static final long REJOIN_NOTICE_GRACE_MS = 5_000L;
    private static final long DUPLICATE_WINDOW_NS = 2_000_000_000L;
    private static final Path CACHE_PATH = FabricLoader.getInstance().getConfigDir()
        .resolve("asia-client").resolve("hoplite-kills.json");
    private static Map<String, Integer> kills = Map.of();
    private static final Map<String, Set<UUID>> PROFILES = new HashMap<>();
    private static final Map<PlayerPair, Long> RECENT_KILLS = new HashMap<>();
    private static final ExecutorService CACHE_WRITER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Asia kill cache");
        thread.setDaemon(true);
        return thread;
    });
    private static boolean initialized;
    private static ClientWorld hubLevel;
    private static long hubEnteredAt;
    private static ClientWorld lastSidebarLevel;
    private static Language lastSidebarLanguage;
    private static long lastSidebarRevision;
    private static long lastUpdatedAt;
    private static boolean miningPhasePending;
    private static boolean civilizationAnnounced;
    private static boolean killListMatch;
    private static MatchState matchState = MatchState.WAITING;
    private static Cache pendingCache;
    private static boolean pendingDelete;
    private static boolean writerScheduled;

    public interface SidebarRevision {
        long asia$getSidebarRevision();
    }

    private enum MatchState {
        WAITING, HUB, REJOIN_AVAILABLE, ACTIVE, ENDED
    }

    private record Cache(long savedAt, Map<String, Integer> kills) {
    }

    private record PlayerPair(String victim, String attacker) {
    }

    private KillTracker() {
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        ClientTickEvents.END_CLIENT_TICK.register(KillTracker::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onMessage(message.getString(), true);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receivedAt) ->
            onMessage(message.getString(), false));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopCacheWriter());
        if (!Files.isRegularFile(CACHE_PATH)) return;
        try (var reader = Files.newBufferedReader(CACHE_PATH)) {
            Cache saved = GSON.fromJson(reader, Cache.class);
            if (saved == null || saved.kills() == null) return;
            lastUpdatedAt = saved.savedAt();
            if (isExpired(System.currentTimeMillis())) {
                clearCounts();
                return;
            }
            Map<String, Integer> restored = new HashMap<>();
            saved.kills().forEach((username, count) -> {
                if (username != null && count != null && KillMessage.PLAYER_NAME.matcher(username).matches() && count > 0) {
                    restored.merge(KillMessage.normalizeName(username), count, Integer::sum);
                }
            });
            kills = Map.copyOf(restored);
        } catch (IOException | JsonParseException | IllegalStateException exception) {
            AsiaClient.LOGGER.warn("Could not load Hoplite kill cache from {}", CACHE_PATH, exception);
        }
    }

    private static synchronized void onMessage(String raw, boolean gameMessage) {
        if (raw.indexOf(':') >= 0 || raw.indexOf('：') >= 0) return;
        String text = KillMessage.plainText(raw);
        if (gameMessage && text.equals("Welcome to Hoplite!")) {
            onHubEntered();
            return;
        }
        if (ACTIVE_GAME_REJOIN.equalsIgnoreCase(text)) {
            onActiveGameRejoin();
            return;
        }
        if (MATCH_START.matcher(text).matches() || ROYALE_START.matcher(text).matches()) {
            onMatchStart();
            civilizationAnnounced = gameMessage && HopliteKillListMode.confirmsCivilization(text);
            return;
        }
        if (MATCH_END.matcher(text).matches()) {
            onMatchEnd();
            return;
        }
        if (gameMessage && HopliteKillListMode.confirmsCivilization(text)) {
            civilizationAnnounced = true;
            lastSidebarLevel = null;
            return;
        }

        KillMessage kill = KillMessage.parse(raw, text, gameMessage);
        if (kill == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        updateMatchState(client);
        if (kill.creditedRoyale() && (matchState == MatchState.WAITING || matchState == MatchState.REJOIN_AVAILABLE)) {
            matchState = MatchState.ACTIVE;
        }
        if (matchState != MatchState.ACTIVE) return;
        if (!kill.announced()) {
            observePlayers(client);
            UUID victim = knownPlayer(kill.victim());
            UUID attacker = knownPlayer(kill.attacker());
            if (victim == null || attacker == null || victim.equals(attacker)) return;
        }

        var modules = AsiaClient.get().modules();
        if (kill.environmental() && !kill.dripstone()) return;
        if (miningPhasePending && modules.get("tab_traces").setting("Track only after mining phase", false)) return;

        long now = System.nanoTime();
        RECENT_KILLS.values().removeIf(time -> now - time >= DUPLICATE_WINDOW_NS);
        if (RECENT_KILLS.putIfAbsent(new PlayerPair(kill.victim(), kill.attacker()), now) != null) return;

        expireIfStale();
        Map<String, Integer> updated = new HashMap<>(kills);
        updated.merge(kill.attacker(), 1, Integer::sum);
        kills = Map.copyOf(updated);
        lastUpdatedAt = System.currentTimeMillis();
        queueSave();
    }

    public static synchronized int getKills(String username) {
        expireIfStale();
        return matchState != MatchState.ACTIVE || username == null ? 0
            : kills.getOrDefault(KillMessage.normalizeName(username), 0);
    }

    public static synchronized Map<String, Integer> getKills() {
        expireIfStale();
        return matchState == MatchState.ACTIVE ? kills : Map.of();
    }

    public static synchronized boolean isKillListMatch(MinecraftClient client) {
        return killListMatch && matchState == MatchState.ACTIVE && client.world == lastSidebarLevel;
    }

    private static void onActiveGameRejoin() {
        matchState = MatchState.REJOIN_AVAILABLE;
        civilizationAnnounced = false;
        killListMatch = false;
        lastSidebarLevel = null;
    }

    private static void onHubEntered() {
        resetObservations();
        hubLevel = MinecraftClient.getInstance().world;
        hubEnteredAt = System.currentTimeMillis();
        matchState = MatchState.HUB;
    }

    private static void onMatchStart() {
        resetObservations();
        clearCounts();
        matchState = MatchState.ACTIVE;
    }

    private static void onMatchEnd() {
        resetObservations();
        clearCounts();
        matchState = MatchState.ENDED;
    }

    private static void clearCounts() {
        kills = Map.of();
        lastUpdatedAt = 0L;
        if (CACHE_WRITER.isShutdown()) return;
        pendingCache = null;
        pendingDelete = true;
        scheduleCacheWrite();
    }

    private static synchronized void onDisconnect() {
        if (!kills.isEmpty()) queueSave();
        resetObservations();
        hubLevel = null;
        matchState = MatchState.WAITING;
    }

    private static void resetObservations() {
        PROFILES.clear();
        RECENT_KILLS.clear();
        lastSidebarLevel = null;
        miningPhasePending = false;
        civilizationAnnounced = false;
        killListMatch = false;
    }

    private static synchronized void tick(MinecraftClient client) {
        updateMatchState(client);
        if (matchState == MatchState.ACTIVE) observePlayers(client);
    }

    private static void observePlayers(MinecraftClient client) {
        var connection = client.getNetworkHandler();
        if (connection != null) {
            connection.getPlayerList().forEach(info -> observe(info.getProfile().name(), info.getProfile().id()));
        }
        if (client.world != null) {
            client.world.getPlayers().forEach(player -> observe(player.getGameProfile().name(), player.getUuid()));
        }
    }

    private static void observe(String name, UUID uuid) {
        if (name == null || uuid == null || !KillMessage.PLAYER_NAME.matcher(name).matches()) return;
        PROFILES.computeIfAbsent(KillMessage.normalizeName(name), key -> new HashSet<>()).add(uuid);
    }

    private static UUID knownPlayer(String name) {
        Set<UUID> matches = PROFILES.get(name);
        return matches != null && matches.size() == 1 ? matches.iterator().next() : null;
    }

    private static void updateMatchState(MinecraftClient client) {
        if (matchState == MatchState.HUB && client.world == hubLevel) {
            if (!kills.isEmpty() && System.currentTimeMillis() - hubEnteredAt >= REJOIN_NOTICE_GRACE_MS) {
                clearCounts();
            }
            return;
        }
        if (matchState == MatchState.ENDED || client.world == null || client.player == null || client.world == hubLevel) return;

        Scoreboard scoreboard = client.world.getScoreboard();
        Language language = Language.getInstance();
        long revision = ((SidebarRevision) scoreboard).asia$getSidebarRevision();
        if (lastSidebarLevel == client.world && lastSidebarLanguage == language && lastSidebarRevision == revision) return;
        lastSidebarLevel = client.world;
        lastSidebarLanguage = language;
        lastSidebarRevision = revision;

        List<String> lines = sidebar(scoreboard, client.player.getNameForScoreboard());
        List<String> plainLines = lines == null ? List.of() : lines.stream().map(KillTracker::cleanSidebarLine).toList();
        miningPhasePending = plainLines.stream().anyMatch(line -> line.contains("mining phase in"));
        HopliteKillListMode mode = HopliteKillListMode.fromSidebar(plainLines);
        if (mode == HopliteKillListMode.OTHER) civilizationAnnounced = false;
        killListMatch = false;
        if (!isMatchSidebar(plainLines)) return;
        var server = client.getCurrentServerEntry();
        boolean directConnection = server != null && server.address != null
            && ScoreboardHud.containsHopliteAddress(server.address);
        if (matchState == MatchState.ACTIVE || matchState == MatchState.REJOIN_AVAILABLE || directConnection
                || (lines != null && lines.stream().anyMatch(ScoreboardHud::containsHopliteAddress))) {
            matchState = MatchState.ACTIVE;
            killListMatch = mode == HopliteKillListMode.SUPPORTED
                || (mode == HopliteKillListMode.UNKNOWN && civilizationAnnounced);
        }
    }

    private static List<String> sidebar(Scoreboard scoreboard, String playerName) {
        ScoreboardObjective objective = null;
        Team team = scoreboard.getScoreHolderTeam(playerName);
        if (team != null) {
            ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(team.getColor());
            if (slot != null) objective = scoreboard.getObjectiveForSlot(slot);
        }
        if (objective == null) objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return null;

        List<String> lines = new ArrayList<>();
        lines.add(objective.getDisplayName().getString());
        scoreboard.getScoreboardEntries(objective).stream()
            .filter(entry -> !entry.hidden())
            .sorted(SIDEBAR_ORDER)
            .limit(15)
            .forEach(entry -> lines.add(Team.decorateName(
                scoreboard.getScoreHolderTeam(entry.owner()), entry.name()).getString()));
        return lines;
    }

    private static boolean isMatchSidebar(List<String> lines) {
        return lines.stream().anyMatch(line -> line.contains("game stats") || line.contains("your stats"));
    }

    private static String cleanSidebarLine(String line) {
        return SIDEBAR_SEPARATORS.matcher(SIDEBAR_FORMATTING.matcher(line).replaceAll(""))
            .replaceAll(" ").trim().toLowerCase(Locale.ROOT);
    }

    private static void expireIfStale() {
        if (!kills.isEmpty() && isExpired(System.currentTimeMillis())) clearCounts();
    }

    private static boolean isExpired(long now) {
        return lastUpdatedAt <= 0L || now - lastUpdatedAt > CACHE_MAX_AGE_MS || lastUpdatedAt > now;
    }

    private static void queueSave() {
        if (CACHE_WRITER.isShutdown()) return;
        pendingCache = new Cache(lastUpdatedAt, kills);
        scheduleCacheWrite();
    }

    private static void scheduleCacheWrite() {
        if (writerScheduled) return;
        writerScheduled = true;
        CACHE_WRITER.execute(KillTracker::drainCacheWrites);
    }

    private static void drainCacheWrites() {
        while (true) {
            Cache snapshot;
            boolean delete;
            synchronized (KillTracker.class) {
                snapshot = pendingCache;
                delete = pendingDelete;
                if (snapshot == null && !delete) {
                    writerScheduled = false;
                    return;
                }
                pendingCache = null;
                pendingDelete = false;
            }
            // Keep the reset ahead of a later save, even when both were queued together.
            if (delete) deleteCache();
            if (snapshot != null) saveCache(snapshot);
        }
    }

    private static void stopCacheWriter() {
        synchronized (KillTracker.class) {
            if (!kills.isEmpty()) queueSave();
            CACHE_WRITER.shutdown();
        }
        CACHE_WRITER.close();
    }

    private static void deleteCache() {
        try {
            Files.deleteIfExists(CACHE_PATH);
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not clear Hoplite kill cache at {}", CACHE_PATH, exception);
        }
    }

    private static void saveCache(Cache snapshot) {
        try {
            Files.createDirectories(CACHE_PATH.getParent());
            Path temporary = Files.createTempFile(CACHE_PATH.getParent(), "hoplite-kills", ".tmp");
            try {
                Files.writeString(temporary, GSON.toJson(snapshot));
                try {
                    Files.move(temporary, CACHE_PATH, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, CACHE_PATH, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not save Hoplite kill cache to {}", CACHE_PATH, exception);
        }
    }
}
