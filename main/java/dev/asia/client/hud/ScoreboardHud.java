package dev.asia.client.hud;

import com.google.common.net.InternetDomainName;
import dev.asia.client.AsiaClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.util.math.MathHelper;

import java.util.Objects;
import java.util.regex.Pattern;

public final class ScoreboardHud {
    public static final String ID = "scoreboard";
    public static final String SETTINGS_GROUP = "Scoreboard...";
    public static final String SERVER_IP_SETTING = "Custom Server IP Display";
    public static final String SERVER_IP_ENABLED_SETTING = "Enable Custom Server IP";

    // The sidebar advertises Hoplite's public address even when joining through a relay.
    private static final String HOPLITE_HOST = "(?:[a-z0-9ᴍᴄ-]+\\.)*[hʜ][oᴏ][pᴘ][lʟ][iɪ][tᴛ][eᴇ]\\.[gɢ]{2}";
    private static final Pattern HOPLITE_ADDRESS = hostPattern(HOPLITE_HOST);

    private static Panel panel;
    private static String lastServerAddress;
    private static Pattern serverAddressPattern = HOPLITE_ADDRESS;

    private ScoreboardHud() {
    }

    public static boolean containsHopliteAddress(String text) {
        return HOPLITE_ADDRESS.matcher(text).find();
    }

    public static ServerIpDisplay serverIpDisplay() {
        AsiaClient asia = AsiaClient.get();
        if (asia == null) return null;
        var hud = asia.modules().get("hud");
        if (!hud.enabled() || !hud.findChild(SETTINGS_GROUP, SERVER_IP_ENABLED_SETTING).enabled()) return null;
        String replacement = hud.findChild(SETTINGS_GROUP, SERVER_IP_SETTING).stringValue().strip();
        if (replacement.isEmpty()) return null;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.isInSingleplayer()) return null;
        var entry = client.getCurrentServerEntry();
        String serverAddress = entry == null ? null : entry.address;
        if (!Objects.equals(serverAddress, lastServerAddress)) {
            lastServerAddress = serverAddress;
            String host = serverAddress == null ? "" : ServerAddress.parse(serverAddress).getAddress();
            serverAddressPattern = addressPattern(host);
        }
        return new ServerIpDisplay(serverAddressPattern, replacement);
    }

    private static Pattern addressPattern(String host) {
        if (host.isEmpty()) return HOPLITE_ADDRESS;
        String address = Pattern.quote(host);
        if (host.indexOf(':') >= 0) {
            address = "(?:\\[" + address + "\\](?::[0-9]{1,5})?|" + address + ")";
            return Pattern.compile(HOPLITE_ADDRESS.pattern() + "|(?<![\\w:])" + address + "(?![\\w:])",
                HOPLITE_ADDRESS.flags());
        }
        if (InternetDomainName.isValid(host)) {
            InternetDomainName domain = InternetDomainName.from(host);
            if (domain.isUnderPublicSuffix()) {
                address = "(?:[a-z0-9-]+\\.)*" + Pattern.quote(domain.topPrivateDomain().toString());
            }
        }
        return hostPattern("(?:" + HOPLITE_HOST + "|" + address + ")");
    }

    private static Pattern hostPattern(String host) {
        return Pattern.compile("(?<![\\p{L}\\w.-])" + host + "(?::[0-9]{1,5})?(?![\\p{L}\\w-]|\\.[\\p{L}\\w-])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    public record ServerIpDisplay(Pattern address, String replacement) {
        public MutableText replace(Text text) {
            var match = address.matcher(TextVisitFactory.removeFormattingCodes(text));
            if (!match.find()) return null;

            // Match the same visible characters that Minecraft draws, even across styles.
            MutableText result = Text.empty();
            StringBuilder run = new StringBuilder();
            Style[] runStyle = {Style.EMPTY};
            int[] offset = {0};
            boolean[] matched = {true};
            TextVisitFactory.visitFormatted(text, Style.EMPTY, (index, style, codePoint) -> {
                int position = offset[0];
                offset[0] += Character.charCount(codePoint);
                boolean replace = matched[0] && position >= match.start();
                if (replace && position == match.start()) {
                    appendRun(result, run, runStyle[0]);
                    result.append(Text.literal(replacement).setStyle(style));
                }
                if (replace) {
                    if (offset[0] >= match.end()) matched[0] = match.find();
                } else {
                    if (!style.equals(runStyle[0])) appendRun(result, run, runStyle[0]);
                    runStyle[0] = style;
                    run.appendCodePoint(codePoint);
                }
                return true;
            });
            appendRun(result, run, runStyle[0]);
            return result;
        }

        private static void appendRun(MutableText result, StringBuilder run, Style style) {
            if (run.isEmpty()) return;
            result.append(Text.literal(run.toString()).setStyle(style));
            run.setLength(0);
        }
    }

    public static void clearBounds() {
        panel = null;
    }

    public static void transform(DrawContext context, int left, int top, int right, int bottom) {
        panel = new Panel(left, top, right - left, bottom - top,
            context.getScaledWindowWidth(), context.getScaledWindowHeight());
        float scale = HudScale.get(ID);
        Bounds bounds = layout(scale);
        context.getMatrices().translate(bounds.x(), bounds.y()).scale(scale).translate(-left, -top);
    }

    public static float[] bounds() {
        if (panel == null || MinecraftClient.getInstance().world == null) return null;
        Bounds bounds = layout(HudScale.get(ID));
        return new float[]{bounds.x(), bounds.y(), bounds.width(), bounds.height()};
    }

    public static void setEditorPosition(float x, float y) {
        if (panel == null) return;
        Bounds base = panel.scaled(HudScale.get(ID));
        AsiaClient.get().config().hudPositions.put(ID, new double[]{x - base.x(), y - base.y()});
    }

    private static Bounds layout(float scale) {
        Bounds base = panel.scaled(scale);
        AsiaClient client = AsiaClient.get();
        double[] position = client == null ? null : client.config().hudPositions.get(ID);
        if ((position == null || position.length < 2) && scale == 1.0F) return base;
        float x = base.x();
        float y = base.y();
        if (position != null && position.length >= 2) {
            x += (float) position[0];
            y += (float) position[1];
        }
        return new Bounds(
            MathHelper.clamp(x, 0.0F, Math.max(0.0F, panel.screenWidth() - base.width())),
            MathHelper.clamp(y, 0.0F, Math.max(0.0F, panel.screenHeight() - base.height())),
            base.width(), base.height());
    }

    private record Panel(int left, int top, int width, int height, int screenWidth, int screenHeight) {
        Bounds scaled(float scale) {
            float scaledWidth = width * scale;
            float scaledHeight = height * scale;
            return new Bounds(left + width - scaledWidth, top + (height - scaledHeight) * 0.5F,
                scaledWidth, scaledHeight);
        }
    }

    private record Bounds(float x, float y, float width, float height) {
    }
}
