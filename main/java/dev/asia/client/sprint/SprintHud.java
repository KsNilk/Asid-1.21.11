package dev.asia.client.sprint;

import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.module.ClientModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import net.minecraft.util.PlayerInput;

import java.util.Locale;

public final class SprintHud {
    private enum Status {
        SPRINT_TOGGLED("sprinting.toggled"),
        SPRINT_HELD("sprinting.held"),
        SPRINT_VANILLA("sprinting.vanilla"),
        SNEAK_TOGGLED("sneaking.toggled"),
        SNEAK_HELD("sneaking.held"),
        SNEAK_VANILLA("sneaking.vanilla"),
        DESCEND_TOGGLED("descending.toggled"),
        DESCEND_HELD("descending.held"),
        DESCEND_VANILLA("descending.vanilla"),
        FLYING("flying"),
        RIDING("riding");

        private final String key;

        Status(String key) {
            this.key = "hud.asia.sprint." + key;
        }
    }

    private static Language language;
    private static ClientPlayerEntity player;
    private static boolean showStatus;
    private static Status lastStatus;
    private static Status lastFlightSprint;
    private static float lastBoost = 1.0F;
    private static String text;
    private static String preview;

    private SprintHud() {
    }

    public static void tick(MinecraftClient client) {
        ClientModule module = Sprint.enabledModule();
        showStatus = module != null && module.setting(Sprint.SHOW_STATUS, true);
        player = showStatus ? client.player : null;
        if (!showStatus) {
            updateText(null);
            return;
        }

        Language currentLanguage = Language.getInstance();
        if (language != currentLanguage) {
            language = currentLanguage;
            preview = "[" + translate(Status.SPRINT_TOGGLED) + "]";
            lastStatus = null;
            text = null;
        }
        if (player == null) {
            updateText(null);
            return;
        }

        ClientConfig config = AsiaClient.get().config();
        if (player.getAbilities().flying) {
            PlayerInput input = player.input.playerInput;
            if (input.sneak() && !input.jump()) {
                updateText(sneakStatus(client, sneakToggled(client, module, config), true));
            } else {
                Status flightSprint = player.isSprinting() && module.setting(Sprint.SHOW_SPRINT_IN_FLIGHT, true)
                    ? sprintStatus(client, sprintToggled(client, module, config)) : null;
                updateText(Status.FLYING, flightSprint, Sprint.flightMultiplier(client));
            }
        } else if (player.hasVehicle()) {
            updateText(Status.RIDING);
        } else {
            boolean sneakToggled = sneakToggled(client, module, config);
            if (player.isSneaking() || sneakToggled) {
                updateText(sneakStatus(client, sneakToggled, false));
                return;
            }
            boolean sprintToggled = sprintToggled(client, module, config);
            updateText(player.isSprinting() || sprintToggled ? sprintStatus(client, sprintToggled) : null);
        }
    }

    public static String text(MinecraftClient client, boolean editing) {
        if (!showStatus) return null;
        if (editing) return preview;
        return player == client.player ? text : null;
    }

    private static boolean sneakToggled(MinecraftClient client, ClientModule module, ClientConfig config) {
        return module.setting(Sprint.TOGGLE_SNEAK, false) ? config.sneakToggled
            : client.options.getSneakToggled().getValue() && client.options.sneakKey.isPressed();
    }

    private static boolean sprintToggled(MinecraftClient client, ClientModule module, ClientConfig config) {
        return module.setting(Sprint.TOGGLE_SPRINT, true) ? config.sprintToggled
            : client.options.getSprintToggled().getValue() && client.options.sprintKey.isPressed();
    }

    private static Status sneakStatus(MinecraftClient client, boolean toggled, boolean descending) {
        if (toggled) return descending ? Status.DESCEND_TOGGLED : Status.SNEAK_TOGGLED;
        if (Sprint.physicallyPressed(client, client.options.sneakKey)) {
            return descending ? Status.DESCEND_HELD : Status.SNEAK_HELD;
        }
        return descending ? Status.DESCEND_VANILLA : Status.SNEAK_VANILLA;
    }

    private static Status sprintStatus(MinecraftClient client, boolean toggled) {
        if (toggled) return Status.SPRINT_TOGGLED;
        return Sprint.physicallyPressed(client, client.options.sprintKey) ? Status.SPRINT_HELD : Status.SPRINT_VANILLA;
    }

    private static void updateText(Status status) {
        updateText(status, null, 1.0F);
    }

    private static void updateText(Status status, Status flightSprint, float boost) {
        if (lastStatus == status && lastFlightSprint == flightSprint && lastBoost == boost) return;
        lastStatus = status;
        lastFlightSprint = flightSprint;
        lastBoost = boost;
        if (status == null) {
            text = null;
            return;
        }

        String label = translate(status);
        if (flightSprint != null) label += " + " + translate(flightSprint);
        if (boost > 1.0F) label += " " + String.format(Locale.ROOT, "%.2f", boost) + "\u00D7";
        text = "[" + label + "]";
    }

    private static String translate(Status status) {
        return Text.translatable(status.key).getString();
    }
}
