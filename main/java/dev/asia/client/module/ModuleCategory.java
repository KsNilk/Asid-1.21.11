package dev.asia.client.module;

public enum ModuleCategory {
    COMBAT("Combat", "combat", 0xFFE74C3C),
    MOVEMENT("Movement", "movement", 0xFF2ECC71),
    PLAYER("Player", "player", 0xFF8E44AD),
    OTHER("Other", "other", 0xFFF39C12),
    VISUALS("Visual", "visual", 0xFF3700CE);

    private final String title;
    private final String icon;
    private final int color;

    ModuleCategory(String title, String icon, int color) {
        this.title = title;
        this.icon = icon;
        this.color = color;
    }

    public String title() {
        return title;
    }

    public String icon() {
        return icon;
    }

    public int color() {
        return color;
    }
}
