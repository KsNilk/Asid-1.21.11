package dev.asia.client.command;

import dev.asia.client.waypoint.Waypoint;
import dev.asia.client.waypoint.WaypointManager;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.Locale;

public final class WaypointCommand {
    private static final String USAGE = "Usage: .wp add <name> [x y z] | .wp remove <name>";

    private WaypointCommand() {
    }

    public static void initialize() {
        ClientSendMessageEvents.ALLOW_CHAT.register(WaypointCommand::allowChat);
    }

    private static boolean allowChat(String message) {
        String[] parts = message.strip().split("\\s+");
        if (!parts[0].equalsIgnoreCase(".wp") && !parts[0].equalsIgnoreCase(".waypoint")
            && !parts[0].equalsIgnoreCase(".waypoints")) return true;
        try {
            if ((parts.length == 3 || parts.length == 6) && parts[1].equalsIgnoreCase("add")) {
                double x;
                double y;
                double z;
                if (parts.length == 3) {
                    var player = MinecraftClient.getInstance().player;
                    if (player == null) throw new IllegalStateException("Join a world before adding a waypoint.");
                    x = player.getX();
                    y = player.getY();
                    z = player.getZ();
                } else {
                    x = Double.parseDouble(parts[3]);
                    y = Double.parseDouble(parts[4]);
                    z = Double.parseDouble(parts[5]);
                }
                Waypoint waypoint = WaypointManager.upsert(null, parts[2], x, y, z);
                feedback(String.format(Locale.ROOT, "Added %s (%.2f, %.2f, %.2f).",
                    waypoint.name(), waypoint.x(), waypoint.y(), waypoint.z()));
            } else if (parts.length == 3 && parts[1].equalsIgnoreCase("remove")) {
                feedback(WaypointManager.remove(parts[2]) ? "Removed " + parts[2] + "."
                    : "No waypoint with that name exists in this dimension.");
            } else {
                feedback(USAGE);
            }
        } catch (NumberFormatException exception) {
            feedback("Coordinates must be numbers. " + USAGE);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            feedback(exception.getMessage());
        }
        return false;
    }

    private static void feedback(String message) {
        MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(Text.literal("[Asid] " + message));
    }
}
