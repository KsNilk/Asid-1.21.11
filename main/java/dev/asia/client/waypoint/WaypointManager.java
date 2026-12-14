package dev.asia.client.waypoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.asia.client.AsiaClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class WaypointManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
        .resolve("asia-client").resolve("waypoints.json");
    private static final String DEFAULT_ORIGIN_NAME = "00";
    private static final double ARRIVAL_RADIUS_SQUARED = 5.0 * 5.0;
    private static final List<TemporaryWaypoint> temporaryPoints = new CopyOnWriteArrayList<>();
    private static List<Waypoint> points = List.of(defaultOrigin());
    private static boolean initialized;

    private record TemporaryWaypoint(Waypoint point, long expiresAtNanos) {
        boolean expired(long now) {
            return now - expiresAtNanos >= 0;
        }
    }

    private WaypointManager() {
    }

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        if (!Files.isRegularFile(PATH)) return;
        try {
            Waypoint[] saved = GSON.fromJson(Files.readString(PATH), Waypoint[].class);
            if (saved == null) return;
            Waypoint origin = defaultOrigin();
            List<Waypoint> custom = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (Waypoint point : saved) {
                if (point == null) continue;
                String name = validateName(point.name());
                validateCoordinates(point.x(), point.y(), point.z());
                if (point.origin() || "origin".equals(point.id())) {
                    boolean legacyName = "0, 0".equals(name);
                    origin = legacyName && point.x() == 0 && point.y() == 64 && point.z() == 0
                        ? defaultOrigin()
                        : new Waypoint("origin", legacyName ? DEFAULT_ORIGIN_NAME : name, "*", "*",
                            point.x(), point.y(), point.z(), true);
                } else if (point.id() != null && !point.id().isBlank() && ids.add(point.id())
                    && point.world() != null && !point.world().isBlank() && !"*".equals(point.world())
                    && point.dimension() != null && !point.dimension().isBlank() && !"*".equals(point.dimension())) {
                    custom.add(new Waypoint(point.id(), name, point.world(), point.dimension(),
                        point.x(), point.y(), point.z(), false));
                }
            }
            List<Waypoint> loaded = new ArrayList<>();
            loaded.add(origin);
            for (Waypoint point : custom) {
                if (DEFAULT_ORIGIN_NAME.equals(origin.name()) && origin.name().equals(point.name())
                    && point.x() == origin.x() && point.y() == origin.y() && point.z() == origin.z()) continue;
                loaded.add(point);
            }
            points = List.copyOf(loaded);
        } catch (IOException | JsonParseException | IllegalArgumentException exception) {
            AsiaClient.LOGGER.warn("Could not read waypoints", exception);
        }
    }

    public static List<Waypoint> all() {
        if (temporaryPoints.isEmpty()) return points;
        List<Waypoint> combined = new ArrayList<>(points);
        for (TemporaryWaypoint temporary : temporaryPoints) combined.add(temporary.point());
        return List.copyOf(combined);
    }

    public static Waypoint origin() {
        return points.getFirst();
    }

    public static List<Waypoint> visible(MinecraftClient client) {
        if (client.world == null || client.player == null) return List.of();
        String world = worldKey(client);
        String dimension = dimensionKey(client);
        return all().stream().filter(point -> point.origin()
            || (point.world().equals(world) && point.dimension().equals(dimension))).toList();
    }

    public static boolean addTemporary(MinecraftClient client, String name, double x, double y, double z,
                                       long expiresAtNanos) {
        if (client.player == null) return false;
        String world = worldKey(client);
        String dimension = dimensionKey(client);
        long now = System.nanoTime();
        if (world.isEmpty() || dimension.isEmpty() || now - expiresAtNanos >= 0) return false;
        name = validateName(name);
        validateCoordinates(x, y, z);
        for (TemporaryWaypoint temporary : temporaryPoints) {
            Waypoint point = temporary.point();
            if (!temporary.expired(now) && point.world().equals(world) && point.dimension().equals(dimension)
                && point.name().equalsIgnoreCase(name) && point.x() == x && point.y() == y && point.z() == z) {
                return false;
            }
        }
        Waypoint point = new Waypoint(UUID.randomUUID().toString(), name, world, dimension, x, y, z, false);
        temporaryPoints.add(new TemporaryWaypoint(point, expiresAtNanos));
        return true;
    }

    public static void tickTemporary(MinecraftClient client) {
        if (temporaryPoints.isEmpty()) return;
        long now = System.nanoTime();
        var player = client.player;
        String world = player == null ? "" : worldKey(client);
        String dimension = player == null ? "" : dimensionKey(client);
        temporaryPoints.removeIf(temporary -> {
            if (temporary.expired(now)) return true;
            Waypoint point = temporary.point();
            if (player == null || !point.world().equals(world) || !point.dimension().equals(dimension)) return false;
            double dx = player.getX() - point.x();
            double dz = player.getZ() - point.z();
            return dx * dx + dz * dz <= ARRIVAL_RADIUS_SQUARED;
        });
    }

    public static boolean isTemporary(String id) {
        return temporaryPoints.stream().anyMatch(temporary -> temporary.point().id().equals(id));
    }

    public static String worldKey(MinecraftClient client) {
        if (client.world == null) return "";
        var server = client.getServer();
        if (server != null) {
            String path = server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize().toString();
            if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) {
                path = path.toLowerCase(Locale.ROOT);
            }
            return "save:" + path;
        }
        var entry = client.getCurrentServerEntry();
        return entry == null ? "" : "server:" + entry.address.strip().toLowerCase(Locale.ROOT);
    }

    public static String dimensionKey(MinecraftClient client) {
        return client.world == null ? "" : client.world.getRegistryKey().getValue().toString();
    }

    public static Waypoint upsert(String id, String name, double x, double y, double z) {
        if (isTemporary(id)) throw new IllegalArgumentException("Temporary waypoints cannot be edited.");
        name = validateName(name);
        validateCoordinates(x, y, z);
        Waypoint existing = id == null ? null : points.stream().filter(point -> point.id().equals(id))
            .findFirst().orElseThrow(() -> new IllegalArgumentException("Waypoint no longer exists."));
        String world;
        String dimension;
        if (existing != null) {
            world = existing.world();
            dimension = existing.dimension();
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            world = worldKey(client);
            dimension = dimensionKey(client);
            if (client.player == null || world.isEmpty() || dimension.isEmpty()) {
                throw new IllegalStateException("Join a world before adding a waypoint.");
            }
        }
        boolean origin = existing != null && existing.origin();
        if (!origin) {
            for (Waypoint point : points) {
                if (!point.origin() && !point.id().equals(id) && point.world().equals(world)
                    && point.dimension().equals(dimension) && point.name().equalsIgnoreCase(name)) {
                    throw new IllegalArgumentException("A waypoint with that name already exists in this dimension.");
                }
            }
        }
        Waypoint updated = new Waypoint(existing == null ? UUID.randomUUID().toString() : existing.id(),
            name, world, dimension, x, y, z, origin);
        List<Waypoint> next = new ArrayList<>(points);
        if (existing == null) next.add(updated);
        else next.set(next.indexOf(existing), updated);
        write(next);
        points = List.copyOf(next);
        return updated;
    }

    public static boolean removeById(String id) {
        if (id == null || "origin".equals(id)) return false;
        if (temporaryPoints.removeIf(temporary -> temporary.point().id().equals(id))) return true;
        List<Waypoint> next = new ArrayList<>(points);
        if (!next.removeIf(point -> !point.origin() && point.id().equals(id))) return false;
        write(next);
        points = List.copyOf(next);
        return true;
    }

    public static boolean remove(String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        String world = worldKey(client);
        String dimension = dimensionKey(client);
        if (client.player == null || world.isEmpty() || dimension.isEmpty()) {
            throw new IllegalStateException("Join a world before removing a waypoint.");
        }
        return all().stream().filter(point -> !point.origin() && point.world().equals(world)
                && point.dimension().equals(dimension) && point.name().equalsIgnoreCase(name.strip()))
            .findFirst().map(point -> removeById(point.id())).orElse(false);
    }

    public static void save() {
        write(points);
    }

    private static void write(List<Waypoint> waypoints) {
        Path temporary = PATH.resolveSibling("waypoints.json.tmp");
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(temporary, GSON.toJson(waypoints));
            try {
                Files.move(temporary, PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save waypoints.", exception);
        }
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Enter a waypoint name.");
        String value = name.strip();
        if (value.length() > 64 || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Waypoint names must be at most 64 characters without control characters.");
        }
        return value;
    }

    private static void validateCoordinates(double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite numbers.");
        }
    }

    private static Waypoint defaultOrigin() {
        return new Waypoint("origin", DEFAULT_ORIGIN_NAME, "*", "*", 0, 100, 0, true);
    }
}
