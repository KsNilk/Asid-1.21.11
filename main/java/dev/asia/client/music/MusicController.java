package dev.asia.client.music;

import com.google.gson.JsonObject;
import dev.asia.client.AsiaClient;
import dev.asia.client.notification.AsiaNotificationManager;

import java.lang.reflect.Method;

public final class MusicController {
    private static final String MUSIC_CLIENT = "me.sorihiko.dango.DangoClient";
    private static boolean playbackInitialized;
    private static Object player;
    private static Method currentTrack;
    private static Method playbackState;
    private static Method shownState;
    private static Method trackKey;
    private static Method trackName;
    private static String lastTrackKey;
    private static boolean musicIslandBridgeInitialized;
    private static Method setNotificationIslandEnabled;
    private static Method setNotificationIslandScale;
    private static Method isMusicIslandEnabled;
    private static Method setIslandPosition;
    private static Method setIslandNotification;
    private static Method islandBounds;
    private static Boolean lastIslandEnabled;
    private static float lastIslandScale = Float.NaN;
    private static float lastIslandClearProgress = Float.NaN;
    private static boolean coverBridgeInitialized;
    private static Object coverCache;
    private static Method uploadCover;
    private static Method roundedCover;
    private static Method textureId;

    private MusicController() {
    }

    public static void open() {
        try {
            Class<?> platform = Class.forName("me.sorihiko.dango.modern.ModernPlatform");
            platform.getMethod("openMusicScreen").invoke(platform.getField("INSTANCE").get(null));
        } catch (ReflectiveOperationException | LinkageError exception) {
            AsiaClient.LOGGER.error("Could not open Music", exception);
            AsiaNotificationManager.info("Music", "Unable to open the music player");
        }
    }

    public static JsonObject captureSettings() {
        try {
            return (JsonObject) Class.forName(MUSIC_CLIENT).getMethod("captureSettings").invoke(null);
        } catch (ReflectiveOperationException | LinkageError exception) {
            AsiaClient.LOGGER.warn("Could not read Music settings", exception);
            return null;
        }
    }

    public static void applySettings(JsonObject settings) {
        if (settings == null) return;
        try {
            Class.forName(MUSIC_CLIENT).getMethod("applySettings", JsonObject.class).invoke(null, settings);
        } catch (ReflectiveOperationException | LinkageError exception) {
            AsiaClient.LOGGER.warn("Could not apply Music settings", exception);
        }
    }

    public static void setNotificationIslandEnabled(boolean enabled) {
        initializeMusicIslandBridge();
        if (setNotificationIslandEnabled == null || Boolean.valueOf(enabled).equals(lastIslandEnabled)) return;
        try {
            setNotificationIslandEnabled.invoke(null, enabled);
            lastIslandEnabled = enabled;
        } catch (ReflectiveOperationException | LinkageError exception) {
            setNotificationIslandEnabled = null;
            AsiaClient.LOGGER.warn("Could not set the Music island state", exception);
        }
    }

    public static boolean isMusicIslandEnabled() {
        initializeMusicIslandBridge();
        if (isMusicIslandEnabled == null) return false;
        try {
            return (Boolean) isMusicIslandEnabled.invoke(null);
        } catch (ReflectiveOperationException | LinkageError exception) {
            isMusicIslandEnabled = null;
            AsiaClient.LOGGER.warn("Could not read the Music island setting", exception);
            return false;
        }
    }

    public static void setNotificationIslandScale(float scale) {
        initializeMusicIslandBridge();
        if (setNotificationIslandScale == null || scale == lastIslandScale) return;
        try {
            setNotificationIslandScale.invoke(null, scale);
            lastIslandScale = scale;
        } catch (ReflectiveOperationException | LinkageError exception) {
            setNotificationIslandScale = null;
            AsiaClient.LOGGER.warn("Could not resize the notification island", exception);
        }
    }

    public static void setIslandPosition(float centerX, float topY) {
        initializeMusicIslandBridge();
        if (setIslandPosition == null) return;
        try {
            setIslandPosition.invoke(null, centerX, topY);
        } catch (ReflectiveOperationException | LinkageError exception) {
            setIslandPosition = null;
            AsiaClient.LOGGER.warn("Could not move the Music island", exception);
        }
    }

    public static void clearIslandNotification(float progress) {
        setIslandNotification(null, null, null, -1, false, false, null, progress);
    }

