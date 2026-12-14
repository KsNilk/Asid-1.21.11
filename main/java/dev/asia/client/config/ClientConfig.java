package dev.asia.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.asia.client.AsiaClient;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.itemscale.HopliteArtifactIds;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class ClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = SharedProfiles.CURRENT;
    private static final Path PROFILE_DIRECTORY = SharedProfiles.DIRECTORY;
    private static final DateTimeFormatter PROFILE_DATE = DateTimeFormatter.ofPattern("yyMMdd", Locale.ROOT);
    private static final Object SAVE_LOCK = new Object();
    private static final AtomicLong SPRINT_SAVE_VERSION = new AtomicLong();
    private static final ScheduledThreadPoolExecutor SPRINT_SAVER = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "Asia Sprint Config");
        thread.setDaemon(true);
        return thread;
    });
    private static ScheduledFuture<Boolean> pendingSprintSave;

    static {
        SPRINT_SAVER.setRemoveOnCancelPolicy(true);
    }

    public boolean hudEnabled = true;
    public boolean menuBlur = true;
    public boolean sprintToggled;
    public boolean sneakToggled;
    public Map<String, Boolean> modules = new LinkedHashMap<>();
    public Map<String, Boolean> settings = new LinkedHashMap<>();
    public Map<String, String> values = new LinkedHashMap<>();
    public Map<String, String> clientKeybinds = new LinkedHashMap<>();
    public Map<String, double[]> panelPositions = new LinkedHashMap<>();
    public Map<String, double[]> hudPositions = new LinkedHashMap<>();
    public Map<String, Float> hudScales = new LinkedHashMap<>();
    public Map<String, Boolean> guiExpandedGroups = new LinkedHashMap<>();
    public Map<String, double[]> informationWidths = new LinkedHashMap<>();
    public List<String> itemCounterItems = List.of("minecraft:experience_bottle");
    public Map<String, Double> itemCounterScales = new LinkedHashMap<>();
    public Map<String, Integer> droppedItemScales = new LinkedHashMap<>();
    public List<String> droppedArtifactIds = HopliteArtifactIds.IDS;
    public int droppedArtifactScale = DropItemScale.DEFAULT_PERCENT;
    public CrosshairSettings crosshairSettings = new CrosshairSettings();
    public AttackIndicatorSettings attackIndicatorSettings = new AttackIndicatorSettings();
    public JsonObject musicSettings;

    public static ClientConfig load() {
        try {
            SharedProfiles.migrate(GSON);
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not read client config", exception);
        }
        return load(PATH);
    }

    public static ClientConfig load(Path path) {
        if (!Files.isRegularFile(path)) {
            return new ClientConfig();
        }

        try {
            return read(path);
        } catch (IOException | JsonParseException exception) {
            AsiaClient.LOGGER.warn("Could not read client config", exception);
            return new ClientConfig();
        }
    }

    public static ClientConfig loadProfile(Path path) {
        try {
            return read(path);
        } catch (IOException | JsonParseException exception) {
            AsiaClient.LOGGER.warn("Could not read client config profile {}", path, exception);
            return null;
        }
    }

    private static ClientConfig read(Path path) throws IOException {
        ClientConfig config = GSON.fromJson(Files.readString(path), ClientConfig.class);
        if (config == null) {
            throw new JsonParseException("Expected a client config object");
        }
        if (config.modules == null) {
            config.modules = new LinkedHashMap<>();
        }
        if (config.settings == null) {
            config.settings = new LinkedHashMap<>();
        }
        if (config.values == null) {
            config.values = new LinkedHashMap<>();
        }
        if (config.clientKeybinds == null) {
            config.clientKeybinds = new LinkedHashMap<>();
        }
        if (config.panelPositions == null) {
            config.panelPositions = new LinkedHashMap<>();
        }
        if (config.hudPositions == null) {
            config.hudPositions = new LinkedHashMap<>();
        }
        if (config.hudScales == null) {
            config.hudScales = new LinkedHashMap<>();
        }
        if (config.guiExpandedGroups == null) {
            config.guiExpandedGroups = new LinkedHashMap<>();
        }
        if (config.informationWidths == null) {
            config.informationWidths = new LinkedHashMap<>();
        }
        if (config.itemCounterItems == null) {
            config.itemCounterItems = List.of();
        }
        if (config.itemCounterScales == null) {
            config.itemCounterScales = new LinkedHashMap<>();
        }
        if (config.droppedItemScales == null) {
            config.droppedItemScales = new LinkedHashMap<>();
        }
        if (config.droppedArtifactIds == null) {
            config.droppedArtifactIds = HopliteArtifactIds.IDS;
        }
        if (config.crosshairSettings == null) {
            config.crosshairSettings = new CrosshairSettings();
        }
        config.crosshairSettings.normalize();
        if (config.attackIndicatorSettings == null) {
            config.attackIndicatorSettings = new AttackIndicatorSettings();
        }
        config.attackIndicatorSettings.normalize();
        return config;
    }

    public static Path path() {
        return PATH;
    }

    public static Path profileDirectory() {
        return PROFILE_DIRECTORY;
    }

    public void save() {
        save(PATH);
    }

    public void save(Path path) {
        synchronized (SAVE_LOCK) {
            try {
                SharedProfiles.save(path, GSON.toJson(this));
                if (PATH.equals(path)) cancelSprintSave();
            } catch (IOException exception) {
                AsiaClient.LOGGER.error("Could not save client config to {}", path, exception);
            }
        }
    }

    public void queueSprintSave() {
        cancelSprintSave();
        long version = SPRINT_SAVE_VERSION.get();
        boolean sprint = sprintToggled;
        boolean sneak = sneakToggled;
        pendingSprintSave = SPRINT_SAVER.schedule(() -> saveSprintState(version, sprint, sneak), 500, TimeUnit.MILLISECONDS);
    }

    public void flushSprintSave() {
        ScheduledFuture<Boolean> pending = pendingSprintSave;
        if (pending != null && (pending.state() != Future.State.SUCCESS || !pending.resultNow())) save();
    }

    private static void cancelSprintSave() {
        SPRINT_SAVE_VERSION.incrementAndGet();
        if (pendingSprintSave != null) {
            pendingSprintSave.cancel(false);
            pendingSprintSave = null;
        }
    }

    private static boolean saveSprintState(long version, boolean sprint, boolean sneak) {
        synchronized (SAVE_LOCK) {
            if (version != SPRINT_SAVE_VERSION.get()) return false;
            try {
                // Merge only the two toggles into the last saved config, without sharing live client settings.
                JsonObject saved = Files.isRegularFile(PATH)
                    ? JsonParser.parseString(Files.readString(PATH)).getAsJsonObject()
                    : new JsonObject();
                saved.addProperty("sprintToggled", sprint);
                saved.addProperty("sneakToggled", sneak);
                SharedProfiles.save(PATH, GSON.toJson(saved));
                return true;
            } catch (IOException | JsonParseException | IllegalStateException exception) {
                AsiaClient.LOGGER.error("Could not save sprint state to {}", PATH, exception);
                return false;
            }
        }
    }

    public boolean saveProfile() {
        String baseName = "#" + LocalDate.now().format(PROFILE_DATE);
        String json = GSON.toJson(this);
        try {
            Files.createDirectories(PROFILE_DIRECTORY);
            for (int suffix = 0; ; suffix++) {
                String name = suffix == 0 ? baseName : baseName + "（" + suffix + "）";
                Path profile = PROFILE_DIRECTORY.resolve(name + ".json");
                BufferedWriter writer;
                try {
                    writer = Files.newBufferedWriter(profile, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                } catch (FileAlreadyExistsException exception) {
                    continue;
                }

                try (writer) {
                    writer.write(json);
                } catch (IOException exception) {
                    try {
                        Files.deleteIfExists(profile);
                    } catch (IOException cleanupException) {
                        exception.addSuppressed(cleanupException);
                    }
                    throw exception;
                }
                return true;
            }
        } catch (IOException exception) {
            AsiaClient.LOGGER.error("Could not save client config profile in {}", PROFILE_DIRECTORY, exception);
            return false;
        }
    }
}
