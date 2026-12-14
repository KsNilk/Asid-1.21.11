package dev.asia.client.sprint;

import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.PlayerInput;
import org.lwjgl.glfw.GLFW;

public final class Sprint {
    public static final String MODULE_ID = "sprint";
    public static final String HUD_GROUP = "Sprint...";
    static final String TOGGLE_SPRINT = "Toggle Sprint";
    static final String TOGGLE_SNEAK = "Toggle Sneak";
    private static final String DISABLE_DOUBLE_TAP = "Disable Double-Tap Sprint";
    private static final String UNSNEAK_ON_FLIGHT = "Unsneak on Flight";
    private static final String FLY_BOOST = "Fly Boost";
    private static final String FLY_BOOST_AMOUNT = "Fly Boost Multiplier";
    static final String SHOW_SPRINT_IN_FLIGHT = "Show Sprint in Flight";
    static final String SHOW_STATUS = "Show Status";
    private static KeyBinding sprintToggleKey;
    private static KeyBinding sneakToggleKey;

    private Sprint() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Sprint", "Toggle sprint and sneak and show movement status", ModuleCategory.MOVEMENT, false)
            .setting(TOGGLE_SPRINT, "Press the sprint key once to toggle sprinting", true)
            .setting(TOGGLE_SNEAK, "Press the sneak key once to toggle sneaking", false)
            .setting(DISABLE_DOUBLE_TAP, "Disable double-tapping forward to sprint", false)
            .setting(UNSNEAK_ON_FLIGHT, "Release toggled sneak when flight starts", true)
            .setting(FLY_BOOST, "Boost creative flight while holding sprint in singleplayer", false)
            .number(FLY_BOOST_AMOUNT, "Creative flight speed multiplier", 4.0D, 1.0D, 10.0D, 0.5D)
            .setting(SHOW_SPRINT_IN_FLIGHT, "Show the sprint state alongside the flight state", true)
            .setting(SHOW_STATUS, "Show movement status in the HUD", true);
    }

    public static void setToggleKeys(KeyBinding sprint, KeyBinding sneak) {
        sprintToggleKey = sprint;
        sneakToggleKey = sneak;
    }

    public static PlayerInput updateInput(PlayerInput input) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule module = enabledModule();
        if (module == null || !acceptsInput(client)) return input;

        ClientConfig config = AsiaClient.get().config();
        boolean sprint = input.sprint();
        boolean sneak = input.sneak();
        if (module.setting(TOGGLE_SPRINT, true)) {
            boolean boosting = canBoost(client, module);
            sprint = boosting ? physicallyPressed(client, client.options.sprintKey)
                : config.sprintToggled || isSeparateKey(sprintToggleKey) && physicallyPressed(client, client.options.sprintKey);
        }
        if (module.setting(TOGGLE_SNEAK, false)) {
            sneak = config.sneakToggled || isSeparateKey(sneakToggleKey) && physicallyPressed(client, client.options.sneakKey);
        }
        if (sneak == input.sneak() && sprint == input.sprint()) return input;
        return new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), input.jump(), sneak, sprint);
    }

    public static void onKeyPressed(InputUtil.Key key) {
        ClientModule module = enabledModule();
        if (module == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!acceptsInput(client)) return;

        KeyBinding sprintKey = isSeparateKey(sprintToggleKey) ? sprintToggleKey : client.options.sprintKey;
        KeyBinding sneakKey = isSeparateKey(sneakToggleKey) ? sneakToggleKey : client.options.sneakKey;
        boolean sprint = key.equals(KeyBindingHelper.getBoundKeyOf(sprintKey))
            && module.setting(TOGGLE_SPRINT, true)
            && (sprintKey == sprintToggleKey || !canBoost(client, module));
        boolean sneak = key.equals(KeyBindingHelper.getBoundKeyOf(sneakKey)) && module.setting(TOGGLE_SNEAK, false);
        if (!sprint && !sneak) return;

        ClientConfig config = AsiaClient.get().config();
        if (sprint) config.sprintToggled = !config.sprintToggled;
        if (sneak) config.sneakToggled = !config.sneakToggled;
        config.queueSprintSave();
    }

    private static boolean isSeparateKey(KeyBinding key) {
        return key != null && !key.isUnbound();
    }

    static boolean physicallyPressed(MinecraftClient client, KeyBinding binding) {
        if (!acceptsInput(client) || binding.isUnbound()) return false;
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);
        return switch (key.getCategory()) {
            case MOUSE -> GLFW.glfwGetMouseButton(client.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
            case KEYSYM -> InputUtil.isKeyPressed(client.getWindow(), key.getCode());
            case SCANCODE -> binding.isPressed();
        };
    }

    private static boolean acceptsInput(MinecraftClient client) {
        return client.player != null && client.currentScreen == null && client.getOverlay() == null && client.isWindowFocused();
    }

    public static int doubleTapWindow(int vanilla) {
        ClientModule module = enabledModule();
        return module != null && module.setting(DISABLE_DOUBLE_TAP, false) ? 0 : vanilla;
    }

    public static void onFlightStarted() {
        ClientModule module = enabledModule();
        if (module == null || !module.setting(TOGGLE_SNEAK, false) || !module.setting(UNSNEAK_ON_FLIGHT, true)) return;
        ClientConfig config = AsiaClient.get().config();
        if (config.sneakToggled) {
            config.sneakToggled = false;
            config.queueSprintSave();
        }
    }

    private static boolean canBoost(MinecraftClient client, ClientModule module) {
        var server = client.getServer();
        return module.setting(FLY_BOOST, false) && server != null && !server.isRemote()
            && client.player != null && client.player.getAbilities().creativeMode && client.player.getAbilities().flying;
    }

    public static float flightMultiplier(MinecraftClient client) {
        ClientModule module = enabledModule();
        if (module != null && canBoost(client, module) && physicallyPressed(client, client.options.sprintKey)) {
            return (float) module.number(FLY_BOOST_AMOUNT, 4.0D);
        }
        return 1.0F;
    }

    static ClientModule enabledModule() {
        AsiaClient asia = AsiaClient.get();
        if (asia == null) return null;
        ClientModule module = asia.modules().get(MODULE_ID);
        return module != null && module.enabled() ? module : null;
    }

}
