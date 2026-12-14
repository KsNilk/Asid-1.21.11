package dev.asia.client.crosshair;

import dev.asia.client.AsiaClient;

public final class CrosshairSettings {
    public static final String MODULE_ID = "custom_crosshair";
    public static final int GRID_SIZE = 15;
    private static final String DEFAULT_PIXELS = buildDefaultPixels();

    public Profile normal = normalProfile();
    public Profile friendly = friendlyProfile();
    public Profile enemy = enemyProfile();
    public Profile elytra = elytraProfile();
    public boolean showInThirdPerson = true;
    public boolean showInSpectator = true;
    public boolean showFireworkIndicator = true;

    public enum Shape {
        CROSS, CIRCLE, ARROW, TRIANGLE, SQUARE, DOT, CIRCLE_DOT, X, CUSTOM
    }

    public static final class Profile {
        public boolean enabled = true;
        public Shape shape = Shape.CROSS;
        public int color = 0xFFFFFFFF;
        public boolean outline = true;
        public int outlineColor = 0xD0000000;
        public int width = 4;
        public int height = 4;
        public int gap = 2;
        public int thickness = 1;
        public boolean centerDot;
        public int dotSize = 1;
        public int scale = 100;
        public boolean dynamicBow;
        public int bowSpread = 4;
        public boolean dynamicAttack;
        public int attackSpread = 3;
        public boolean healthColorShift;
        public int healthColor = 0xFFFF5454;
        public int healthThreshold = 6;
        public String pixels = DEFAULT_PIXELS;

        private void normalize(Shape defaultShape) {
            if (shape == null) shape = defaultShape;
            width = Math.clamp(width, 0, 20);
            height = Math.clamp(height, 0, 20);
            gap = Math.clamp(gap, 0, 12);
            thickness = Math.clamp(thickness, 1, 6);
            dotSize = Math.clamp(dotSize, 1, 12);
            scale = Math.clamp(scale, 50, 200);
            bowSpread = Math.clamp(bowSpread, 0, 20);
            attackSpread = Math.clamp(attackSpread, 0, 20);
            healthThreshold = Math.clamp(healthThreshold, 1, 20);
            if (pixels == null || pixels.length() != GRID_SIZE * GRID_SIZE
                || !pixels.chars().allMatch(pixel -> pixel == '0' || pixel == '1')) {
                pixels = DEFAULT_PIXELS;
            }
        }
    }

    public static CrosshairSettings get() {
        return AsiaClient.get().config().crosshairSettings;
    }

    public static void save() {
        AsiaClient.get().saveConfig();
    }

    public static String defaultPixels() {
        return DEFAULT_PIXELS;
    }

    public void normalize() {
        if (normal == null) normal = normalProfile();
        if (friendly == null) friendly = friendlyProfile();
        if (enemy == null) enemy = enemyProfile();
        if (elytra == null) elytra = elytraProfile();
        normal.normalize(Shape.CROSS);
        friendly.normalize(Shape.CROSS);
        enemy.normalize(Shape.CROSS);
        elytra.normalize(Shape.ARROW);
    }

    private static Profile normalProfile() {
        return new Profile();
    }

    private static Profile friendlyProfile() {
        Profile profile = new Profile();
        profile.color = 0xFF69E5A2;
        return profile;
    }

    private static Profile enemyProfile() {
        Profile profile = new Profile();
        profile.color = 0xFFFF646D;
        return profile;
    }

    private static Profile elytraProfile() {
        Profile profile = new Profile();
        profile.enabled = false;
        profile.shape = Shape.ARROW;
        profile.scale = 75;
        return profile;
    }

    private static String buildDefaultPixels() {
        int center = GRID_SIZE / 2;
        StringBuilder pixels = new StringBuilder(GRID_SIZE * GRID_SIZE);
        for (int row = 0; row < GRID_SIZE; row++) {
            for (int column = 0; column < GRID_SIZE; column++) {
                int distance = row == center ? Math.abs(column - center)
                    : column == center ? Math.abs(row - center) : 0;
                pixels.append(distance >= 2 && distance <= 5 ? '1' : '0');
            }
        }
        return pixels.toString();
    }
}
