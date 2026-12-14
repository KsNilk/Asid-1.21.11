package dev.asia.client.hud;

import dev.asia.client.AsiaClient;
import dev.asia.client.killtracker.KillTracker;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.ping.PingDisplay;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

public final class HopliteKillsHud {
    public static final String MODULE_ID = "tab_traces";

    private static List<PlayerListEntry> activeEntries;
    private static RankedList rankedList;

    private record RankedPlayer(PlayerListEntry entry, String name, int kills, boolean local) {
    }

    private record RankedList(Map<String, Integer> counts, String localPlayer, int limit,
                              List<PlayerListEntry> listed, List<PlayerListEntry> entries) {
        boolean matches(Collection<PlayerListEntry> source) {
            if (source.size() != listed.size()) return false;
            int index = 0;
            for (PlayerListEntry entry : source) {
                if (entry != listed.get(index++)) return false;
            }
            return true;
        }
    }

    private HopliteKillsHud() {
    }

    public static void render(DrawContext context, int screenWidth, boolean preview) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        if (!preview && (AsiaHud.isEditorMode() || client.options.playerListKey.isPressed()
            || !KillTracker.isKillListMatch(client))) return;
        List<PlayerListEntry> entries = entries();
        if (entries.isEmpty()) return;

        context.createNewRootLayer();
        context.getMatrices().pushMatrix();
        activeEntries = entries;
        try {
            PlayerListPosition.transform(context, screenWidth);
            client.inGameHud.getPlayerListHud().render(context, screenWidth, client.world.getScoreboard(), null);
        } finally {
            activeEntries = null;
            context.getMatrices().popMatrix();
        }
    }

    public static List<PlayerListEntry> activeEntries() {
        return activeEntries;
    }

    public static List<PlayerListEntry> entries() {
        if (activeEntries != null) return activeEntries;
        MinecraftClient client = MinecraftClient.getInstance();
        var network = client.getNetworkHandler();
        ClientModule module = module();
        if (network == null || client.player == null || module == null || !module.enabled()) return List.of();

        int limit = (int) module.number("Player Limit", 3);
        Collection<PlayerListEntry> listed = network.getListedPlayerListEntries();
        Map<String, Integer> counts = KillTracker.getKills();
        String localPlayer = client.player.getGameProfile().name().toLowerCase(Locale.ROOT);
        if (counts.isEmpty()) {
            rankedList = null;
            for (PlayerListEntry entry : listed) {
                if (localPlayer.equalsIgnoreCase(entry.getProfile().name())) return List.of(entry);
            }
            return List.of();
        }
        if (rankedList != null && rankedList.counts() == counts && rankedList.limit() == limit
            && rankedList.localPlayer().equals(localPlayer) && rankedList.matches(listed)) return rankedList.entries();

        List<RankedPlayer> ranked = new ArrayList<>();
        for (PlayerListEntry entry : listed) {
            String name = entry.getProfile().name().toLowerCase(Locale.ROOT);
            int kills = counts.getOrDefault(name, 0);
            boolean local = name.equals(localPlayer);
            if (local || kills > 0) ranked.add(new RankedPlayer(entry, name, kills, local));
        }
        ranked.sort(Comparator.comparing(RankedPlayer::local).reversed()
            .thenComparing(Comparator.comparingInt(RankedPlayer::kills).reversed())
            .thenComparing(RankedPlayer::name));
        int size = limit <= 10 ? Math.min(limit, ranked.size()) : ranked.size();
        List<PlayerListEntry> entries = ranked.subList(0, size).stream().map(RankedPlayer::entry).toList();
        rankedList = new RankedList(counts, localPlayer, limit, List.copyOf(listed), entries);
        return entries;
    }

    public static int extraCountWidth(List<PlayerListEntry> entries) {
        var font = MinecraftClient.getInstance().textRenderer;
        int widest = 0;
        for (PlayerListEntry entry : entries) {
            widest = Math.max(widest, font.getWidth(countText(entry)));
        }
        return widest == 0 ? 0 : widest + 3;
    }

    public static void drawCount(DrawContext context, int width, int x, int y, PlayerListEntry entry) {
        var font = MinecraftClient.getInstance().textRenderer;
        String count = countText(entry);
        int color = module().settings().stream().filter(setting -> "Kill Count Color".equals(setting.name()))
            .findFirst().map(ClientSetting::color).orElse(0xFFFFFFFF);
        int textX = x + width - PingDisplay.reservedWidth(entry) - font.getWidth(count) - 1;
        context.drawTextWithShadow(font, count, textX, y, color);
    }

    private static String countText(PlayerListEntry entry) {
        return "S" + KillTracker.getKills(entry.getProfile().name());
    }

    private static ClientModule module() {
        return AsiaClient.get() == null ? null : AsiaClient.get().modules().get(MODULE_ID);
    }
}
