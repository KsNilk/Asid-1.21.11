package dev.asia.client.nickname;

import dev.asia.client.AsiaClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.ObjectTextContent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Nickname {
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Map<UUID, String> ALIASES = new HashMap<>();
    private static final Map<UUID, String> REGISTERED_NAMES = new HashMap<>();
    private static final Map<String, Name> NAMES = new HashMap<>();
    private static final Map<Pattern, Name> NONSTANDARD_NAMES = new HashMap<>();
    private static int nextAlias = 1;
    private static int revision;
    private static int resetRevision;
    private static boolean registrationDirty = true;

    private Nickname() {
    }

    public static boolean enabled() {
        AsiaClient client = AsiaClient.get();
        return client != null && client.modules().isEnabled("nickname");
    }

    public static int version() {
        return enabled() ? (revision << 1) | 1 : 0;
    }

    public static void reset() {
        ALIASES.clear();
        REGISTERED_NAMES.clear();
        NAMES.clear();
        NONSTANDARD_NAMES.clear();
        nextAlias = 1;
        resetRevision = ++revision;
        registrationDirty = true;
    }

    public static void initialize() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof PlayerEntity) registrationDirty = true;
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof PlayerEntity) registrationDirty = true;
        });
    }

    public static void markRegistrationDirty() {
        registrationDirty = true;
    }

    public static boolean chatNeedsRefresh(int previousVersion, List<ChatHudLine> messages) {
        int currentVersion = version();
        if (currentVersion == previousVersion) return false;
        if (currentVersion == 0 || previousVersion <= 0) return true;
        int previousRevision = previousVersion >>> 1;
        if (previousRevision < resetRevision) return true;
        for (ChatHudLine message : messages) {
            for (Match match : matches(message.content().getString())) {
                if (match.name().revision() > previousRevision) return true;
            }
        }
        return false;
    }

    public static void tick(MinecraftClient client) {
        if (!registrationDirty) return;
        registrationDirty = false;
        if (client.getNetworkHandler() != null) {
            for (var entry : client.getNetworkHandler().getPlayerList()) {
                register(entry.getProfile().id(), entry.getProfile().name());
            }
        }
        if (client.world != null) {
            for (var player : client.world.getPlayers()) {
                register(player.getUuid(), player.getGameProfile().name());
            }
        }
    }

    public static Text player(Text text, UUID id, String name) {
        if (text == null || isSelf(id, name)) return text;
        register(id, name);
        return mask(text);
    }

    public static String mask(String text) {
        if (text == null || !enabled() || NAMES.isEmpty()) return text;
        List<Match> matches = matches(text);
        if (matches.isEmpty()) return text;
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        for (Match match : matches) {
            result.append(text, cursor, match.start()).append(match.name().alias());
            cursor = match.end();
        }
        result.append(text, cursor, text.length());
        return result.toString();
    }

    public static Text mask(Text text) {
        if (text == null || !enabled() || NAMES.isEmpty()) return text;
        List<Run> runs = new ArrayList<>();
        StringBuilder visible = new StringBuilder();
        collect(text, Style.EMPTY, runs, visible);
        List<Match> matches = matches(visible.toString());
        if (matches.isEmpty()) return text;

        MutableText result = Text.empty();
        int cursor = 0;
        for (Match match : matches) {
            appendRange(result, runs, cursor, match.start());
            result.append(Text.literal(match.name().alias()).setStyle(styleAt(runs, match.start())));
            cursor = match.end();
        }
        appendRange(result, runs, cursor, visible.length());
        return result;
    }

    private static void register(UUID id, String name) {
        if (id == null || name == null || name.isEmpty() || name.equals(REGISTERED_NAMES.get(id))) return;
        if (isSelf(id, name)) return;
        String alias = ALIASES.get(id);
        if (alias == null) {
            do {
                alias = "Player" + nextAlias++;
            } while (isSelf(null, alias));
            ALIASES.put(id, alias);
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        REGISTERED_NAMES.put(id, name);
        if (!NAMES.containsKey(normalized)) {
            Name registered = new Name(alias, ++revision);
            NAMES.put(normalized, registered);
            if (!PLAYER_NAME.matcher(normalized).matches()) {
                NONSTANDARD_NAMES.put(Pattern.compile("(?=(?<![A-Za-z0-9_])(" + Pattern.quote(normalized)
                    + ")(?![A-Za-z0-9_]))", Pattern.CASE_INSENSITIVE), registered);
            }
        }
    }

    private static boolean isSelf(UUID id, String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return false;
        if (client.player != null && (client.player.getUuid().equals(id)
            || client.player.getGameProfile().name().equalsIgnoreCase(name))) return true;
        return name != null && client.getSession() != null
            && client.getSession().getUsername().equalsIgnoreCase(name);
    }

    private static List<Match> matches(String text) {
        List<Match> matches = new ArrayList<>();
        Matcher tokens = PLAYER_NAME.matcher(text);
        while (tokens.find()) {
            Name name = NAMES.get(tokens.group().toLowerCase(Locale.ROOT));
            if (name != null) matches.add(new Match(tokens.start(), tokens.end(), name));
        }
        if (NONSTANDARD_NAMES.isEmpty()) return matches;
        for (var entry : NONSTANDARD_NAMES.entrySet()) {
            Matcher matcher = entry.getKey().matcher(text);
            while (matcher.find()) matches.add(new Match(matcher.start(1), matcher.end(1), entry.getValue()));
        }
        // Proxy servers can supply names outside Minecraft's normal username alphabet.
        matches.sort(Comparator.comparingInt(Match::start)
            .thenComparing(Comparator.comparingInt(Match::end).reversed()));
        List<Match> result = new ArrayList<>();
        int end = 0;
        for (Match match : matches) {
            if (match.start() < end) continue;
            result.add(match);
            end = match.end();
        }
        return result;
    }

    private static void collect(Text text, Style parent, List<Run> runs, StringBuilder visible) {
        Style inherited = text.getStyle().withParent(parent);
        ObjectTextContent object = text.getContent() instanceof ObjectTextContent content ? content : null;
        text.getContent().visit((style, value) -> {
            int start = visible.length();
            visible.append(value);
            runs.add(new Run(start, visible.length(), value, style, object));
            return Optional.empty();
        }, inherited);
        for (Text sibling : text.getSiblings()) collect(sibling, inherited, runs, visible);
    }

    private static Style styleAt(List<Run> runs, int index) {
        for (Run run : runs) if (index >= run.start && index < run.end) return run.style;
        return Style.EMPTY;
    }

    private static void appendRange(MutableText result, List<Run> runs, int start, int end) {
        for (Run run : runs) {
            int from = Math.max(start, run.start);
            int to = Math.min(end, run.end);
            if (from >= to) continue;
            if (run.object != null) result.append(MutableText.of(run.object).setStyle(run.style));
            else result.append(Text.literal(run.value.substring(from - run.start, to - run.start)).setStyle(run.style));
        }
    }

    private record Run(int start, int end, String value, Style style, ObjectTextContent object) {
    }

    private record Name(String alias, int revision) {
    }

    private record Match(int start, int end, Name name) {
    }
}
