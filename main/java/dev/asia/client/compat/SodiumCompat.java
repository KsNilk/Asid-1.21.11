package dev.asia.client.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.util.Optional;

public final class SodiumCompat {
    private static final String MOD_ID = "sodium";

    private SodiumCompat() {
    }

    public static boolean isLoaded() {
        return FabricLoader.getInstance().isModLoaded(MOD_ID);
    }

    public static String status() {
        if (!isLoaded()) {
            return "Not installed";
        }

        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(MOD_ID);
        return container
            .map(mod -> "Sodium " + mod.getMetadata().getVersion().getFriendlyString())
            .orElse("Sodium detected");
    }
}
