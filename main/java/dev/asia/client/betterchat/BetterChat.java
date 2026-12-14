package dev.asia.client.betterchat;

import dev.asia.client.config.ClientConfig;
import net.minecraft.client.util.InputUtil;
import dev.asia.client.AsiaClient;
import dev.asia.client.hud.HudScale;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import java.util.List;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class BetterChat {
    public static final String MODULE_ID = "better_chat";
    public static final String NAME = "Chat";
    public static final int PADDING = 4;
    public static final int BOTTOM_MARGIN = 40;

    private static final String SMOOTH = "Smooth Animation";
    private static final String SCALE = "Scale";
    private static final String WIDTH = "Width";
    private static final String HISTORY = "History";
    private static final String STACK = "Message Stacking";
    private static final String APPEARANCE = "Chat Appearance";
    private static final String HEADS = "Player Heads";
    private static final String EMOJI = "Emoji";
    private static final String COPY = "Copy Messages";
    private static final String IMAGES = "Image Previews";
    private static final String NAME_STYLE = "Name Style";
    private static final String TIME = "Timestamps";
    private static final String MENTIONS = "Mentions";
    private static final String BACKGROUND = "Chat Background Opacity";
    private static final String SHOW_HEADS = "Chat Heads";
    private static final List<String> DISPLAY_GROUPS = List.of(STACK, EMOJI, NAME_STYLE, TIME);
    private static final List<String> LEGACY_HEAD_SETTINGS = List.of(
        "Render Position", "Sender Detection", "Smart Heuristics", "System Messages", "Offset Non Player Text",
        "Shadow", "Hat", "3D Amount", "Right Padding");
    private static final int DEFAULT_WIDTH = 320;
    private static final int DEFAULT_SCALE_PERCENT = 100;
    private static KeyBinding copyKey;

    private BetterChat() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, NAME, "Customize chat messages, appearance, and interactions",
            ModuleCategory.VISUALS, true)
            .setting(SMOOTH, "Slide new chat messages into view", true)
            .number("Smooth Chat Speed", "Speed of the chat animation", 3, 1, 10, 1)
            .setting("Hide Chat", "Hide the message area of chat", false)
            .setting("Hide Profane Messages", "Hide messages with profanity instead of masking the matched words", false)
            .number(SCALE, "Chat text scale (%)", DEFAULT_SCALE_PERCENT, 10, 100, 1)
            .number(WIDTH, "Chat width (GUI pixels)", DEFAULT_WIDTH, 40, 320, 1)
            .group(HISTORY, "Chat history and message length",
                new ClientSetting("Unlimited Chat History", "Keep more than the vanilla chat history limit", true),
                new ClientSetting("Keep Chat on Disconnect", "Keep the chat history when you leave or switch servers", true),
                new ClientSetting("Modern Chat Length on Hypixel", "Use the modern 256-character limit on Hypixel", false),
                new ClientSetting("Long Chat in Singleplayer", "Allow longer messages in local worlds", false))
            .group(STACK, "Combine duplicate chat messages",
                new ClientSetting("Stack Duplicate Messages", "Combine repeated chat messages into a single entry", false),
                new ClientSetting("Time-Based Stacking", "Stack duplicates within a time window, even if other messages arrive between them", true),
                ClientSetting.number("Stacking Window", "Time window for stacking duplicates in seconds", 10, 1, 60, 1),
                new ClientSetting("Ignore Blank Messages", "Skip blank lines when looking for duplicate messages", false),
                new ClientSetting("Ignore Line Breaks", "Skip separator lines when looking for duplicate messages", false))
            .group(APPEARANCE, "Chat placement, text, and background",
                new ClientSetting("Raise Chat", "Move chat up by 12 pixels", false),
                new ClientSetting("Chat Text Shadow", "Draw a shadow behind chat text", true),
                ClientSetting.number(BACKGROUND, "Multiplier for the chat message background opacity", 1, 0, 1, 0.01),
                ClientSetting.number("Input Background Opacity", "Opacity of the chat input background", 5, 0, 10, 0.1))
            .group(HEADS, "Show Minecraft player heads beside chat messages",
                new ClientSetting(SHOW_HEADS, "Show a player's head beside their chat message", false),
                new ClientSetting("Find Unknown Player Skins", "Look up skins for senders outside the player list", false),
                ClientSetting.enumValue("Render Position", "Head placement", "Before Name", "Before Name", "Before Line"),
                ClientSetting.enumValue("Sender Detection", "How message senders are identified", "UUID and Heuristic",
                    "UUID and Heuristic", "UUID Only", "Heuristic Only"),
                new ClientSetting("Smart Heuristics", "Prefer names near the start of a message", true),
                new ClientSetting("System Messages", "Detect senders in server messages", true),
                new ClientSetting("Offset Non Player Text", "Reserve head space on other lines", true),
                new ClientSetting("Shadow", "Draw the head shadow", true),
                new ClientSetting("Hat", "Draw the skin hat layer", true),
                ClientSetting.number("3D Amount", "Hat layer depth", 0.0D, 0.0D, 1.0D, 0.05D),
                ClientSetting.number("Right Padding", "Space after the head", 1.0D, 0.0D, 8.0D, 1.0D))
            .group(EMOJI, "Emoji appearance and shortcodes",
                new ClientSetting("Chat Emoji", "Show emoji in chat and suggest shortcodes as you type", true),
                new ClientSetting("Unicode Emoji Only", "Use the Minecraft font for emoji supported by the game", false),
                new ClientSetting("Convert Incoming Shortcodes", "Turn emoji shortcodes in incoming messages into emoji", true),
                new ClientSetting("Send Emoji as Shortcodes", "Send emoji to the server as shortcodes", false))
            .group(COPY, "Copy a chat message to the clipboard",
                new ClientSetting("Copy Chat", "Copy a message by holding the Copy Chat key while clicking", false),
                new ClientSetting("Right Click to Copy", "Right-click a message to copy it without holding a key", true))
            .group(IMAGES, "Preview linked images while hovering over a message",
                new ClientSetting("Hover Image Preview", "Preview images in a message and use Control to cycle between them", false),
                ClientSetting.number("Minimum Image Size", "Minimum preview size as a percentage of the screen", 0, 0, 100, 1),
                ClientSetting.number("Maximum Image Size", "Maximum preview size as a percentage of the screen", 30, 0, 100, 1),
                new ClientSetting("Shift to Expand Images", "Hold Shift to expand the preview to fit the screen", true))
            .group(NAME_STYLE, "Styles for your username when other players mention you",
                ClientSetting.color("Highlight Name Color", "Color for your username in mentions", 0xFFFFFF55),
                new ClientSetting("Bold Names", "Make the highlighted name bold", false),
                new ClientSetting("Italic Names", "Italicize the highlighted name", false),
                new ClientSetting("Underline Names", "Underline the highlighted name", false),
                new ClientSetting("Strikethrough Names", "Apply strikethrough to the highlighted name", false),
                new ClientSetting("Obfuscate Names", "Apply Minecraft's obfuscated text style to the highlighted name", false))
            .group(TIME, "Time displayed next to each message",
                new ClientSetting("Chat Timestamps", "Show the arrival time before each message", false),
                ClientSetting.color("Timestamp Color", "Color of the chat timestamp", 0xFFAAAAAA),
                ClientSetting.color("Timestamp Bracket Color", "Color of the brackets around the timestamp", 0xFFAAAAAA),
                new ClientSetting("Italic Timestamps", "Italicize timestamps", true),
                new ClientSetting("Bold Timestamps", "Make timestamps bold", false),
                new ClientSetting("12-Hour Clock", "Use a 12-hour clock for the timestamp", true),
                new ClientSetting("Show AM/PM", "Show AM or PM in 12-hour mode", false),
                new ClientSetting("Show Seconds", "Include seconds in the timestamp", false),
                new ClientSetting("Show Brackets", "Put square brackets around the timestamp", true))
            .group(MENTIONS, "Play a sound when a message mentions you",
                new ClientSetting("Highlight Mentions", "Highlight your username in messages from others", true),
                new ClientSetting("Chat Ping Sound", "Play a sound when a message contains your name", true),
                new ClientSetting("Exact Name Match", "Require your full username to be a separate word", false));
    }

    public interface MessageLookup {
        ChatHudLine asia$findMessage(double mouseX, double mouseY);
    }

    public static void setCopyKey(KeyBinding binding) {
        copyKey = binding;
    }

    public static boolean copyKeyDown() {
        if (copyKey == null || copyKey.isUnbound()) return false;
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(copyKey);
        var window = MinecraftClient.getInstance().getWindow();
        return key.getCategory() == InputUtil.Type.MOUSE
            ? GLFW.glfwGetMouseButton(window.getHandle(), key.getCode()) == GLFW.GLFW_PRESS
            : key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(window, key.getCode());
    }

    public static void migrateSettings(ClientConfig config) {
        String opacity = MODULE_ID + "." + APPEARANCE + "/" + BACKGROUND;
        String oldBackground = MODULE_ID + ".Clear Background";
        String clear = config.values.get(oldBackground);
        if (clear == null && config.settings.containsKey(oldBackground)) {
            clear = String.valueOf(config.settings.get(oldBackground));
        }
        if (!config.values.containsKey(opacity) && Boolean.parseBoolean(clear)) {
            config.values.put(opacity, "0");
        }
        String heads = MODULE_ID + "." + HEADS + "/" + SHOW_HEADS;
        Boolean oldHeads = config.modules.get("chat_heads");
        if (!config.values.containsKey(heads) && !config.settings.containsKey(heads) && oldHeads != null) {
            config.values.put(heads, oldHeads.toString());
        }
        for (String setting : LEGACY_HEAD_SETTINGS) {
            String key = MODULE_ID + "." + HEADS + "/" + setting;
            if (config.values.containsKey(key) || config.settings.containsKey(key)) continue;
            String oldKey = "chat_heads." + setting;
            String value = config.values.get(oldKey);
            Boolean legacyBoolean = config.settings.get(oldKey);
            if (value == null && legacyBoolean != null) value = legacyBoolean.toString();
            if (value != null) config.values.put(key, value);
        }
    }

    public static boolean enabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    public static boolean hasCustomLayout() {
        return enabled() || hasCustomPosition() || HudScale.get(MODULE_ID) != 1.0F;
    }

    public static boolean smoothAnimation() {
        ClientModule module = module();
        return module != null && module.enabled() && module.setting(SMOOTH, true);
    }

    public static long animationNanos() {
        return Math.round(750_000_000D / module().number("Smooth Chat Speed", 3));
    }

    public static boolean hideChat() { return enabled() && module().setting("Hide Chat", false); }
    public static boolean stopProfaneMessages() { return enabled() && module().setting("Hide Profane Messages", false); }
    public static boolean unlimitedHistory() { return option(HISTORY, "Unlimited Chat History"); }
    public static boolean keepChat() { return option(HISTORY, "Keep Chat on Disconnect"); }
    public static boolean modernHypixelLength() { return option(HISTORY, "Modern Chat Length on Hypixel"); }
    public static boolean longSingleplayer() { return option(HISTORY, "Long Chat in Singleplayer"); }
    public static boolean stackMessages() { return option(STACK, "Stack Duplicate Messages"); }
    public static boolean timeBasedStacking() { return option(STACK, "Time-Based Stacking"); }
    public static int stackingWindow() { return (int) number(STACK, "Stacking Window", 10); }
    public static boolean stackIgnoreBlank() { return option(STACK, "Ignore Blank Messages"); }
    public static boolean stackIgnoreBreak() { return option(STACK, "Ignore Line Breaks"); }
    public static boolean shadow() { return !enabled() || option(APPEARANCE, "Chat Text Shadow"); }
    public static boolean chatHeads() { return option(HEADS, SHOW_HEADS); }
    public static List<ClientSetting> chatHeadSettings() {
        ClientModule module = module();
        return module == null ? List.of() : module.findGroup(HEADS).children();
    }

    public static boolean fetchUnknownHeads() { return chatHeads() && option(HEADS, "Find Unknown Player Skins"); }
    public static boolean emoji() { return option(EMOJI, "Chat Emoji"); }
    public static boolean emojiUnicodeOnly() { return option(EMOJI, "Unicode Emoji Only"); }
    public static boolean emojiConvertShortcodes() { return option(EMOJI, "Convert Incoming Shortcodes"); }
    public static boolean emojiSendShortcodes() { return option(EMOJI, "Send Emoji as Shortcodes"); }
    public static boolean copyChat() { return option(COPY, "Copy Chat"); }
    public static boolean copyChatRightClick() { return option(COPY, "Right Click to Copy"); }
    public static boolean hoverImagePreview() { return option(IMAGES, "Hover Image Preview"); }
    public static double minImageSize() { return number(IMAGES, "Minimum Image Size", 0); }
    public static double maxImageSize() { return number(IMAGES, "Maximum Image Size", 30); }
    public static boolean fullscreenImage() { return option(IMAGES, "Shift to Expand Images"); }
    public static boolean nameBold() { return option(NAME_STYLE, "Bold Names"); }
    public static boolean nameItalic() { return option(NAME_STYLE, "Italic Names"); }
    public static boolean nameUnderline() { return option(NAME_STYLE, "Underline Names"); }
    public static boolean nameStrikethrough() { return option(NAME_STYLE, "Strikethrough Names"); }
    public static boolean nameObfuscated() { return option(NAME_STYLE, "Obfuscate Names"); }
    public static boolean timestamps() { return option(TIME, "Chat Timestamps"); }
    public static boolean timestampItalics() { return option(TIME, "Italic Timestamps"); }
    public static boolean timestampBold() { return option(TIME, "Bold Timestamps"); }
    public static boolean twelveHourClock() { return option(TIME, "12-Hour Clock"); }
    public static boolean showAmPm() { return option(TIME, "Show AM/PM"); }
    public static boolean showSeconds() { return option(TIME, "Show Seconds"); }
    public static boolean showBrackets() { return option(TIME, "Show Brackets"); }
    public static boolean pingSound() { return option(MENTIONS, "Chat Ping Sound"); }
    public static boolean pingExactMatch() { return option(MENTIONS, "Exact Name Match"); }
    public static boolean highlightMentions() { return option(MENTIONS, "Highlight Mentions"); }
    public static int highlightNameColor() { return module().findChild(NAME_STYLE, "Highlight Name Color").color(); }
    public static int timestampColor() { return module().findChild(TIME, "Timestamp Color").color(); }
    public static int timestampBracketsColor() { return module().findChild(TIME, "Timestamp Bracket Color").color(); }

    public static float backgroundOpacity(float vanilla) {
        return (float) (vanilla * number(APPEARANCE, BACKGROUND, 1));
    }

    public static int inputBackground(int vanilla) {
        int opacity = (int) (ColorHelper.getAlpha(vanilla) * number(APPEARANCE, "Input Background Opacity", 5) / 5);
        return ColorHelper.withAlpha(Math.min(255, opacity), vanilla);
    }

    public static int displaySettingsHash() {
        if (!enabled()) return 0;
        int hash = Boolean.hashCode(unlimitedHistory());
        hash = 31 * hash + Boolean.hashCode(stopProfaneMessages());
        hash = 31 * hash + Boolean.hashCode(shadow());
        hash = 31 * hash + Boolean.hashCode(highlightMentions());
        hash = 31 * hash + Boolean.hashCode(pingExactMatch());
        for (String group : DISPLAY_GROUPS) {
            for (ClientSetting setting : module().findGroup(group).children()) {
                hash = 31 * hash + switch (setting.type()) {
                    case BOOLEAN -> Boolean.hashCode(setting.enabled());
                    case NUMBER -> Double.hashCode(setting.number());
                    case COLOR -> setting.color();
                    default -> 0;
                };
            }
        }
        return hash;
    }

    private static boolean option(String group, String name) {
        ClientModule module = module();
        return module != null && module.enabled() && module.findChild(group, name).enabled();
    }

    private static double number(String group, String name, double fallback) {
        ClientModule module = module();
        return module != null && module.enabled() ? module.findChild(group, name).number() : fallback;
    }

    public static double scale() {
        double scale = enabled() ? module().number(SCALE, DEFAULT_SCALE_PERCENT) / 100.0
            : MinecraftClient.getInstance().options.getChatScale().getValue();
        return Math.max(0.1, scale) * HudScale.get(MODULE_ID);
    }

    public static int width() {
        return width(MinecraftClient.getInstance().getWindow().getScaledWidth());
    }

    private static int width(int screenWidth) {
        double width = enabled() ? module().number(WIDTH, DEFAULT_WIDTH)
            : ChatHud.getWidth(MinecraftClient.getInstance().options.getChatWidth().getValue());
        int requested = MathHelper.ceil(width * HudScale.get(MODULE_ID));
        int available = screenWidth - MathHelper.ceil(13 * scale());
        return MathHelper.clamp(requested, 1, Math.max(1, available));
    }

    public static int boxWidth(int screenWidth) {
        double scale = scale();
        return Math.min(screenWidth, MathHelper.ceil((MathHelper.ceil(width(screenWidth) / scale) + 3 * PADDING) * scale));
    }

    public static int lineHeight() {
        return (int) (9 * (1 + MinecraftClient.getInstance().options.getChatLineSpacing().getValue()));
    }

    public static int previewHeight(int screenHeight) {
        return Math.min(screenHeight, MathHelper.ceil(2 * lineHeight() * scale()));
    }

    public static boolean hasCustomPosition() {
        return position() != null;
    }

    public static int left(int screenWidth) {
        double[] position = position();
        return position == null ? 0 : MathHelper.clamp((int) position[0], 0, screenWidth - boxWidth(screenWidth));
    }

    public static int bottom(int screenHeight) {
        double[] position = position();
        int offset = verticalOffset();
        if (position == null) return Math.max(0, screenHeight - BOTTOM_MARGIN - offset);
        return MathHelper.clamp((int) position[1] - offset, previewHeight(screenHeight), screenHeight);
    }

    public static void move(int x, int bottom, int screenWidth, int screenHeight) {
        AsiaClient.get().config().hudPositions.put(MODULE_ID, new double[]{
            MathHelper.clamp(x, 0, screenWidth - boxWidth(screenWidth)),
            MathHelper.clamp(bottom, previewHeight(screenHeight), screenHeight) + verticalOffset()
        });
    }

    private static int verticalOffset() {
        return option(APPEARANCE, "Raise Chat") ? 12 : 0;
    }

    public static void reset() {
        ClientModule module = module();
        if (module == null) return;
        ClientModule defaults = createModule();
        resetSettings(module.settings(), defaults.settings());
        AsiaClient client = AsiaClient.get();
        client.config().hudPositions.remove(MODULE_ID);
        HudScale.set(MODULE_ID, 1.0F);
        client.saveConfig();
    }

    private static void resetSettings(List<ClientSetting> settings, List<ClientSetting> defaults) {
        for (int index = 0; index < settings.size(); index++) {
            ClientSetting setting = settings.get(index);
            ClientSetting original = defaults.get(index);
            if (setting.type() == ClientSetting.Type.GROUP) resetSettings(setting.children(), original.children());
            else setting.setValueString(original.valueString());
        }
    }

    private static ClientModule module() {
        AsiaClient client = AsiaClient.get();
        return client == null ? null : client.modules().get(MODULE_ID);
    }

    private static double[] position() {
        AsiaClient client = AsiaClient.get();
        if (client == null) return null;
        double[] position = client.config().hudPositions.get(MODULE_ID);
        return position != null && position.length >= 2
            && Double.isFinite(position[0]) && Double.isFinite(position[1]) ? position : null;
    }
}
