package dev.asia.client.nightvision;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;

public final class NightVision {
    private static final String MODULE_ID = "night_vision";
    private static final String MODE = "Mode";
    private static final String VANILLA = "Vanilla";
    private static final String GAMMA = "Gamma";

    private NightVision() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Night Vision", "Brighten dark areas with night vision or gamma",
            ModuleCategory.VISUALS, false)
            .enumValue(MODE, "Night vision mode", VANILLA, VANILLA, GAMMA);
    }

    public static boolean isVanillaEnabled() {
        return isEnabled(VANILLA);
    }

    public static boolean isGammaEnabled() {
        return isEnabled(GAMMA);
    }

    private static boolean isEnabled(String mode) {
        AsiaClient client = AsiaClient.get();
        if (client == null) return false;

        ClientModule module = client.modules().get(MODULE_ID);
        if (module == null || !module.enabled()) return false;

        for (var setting : module.settings()) {
            if (MODE.equals(setting.name())) return mode.equals(setting.option());
        }
        return false;
    }
}