    public static void setIslandNotification(String title, String message, String itemName, int iconIndex,
                                             boolean transparentIcon, boolean success, Object coverTrack, float progress) {
        if (title == null && progress == lastIslandClearProgress) return;
        initializeMusicIslandBridge();
        if (setIslandNotification == null) return;
        try {
            setIslandNotification.invoke(null, title, message, itemName, iconIndex, transparentIcon, success, coverTrack, progress);
            lastIslandClearProgress = title == null ? progress : Float.NaN;
        } catch (ReflectiveOperationException | LinkageError exception) {
            setIslandNotification = null;
            AsiaClient.LOGGER.warn("Could not show the notification in the Music island", exception);
        }
    }

    public static float[] islandBounds() {
        initializeMusicIslandBridge();
        if (islandBounds == null) return null;
        try {
            return (float[]) islandBounds.invoke(null);
        } catch (ReflectiveOperationException | LinkageError exception) {
            islandBounds = null;
            AsiaClient.LOGGER.warn("Could not read the Music island bounds", exception);
            return null;
        }
    }

    private static void initializeMusicIslandBridge() {
        if (musicIslandBridgeInitialized) return;
        musicIslandBridgeInitialized = true;
        try {
            Class<?> musicClient = Class.forName(MUSIC_CLIENT);
            setNotificationIslandEnabled = musicClient.getMethod("setNotificationIslandEnabled", boolean.class);
            setIslandPosition = musicClient.getMethod("setIslandPosition", float.class, float.class);
            setIslandNotification = musicClient.getMethod("setIslandNotification",
                String.class, String.class, String.class, int.class, boolean.class, boolean.class, Object.class, float.class);
            islandBounds = musicClient.getMethod("islandBounds");
            isMusicIslandEnabled = musicClient.getMethod("isMusicIslandEnabled");
            setNotificationIslandScale = musicClient.getMethod("setNotificationIslandScale", float.class);
        } catch (ReflectiveOperationException | LinkageError exception) {
            AsiaClient.LOGGER.warn("Could not connect the Music island to Notification", exception);
        }
    }

    public static void tick() {
        try {
            if (!playbackInitialized) {
                playbackInitialized = true;
                Class<?> playerClass = Class.forName("me.sorihiko.dango.music.MusicPlayer");
                Class<?> trackClass = Class.forName("me.sorihiko.dango.music.NeteaseTrack");
                currentTrack = playerClass.getMethod("getCurrent");
                playbackState = playerClass.getMethod("getState");
                shownState = playerClass.getMethod("getShownState");
                trackKey = trackClass.getMethod("getKey");
                trackName = trackClass.getMethod("getName");
                player = playerClass.getField("INSTANCE").get(null);
            }
            if (player == null) return;
            Object track;
            synchronized (player) {
                track = currentTrack.invoke(player);
                if (track == null) {
                    lastTrackKey = null;
                    return;
                }
                if (!"PLAYING".equals(((Enum<?>) playbackState.invoke(player)).name())) return;
                String key = (String) trackKey.invoke(track);
                if (key.equals(lastTrackKey)) return;
                lastTrackKey = key;
            }
            AsiaNotificationManager.music((String) trackName.invoke(track), track);
        } catch (ReflectiveOperationException | LinkageError exception) {
            player = null;
            AsiaClient.LOGGER.error("Could not read Music playback", exception);
        }
    }

    public static boolean isPlaying() {
        if (player == null || shownState == null) return false;
        try {
            return "PLAYING".equals(((Enum<?>) shownState.invoke(player)).name());
        } catch (ReflectiveOperationException | LinkageError exception) {
            shownState = null;
            AsiaClient.LOGGER.warn("Could not read the visible Music playback state", exception);
            return false;
        }
    }

    /** Returns the rounded cover texture already used by Music, or null while it is loading. */
    public static Integer coverTexture(Object track) {
        if (track == null) return null;
        try {
            if (!coverBridgeInitialized) {
                coverBridgeInitialized = true;
                Class<?> cacheClass = Class.forName("me.sorihiko.dango.music.CoverCache");
                uploadCover = cacheClass.getMethod("uploadHud");
                roundedCover = cacheClass.getMethod("trackRounded", track.getClass(), float.class);
                textureId = Class.forName("me.sorihiko.dango.modern.ModernTexture").getMethod("textureId");
                coverCache = cacheClass.getField("INSTANCE").get(null);
            }
            if (coverCache == null) return null;
            uploadCover.invoke(coverCache);
            Object texture = roundedCover.invoke(coverCache, track, 0.2F);
            if (texture == null) return null;
            return (Integer) textureId.invoke(texture);
        } catch (ReflectiveOperationException | LinkageError exception) {
            coverCache = null;
            return null;
        }
    }
}
