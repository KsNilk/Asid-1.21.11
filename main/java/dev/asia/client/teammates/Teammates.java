package dev.asia.client.teammates;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.protobuf.Any;
import com.google.protobuf.InvalidProtocolBufferException;
import com.mojang.serialization.JsonOps;
import dev.asia.client.AsiaClient;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.teammates.model.Teammate;
import dev.asia.client.teammates.render.TeammateRenderer;
import lunarclient.apollo.team.v1.Schema.ResetTeamMembersMessage;
import lunarclient.apollo.team.v1.Schema.UpdateTeamMembersMessage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class Teammates {
    private static final Map<UUID, Teammate> TEAMMATES = new ConcurrentHashMap<>();

    private Teammates() {
    }

    public static boolean enabled() {
        return AsiaClient.get() != null && AsiaClient.get().modules().isEnabled("teammates");
    }

    public static float markerScale() {
        return (float) AsiaClient.get().modules().get("teammates").number("Marker-Scale", 1.0D);
    }

    public static float heightOffset() {
        return (float) AsiaClient.get().modules().get("teammates").number("Height-Offset", 0.0D);
    }

    public static double hideDistance() {
        return AsiaClient.get().modules().get("teammates").number("Hide-Distance", 20.0D);
    }

    public static boolean showDistance() {
        return AsiaClient.get().modules().get("teammates").setting("Show-Distance", true);
    }

    public static Map<UUID, Teammate> all() {
        return TEAMMATES;
    }

    public static void clear() {
        TEAMMATES.clear();
        TeammateRenderer.clearCache();
    }

    public static void handle(Any message) {
        AsiaClient client = AsiaClient.get();
        if (client == null || (!enabled() && !client.modules().isEnabled(CrosshairSettings.MODULE_ID))) return;
        unpack(message, ResetTeamMembersMessage.class).ifPresent(ignored -> TEAMMATES.clear());
        unpack(message, UpdateTeamMembersMessage.class).ifPresent(Teammates::update);
    }

    private static void update(UpdateTeamMembersMessage message) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        long now = System.currentTimeMillis();
        RegistryWrapper.WrapperLookup registries = world == null
            ? DynamicRegistryManager.EMPTY
            : world.getRegistryManager();
        Set<UUID> currentIds = message.getMembersList().stream()
            .map(member -> new UUID(member.getPlayerUuid().getHigh64(), member.getPlayerUuid().getLow64()))
            .collect(Collectors.toSet());
        TEAMMATES.keySet().removeIf(id -> !currentIds.contains(id));
        TEAMMATES.values().removeIf(teammate -> teammate.getLastUpdate() < now - 30_000L);

        message.getMembersList().forEach(member -> {
            UUID id = new UUID(member.getPlayerUuid().getHigh64(), member.getPlayerUuid().getLow64());
            var location = member.getLocation();
            Teammate teammate = TEAMMATES.computeIfAbsent(id, key -> new Teammate(key, now));
            teammate.update(location.getX(), location.getY(), location.getZ(), location.getWorld(),
                displayName(member.getAdventureJsonPlayerName(), registries),
                new java.awt.Color(member.getMarkerColor().getColor()), now);
        });
    }

    private static MutableText displayName(String json, RegistryWrapper.WrapperLookup registries) {
        try {
            JsonElement element = JsonParser.parseString(json);
            return (MutableText) TextCodecs.CODEC.parse(registries.getOps(JsonOps.INSTANCE), element).getOrThrow();
        } catch (RuntimeException ignored) {
            return Text.literal("");
        }
    }

    private static <T extends com.google.protobuf.GeneratedMessage> Optional<T> unpack(Any message, Class<T> type) {
        try {
            return message.is(type) ? Optional.of(message.unpack(type)) : Optional.empty();
        } catch (InvalidProtocolBufferException ignored) {
            return Optional.empty();
        }
    }
}
