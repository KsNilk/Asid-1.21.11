package dev.asia.client;

import dev.asia.client.airdrop.AirdropLocator;
import dev.asia.client.animatium.Animatium;
import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.attackindicator.AttackIndicatorState;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.blockhighlight.BlockHighlightRenderer;
import dev.asia.client.compat.SodiumCompat;
import dev.asia.client.command.BindCommand;
import dev.asia.client.command.WaypointCommand;
import dev.asia.client.waypoint.WaypointManager;
import dev.asia.client.waypoint.WaypointRenderer;
import dev.asia.client.coolite.CooldownHud;
import dev.asia.client.chatheads.ChatHeads;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.confirmedhit.ConfirmedHit;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.PotionIcons;
import dev.asia.client.hitbox.Hitbox;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.killtracker.KillTracker;
import dev.asia.client.legendwatch.LegendwatchConfig;
import dev.asia.client.legendwatch.listener.ChatListener;
import dev.asia.client.legendwatch.tracker.CraftTracker;
import dev.asia.client.module.ModuleManager;
import dev.asia.client.module.ClientModule;
import dev.asia.client.nickname.Nickname;
import dev.asia.client.reachdisplay.ReachDisplay;
import dev.asia.client.render.AsiaNanoVgRenderer;
import dev.asia.client.sprint.Sprint;
import dev.asia.client.sprint.SprintHud;
import dev.asia.client.teammates.Teammates;
import dev.asia.client.teammates.render.TeammateRenderer;
import dev.asia.client.music.MusicController;
import dev.asia.client.ui.ClientGui;
import dev.asia.client.zoom.ZoomController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AsiaClient implements ClientModInitializer {
    public static final String MOD_ID = "asia";
    public static final String RELEASE_DATE = "#261213";
    public static final Logger LOGGER = LoggerFactory.getLogger("Asia Client");
    private static final KeyBinding.Category TABGUI_CATEGORY = KeyBinding.Category.create(Identifier.of(MOD_ID, "tabgui"));

    private static AsiaClient instance;

    private final ModuleManager modules = new ModuleManager();
    private ClientConfig config;
    private KeyBinding openMenuKey;
    private final List<KeyBinding> clientKeyBindings = new ArrayList<>();
    private final List<TabGuiBinding> tabGuiBindings = new ArrayList<>();
    private final Set<Integer> previousTabStringKeys = new HashSet<>();
    private final Set<Integer> previousModuleKeys = new HashSet<>();

    private record TabGuiBinding(KeyBinding key, int action) {
    }

    @Override
    public void onInitializeClient() {
        instance = this;
        config = ClientConfig.load();
        modules.applyConfig(config);
        ReachDisplay.initialize();
        Sprint.setToggleKeys(
            registerClientKeyBinding(new KeyBinding("key.asia.sprint.toggle", GLFW.GLFW_KEY_UNKNOWN, KeyBinding.Category.MOVEMENT)),
            registerClientKeyBinding(new KeyBinding("key.asia.sprint.sneak", GLFW.GLFW_KEY_UNKNOWN, KeyBinding.Category.MOVEMENT)));
        ClientTickEvents.END_CLIENT_TICK.register(SprintHud::tick);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> applyProfileSettings());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveConfig());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> AsiaNanoVgRenderer.closeHudCache());
        ClientTickEvents.END_CLIENT_TICK.register(Animatium::tick);
        ClientTickEvents.END_CLIENT_TICK.register(AttackIndicatorState::tick);
        ClientTickEvents.START_CLIENT_TICK.register(ConfirmedHit::tick);
        BlockHighlightRenderer.initialize();
        Hitbox.initialize();
        TeammateRenderer.initialize();
        CooldownHud.applyConfig();
        ArmorStatusHud.initialize();
        ItemCounterHud.initialize();
        BindCommand.initialize();
        WaypointManager.initialize();
        WaypointCommand.initialize();
        WaypointRenderer.initialize();
        AirdropLocator.initialize();
        ZoomController.initialize();
        ChatHeads.init();
        Nickname.initialize();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> Nickname.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Nickname.reset());
        PotionIcons.initialize();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CooldownHud.reset());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> Teammates.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Teammates.clear());
        LegendwatchConfig.syncFromModules();
        KillTracker.init();
        if (!FabricLoader.getInstance().isModLoaded("legendwatch")) {
            CraftTracker.init();
            ChatListener.init();
            ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> CraftTracker.onMatchReset());
            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CraftTracker.onMatchReset());
        }

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenMouseEvents.beforeMouseClick(screen).register((currentScreen, click) -> {
                if (click.button() == 0) AsiaHud.beginCompassDrag((float) click.x(), (float) click.y());
            });
            ScreenMouseEvents.beforeMouseDrag(screen).register((currentScreen, click, offsetX, offsetY) -> {
                if (click.button() == 0) AsiaHud.updateCompassDrag((float) click.x(), (float) click.y());
            });
            ScreenMouseEvents.afterMouseRelease(screen).register((currentScreen, click, consumed) -> {
                if (click.button() == 0) AsiaHud.endCompassDrag();
                return consumed;
            });
            ScreenEvents.remove(screen).register(currentScreen -> AsiaHud.endCompassDrag());
        });

        openMenuKey = registerClientKeyBinding(
            new KeyBinding(
                "key.asia.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of(MOD_ID, "client"))
            )
        );
        BetterChat.setCopyKey(registerClientKeyBinding(
            new KeyBinding("key.asia.copy_chat", GLFW.GLFW_KEY_LEFT_CONTROL, openMenuKey.getCategory())));
        registerTabGuiBinding("up", GLFW.GLFW_KEY_UP, AsiaHud.TAB_UP);
        registerTabGuiBinding("up_numpad", GLFW.GLFW_KEY_KP_8, AsiaHud.TAB_UP);
        registerTabGuiBinding("down", GLFW.GLFW_KEY_DOWN, AsiaHud.TAB_DOWN);
        registerTabGuiBinding("down_numpad", GLFW.GLFW_KEY_KP_2, AsiaHud.TAB_DOWN);
        registerTabGuiBinding("left", GLFW.GLFW_KEY_LEFT, AsiaHud.TAB_LEFT);
        registerTabGuiBinding("left_numpad", GLFW.GLFW_KEY_KP_4, AsiaHud.TAB_LEFT);
        registerTabGuiBinding("right", GLFW.GLFW_KEY_RIGHT, AsiaHud.TAB_RIGHT);
        registerTabGuiBinding("right_numpad", GLFW.GLFW_KEY_KP_6, AsiaHud.TAB_RIGHT);
        registerTabGuiBinding("enter", GLFW.GLFW_KEY_ENTER, AsiaHud.TAB_ENTER);
        registerTabGuiBinding("enter_numpad", GLFW.GLFW_KEY_KP_ENTER, AsiaHud.TAB_ENTER);
        registerTabGuiBinding("select_numpad", GLFW.GLFW_KEY_KP_5, AsiaHud.TAB_ENTER);
        registerTabGuiNumberBinding("increase", GLFW.GLFW_KEY_N, true);
        registerTabGuiNumberBinding("decrease", GLFW.GLFW_KEY_J, false);
        registerTabGuiNumberBinding("increase_numpad", GLFW.GLFW_KEY_KP_ADD, true);
        registerTabGuiNumberBinding("decrease_numpad", GLFW.GLFW_KEY_KP_SUBTRACT, false);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            WaypointManager.tickTemporary(client);
            Nickname.tick(client);
            MusicController.tick();
            CooldownHud.tick(client);
            ItemCounterHud.tick(client);
            while (openMenuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(ClientGui.create());
                }
            }
            for (TabGuiBinding binding : tabGuiBindings) {
                while (binding.key().wasPressed()) AsiaHud.handleTabGuiKey(binding.action());
            }
            processTabGuiStringInput(client);
            processModuleKeys(client);
        });

        LOGGER.info(
            "Asia Client initialized on Minecraft {} with Sodium {}",
            FabricLoader.getInstance().getModContainer("minecraft").map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("unknown"),
            SodiumCompat.status()
        );
    }

    private void processModuleKeys(MinecraftClient client) {
        Set<Integer> down = new HashSet<>();
        if (client.isWindowFocused()) {
            modules.all().forEach(module -> {
                int key = module.keybind();
                if (key != -1 && isModuleKeyPressed(key)) down.add(key);
            });
            if (client.currentScreen == null && client.world != null && client.player != null
                && client.getOverlay() == null && !AsiaHud.isTabStringEditing()) {
                boolean changed = false;
                for (var module : modules.all()) {
                    int key = module.keybind();
                    if (!module.id().equals("zoom") && key != -1 && down.contains(key)
                        && !previousModuleKeys.contains(key)) {
                        module.toggle();
                        changed = true;
                    }
                }
                if (changed) saveConfig();
            }
        }
        previousModuleKeys.clear();
        previousModuleKeys.addAll(down);
    }

    public static boolean isModuleKeyPressed(int keybind) {
        if (keybind == -1) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!client.isWindowFocused()) return false;
        long window = client.getWindow().getHandle();
        if (ClientModule.isMouseKeybind(keybind)) {
            return GLFW.glfwGetMouseButton(window, ClientModule.mouseButton(keybind)) == GLFW.GLFW_PRESS;
        }
        return keybind >= 32 && keybind <= 348
            && GLFW.glfwGetKey(window, keybind) == GLFW.GLFW_PRESS;
    }

    private void registerTabGuiBinding(String name, int keyCode, int action) {
        KeyBinding key = registerClientKeyBinding(new KeyBinding(
            "key.asia.tabgui." + name,
            InputUtil.Type.KEYSYM,
            keyCode,
            TABGUI_CATEGORY
        ));
        tabGuiBindings.add(new TabGuiBinding(key, action));
    }

    private void registerTabGuiNumberBinding(String name, int keyCode, boolean increase) {
        KeyBinding key = registerClientKeyBinding(new KeyBinding(
            "key.asia.tabgui." + name,
            InputUtil.Type.KEYSYM,
            keyCode,
            TABGUI_CATEGORY
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) AsiaHud.adjustSelectedTabNumber(increase);
        });
    }

    private KeyBinding registerClientKeyBinding(KeyBinding binding) {
        KeyBindingHelper.registerKeyBinding(binding);
        clientKeyBindings.add(binding);
        return binding;
    }

    private void processTabGuiStringInput(MinecraftClient client) {
        if (!AsiaHud.isTabStringEditing() || client.currentScreen != null) {
            previousTabStringKeys.clear();
            return;
        }
        long handle = client.getWindow().getHandle();
        Set<Integer> keys = new HashSet<>();
        for (int key = GLFW.GLFW_KEY_A; key <= GLFW.GLFW_KEY_Z; key++) keys.add(key);
        for (int key = GLFW.GLFW_KEY_0; key <= GLFW.GLFW_KEY_9; key++) keys.add(key);
        int[] punctuation = {GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_APOSTROPHE, GLFW.GLFW_KEY_COMMA,
            GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_PERIOD, GLFW.GLFW_KEY_SLASH, GLFW.GLFW_KEY_SEMICOLON,
            GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_LEFT_BRACKET, GLFW.GLFW_KEY_BACKSLASH,
            GLFW.GLFW_KEY_RIGHT_BRACKET, GLFW.GLFW_KEY_GRAVE_ACCENT, GLFW.GLFW_KEY_BACKSPACE};
        for (int key : punctuation) keys.add(key);

        Set<Integer> down = new HashSet<>();
        for (int key : keys) {
            if (GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS) down.add(key);
        }
        boolean shift = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        for (int key : down) {
            if (previousTabStringKeys.contains(key)) continue;
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                AsiaHud.deleteSelectedTabStringCharacter();
                continue;
            }
            String value = tabInputCharacter(key, shift);
            if (!value.isEmpty()) AsiaHud.appendSelectedTabString(value);
        }
        previousTabStringKeys.clear();
        previousTabStringKeys.addAll(down);
    }

    private static String tabInputCharacter(int key, boolean shift) {
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
            return String.valueOf((char) (shift ? key : Character.toLowerCase(key)));
        }
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            String shifted = ")!@#$%^&*(";
            return String.valueOf(shift ? shifted.charAt(key - GLFW.GLFW_KEY_0) : (char) key);
        }
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> " ";
            case GLFW.GLFW_KEY_APOSTROPHE -> shift ? "\"" : "'";
            case GLFW.GLFW_KEY_COMMA -> shift ? "<" : ",";
            case GLFW.GLFW_KEY_MINUS -> shift ? "_" : "-";
            case GLFW.GLFW_KEY_PERIOD -> shift ? ">" : ".";
            case GLFW.GLFW_KEY_SLASH -> shift ? "?" : "/";
            case GLFW.GLFW_KEY_SEMICOLON -> shift ? ":" : ";";
            case GLFW.GLFW_KEY_EQUAL -> shift ? "+" : "=";
            case GLFW.GLFW_KEY_LEFT_BRACKET -> shift ? "{" : "[";
            case GLFW.GLFW_KEY_BACKSLASH -> shift ? "|" : "\\";
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> shift ? "}" : "]";
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> shift ? "~" : "`";
            default -> "";
        };
    }

    public void setModuleKeybind(ClientModule module, int keyCode) {
        module.setKeybind(keyCode);
        if (module.keybind() != -1) previousModuleKeys.add(module.keybind());
        saveConfig();
    }

    public void saveConfig() {
        modules.writeConfig(config);
        for (KeyBinding binding : clientKeyBindings) {
            config.clientKeybinds.put(binding.getId(), binding.getBoundKeyTranslationKey());
        }
        var musicSettings = MusicController.captureSettings();
        if (musicSettings != null) config.musicSettings = musicSettings;
        config.save();
        LegendwatchConfig.syncFromModules();
    }

    public void reloadConfig() {
        config.flushSprintSave();
        config = ClientConfig.load();
        modules.applyConfig(config);
        CooldownHud.applyConfig();
        applyProfileSettings();
        LegendwatchConfig.syncFromModules();
    }

    public boolean reloadConfig(Path path) {
        ClientConfig profile = ClientConfig.loadProfile(path);
        if (profile == null) return false;
        config.flushSprintSave();
        config = profile;
        modules.applyConfig(config);
        CooldownHud.applyConfig();
        applyProfileSettings();
        saveConfig();
        return true;
    }

    private void applyProfileSettings() {
        MusicController.applySettings(config.musicSettings);
        boolean changed = false;
        for (KeyBinding binding : clientKeyBindings) {
            String key = config.clientKeybinds.get(binding.getId());
            if (key == null || key.equals(binding.getBoundKeyTranslationKey())) continue;
            try {
                binding.setBoundKey(InputUtil.fromTranslationKey(key));
                changed = true;
            } catch (IllegalArgumentException ignored) {
                // Keep the current binding if the saved key is invalid.
            }
        }
        if (changed) {
            KeyBinding.updateKeysByCode();
            client().options.write();
        }
    }

    public ModuleManager modules() {
        return modules;
    }

    public ClientConfig config() {
        return config;
    }

    public static AsiaClient get() {
        return instance;
    }

    public static MinecraftClient client() {
        return MinecraftClient.getInstance();
    }
}
