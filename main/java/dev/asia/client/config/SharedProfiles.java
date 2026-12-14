package dev.asia.client.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

final class SharedProfiles {
    private static final Path MODULE = Path.of("modules", "26.2");
    private static final Path GAME = gameDirectory();
    private static final Path PROFILES = Path.of("config", "asia-client", "profiles");
    static final Path DIRECTORY = GAME.resolve(PROFILES);
    static final Path CURRENT = DIRECTORY.resolve("asia-client.autosave");

    private SharedProfiles() {
    }

    private static Path gameDirectory() {
        Path game = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        return game.endsWith(MODULE) ? game.getParent().getParent() : game;
    }

    static void migrate(Gson gson) throws IOException {
        if (Files.exists(CURRENT)) return;

        Path module = GAME.resolve(MODULE);
        Path primary = GAME.resolve("config/asia-client.json");
        Path secondary = module.resolve("config/asia-client.json");
        if (Files.isRegularFile(secondary) && (!Files.isRegularFile(primary)
                || Files.getLastModifiedTime(secondary).compareTo(Files.getLastModifiedTime(primary)) > 0)) {
            Path older = primary;
            primary = secondary;
            secondary = older;
        }
        JsonObject current = readLegacy(primary);
        JsonObject previous = readLegacy(secondary);
        if (current.isEmpty()) current = previous;
        else mergeMissingSettings(current, previous);
        try {
            write(CURRENT, gson.toJson(current), false);
        } catch (FileAlreadyExistsException ignored) {
            return;
        }

        Path oldProfiles = module.resolve(PROFILES);
        if (Files.isDirectory(oldProfiles) && !Files.isSameFile(oldProfiles, DIRECTORY)) {
            try (var profiles = Files.list(oldProfiles)) {
                for (Path profile : profiles.filter(Files::isRegularFile).toList()) {
                    String name = profile.getFileName().toString();
                    if (name.toLowerCase(Locale.ROOT).endsWith(".json")) copyProfile(profile, name);
                }
            }
        }
    }

    private static void mergeMissingSettings(JsonObject current, JsonObject previous) {
        for (String key : List.of("modules", "settings", "values", "clientKeybinds", "hudPositions",
                "hudScales", "panelPositions", "guiExpandedGroups", "informationWidths")) {
            if (!previous.has(key) || !previous.get(key).isJsonObject()) continue;
            if (!current.has(key) || !current.get(key).isJsonObject()) current.add(key, new JsonObject());
            previous.getAsJsonObject(key).asMap().forEach(current.getAsJsonObject(key).asMap()::putIfAbsent);
        }
    }

    private static JsonObject readLegacy(Path path) throws IOException {
        if (Files.isRegularFile(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                var data = JsonParser.parseReader(reader);
                if (data.isJsonObject()) return data.getAsJsonObject();
            } catch (JsonParseException ignored) {
                return new JsonObject();
            }
        }
        return new JsonObject();
    }

    private static void copyProfile(Path source, String name) throws IOException {
        Path target = DIRECTORY.resolve(name);
        for (int suffix = 1; ; suffix++) {
            try {
                Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
                return;
            } catch (FileAlreadyExistsException exception) {
                if (Files.isRegularFile(target) && Files.mismatch(source, target) == -1) return;
                target = DIRECTORY.resolve(name.substring(0, name.length() - 5) + "（26.2-" + suffix + "）.json");
            }
        }
    }

    static void save(Path path, String json) throws IOException {
        write(path, json, true);
    }

    private static void write(Path path, String json, boolean replace) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "asia-client-", ".tmp");
        try {
            Files.writeString(temp, json);
            if (!replace) {
                Files.move(temp, path);
                return;
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
