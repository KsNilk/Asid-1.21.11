package dev.asia.client.notification;

import dev.asia.client.AsiaClient;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.HudScale;
import dev.asia.client.legendwatch.LegendwatchConfig;
import dev.asia.client.legendwatch.icons.LegendaryIcons;
import dev.asia.client.music.MusicController;
import dev.asia.client.module.ClientModule;
import dev.asia.client.nickname.Nickname;
import dev.asia.client.ui.AsiaClickGuiScreen;
import dev.asia.client.ui.PvpClickGuiScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class AsiaNotificationManager {
    private static final NotificationFont FONT = new NotificationFont();
    private static final NotificationRenderer RENDERER = new NotificationRenderer();
    private static final List<Notification> NOTIFICATIONS = new ArrayList<>();
    private static final String INFO_ICON = "assets/asia/textures/client/contexts/INFO.png";
    private static final String SUCCESS_ICON = "assets/asia/textures/client/contexts/SUCCESS.png";
    private static final String MUSIC_ICON = "assets/asia/textures/client/music/music.png";
    private static final int SLIDE_DURATION_MS = 250;
    private static final int ISLAND_EXIT_MS = 300;
    private static final int COVER_FADE_MS = 180;
    private static final int COVER_RETRY_MS = 32;
    private static final long CLOCK_START = System.nanoTime();
    private static final Color BACKGROUND = new Color(0, 0, 0, 112);
    private static final Color INFO = new Color(170, 170, 170);
    private static final Color SUCCESS = new Color(46, 204, 113);
    private static final Color TITLE = new Color(204, 204, 204);
    private static final Color MESSAGE = new Color(153, 153, 153);
    private static final String NOTIFICATION_TITLE = "Legendary Crafted";
    private static final String PREVIEW_TEXT = "Player -> Emerald Blade";
    private static final String PREVIEW_ITEM = "Emerald Blade";
    private static final int PREVIEW_ICON = LegendaryIcons.iconIndex(PREVIEW_ITEM);
    private static final int CONTENT_HEIGHT = 20;
    private static final int FRAME_HEIGHT = CONTENT_HEIGHT + 8;
    private static final int DEFAULT_BOTTOM_GAP = 16;
    private static final String POSITION_ANCHOR = "notification-anchor";
    private static final int FIRST_ATLAS_COLUMNS = 8;
    private static final int FIRST_ATLAS_ROWS = 6;
    private static final int SECOND_ATLAS_COLUMNS = 8;
    private static final int SECOND_ATLAS_START = FIRST_ATLAS_COLUMNS * FIRST_ATLAS_ROWS;
    private static final LegendaryAtlas[] legendaryAtlases = new LegendaryAtlas[4];
    private static int infoImage;
    private static int successImage;
    private static int musicImage;
    private static boolean musicToastFallback;

    private AsiaNotificationManager() {
    }

    public static synchronized void legendaryCrafted(String username, String itemName) {
        if (!enabled()) return;
        String text = username + " -> " + itemName;
        NOTIFICATIONS.add(new Notification(NOTIFICATION_TITLE, text, LegendaryIcons.iconIndex(itemName), itemName, null, false,
            readingDuration(NOTIFICATION_TITLE) + readingDuration(text)));
    }

    public static synchronized void info(String title, String message) {
        if (!enabled()) return;
        NOTIFICATIONS.add(new Notification(title, message, -1, readingDuration(title) + readingDuration(message)));
    }

    public static synchronized void success(String title, String message) {
        if (!enabled()) return;
        NOTIFICATIONS.add(new Notification(title, message, -1, null, null, true,
            readingDuration(title) + readingDuration(message)));
    }

    public static synchronized void success(String title, String message, String legendaryItem) {
        if (!enabled()) return;
        NOTIFICATIONS.add(new Notification(title, message, LegendaryIcons.iconIndex(legendaryItem), legendaryItem, null, true,
            readingDuration(title) + readingDuration(message)));
    }

    public static synchronized void music(String songName, Object track) {
        if (!enabled()) return;
        NOTIFICATIONS.add(new Notification("Music", songName, -1, track,
            readingDuration("Music") + readingDuration(songName)));
    }

    public static synchronized boolean shouldRender(boolean editing) {
        if (!enabled()) {
            NOTIFICATIONS.clear();
            return false;
        }
        if (!islandMode(AsiaClient.get().modules().get("notification"))) return editing || !NOTIFICATIONS.isEmpty();
        return !editing && musicToastFallback && NOTIFICATIONS.stream().anyMatch(AsiaNotificationManager::usesMusicToast);
    }

    public static synchronized void syncMusicIsland(MinecraftClient client) {
        if (!enabled()) {
            NOTIFICATIONS.clear();
            musicToastFallback = false;
            MusicController.setNotificationIslandEnabled(false);
            return;
        }

        boolean island = islandMode(AsiaClient.get().modules().get("notification"));
        musicToastFallback = island && !MusicController.isMusicIslandEnabled();
        MusicController.setNotificationIslandEnabled(island);
        if (island) MusicController.setNotificationIslandScale(HudScale.get("notification"));
        boolean editing = AsiaHud.isEditorMode()
            && (client.currentScreen instanceof AsiaClickGuiScreen || client.currentScreen instanceof PvpClickGuiScreen);
        if (!editing && !island) return;
        long now = animationTime();
        if (editing) {
            for (Notification notification : NOTIFICATIONS) pauseNotification(notification, now);
            if (island) {
                MusicController.setIslandNotification(NOTIFICATION_TITLE, PREVIEW_TEXT, PREVIEW_ITEM, PREVIEW_ICON,
                    transparentIcon(PREVIEW_ICON), false, null, 0.35F);
            }
            return;
        }
        if (client.world == null || client.player == null || client.options.hudHidden) {
            for (Notification notification : NOTIFICATIONS) {
                if (!usesMusicToast(notification)) pauseNotification(notification, now);
            }
            MusicController.clearIslandNotification(0);
            return;
        }

        boolean hasIslandHead = false;
        Iterator<Notification> iterator = NOTIFICATIONS.iterator();
        while (iterator.hasNext()) {
            Notification notification = iterator.next();
            if (usesMusicToast(notification)) continue;
            if (hasIslandHead) {
                pauseNotification(notification, now);
                continue;
            }

            float progress = (float) advance(notification, now);
            if (notification.exitStartedAt < 0) {
                MusicController.setIslandNotification(Nickname.mask(notification.title), Nickname.mask(notification.text),
                    notification.legendaryItem, notification.iconIndex, transparentIcon(notification.iconIndex),
                    notification.success, notification.coverTrack, progress);
                hasIslandHead = true;
            } else if (now - notification.exitStartedAt < ISLAND_EXIT_MS) {
                MusicController.clearIslandNotification(1);
                hasIslandHead = true;
            } else {
                iterator.remove();
            }
        }
        if (!hasIslandHead) MusicController.clearIslandNotification(0);
    }

    private static boolean usesMusicToast(Notification notification) {
        return musicToastFallback && notification.coverTrack != null;
    }

    private static void pauseNotification(Notification notification, long now) {
        if (notification.startedAt >= 0 && notification.pausedAt < 0) notification.pausedAt = now;
    }

    private static boolean transparentIcon(int iconIndex) {
        return iconIndex >= 0 && LegendwatchConfig.transparentIconsEnabled.get();
    }

    public static synchronized void prepareTextures() {
        long now = animationTime();
        for (Notification notification : NOTIFICATIONS) {
            if (notification.coverTrack == null || now < notification.nextCoverLookupAt) continue;
            Integer texture = MusicController.coverTexture(notification.coverTrack);
            if (texture != null && !texture.equals(notification.coverTexture)) notification.coverReadyAt = now;
            notification.coverTexture = texture;
            notification.nextCoverLookupAt = texture == null ? now + COVER_RETRY_MS : now;
        }
    }

    public static synchronized void render(float screenWidth, float screenHeight, boolean clickGuiOpen, boolean editing) {
        if (!enabled()) return;
        ClientModule module = AsiaClient.get().modules().get("notification");
        boolean musicOnly = islandMode(module);
        if (musicOnly && (editing || !musicToastFallback)) return;
        float scale = scaleToFit(screenWidth, screenHeight);
        try {
            RENDERER.begin(screenWidth / scale, screenHeight / scale);
            if (editing) {
                float[] bounds = previewBounds(module, screenWidth, screenHeight);
                drawNotification(NOTIFICATION_TITLE, PREVIEW_TEXT, PREVIEW_ICON, previewWidth() - 4, null, 0.0F,
                    false, false, bounds[0] / scale + 2, bounds[1] / scale + 4, 0.35D);
            } else {
                renderNotifications(module, screenWidth, screenHeight, scale, clickGuiOpen, musicOnly);
            }
        } finally {
            RENDERER.end();
        }
    }

    private static boolean enabled() {
        return AsiaClient.get() != null && AsiaClient.get().modules().isEnabled("notification");
    }

    public static boolean isDynamicIslandEnabled() {
        return enabled() && islandMode(AsiaClient.get().modules().get("notification"));
    }

    private static boolean islandMode(ClientModule module) {
        for (var setting : module.settings()) {
            if ("Mode".equals(setting.name())) return "Dynamic Island".equals(setting.option());
        }
        return false;
    }

    public static float[] previewBounds() {
        if (!enabled()) return null;
        var window = MinecraftClient.getInstance().getWindow();
        ClientModule module = AsiaClient.get().modules().get("notification");
        return previewBounds(module, window.getScaledWidth(), window.getScaledHeight());
    }

    private static float[] previewBounds(ClientModule module, float screenWidth, float screenHeight) {
        if (islandMode(module)) {
            var window = MinecraftClient.getInstance().getWindow();
            float[] bounds = MusicController.islandBounds();
            if (bounds != null && bounds.length == 4) {
                float scaleX = screenWidth / Math.max(1, window.getFramebufferWidth());
                float scaleY = screenHeight / Math.max(1, window.getFramebufferHeight());
                return new float[]{bounds[0] * scaleX, bounds[1] * scaleY, bounds[2] * scaleX, bounds[3] * scaleY};
            }
            return null;
        }
        float scale = scaleToFit(screenWidth, screenHeight);
        float width = previewWidth() * scale;
        float height = FRAME_HEIGHT * scale;
        float x = (float) module.number("Pos-X", -1);
        float y = (float) module.number("Pos-Y", -1);
        if (x < 0) x = 0;
        else if (anchoredRight(module, screenWidth)) x = screenWidth - width;
        if (y < 0) y = screenHeight - height - DEFAULT_BOTTOM_GAP;
        else if (anchoredBottom(module, screenHeight)) y = screenHeight - height;
        x = Math.max(0, Math.min(screenWidth - width, x));
        y = Math.max(0, Math.min(screenHeight - height, y));
        return new float[]{x, y, width, height};
    }

    public static void setEditorPosition(float x, float y, float screenWidth, float screenHeight,
                                         float previewWidth, float previewHeight) {
        ClientModule module = AsiaClient.get().modules().get("notification");
        if (islandMode(module)) {
            MusicController.setNotificationIslandScale(HudScale.get("notification"));
            MusicController.setIslandPosition((x + previewWidth / 2) / Math.max(1, screenWidth),
                y / Math.max(1, screenHeight));
            return;
        }
        int right = Math.abs(x + previewWidth - screenWidth) <= 0.5F ? 1 : 0;
        int bottom = Math.abs(y + previewHeight - screenHeight) <= 0.5F ? 1 : 0;
        module.setNumber("Pos-X", x);
        module.setNumber("Pos-Y", y);
        AsiaClient.get().config().hudPositions.put(POSITION_ANCHOR, new double[]{
            module.number("Pos-X", -1), module.number("Pos-Y", -1),
            right, bottom
        });
    }

    private static boolean anchoredRight(ClientModule module, float screenWidth) {
        double x = module.number("Pos-X", -1);
        double[] anchor = AsiaClient.get().config().hudPositions.get(POSITION_ANCHOR);
        if (anchor != null && anchor.length >= 4 && anchor[0] == x) return anchor[2] == 1;
        return x >= 0 && Math.abs(x + previewWidth() - screenWidth) <= 0.5D;
    }

    private static boolean anchoredBottom(ClientModule module, float screenHeight) {
        double y = module.number("Pos-Y", -1);
        double[] anchor = AsiaClient.get().config().hudPositions.get(POSITION_ANCHOR);
        if (anchor != null && anchor.length >= 4 && anchor[1] == y) return anchor[3] == 1;
        return y >= 0 && Math.abs(y + FRAME_HEIGHT - screenHeight) <= 0.5D;
    }

    private static int previewWidth() {
        return notificationWidth(NOTIFICATION_TITLE, PREVIEW_TEXT, PREVIEW_ICON) + 4;
    }

    private static float scaleToFit(float screenWidth, float screenHeight) {
        return Math.min(HudScale.get("notification"), Math.min(screenWidth / previewWidth(), screenHeight / FRAME_HEIGHT));
    }

    private static void renderNotifications(ClientModule module, float screenWidth, float screenHeight, float scale,
                                            boolean clickGuiOpen, boolean musicOnly) {
        long now = animationTime();
        boolean right = anchoredRight(module, screenWidth);
        boolean bottom = anchoredBottom(module, screenHeight);
        screenWidth /= scale;
        screenHeight /= scale;
        float rowY = (int) Math.max(4, screenHeight - FRAME_HEIGHT + 4 - DEFAULT_BOTTOM_GAP / scale);
        double customX = module.number("Pos-X", -1) / scale;
        double customY = module.number("Pos-Y", -1) / scale;
        if (customY >= 0) {
            if (bottom) customY = screenHeight - FRAME_HEIGHT;
            rowY = (int) Math.max(4, Math.min(screenHeight - FRAME_HEIGHT + 4, customY + 4));
        }
        Iterator<Notification> iterator = NOTIFICATIONS.iterator();
        while (iterator.hasNext()) {
            Notification notification = iterator.next();
            if (musicOnly && !usesMusicToast(notification)) continue;
            double timerProgress = advance(notification, now);
            long elapsed = now - notification.startedAt;
            double slideProgress = notification.exitStartedAt < 0L
                ? Math.min(1.0D, elapsed / (double) SLIDE_DURATION_MS)
                : 1.0D - Math.min(1.0D, (now - notification.exitStartedAt) / (double) SLIDE_DURATION_MS);
            if (notification.exitStartedAt >= 0L && slideProgress <= 0.0D) {
                iterator.remove();
                continue;
            }

            boolean music = notification.coverTrack != null;
            if (music) slideProgress = smoothStep(slideProgress);
            int width = notificationWidth(notification.title, notification.text, notification.iconIndex);
            double x = clickGuiOpen ? slideProgress * width : screenWidth - slideProgress * (width + 2);
            if (customX >= 0) {
                float targetX = right
                    ? Math.max(0, screenWidth - width - 4) + 2
                    : (float) Math.max(0, Math.min(screenWidth - width - 4, customX)) + 2;
                if (customX == 0 && !right) {
                    x = -width - 2 + slideProgress * (targetX + width + 2);
                } else {
                    x = screenWidth + 2 + slideProgress * (targetX - screenWidth - 2);
                }
            }
            if (!music) x = (int) x;
            if (customX < 0 && clickGuiOpen) x -= width;
            float coverOpacity = notification.coverTexture == null ? 0.0F : (float) smoothStep(Math.min(1.0D,
                (now - Math.max(notification.startedAt, notification.coverReadyAt)) / (double) COVER_FADE_MS));
            drawNotification(notification.title, notification.text, notification.iconIndex, width, notification.coverTexture,
                coverOpacity, notification.success, music, (float) x, music ? rowY : (int) rowY, timerProgress);

            double nextRowY = rowY - (slideProgress * 12.0F + CONTENT_HEIGHT);
            rowY = music ? (float) nextRowY : (int) nextRowY;
        }
    }

    private static double smoothStep(double progress) {
        return progress * progress * (3.0D - 2.0D * progress);
    }

    private static double advance(Notification notification, long now) {
        if (notification.pausedAt >= 0L) {
            long pausedFor = now - notification.pausedAt;
            notification.startedAt += pausedFor;
            if (notification.exitStartedAt >= 0L) notification.exitStartedAt += pausedFor;
            notification.pausedAt = -1L;
        }
        if (notification.startedAt < 0L) {
            notification.startedAt = now;
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.ui(SoundEvents.ENTITY_ITEM_PICKUP, 1.0F, 0.25F)
            );
        }
        double progress = Math.min(1.0D, (now - notification.startedAt) / (double) notification.durationMs);
        if (progress >= 1.0D && notification.exitStartedAt < 0L) notification.exitStartedAt = now;
        return progress;
    }

    private static long animationTime() {
        return (System.nanoTime() - CLOCK_START) / 1_000_000L;
    }

    private static int notificationWidth(String title, String text, int iconIndex) {
        return Math.max(FONT.width(title), FONT.width(text) + (iconIndex >= 0 ? 11 : 0)) + 30;
    }

    private static void drawNotification(String title, String text, int iconIndex, int width, Integer coverTexture,
                                         float coverOpacity, boolean success, boolean music, float x, float y,
                                         double timerProgress) {
        RENDERER.rect(x - 2, y - 4, width + 4, FRAME_HEIGHT, BACKGROUND);
        float progressRight = (float) (x + (width + 2.0D) * (1.0D - timerProgress));
        RENDERER.rect(x - 2, y + CONTENT_HEIGHT + 2, progressRight - (x - 2), 2, success ? SUCCESS : INFO);
        if (coverOpacity < 1.0F) drawIcon(x + 1, y + 1, success, music, 1.0F - coverOpacity);
        if (coverTexture != null && coverOpacity > 0.0F) RENDERER.cover(coverTexture, x + 1, y + 1, 16, coverOpacity);
        FONT.drawWithShadow(RENDERER, title, x + 20, y - 1.5F, TITLE);
        FONT.drawWithShadow(RENDERER, text, x + 20, y + 9, MESSAGE);
        if (iconIndex >= 0) drawLegendaryIcon(iconIndex, x + 22 + FONT.width(text), y + 11, 8);
    }

    private static void drawLegendaryIcon(int index, float x, float y, float size) {
        boolean secondAtlas = index >= SECOND_ATLAS_START;
        boolean transparent = LegendwatchConfig.transparentIconsEnabled.get();
        int imageIndex = (transparent ? 2 : 0) + (secondAtlas ? 1 : 0);
        LegendaryAtlas atlas = legendaryAtlases[imageIndex];
        if (atlas == null) {
            String name = (transparent ? "transparent_" : "") + "legendary_icons"
                + (secondAtlas ? "_2" : "") + ".png";
            try (InputStream input = AsiaNotificationManager.class.getResourceAsStream(
                "/assets/legendwatch/textures/font/" + name)) {
                if (input == null) return;
                var image = ImageIO.read(input);
                if (image == null) return;
                atlas = new LegendaryAtlas(RENDERER.createTexture(image, false), image.getWidth(), image.getHeight());
                legendaryAtlases[imageIndex] = atlas;
            } catch (IOException exception) {
                return;
            }
        }
        int columns = secondAtlas ? SECOND_ATLAS_COLUMNS : FIRST_ATLAS_COLUMNS;
        int rows = secondAtlas ? 1 : FIRST_ATLAS_ROWS;
        int cell = secondAtlas ? index - SECOND_ATLAS_START : index;
        int cellWidth = atlas.width() / columns;
        int cellHeight = atlas.height() / rows;
        RENDERER.image(atlas.texture(), atlas.width(), atlas.height(),
            (cell % columns) * cellWidth, (cell / columns) * cellHeight, cellWidth, cellHeight, x, y, size, size, Color.WHITE);
    }

    private record LegendaryAtlas(int texture, int width, int height) {
    }

    private static void drawIcon(float x, float y, boolean success, boolean music, float opacity) {
        int image = music ? musicImage : (success ? successImage : infoImage);
        if (image == 0) {
            String path = music ? MUSIC_ICON : (success ? SUCCESS_ICON : INFO_ICON);
            try (InputStream input = AsiaNotificationManager.class.getResourceAsStream("/" + path)) {
                if (input == null) throw new IllegalStateException("Missing notification icon");
                image = RENDERER.createTexture(ImageIO.read(input), music);
                if (music) musicImage = image;
                else if (success) successImage = image;
                else infoImage = image;
            } catch (IOException exception) {
                throw new IllegalStateException("Could not load notification icon", exception);
            }
        }
        Color color = music ? TITLE : (success ? SUCCESS : INFO);
        RENDERER.image(image, 1, 1, 0, 0, 1, 1, x, y, 16, 16, color, opacity);
    }

    private static int readingDuration(String text) {
        int wordCount = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ' ') wordCount++;
        }
        int characterCount = text.length() / 5;
        int weight = (wordCount + characterCount) / 2;
        return (int) ((weight / 200.0F * 60.0F + 1.0F) * 1000.0F);
    }

    private static final class Notification {
        private final String title;
        private final String text;
        private final int iconIndex;
        private final String legendaryItem;
        private final Object coverTrack;
        private final boolean success;
        private Integer coverTexture;
        private long coverReadyAt;
        private long nextCoverLookupAt;
        private final int durationMs;
        private long startedAt = -1L;
        private long exitStartedAt = -1L;
        private long pausedAt = -1L;

        private Notification(String title, String text, int iconIndex, int durationMs) {
            this(title, text, iconIndex, null, durationMs);
        }

        private Notification(String title, String text, int iconIndex, Object coverTrack, int durationMs) {
            this(title, text, iconIndex, null, coverTrack, false, durationMs);
        }

        private Notification(String title, String text, int iconIndex, String legendaryItem, Object coverTrack, boolean success,
                             int durationMs) {
            this.title = title;
            this.text = text;
            this.iconIndex = iconIndex;
            String canonicalItem = LegendaryIcons.getCanonicalName(legendaryItem);
            this.legendaryItem = canonicalItem == null ? legendaryItem : canonicalItem;
            this.coverTrack = coverTrack;
            this.success = success;
            this.durationMs = durationMs;
        }
    }
}
