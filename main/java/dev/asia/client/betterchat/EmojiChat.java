package dev.asia.client.betterchat;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.asia.client.mixin.betterchat.ChatEmojiFontAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.BuiltinEmptyGlyph;
import net.minecraft.text.Text;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;
import net.minecraft.text.TextVisitFactory;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

public final class EmojiChat {
    private static final Logger LOGGER = LoggerFactory.getLogger(EmojiChat.class);
    private static final StyleSpriteSource EMOJI_FONT =
        new StyleSpriteSource.Font(Identifier.of("asia", "chat_emojis"));
    private static final List<String> POPULAR = List.of("smile", "joy", "heart", "thumbsup", "skull", "fire", "eyes", "wave");
    private static final int MAX_SHORTCODE_LENGTH = 96;
    private static final int MAX_SUGGESTIONS = 40;
    private static final int EMOJI_SELECTOR = 0xFE0F;

    private EmojiChat() {
    }

    public static Text display(Text message) {
        if (!BetterChat.emoji()) return message;
        boolean unicodeOnly = BetterChat.emojiUnicodeOnly();
        boolean convertShortcodes = BetterChat.emojiConvertShortcodes();
        if (unicodeOnly && !convertShortcodes) return message;

        StringBuilder visible = new StringBuilder();
        List<TextRun> runs = new ArrayList<>();
        message.visit((style, value) -> {
            if (value.indexOf('§') >= 0) {
                TextVisitFactory.visitFormatted(value, style, (index, formattedStyle, codepoint) -> {
                    appendRun(visible, runs, Character.toString(codepoint), formattedStyle);
                    return true;
                });
            } else {
                appendRun(visible, runs, value, style);
            }
            return Optional.empty();
        }, Style.EMPTY);

        String text = visible.toString();
        MutableText result = null;
        int unchangedFrom = 0;
        int runIndex = 0;
        for (int index = 0; index < text.length(); ) {
            Match match = convertShortcodes ? findShortcode(text, index) : null;
            if (match == null && !unicodeOnly) match = findUnicode(text, index);
            if (match == null) {
                index += Character.charCount(text.codePointAt(index));
                continue;
            }

            while (runs.get(runIndex).end() <= index) runIndex++;
            Style style = runs.get(runIndex).style();
            Text replacement = unicodeOnly ? unicodeGlyph(match.emoji(), style) : colorGlyph(match.emoji(), style);
            if (replacement != null) {
                if (result == null) result = Text.empty();
                appendRange(result, text, runs, unchangedFrom, index);
                result.append(replacement);
                unchangedFrom = match.end();
            }
            index = match.end();
        }

        if (result == null) return message;
        appendRange(result, text, runs, unchangedFrom, text.length());
        return result;
    }

    public static String outgoing(String message) {
        if (!BetterChat.emoji() || BetterChat.emojiSendShortcodes() || message.indexOf(':') < 0) return message;
        boolean unicodeOnly = BetterChat.emojiUnicodeOnly();
        StringBuilder converted = null;
        int unchangedFrom = 0;
        int length = message.length();
        int limit = Math.max(256, length);
        for (int index = message.indexOf(':'); index >= 0; index = message.indexOf(':', index + 1)) {
            Match match = findShortcode(message, index);
            if (match == null) continue;
            String replacement = unicodeOnly ? supportedUnicode(match.emoji(), Style.EMPTY) : match.emoji().unicode();
            if (replacement == null) continue;
            int difference = replacement.length() - (match.end() - index);
            if (length + difference > limit) continue;

            if (converted == null) converted = new StringBuilder(length);
            converted.append(message, unchangedFrom, index).append(replacement);
            length += difference;
            unchangedFrom = match.end();
            index = match.end() - 1;
        }
        return converted == null ? message : converted.append(message, unchangedFrom, message.length()).toString();
    }

    public static @Nullable Suggestions suggestions(String text, int cursor, TextRenderer font, int availableWidth) {
        int start = text.lastIndexOf(':', cursor - 1);
        if (start < 0 || cursor - start > MAX_SHORTCODE_LENGTH + 1 || !isShortcodeStart(text, start)) return null;
        String prefix = text.substring(start + 1, cursor).toLowerCase(Locale.ROOT);
        if (!prefix.chars().allMatch(EmojiChat::isShortcodeCharacter)) return null;

        int end = shortcodeEnd(text, start);
        if (end < text.length() && text.charAt(end) == ':') end++;
        StringRange range = StringRange.between(start, end);
        List<Suggestion> suggestions = new ArrayList<>();
        boolean unicodeOnly = BetterChat.emojiUnicodeOnly();
        if (prefix.isEmpty()) {
            for (String name : POPULAR) addSuggestion(name, Catalogue.SHORTCODES.get(name), range, font, availableWidth, unicodeOnly, suggestions);
        } else {
            for (Map.Entry<String, Emoji> entry : Catalogue.SHORTCODES.tailMap(prefix, true).entrySet()) {
                if (!entry.getKey().startsWith(prefix) || suggestions.size() == MAX_SUGGESTIONS) break;
                addSuggestion(entry.getKey(), entry.getValue(), range, font, availableWidth, unicodeOnly, suggestions);
            }
        }
        return suggestions.isEmpty() ? null : new Suggestions(range, suggestions);
    }

    private static void addSuggestion(String name, @Nullable Emoji emoji, StringRange range, TextRenderer font, int availableWidth,
                                      boolean unicodeOnly, List<Suggestion> suggestions) {
        String shortcode = ":" + name + ":";
        if (emoji == null || font.getWidth(shortcode) > availableWidth) return;
        Text preview = unicodeOnly ? unicodeGlyph(emoji, Style.EMPTY) : colorGlyph(emoji, Style.EMPTY);
        if (preview != null) suggestions.add(new Suggestion(range, shortcode, preview));
    }

