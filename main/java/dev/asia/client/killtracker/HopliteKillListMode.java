package dev.asia.client.killtracker;

import java.util.List;
import java.util.regex.Pattern;

enum HopliteKillListMode {
    UNKNOWN, SUPPORTED, OTHER;

    private static final Pattern CIVILIZATION_TEAM = Pattern.compile(
        "^You have been put on the (?:Arctic|Autumn|Badlands|Desert|Forest|Jungle|Mushroom|Pale Garden|"
            + "Plains|Sakura|Savanna|Swamp|Taiga) Team\\.$", Pattern.CASE_INSENSITIVE);

    static boolean confirmsCivilization(String announcement) {
        return CIVILIZATION_TEAM.matcher(announcement).matches()
            || announcement.equalsIgnoreCase("King Election Phase")
            || announcement.equalsIgnoreCase("King Election Results")
            || announcement.equalsIgnoreCase("Civilization standing.")
            || announcement.equalsIgnoreCase("Become the last Civilization standing.");
    }

    static HopliteKillListMode fromSidebar(List<String> lines) {
        HopliteKillListMode mode = UNKNOWN;
        for (String line : lines) {
            String title = line.startsWith("mode ") ? line.substring(5) : line;
            switch (title) {
                case "solo royale", "civilization royale", "civ royale", "civilization" -> mode = SUPPORTED;
                case "duo royale", "duos royale", "team royale", "teams royale", "speed royale", "duels",
                     "battle royale kit 1v1", "battle royale kit bot 1v1", "battle royale party ffa",
                     "custom kit party ffa", "zombies" -> { return OTHER; }
                default -> { }
            }
        }
        return mode;
    }
}
