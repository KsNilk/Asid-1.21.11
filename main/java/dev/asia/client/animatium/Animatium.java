package dev.asia.client.animatium;

import dev.asia.client.AsiaClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public final class Animatium {
    private Animatium() {
    }

    public static boolean isEnabled() {
        AsiaClient asia = AsiaClient.get();
        return asia != null && asia.modules().isEnabled("animatium");
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !isEnabled()
            || !client.options.attackKey.isPressed() || !player.isUsingItem()
            || player.getActiveHand() != Hand.MAIN_HAND || player.getActiveItem().isEmpty()
            || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        if (!client.world.getBlockState(pos).isAir()) {
            client.world.spawnBlockBreakingParticle(pos, hit.getSide());
        }

        // The one-argument overload also sends a swing packet.
        player.swingHand(Hand.MAIN_HAND, false);
    }
}