    private static @Nullable Match findShortcode(String text, int index) {
        if (text.charAt(index) != ':' || !isShortcodeStart(text, index)) return null;
        int end = shortcodeEnd(text, index);
        if (end == index + 1 || end == text.length() || text.charAt(end) != ':') return null;
        Emoji emoji = Catalogue.SHORTCODES.get(text.substring(index + 1, end).toLowerCase(Locale.ROOT));
        return emoji == null ? null : new Match(emoji, end + 1);
    }

    private static boolean isShortcodeStart(String text, int index) {
        return index == 0 || text.charAt(index - 1) != '/';
    }

    private static int shortcodeEnd(String text, int start) {
        int end = start + 1;
        while (end < text.length() && end - start <= MAX_SHORTCODE_LENGTH && isShortcodeCharacter(text.charAt(end))) end++;
        return end;
    }

    private static boolean isShortcodeCharacter(int c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '+' || c == '-';
    }

    private static @Nullable Match findUnicode(String text, int start) {
        if (start > 0 && text.charAt(start - 1) == 0x200D) return null;
        EmojiNode node = Catalogue.UNICODE;
        Emoji emoji = null;
        int matchedEnd = start;
        for (int index = start; index < text.length(); ) {
            int codepoint = text.codePointAt(index);
            node = node.children.get(codepoint);
            if (node == null) break;
            index += Character.charCount(codepoint);
            if (node.emoji != null) {
                emoji = node.emoji;
                matchedEnd = index;
            }
        }
        if (emoji == null) return null;
        if (matchedEnd < text.length()) {
            int next = text.codePointAt(matchedEnd);
            if (next == 0xFE0E || next == 0x200D || next >= 0xE0020 && next <= 0xE007F) return null;
        }
        return new Match(emoji, matchedEnd);
    }

    private static Text colorGlyph(Emoji emoji, Style style) {
        return Text.literal(emoji.glyph()).setStyle(style.withFont(EMOJI_FONT).withColor(0xFFFFFF)
            .withShadowColor(0).withBold(false).withItalic(false).withObfuscated(false));
    }

    private static @Nullable Text unicodeGlyph(Emoji emoji, Style style) {
        String supported = supportedUnicode(emoji, style);
        return supported == null ? null : Text.literal(supported).setStyle(style);
    }

    private static @Nullable String supportedUnicode(Emoji emoji, Style style) {
        String unicode = emoji.unicode();
        int codepoint = unicode.codePointAt(0);
        int length = Character.charCount(codepoint);
        if (unicode.length() != length && (unicode.length() != length + 1 || unicode.charAt(length) != EMOJI_SELECTOR)) return null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.textRenderer == null) return null;
        return ((ChatEmojiFontAccessor) client.textRenderer).asid$glyphSource(style.getFont()).get(codepoint).getMetrics() == BuiltinEmptyGlyph.MISSING
            ? null : unicode.substring(0, length);
    }

    private static void appendRun(StringBuilder visible, List<TextRun> runs, String value, Style style) {
        if (value.isEmpty()) return;
        TextRun last = runs.isEmpty() ? null : runs.getLast();
        int start = visible.length();
        if (last != null && last.style().equals(style)) {
            runs.removeLast();
            start = last.start();
        }
        visible.append(value);
        runs.add(new TextRun(start, visible.length(), style));
    }

    private static void appendRange(MutableText result, String text, List<TextRun> runs, int start, int end) {
        for (TextRun run : runs) {
            if (run.end() <= start) continue;
            if (run.start() >= end) break;
            int from = Math.max(start, run.start());
            int to = Math.min(end, run.end());
            if (from < to) result.append(Text.literal(text.substring(from, to)).setStyle(run.style()));
        }
    }

    private static String fromHex(String sequence) {
        StringBuilder unicode = new StringBuilder();
        for (String part : sequence.split("-")) unicode.appendCodePoint(Integer.parseInt(part, 16));
        return unicode.toString();
    }

    private record TextRun(int start, int end, Style style) {
    }

    private record Emoji(String glyph, String unicode) {
    }

    private record Match(Emoji emoji, int end) {
    }

    private static final class EmojiNode {
        private final Map<Integer, EmojiNode> children = new HashMap<>();
        private @Nullable Emoji emoji;

        private void add(String unicode, Emoji value) {
            EmojiNode node = this;
            for (int offset = 0; offset < unicode.length(); ) {
                int codepoint = unicode.codePointAt(offset);
                node = node.children.computeIfAbsent(codepoint, ignored -> new EmojiNode());
                offset += Character.charCount(codepoint);
            }
            node.emoji = value;
        }
    }

    private static final class Catalogue {
        private static final NavigableMap<String, Emoji> SHORTCODES = new TreeMap<>();
        private static final EmojiNode UNICODE = new EmojiNode();

        static {
            try (InputStream stream = EmojiChat.class.getResourceAsStream("/assets/asia/chat/emojis.tsv")) {
                if (stream == null) throw new IOException("Missing emoji catalogue resource");
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String[] parts = line.split("\t", -1);
                        Emoji emoji = new Emoji(fromHex(parts[0]), fromHex(parts[1]));
                        if (!parts[2].isEmpty()) {
                            for (String variant : parts[2].split(",")) UNICODE.add(fromHex(variant), emoji);
                        }
                        if (!parts[3].isEmpty()) {
                            for (String alias : parts[3].split(",")) SHORTCODES.put(alias, emoji);
                        }
                    }
                }
            } catch (IOException exception) {
                LOGGER.warn("Could not load the chat emoji catalogue", exception);
            }
        }
    }
}
