package dev.asia.client.hitcolor;

public enum DamageVariant {
    OTHER(0, "Color"),
    MELEE(1, "Melee"),
    RANGED(2, "Ranged"),
    MAGIC(3, "Magic"),
    CRITICAL(4, "Critical"),
    MACE(5, "Mace"),
    EXPLOSION(6, "Explosion");

    private final int column;
    private final String setting;

    DamageVariant(int column, String setting) {
        this.column = column;
        this.setting = setting;
    }

    public int column() {
        return column;
    }

    public String setting() {
        return setting;
    }
}
