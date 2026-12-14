/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.chatheads;

import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.betterchat.ChatMessageText;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.nickname.Nickname;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.ChatMessages;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.object.PlayerTextObjectContents;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ChatHeads {
    public static final String HEAD_MARKER = "asid:chat_head";
    private static final Identifier PADDING_FONT = Identifier.of("asia", "chat_heads_padding");
    private static final Identifier DISABLE_RESOURCE = Identifier.of("chat_heads", "disable");
    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final Map<String, String> NAME_ALIASES = new LinkedHashMap<>();
    private static MessageContext currentContext = new MessageContext(null, false, false, ChatMessageText.Source.SYSTEM_CLIENT);
    private static boolean serverSentUuid;
    private static boolean serverDisabled;

    private ChatHeads() {
    }

    public record MessageContext(PlayerListEntry sender, boolean systemMessage, boolean serverUsesUuid,
                                 ChatMessageText.Source source) {
    }

    public record HeadData(PlayerListEntry player, int codePointIndex) {
    }

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            serverSentUuid = false;
            serverDisabled = false;
            NAME_ALIASES.clear();
            currentContext = new MessageContext(null, false, false, ChatMessageText.Source.SYSTEM_CLIENT);
        });
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of("asia", "chat_heads");
            }

            @Override
            public void reload(ResourceManager manager) {
                serverDisabled = manager.getResource(DISABLE_RESOURCE).isPresent();
            }
        });
    }

    public static MessageContext pushContext(UUID sender, boolean systemMessage) {
        MessageContext previous = currentContext;
        ClientPlayNetworkHandler network = MinecraftClient.getInstance().getNetworkHandler();
        PlayerListEntry player = sender == null || network == null ? null : network.getPlayerListEntry(sender);
        currentContext = new MessageContext(player, systemMessage, serverSentUuid || player != null,
            systemMessage ? ChatMessageText.Source.SYSTEM_SERVER : ChatMessageText.Source.PLAYER);
        return previous;
    }

    public static void restoreContext(MessageContext previous) {
        currentContext = previous;
    }

    public static MessageContext captureContext(Text message) {
        detectNameAlias(message);
        if (currentContext.sender() != null) serverSentUuid = true;
        return new MessageContext(currentContext.sender(), currentContext.systemMessage(), serverSentUuid, currentContext.source());
    }

    public static int settingsHash() {
        if (!enabled()) return 0;
        int hash = 1;
        for (ClientSetting setting : BetterChat.chatHeadSettings()) {
            int valueHash = switch (setting.type()) {
                case BOOLEAN -> Boolean.hashCode(setting.enabled());
                case NUMBER -> Double.hashCode(setting.number());
                case ENUM, STRING -> setting.option().hashCode();
                case COLOR -> Integer.hashCode(setting.color());
                case GROUP, ACTION -> 0;
            };
            hash = 31 * hash + valueHash;
        }
        return hash;
    }

    public static List<OrderedText> breakLines(Text message, Text original, MessageContext context,
                                                TextRenderer renderer, int width) {
        if (!enabled()) {
            return wrapLines(message, width, renderer);
        }

        boolean detectSender = !context.systemMessage() || option("System Messages", true);
        PlayerListEntry sender = detectSender ? context.sender() : null;
        String detection = enumOption("Sender Detection", "UUID and Heuristic");
        boolean forceHeuristic = message.getContent() instanceof net.minecraft.text.TranslatableTextContent translated
            && translated.getKey().equals("showcaseitem.misc.shared_item");
        if (detection.equals("Heuristic Only") || forceHeuristic) sender = null;
        boolean heuristicAllowed = detectSender && (!detection.equals("UUID Only") || forceHeuristic)
            && (detection.equals("Heuristic Only") || forceHeuristic || !context.serverUsesUuid() || !option("Smart Heuristics", true));

        ArrayList<Text> components = ChatHeadTextProcessor.split(message);
        if (ChatHeadTextProcessor.containsPlayerSprite(components)) {
            return wrapLines(message, width, renderer);
        }

        PlayerNames names = new PlayerNames(MinecraftClient.getInstance().getNetworkHandler());
        if (sender != null) names.addProfileName(sender);
        else if (heuristicAllowed) names.collectProfileNames();

        PlayerListEntry detected = ChatHeadTextProcessor.addChatHeadForClickTellCommand(components, names);
        if (detected == null) {
            if (sender != null) names.add(sender);
            else if (heuristicAllowed) names.collectAllNames();
            detected = ChatHeadTextProcessor.addChatHeadForPlayerName(components, names);
        }
        if (detected == null) detected = sender;
        String unknown = detected == null && BetterChat.fetchUnknownHeads()
            ? ChatMessageText.senderName(original, context.source()) : null;
        MutableText head = detected != null ? createHead(detected, message)
            : unknown != null ? createHead(ProfileComponent.ofDynamic(unknown), option("Hat", true), message) : null;

        if (enumOption("Render Position", "Before Name").equals("Before Line")) {
            if (option("Offset Non Player Text", true)) {
                List<OrderedText> lines = wrapLines(message, Math.max(1, width - headWidth()), renderer);
                List<OrderedText> result = new ArrayList<>(lines.size());
                for (int index = 0; index < lines.size(); index++) {
                    OrderedText prefix = index == 0 && head != null
                        ? head.asOrderedText() : padding(headWidth()).asOrderedText();
                    result.add(OrderedText.concat(prefix, lines.get(index)));
                }
                return result;
            }
            Text decorated = head == null ? message : Text.empty().append(head).append(message);
            return wrapLines(decorated, width, renderer);
        }

        if (head == null) return wrapLines(message, width, renderer);
        Text decorated = ChatHeadTextProcessor.containsPlayerSprite(components)
            ? ChatHeadTextProcessor.join(components) : Text.empty().append(head).append(message);
        return wrapLines(decorated, width, renderer);
    }

    private static List<OrderedText> wrapLines(Text message, int width, TextRenderer renderer) {
        return ChatMessages.breakRenderedChatMessageLines(Nickname.mask(message), width, renderer);
    }

    public static MutableText createHead(PlayerListEntry player, Text message) {
        return createHead(ProfileComponent.ofStatic(player.getProfile()), option("Hat", true) && player.shouldShowHat(), message);
    }

    private static MutableText createHead(ProfileComponent profile, boolean hat, Text message) {
        Style style = Style.EMPTY.withColor(0xFFFFFF).withInsertion(HEAD_MARKER)
            .withBold(false).withItalic(false).withObfuscated(false).withUnderline(false)
            .withStrikethrough(message.getStyle().isStrikethrough());
        if (!option("Shadow", true)) style = style.withoutShadow();
        MutableText head = Text.object(new PlayerTextObjectContents(profile, hat)).setStyle(style);
        return Text.empty().append(head).append(padding(headWidth() - 8));
    }

    private static MutableText padding(int width) {
        return Text.literal(String.valueOf((char) (0xE000 + Math.clamp(width, 0, 32))))
            .setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(PADDING_FONT)).withBold(false).withItalic(false));
    }

    public static boolean isChatHead(Style style) {
        return HEAD_MARKER.equals(style.getInsertion());
    }

    public static float threeDeeAmount() {
        return (float) number("3D Amount", 0.0D);
    }

    public static boolean shadow() {
        return option("Shadow", true);
    }

    private static int headWidth() {
        return 8 + (int) number("Right Padding", 1.0D) + Math.round(2.0F * threeDeeAmount());
    }

    private static boolean enabled() {
        return BetterChat.chatHeads() && !serverDisabled && !FabricLoader.getInstance().isModLoaded("chat_heads");
    }

    private static boolean option(String name, boolean fallback) {
        ClientSetting setting = findSetting(name);
        return setting == null ? fallback : setting.enabled();
    }

    private static String enumOption(String name, String fallback) {
        ClientSetting setting = findSetting(name);
        return setting == null ? fallback : setting.option();
    }

    private static double number(String name, double fallback) {
        ClientSetting setting = findSetting(name);
        return setting == null ? fallback : setting.number();
    }

    private static ClientSetting findSetting(String name) {
        for (ClientSetting setting : BetterChat.chatHeadSettings()) {
            if (setting.name().equals(name)) return setting;
        }
        return null;
    }

    private static void detectNameAlias(Text message) {
        String text = FORMATTING.matcher(message.getString()).replaceAll("");
        int separator = text.indexOf(" is ");
        if (separator <= 0) return;
        String nickname = text.substring(0, separator);
        String profileName = text.substring(separator + 4);
        if (!nickname.contains(" ") && !profileName.isEmpty() && !profileName.contains(" ")) {
            NAME_ALIASES.put(nickname, profileName);
        }
    }

    public static HeadData scanForPlayerName(String message, PlayerNames names) {
        int[] sequence = message.codePoints().toArray();
        List<String> candidates = names.players.keySet().stream()
            .sorted(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder())).toList();
        for (int index = 0; index < sequence.length; index++) {
            if (index > 0 && isWordCharacter(sequence[index - 1]) && isWordCharacter(sequence[index])) continue;
            for (String name : candidates) {
                int[] nameSequence = name.codePoints().toArray();
                if (index + nameSequence.length > sequence.length) continue;
                if (isWordCharacter(nameSequence[nameSequence.length - 1]) && index + nameSequence.length < sequence.length
                    && isWordCharacter(sequence[index + nameSequence.length])) continue;
                boolean matches = true;
                for (int offset = 0; offset < nameSequence.length; offset++) {
                    if (sequence[index + offset] != nameSequence[offset]) {
                        matches = false;
                        break;
                    }
                }
                if (matches) return new HeadData(names.get(name), index);
            }
        }
        return null;
    }

    private static boolean isWordCharacter(int codePoint) {
        return Character.isLetterOrDigit(codePoint) || codePoint == '_' || Character.getNumericValue(codePoint) != -1;
    }

    public static final class PlayerNames {
        private final ClientPlayNetworkHandler network;
        private final Map<String, PlayerListEntry> players = new LinkedHashMap<>();

        private PlayerNames(ClientPlayNetworkHandler network) {
            this.network = network;
        }

        public void collectProfileNames() {
            if (network == null) return;
            network.getPlayerList().stream().filter(player -> !player.getProfile().name().startsWith("|slot_"))
                .forEach(this::addProfileName);
        }

        public void collectAllNames() {
            collectProfileNames();
            if (network != null) network.getPlayerList().stream()
                .filter(player -> !player.getProfile().name().startsWith("|slot_")).forEach(this::addDisplayName);
            addAliases();
        }

        public void addProfileName(PlayerListEntry player) {
            String name = FORMATTING.matcher(player.getProfile().name()).replaceAll("");
            if (!name.isBlank()) players.put(name, player);
        }

        public void add(PlayerListEntry player) {
            addProfileName(player);
            addDisplayName(player);
            addAliases();
        }

        private void addDisplayName(PlayerListEntry player) {
            if (player.getDisplayName() == null) return;
            String name = FORMATTING.matcher(player.getDisplayName().getString()).replaceAll("");
            if (!name.isBlank()) players.putIfAbsent(name, player);
        }

        private void addAliases() {
            NAME_ALIASES.forEach((nickname, profileName) -> {
                PlayerListEntry player = players.get(profileName);
                if (player != null) players.putIfAbsent(nickname, player);
            });
        }

        public PlayerListEntry get(String name) {
            return players.get(name);
        }
    }
}
