package dev.asia.client.betterchat;

import java.time.Instant;
import java.util.LinkedHashMap;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

public final class ChatStack {
    private static final int TRACKED_MESSAGES_LIMIT = 8192;

    public interface MessageData {
        Instant asia$receivedAt();

        void asia$setChatDisplay(Text content, int count);

        Text asia$chatDisplay();

        ChatMessageText.Source asia$source();

        PlayerListEntry asia$sender();
    }

    public interface VisibleLine {
        ChatHudLine asia$parent();
        void asia$setParent(ChatHudLine parent);
    }

    public static VisibleLine visible(ChatHudLine.Visible visible) {
        return (VisibleLine) (Object) visible;
    }

    private record Key(Text content, ChatMessageText.Source source) {
        Key(ChatHudLine message) {
            this(message.content(), data(message).asia$source());
        }
    }

    public record Entry(ChatHudLine message, int count) {
        Instant receivedAt() {
            return data(message).asia$receivedAt();
        }
    }

    private final LinkedHashMap<Key, Entry> recent = new LinkedHashMap<>();
    private Entry last;

    public Entry add(ChatHudLine message, Text content) {
        MessageData display = data(message);
        display.asia$setChatDisplay(content, 1);
        if (content == null || !BetterChat.stackMessages()) return null;
        if ((BetterChat.stackIgnoreBlank() || BetterChat.stackIgnoreBreak()) && ignored(content.getString())) return null;

        Entry previous;
        Key key = new Key(message);
        if (BetterChat.timeBasedStacking()) {
            Instant cutoff = display.asia$receivedAt().minusSeconds(BetterChat.stackingWindow());
            var iterator = recent.values().iterator();
            while (iterator.hasNext() && iterator.next().receivedAt().isBefore(cutoff)) iterator.remove();
            previous = recent.remove(key);
            recent.put(key, next(message, previous));
            if (recent.size() > TRACKED_MESSAGES_LIMIT) recent.pollFirstEntry();
        } else {
            previous = last != null && key.equals(new Key(last.message())) ? last : null;
            last = next(message, previous);
        }
        if (previous != null) display.asia$setChatDisplay(content, previous.count() + 1);
        return previous;
    }

    public void clear() {
        recent.clear();
        last = null;
    }

    private static Entry next(ChatHudLine message, Entry previous) {
        return new Entry(message, previous == null ? 1 : previous.count() + 1);
    }

    private static boolean ignored(String text) {
        if (BetterChat.stackIgnoreBlank() && text.isEmpty()) return true;
        return BetterChat.stackIgnoreBreak()
            && (text.chars().allMatch(character -> character == '-') || text.chars().allMatch(character -> character == '▬'));
    }

    public static MessageData data(ChatHudLine message) {
        return (MessageData) (Object) message;
    }
}
