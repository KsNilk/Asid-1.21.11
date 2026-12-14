package dev.asia.client.ping;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;

public final class PingDisplay {
    private static final String DEFAULT_FORMAT = "%dms";

    private PingDisplay() {
    }

    public static ClientModule createModule() {
        ClientModule module = new ClientModule("ping", "Ping", "Show numeric latency in the player list", ModuleCategory.OTHER, false)
            .setting("Auto-Color", "Color ping text according to latency", true)
            .setting("Ping-Bars", "Also show the vanilla connection bars", false)
            .color("Text-Color", "Ping text color when Auto-Color is disabled", 0xFFA0A0A0);
        module.settings().add(ClientSetting.string("Text-Format", "Ping text format; %d is the latency", DEFAULT_FORMAT));
        return module;
    }

    public static boolean isEnabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    public static boolean shouldRenderBars() {
        ClientModule module = module();
        return module != null && module.setting("Ping-Bars", false);
    }

    public static int extraWidth(List<PlayerListEntry> entries) {
        ClientModule module = module();
        if (module == null || !module.enabled()) return 0;
        return extraWidth(module, entries);
    }

    public static int reservedWidth(PlayerListEntry entry) {
        ClientModule module = module();
        if (module == null || !module.enabled()) return 13;
        int textWidth = MinecraftClient.getInstance().textRenderer.getWidth(format(module, entry.getLatency()));
        int rightPadding = module.setting("Ping-Bars", false) ? 13 : 2;
        return Math.max(13, textWidth + rightPadding + 1);
    }

    private static int extraWidth(ClientModule module, List<PlayerListEntry> entries) {
        MinecraftClient client = MinecraftClient.getInstance();
        int textWidth = 0;
        for (PlayerListEntry entry : entries) {
            textWidth = Math.max(textWidth, client.textRenderer.getWidth(format(module, entry.getLatency())));
        }
        int rightPadding = module.setting("Ping-Bars", false) ? 13 : 2;
        return Math.max(0, textWidth + rightPadding + 1 - 13);
    }

    public static void render(MinecraftClient client, DrawContext context, int width, int x, int y,
                              PlayerListEntry entry, Runnable renderBars) {
        ClientModule module = module();
        if (module == null || !module.enabled()) return;

        String text = format(module, entry.getLatency());
        int color = module.setting("Auto-Color", true) ? PingColors.forLatency(entry.getLatency())
            : setting(module, "Text-Color").color() | 0xFF000000;
        boolean bars = shouldRenderBars();
        int textWidth = client.textRenderer.getWidth(text);
        int textX = x + width - textWidth - (bars ? 13 : 2);
        context.drawTextWithShadow(client.textRenderer, text, textX, y, color);
        if (bars) renderBars.run();
    }

    private static String format(ClientModule module, int latency) {
        String format = setting(module, "Text-Format").stringValue();
        if (format == null || !format.contains("%d")) return latency + "ms";
        try {
            return String.format(Locale.ROOT, format, latency);
        } catch (IllegalFormatException exception) {
            return latency + "ms";
        }
    }

    private static ClientSetting setting(ClientModule module, String name) {
        return module.settings().stream().filter(setting -> setting.name().equals(name)).findFirst().orElseThrow();
    }

    private static ClientModule module() {
        return AsiaClient.get() == null ? null : AsiaClient.get().modules().get("ping");
    }
}
