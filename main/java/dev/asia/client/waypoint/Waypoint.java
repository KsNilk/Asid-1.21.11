package dev.asia.client.waypoint;

public record Waypoint(String id, String name, String world, String dimension,
                       double x, double y, double z, boolean origin) {
}
