package dev.asia.client.betterchat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.Text;
import net.minecraft.network.message.FilterMask;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.TextVisitFactory;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatMessageText {
    private static final String PROFANITY_WORDS = "/assets/asia/chat/profanity.txt";
    private static final Pattern ANGLE_HEADER = Pattern.compile("^\\s*<([^\\r\\n<>]{1,80})>\\s*");
    private static final Pattern CHAT_HEADER = Pattern.compile("^([^\\r\\n]{1,96}?)\\s*(?:[:：]\\s*|[»›]\\s+)");
    private static final Pattern HEADER_USERNAME = Pattern.compile("(?<![A-Za-z0-9_])([A-Za-z0-9_]{1,16})(?:\\s*\\[[^\\]\\r\\n]+])*\\s*$");
    private static final Pattern RANK_PREFIX = Pattern.compile("(?:\\s*(?:\\[[^\\]\\r\\n]+]|[\\p{So}✫✪★☆]+))*\\s*");
    private static final Pattern CHANNEL_PREFIX = Pattern.compile("(?i)^\\s*(?:(?:Party|Guild|Officer|Co-?op|Shout)\\s*[>»›]|From\\b|To\\b)\\s*");
    private static final List<DateTimeFormatter> CLOCK_FORMATS = List.of("HH:mm", "HH:mm:ss", "h:mm", "h:mm:ss", "h:mm a", "h:mm:ss a")
        .stream().map(pattern -> DateTimeFormatter.ofPattern(pattern, Locale.US)).toList();

    public enum Source {
        PLAYER, SYSTEM_SERVER, SYSTEM_CLIENT
    }

    private ChatMessageText() {
    }

    @Nullable
    public static Text filter(Text message, Source source, @Nullable PlayerListEntry sender) {
        if (!BetterChat.enabled() || source == Source.SYSTEM_CLIENT) return message;

        ChatArguments arguments = ChatArguments.of(message);
        Text body = arguments == null ? message : arguments.get(arguments.body());
        StyledText display = StyledText.read(body);
        Header header = arguments == null ? Header.find(display.text(), source, sender) : null;
        BitSet masked = display.profanity(header == null ? 0 : header.bodyStart());
        if (masked.isEmpty()) return message;
        if (BetterChat.stopProfaneMessages()) return null;

        Text filtered = display.mask(masked);
        return arguments == null ? filtered : arguments.replace(message, arguments.body(), filtered);
    }

    public static Text decorate(Text message, Source source, Instant received, @Nullable PlayerListEntry sender) {
        if (!BetterChat.enabled()) return message;
        if (BetterChat.highlightMentions() && source != Source.SYSTEM_CLIENT) {
            message = highlightMentions(message, source, sender);
        }
        if (!BetterChat.timestamps()) return message;
        return Text.empty().append(timestamp(received)).append(" ").append(message);
    }

    public static Text timestamp(Instant received) {
        int format = BetterChat.showSeconds() ? 1 : 0;
        if (BetterChat.twelveHourClock()) format += BetterChat.showAmPm() ? 4 : 2;
        String time = CLOCK_FORMATS.get(format).format(received.atZone(ZoneId.systemDefault()));
        Style formatting = Style.EMPTY.withItalic(BetterChat.timestampItalics()).withBold(BetterChat.timestampBold());
        Text clock = Text.literal(time).setStyle(formatting.withColor(BetterChat.timestampColor() & 0xFFFFFF));
        if (!BetterChat.showBrackets()) return clock;

        Style brackets = formatting.withColor(BetterChat.timestampBracketsColor() & 0xFFFFFF);
        return Text.empty().append(Text.literal("[").setStyle(brackets)).append(clock)
            .append(Text.literal("]").setStyle(brackets));
    }

    public static void ping(Text message, Source source, @Nullable PlayerListEntry sender) {
        if (!BetterChat.pingSound() || source == Source.SYSTEM_CLIENT) return;

        MinecraftClient minecraft = MinecraftClient.getInstance();
        if (minecraft.player == null) return;
        String localName = minecraft.player.getGameProfile().name();
        if (sender != null && sender.getProfile().id().equals(minecraft.player.getUuid())) return;

        String body;
        ChatArguments arguments = ChatArguments.of(message);
        if (arguments != null) {
            if (arguments.sender() < 0 || containsName(TextVisitFactory.removeFormattingCodes(arguments.get(arguments.sender())), localName, true)) return;
            body = TextVisitFactory.removeFormattingCodes(arguments.get(arguments.body()));
        } else {
            body = TextVisitFactory.removeFormattingCodes(message);
            Header header = Header.find(body, source, sender);
            if (header != null) {
                if (header.outgoing() || header.name().equalsIgnoreCase(localName)) return;
                body = body.substring(header.bodyStart());
            }
        }
        if (findName(body, localName, BetterChat.pingExactMatch(), 0) >= 0) {
            minecraft.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0F, 1.0F));
        }
    }

    @Nullable
    public static String senderName(Text message, Source source) {
        if (source == Source.SYSTEM_CLIENT) return null;
        ChatArguments arguments = ChatArguments.of(message);
        if (arguments != null) {
            if (arguments.sender() < 0) return null;
            Matcher name = HEADER_USERNAME.matcher(TextVisitFactory.removeFormattingCodes(arguments.get(arguments.sender())));
            return name.find() ? name.group(1) : null;
        }
        Header header = Header.find(TextVisitFactory.removeFormattingCodes(message), source, null);
        return header == null || header.outgoing() ? null : header.name();
    }

    private static Style nameStyle() {
        Style style = Style.EMPTY.withColor(BetterChat.highlightNameColor() & 0xFFFFFF);
        if (BetterChat.nameBold()) style = style.withBold(true);
        if (BetterChat.nameItalic()) style = style.withItalic(true);
        if (BetterChat.nameUnderline()) style = style.withUnderline(true);
        if (BetterChat.nameStrikethrough()) style = style.withStrikethrough(true);
        if (BetterChat.nameObfuscated()) style = style.withObfuscated(true);
        return style;
    }

    private static Text highlightMentions(Text message, Source source, @Nullable PlayerListEntry sender) {
        MinecraftClient minecraft = MinecraftClient.getInstance();
        if (minecraft == null || minecraft.player == null) return message;
        String localName = minecraft.player.getGameProfile().name();
        ChatArguments arguments = ChatArguments.of(message);
        if (arguments != null) {
            Text body = arguments.get(arguments.body());
            Text highlighted = highlight(body, localName, 0);
            return highlighted == body ? message : arguments.replace(message, arguments.body(), highlighted);
        }

        Header header = Header.find(TextVisitFactory.removeFormattingCodes(message), source, sender);
        return highlight(message, localName, header == null ? 0 : header.bodyStart());
    }

    private static Text highlight(Text message, String name, int offset) {
        String text = TextVisitFactory.removeFormattingCodes(message);
        boolean exact = BetterChat.pingExactMatch();
        int match = findName(text, name, exact, offset);
        if (match < 0) return message;

        BitSet mentions = new BitSet(text.length());
        while (match >= 0) {
            int end = match + name.length();
            mentions.set(match, end);
            match = findName(text, name, exact, end);
        }
        return StyledText.read(message).style(mentions, nameStyle());
    }

    private static boolean containsName(String text, String name, boolean exact) {
        return findName(text, name, exact, 0) >= 0;
    }

    private static int findName(String text, String name, boolean exact, int offset) {
        if (name.isEmpty()) return -1;
        for (int start = offset, end = offset + name.length(); end <= text.length(); start++, end++) {
            if (!text.regionMatches(true, start, name, 0, name.length())) continue;
            if (!exact || ((start == 0 || !usernameChar(text.charAt(start - 1)))
                && (end == text.length() || !usernameChar(text.charAt(end))))) return start;
        }
        return -1;
    }

    private static boolean usernameChar(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
    }

    private static Profanity loadProfanity() {
        InputStream source = ChatMessageText.class.getResourceAsStream(PROFANITY_WORDS);
        if (source == null) throw new IllegalStateException("Missing chat word list " + PROFANITY_WORDS);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
            Profanity root = new Profanity();
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.strip();
                if (!word.isEmpty() && !word.startsWith("//")) root.addWord(word);
            }
            return root;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record ChatArguments(TranslatableTextContent contents, int sender, int body) {
        @Nullable
        static ChatArguments of(Text message) {
            if (!(message.getContent() instanceof TranslatableTextContent contents)) return null;
            ChatArguments arguments = switch (contents.getKey()) {
                case "chat.type.text", "chat.type.announcement", "chat.type.emote", "commands.message.display.incoming" ->
                    new ChatArguments(contents, 0, 1);
                case "commands.message.display.outgoing" -> new ChatArguments(contents, -1, 1);
                case "chat.type.team.text", "chat.type.team.sent" -> new ChatArguments(contents, 1, 2);
                default -> null;
            };
            return arguments != null && contents.getArgs().length > arguments.body() ? arguments : null;
        }

        Text get(int index) {
            Object value = contents.getArgs()[index];
            return value instanceof Text component ? component : Text.literal(String.valueOf(value));
        }

        Text replace(Text original, int index, Text value) {
            Object[] arguments = contents.getArgs().clone();
            arguments[index] = value;
            MutableText updated = Text.translatableWithFallback(contents.getKey(), contents.getFallback(), arguments)
                .setStyle(original.getStyle());
            original.getSiblings().forEach(updated::append);
            return updated;
        }
    }

    private record Header(String name, int bodyStart, boolean outgoing) {
        @Nullable
        static Header find(String text, Source source, @Nullable PlayerListEntry actualSender) {
            Matcher channel = CHANNEL_PREFIX.matcher(text);
            boolean hasChannel = channel.find();
            boolean outgoing = hasChannel && channel.group().strip().equalsIgnoreCase("To");
            int offset = hasChannel ? channel.end() : 0;
            Matcher header = ANGLE_HEADER.matcher(text).region(offset, text.length());
            boolean angle = header.find();
            if (!angle) {
                header = CHAT_HEADER.matcher(text).region(offset, text.length());
                if (!header.find()) return null;
            }

            String label = header.group(1);
            if (actualSender != null) {
                String profileName = actualSender.getProfile().name();
                if (containsName(label, profileName, true)) return new Header(profileName, header.end(), outgoing);
            }

            Matcher name = HEADER_USERNAME.matcher(label);
            if (!name.find()) return null;
            String candidate = name.group(1);
            String prefix = label.substring(0, name.start(1));
            boolean markedSender = angle || hasChannel || !prefix.isBlank() && RANK_PREFIX.matcher(prefix).matches();
            if (!markedSender && (!prefix.isBlank() || source == Source.SYSTEM_SERVER) && !isOnline(candidate)) return null;

            return new Header(candidate, header.end(), outgoing);
        }

        private static boolean isOnline(String name) {
            MinecraftClient minecraft = MinecraftClient.getInstance();
            ClientPlayNetworkHandler connection = minecraft == null ? null : minecraft.getNetworkHandler();
            return connection != null && connection.getPlayerListEntry(name) != null;
        }
    }

    private record StyledText(String text, List<Run> runs) {
        static StyledText read(Text component) {
            StringBuilder text = new StringBuilder();
            List<Run> runs = new ArrayList<>();
            component.visit((style, piece) -> {
                if (piece.indexOf('§') < 0) {
                    append(text, runs, style, piece);
                } else {
                    TextVisitFactory.visitFormatted(piece, style, (index, currentStyle, codepoint) -> {
                        append(text, runs, currentStyle, Character.toString(codepoint));
                        return true;
                    });
                }
                return Optional.empty();
            }, Style.EMPTY);
            return new StyledText(text.toString(), runs);
        }

        private static void append(StringBuilder text, List<Run> runs, Style style, String piece) {
            if (piece.isEmpty()) return;
            int start = text.length();
            text.append(piece);
            if (!runs.isEmpty() && runs.getLast().style().equals(style)) {
                start = runs.removeLast().start();
            }
            runs.add(new Run(start, text.length(), style));
        }

        BitSet profanity(int bodyStart) {
            BitSet masked = Profanity.DICTIONARY.mask(text, bodyStart);

            for (Run run : runs) {
                if (!FilterMask.FILTERED_STYLE.getHoverEvent().equals(run.style().getHoverEvent())) continue;
                for (int i = Math.max(bodyStart, run.start()); i < run.end(); i++) {
                    if (text.charAt(i) == '#') masked.set(i);
                }
            }
            return masked;
        }

        Text mask(BitSet masked) {
            char[] output = text.toCharArray();
            for (int i = masked.nextSetBit(0); i >= 0; i = masked.nextSetBit(i + 1)) output[i] = '*';
            MutableText result = Text.empty();
            for (Run run : runs) {
                result.append(Text.literal(new String(output, run.start(), run.end() - run.start())).setStyle(run.style()));
            }
            return result;
        }

        Text style(BitSet marked, Style overlay) {
            MutableText result = Text.empty();
            for (Run run : runs) {
                for (int start = run.start(); start < run.end();) {
                    boolean highlighted = marked.get(start);
                    int boundary = highlighted ? marked.nextClearBit(start) : marked.nextSetBit(start);
                    int end = boundary < 0 ? run.end() : Math.min(boundary, run.end());
                    Style style = highlighted ? overlay.withParent(run.style()) : run.style();
                    result.append(Text.literal(text.substring(start, end)).setStyle(style));
                    start = end;
                }
            }
            return result;
        }

        private record Run(int start, int end, Style style) {
        }
    }

    private static final class Profanity {
        private static final Profanity DICTIONARY = loadProfanity();
        private final Map<Integer, Profanity> children = new HashMap<>();
        private boolean word;
        private boolean allowEmbedded;

        void addWord(String text) {
            Profanity node = this;
            boolean hasHan = false;
            for (int i = 0; i < text.length();) {
                int codePoint = text.codePointAt(i);
                node = node.children.computeIfAbsent(foldCase(codePoint), key -> new Profanity());
                hasHan |= Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN;
                i += Character.charCount(codePoint);
            }
            node.word = true;
            node.allowEmbedded = hasHan;
        }

        BitSet mask(String text, int bodyStart) {
            BitSet masked = new BitSet();
            for (int start = bodyStart; start < text.length();) {
                int end = match(text, start, bodyStart);
                if (end > start) {
                    masked.set(start, end);
                    start = end;
                } else {
                    start += Character.charCount(text.codePointAt(start));
                }
            }
            return masked;
        }

        private int match(String text, int start, int bodyStart) {
            Profanity node = this;
            int end = start;
            boolean atWordStart = start == bodyStart || !insideWord(text.codePointBefore(start));
            for (int offset = start; offset < text.length();) {
                int codePoint = text.codePointAt(offset);
                node = node.children.get(foldCase(codePoint));
                if (node == null) break;
                offset += Character.charCount(codePoint);
                if (node.word && (node.allowEmbedded || atWordStart
                    && (offset == text.length() || !insideWord(text.codePointAt(offset))))) {
                    end = offset;
                }
            }
            return end;
        }

        private static int foldCase(int codePoint) {
            if (codePoint < 128) return codePoint >= 'A' && codePoint <= 'Z' ? codePoint + ('a' - 'A') : codePoint;
            return Character.toLowerCase(Character.toUpperCase(codePoint));
        }

        private static boolean insideWord(int codePoint) {
            if (codePoint < 128) return usernameChar((char) codePoint);
            int type = Character.getType(codePoint);
            return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN
                || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.DECIMAL_DIGIT_NUMBER || type == Character.LETTER_NUMBER || type == Character.OTHER_NUMBER;
        }
    }
}
