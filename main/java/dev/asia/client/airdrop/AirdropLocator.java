package dev.asia.client.airdrop;

import dev.asia.client.AsiaClient;
import dev.asia.client.notification.AsiaNotificationManager;
import dev.asia.client.waypoint.WaypointManager;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.text.Normalizer;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AirdropLocator {
    private static final long LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(5);
    private static final Pattern KEYWORD = Pattern.compile(
        "\u7A7A\u6295|\\bair[ -]?drops?\\b|\\bsupply\\s+drop\\s+is\\s+spawning\\b", Pattern.CASE_INSENSITIVE);
    private static final String NUMBER = "([+-]?(?:\\d+(?:\\.\\d+)?|\\.\\d+))";
    private static final String NUMBER_START = "(?<![\\w.+-])";
    private static final String NUMBER_END = "(?![\\w+-]|\\.\\d)";
    private static final String PUNCTUATION = "\\s*[,;\u3001]\\s*";
    private static final Pattern X = axis("x");
    private static final Pattern Z = axis("z");
    private static final Pattern BRACKETED = Pattern.compile(
        "[\\[(\u3010]\\s*" + tuple("(?:" + PUNCTUATION + "|\\s+)") + "\\s*[\\])\u3011]");
    private static final Pattern DELIMITED = Pattern.compile(NUMBER_START + tuple(PUNCTUATION) + NUMBER_END);
    private static final Pattern SPACED = Pattern.compile(NUMBER_START + tuple("\\h+") + NUMBER_END);

    private AirdropLocator() {
    }

    public static void initialize() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onMessage(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, timestamp) -> onMessage(message));
    }

    private static void onMessage(Text message) {
        if (!AsiaClient.get().modules().isEnabled("airdrop_locating")) return;
        Coordinates coordinates = parse(Formatting.strip(message.getString()));
        if (coordinates == null) return;

        double x = Double.parseDouble(coordinates.x());
        double z = Double.parseDouble(coordinates.z());
        if (!Double.isFinite(x) || !Double.isFinite(z)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (WaypointManager.addTemporary(client, "Airdrop", x, 100.0, z, System.nanoTime() + LIFETIME_NANOS)) {
            AsiaNotificationManager.info("Airdrop located [" + coordinates.x() + "\uFF0C" + coordinates.z() + "]", "");
        }
    }

    static Coordinates parse(String message) {
        String text = Normalizer.normalize(message, Normalizer.Form.NFKC).replace('\u2212', '-');
        if (!KEYWORD.matcher(text).find()) return null;

        Matcher x = X.matcher(text);
        Matcher z = Z.matcher(text);
        if (x.find() && z.find()) return new Coordinates(x.group(1), z.group(1));

        for (Pattern pattern : new Pattern[]{BRACKETED, DELIMITED, SPACED}) {
            Matcher tuple = pattern.matcher(text);
            if (tuple.find()) {
                String third = tuple.group(3);
                return new Coordinates(tuple.group(1), third == null ? tuple.group(2) : third);
            }
        }
        return null;
    }

    private static Pattern axis(String axis) {
        return Pattern.compile("(?<![a-z0-9_])" + axis + "\\s*[:=]?\\s*" + NUMBER + NUMBER_END,
            Pattern.CASE_INSENSITIVE);
    }

    private static String tuple(String separator) {
        return NUMBER + separator + NUMBER + "(?:" + separator + NUMBER + ")?";
    }

    record Coordinates(String x, String z) {
    }
}
