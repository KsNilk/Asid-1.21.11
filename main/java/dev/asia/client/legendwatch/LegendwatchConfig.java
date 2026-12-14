package dev.asia.client.legendwatch;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import net.fabricmc.loader.api.FabricLoader;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class LegendwatchConfig {
    public enum MidasDisplayMode {
        SHARPNESS_ESTIMATE,
        KILL_COUNT,
        OFF
    }

    public static final AtomicBoolean modEnabled = new AtomicBoolean(true);
    public static final AtomicBoolean iconsEnabled = new AtomicBoolean(true);
    public static final AtomicBoolean transparentIconsEnabled = new AtomicBoolean(true);
    public static final AtomicBoolean predictedEnabled = new AtomicBoolean(true);
    public static final AtomicBoolean experimentalGeraldTrackingEnabled = new AtomicBoolean(true);
    public static final AtomicReference<MidasDisplayMode> midasDisplayMode =
        new AtomicReference<>(MidasDisplayMode.SHARPNESS_ESTIMATE);

    private LegendwatchConfig() {
    }

    public static void syncFromModules() {
        AsiaClient asia = AsiaClient.get();
        ClientModule module = asia == null ? null : asia.modules().get("legendwatch");
        if (module == null) return;

        boolean standaloneInstalled = FabricLoader.getInstance().isModLoaded("legendwatch");
        modEnabled.set(module.enabled() && !standaloneInstalled);
        iconsEnabled.set(booleanSetting(module, "Display...", "Icons", true));
        transparentIconsEnabled.set(booleanSetting(module, "Display...", "Transparent-Icons", true));
        predictedEnabled.set(booleanSetting(module, "Display...", "Predicted", true));
        experimentalGeraldTrackingEnabled.set(booleanSetting(module, "Tracking...", "Gerald-Tracking", true));

        String mode = enumSetting(module, "Midas-Display...", "Mode", "SHARPNESS_ESTIMATE");
        try {
            midasDisplayMode.set(MidasDisplayMode.valueOf(mode));
        } catch (IllegalArgumentException ignored) {
            midasDisplayMode.set(MidasDisplayMode.SHARPNESS_ESTIMATE);
        }
    }

    private static boolean booleanSetting(ClientModule module, String group, String name, boolean fallback) {
        ClientSetting setting = module.findChild(group, name);
        return setting == null ? fallback : setting.enabled();
    }

    private static String enumSetting(ClientModule module, String group, String name, String fallback) {
        ClientSetting setting = module.findChild(group, name);
        return setting == null ? fallback : setting.option();
    }
}
