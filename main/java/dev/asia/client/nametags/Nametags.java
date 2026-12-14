package dev.asia.client.nametags;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.object.AtlasTextObjectContents;
import net.minecraft.util.Atlases;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public final class Nametags {
    private static final AtlasTextObjectContents CLIENT_LOGO =
        new AtlasTextObjectContents(Atlases.GUI, Identifier.of("asia", "nametag_logo"));
    private static final Style LOGO_STYLE = Style.EMPTY.withColor(Formatting.WHITE).withBold(false).withItalic(false)
        .withUnderline(false).withStrikethrough(false).withObfuscated(false);

    private Nametags() {
    }

    public static ClientModule createModule() {
        return new ClientModule("nametags", "Nametags", "Toggle and style entity names and player ping", ModuleCategory.VISUALS, false)
            .setting("Show-Nametags", "Show entity name tags", true)
            .setting("Show-Self", "Show your own name tag in third person", false)
            .setting("Client-Logo", "Show the Asia logo next to your name in third person", true)
            .setting("Show-Bossbar", "Show boss health bars", true)
            .setting("Ping", "Show player latency above their name", true)
            .setting("Text-Shadow", "Draw name tag text shadows", false)
            .number("Background", "Name and ping background opacity", 64, 0, 255, 1);
    }

    public static boolean enabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    public static void updateState(Entity entity, EntityRenderState state) {
        NametagRenderState data = (NametagRenderState) state;
        MinecraftClient client = MinecraftClient.getInstance();
        data.asid$setOwnNametag(entity == client.player);
        data.asid$setPingText(null);
        if (!enabled() || !(entity instanceof AbstractClientPlayerEntity player)) return;
        var network = client.getNetworkHandler();
        var entry = network == null ? null : network.getPlayerListEntry(player.getUuid());
        if (module().setting("Ping", true) && entry != null) {
            data.asid$setPingText(Text.literal("Ping: ").formatted(Formatting.WHITE)
                .append(Text.literal(entry.getLatency() + " ms").formatted(Formatting.GREEN)));
        }
    }

    public static boolean shouldHide(EntityRenderState state) {
        if (!enabled()) return false;
        if (((NametagRenderState) state).asid$isOwnNametag() && showOwnNametag()) return false;
        return !module().setting("Show-Nametags", true);
    }

    public static Entity cameraForNametag(Entity camera, Entity entity) {
        if (!enabled() || !showOwnNametag()) return camera;
        MinecraftClient client = MinecraftClient.getInstance();
        return entity == client.player && !client.options.getPerspective().isFirstPerson() ? null : camera;
    }

    public static Text pingText(EntityRenderState state) {
        return enabled() && module().setting("Ping", true) ? ((NametagRenderState) state).asid$getPingText() : null;
    }

    public static Text appendClientLogo(Text name, EntityRenderState state) {
        if (!enabled() || !module().setting("Client-Logo", true)
            || !((NametagRenderState) state).asid$isOwnNametag()) return name;
        return Text.empty().append(Text.object(CLIENT_LOGO).setStyle(LOGO_STYLE))
            .append(Text.literal(" ")).append(name);
    }

    private static boolean showOwnNametag() {
        return module().setting("Show-Self", false) || module().setting("Client-Logo", true);
    }

    public static boolean showBossbar() {
        return !enabled() || module().setting("Show-Bossbar", true);
    }

    public static boolean textShadow(boolean original) {
        return enabled() ? module().setting("Text-Shadow", false) : original;
    }

    public static float backgroundOpacity(float original) {
        return enabled() ? (float) MathHelper.clamp(module().number("Background", 64), 0, 255) / 255.0F : original;
    }

    private static ClientModule module() {
        AsiaClient client = AsiaClient.get();
        return client == null ? null : client.modules().get("nametags");
    }
}
