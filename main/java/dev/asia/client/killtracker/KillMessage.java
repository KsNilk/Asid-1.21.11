package dev.asia.client.killtracker;

import java.util.Locale;
import java.util.regex.Pattern;

record KillMessage(String victim, String attacker, boolean announced, boolean creditedRoyale,
                   boolean environmental, boolean dripstone) {
    private static final String PLAYER = "(\\.?[A-Za-z0-9_]{1,16})";
    static final Pattern PLAYER_NAME = Pattern.compile(PLAYER);
    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00a7[0-9a-fk-orx]");
    private static final Pattern DECORATIONS = Pattern.compile("\\[[^\\]\\r\\n]*]|[\\p{Co}\\p{So}\uFE0F]");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)\\s+");
    private static final Pattern ENGLISH = Pattern.compile(
        "^(ELIMINATION(?:[!！] *| +))?" + PLAYER
            + "(?:'s (?:mind|life|soul))? (?:was |has |had |(?=hit |went |drowned ))(.+)$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CHINESE = Pattern.compile(
        "^淘 *汰 *[!！] *" + PLAYER + " *被 *" + PLAYER + " *击杀[!！。.]?(?: *翻译)?$");
    private static final Pattern ENDING = Pattern.compile("(?i)(?: *[.!]+)? +\\(?FINAL(?: KILL)?\\)?[.!]*$|[.!]+$");
    private static final Pattern INDIRECT_ATTRIBUTION = Pattern.compile(
        "\\b(?:(?:while|whilst) (?:fighting|trying to escape)|trying to hurt) " + PLAYER + "$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTRIBUTION = Pattern.compile(
        "\\b(?:by|from) " + PLAYER + "(?:'s .+)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DRIPSTONE = Pattern.compile(
        "(?:pricked to death by a pointed dripstone while fighting " + PLAYER
            + "|squashed by " + PLAYER + "'s dripstone)", Pattern.CASE_INSENSITIVE);

    static String plainText(String raw) {
        String formatted = FORMATTING.matcher(raw).replaceAll("")
            .replace('\u2019', '\'').replace('\u2018', '\'');
        return WHITESPACE.matcher(DECORATIONS.matcher(formatted).replaceAll(" ")).replaceAll(" ").strip();
    }

    static KillMessage parse(String raw, String text, boolean gameMessage) {
        String formatted = FORMATTING.matcher(raw).replaceAll("").strip();
        boolean creditedRoyale = formatted.startsWith("\uE640");
        boolean environmental = formatted.startsWith("\uE641");
        if (gameMessage) {
            var translated = CHINESE.matcher(text);
            if (translated.matches()) {
                return kill(translated.group(1), translated.group(2), true, creditedRoyale, environmental, false);
            }
        }

        var english = ENGLISH.matcher(ENDING.matcher(text).replaceFirst(""));
        if (!english.matches()) return null;
        String cause = english.group(3);
        var attacker = INDIRECT_ATTRIBUTION.matcher(cause);
        if (!attacker.find()) {
            attacker = ATTRIBUTION.matcher(cause);
            if (!attacker.find()) return null;
        }
        if (attacker.start() == 0) return null;
        return kill(english.group(2), attacker.group(1), english.group(1) != null,
            creditedRoyale, environmental, DRIPSTONE.matcher(cause).matches());
    }

    static String normalizeName(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static KillMessage kill(String victim, String attacker, boolean announced, boolean creditedRoyale,
                                    boolean environmental, boolean dripstone) {
        String victimName = normalizeName(victim);
        String attackerName = normalizeName(attacker);
        return victimName.equals(attackerName) ? null
            : new KillMessage(victimName, attackerName, announced, creditedRoyale, environmental, dripstone);
    }
}
