package dev.asia.client.legendwatch.icons;

import dev.asia.client.itemscale.HopliteArtifactIds;
import net.minecraft.text.Text;
//? if >=1.21.9 {
import net.minecraft.text.StyleSpriteSource;
//?}
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import dev.asia.client.legendwatch.LegendwatchConfig;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class LegendaryIcons {

    private static final Map<String, String> LEGENDARY_ALIASES = Map.ofEntries(
        Map.entry("Reinforced Elytra's Explosion", "Reinforced Elytra"),
        Map.entry("Summoned Ravager", "Ravager Horn"),
        Map.entry("Happy Ghast", "Ghastly Whistle"),
        Map.entry("Phantom Bow", "Phantom Longbow"),
        Map.entry("Headhunter's Might", "Headhunter's Chestpiece"),
        Map.entry("Dragonight Staff", "Dragon Sceptre"),
        Map.entry("Dragonflame Catalyst", "Dragon Sceptre")
    );

    private static final Map<String, String> CHINESE_ALIASES = Map.ofEntries(
        Map.entry("绿宝石之剑", "Emerald Blade"),
        Map.entry("精灵长矛", "Aiglos"),
        Map.entry("犰狳爆炸器", "Armadillo Detonator"),
        Map.entry("阿尔忒弥斯之弓", "Artemis Bow"),
        Map.entry("蜂巢爆能枪", "Beehive Blaster"),
        Map.entry("猩红链剑", "Crimson Chainsword"),
        Map.entry("轻云之剑", "Cloud Sword"),
        Map.entry("腐败之弩", "Corrupted Crossbow"),
        Map.entry("死亡笔记", "Death Note"),
        Map.entry("强化鞘翅", "Reinforced Elytra"),
        Map.entry("凛冬号角", "Horn of Winter"),
        Map.entry("末影之弓", "Enderbow"),
        Map.entry("唤魔法杖", "Evoker Wand"),
        Map.entry("王者之剑", "Excalibur"),
        Map.entry("嗅探兽 - 杰拉德", "Gerald the Sniffer"),
        Map.entry("恶魂魔哨", "Ghastly Whistle"),
        Map.entry("傀儡重锤", "Golem Hammer"),
        Map.entry("格伦提尔达", "Gruntilda"),
        Map.entry("守卫者激光炮", "Guardian Cannon"),
        Map.entry("钩爪发射器", "Harpoon Launcher"),
        Map.entry("幻翼长弓", "Phantom Longbow"),
        Map.entry("催眠权杖", "Hypnosis Staff"),
        Map.entry("魔法师吉姆", "Jim the Sorcerer"),
        Map.entry("龙之太刀", "Dragon Katana"),
        Map.entry("转化师老金", "Kim the Transmuter"),
        Map.entry("幽匿灵灯", "Sculkweaver's Lantern"),
        Map.entry("冰霜法杖", "Lich Staff"),
        Map.entry("熔岩巨棒", "Magma Club"),
        Map.entry("米达斯之剑", "Midas Sword"),
        Map.entry("雷神之锤", "Mjolnir"),
        Map.entry("波塞冬三叉戟", "Poseidon's Trident"),
        Map.entry("河豚大炮", "Pufferfish Cannon"),
        Map.entry("灾厄号角", "Ravager Horn"),
        Map.entry("死神镰刀", "Reaper Scythe"),
        Map.entry("蛙鸣之弩", "Ribbit Reel"),
        Map.entry("暗影之刃", "Shadow Blade"),
        Map.entry("收缩射线", "Shrink Ray"),
        Map.entry("音速强弩", "Sonic Crossbow"),
        Map.entry("灵魂拳套", "Soul Gauntlet"),
        Map.entry("村民法杖", "Villager Wand"),
        Map.entry("虚空权杖", "Void Staff"),
        Map.entry("战争之镐", "War Pick"),
        Map.entry("凋零双镰", "Wither Sickles"),
        Map.entry("鹰眼之弓", "Eagle Eye Bow"),
        Map.entry("寒冰飞轮", "Freezing Chakram"),
        Map.entry("猎颅者胸甲", "Headhunter's Chestpiece"),
        Map.entry("岩浆大炮", "Magma Cannon"),
        Map.entry("时空之剑", "Chrono Sword"),
        Map.entry("樱花铁扇", "Sakura Tessen"),
        Map.entry("附身古眼", "Elder Eye of Possession"),
        Map.entry("巨龙权杖", "Dragon Sceptre"),
        Map.entry("阿拉赫涅权杖", "Sceptre of Arachne"),
        Map.entry("吸血鬼军刀", "Vampire Sabre")
    );

    private static final Pattern ITEM_NAME_KEY =
            Pattern.compile("br\\.item\\.([a-z0-9]+(?:_[a-z0-9]+)*)\\.name(?:_literal)?");
    private static final Pattern LOCALIZED_WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern LOCALIZED_NAME_SEPARATOR = Pattern.compile(" *[-‐‑‒–—―−·・:] *");

    private record EnglishName(Pattern pattern, String canonicalName) {
    }

    private record LegendaryDefinition(String codepoint) {
        private boolean hasIcon() {
            return codepoint != null;
        }
    }

    //? if >=1.21.9 {
    private static final StyleSpriteSource ICON_FONT =
            new StyleSpriteSource.Font(Identifier.of("legendwatch", "icons"));
    private static final StyleSpriteSource TRANSPARENT_ICON_FONT =
            new StyleSpriteSource.Font(Identifier.of("legendwatch", "transparent_icons"));
    //?} else if >=1.21 {
    /*private static final Identifier ICON_FONT = Identifier.of("legendwatch", "icons");
    private static final Identifier TRANSPARENT_ICON_FONT = Identifier.of("legendwatch", "transparent_icons");*/
    //?} else {
    /*private static final Identifier ICON_FONT = new Identifier("legendwatch", "icons");
    private static final Identifier TRANSPARENT_ICON_FONT = new Identifier("legendwatch", "transparent_icons");*/
    //?}

    private static final Map<String, LegendaryDefinition> LEGENDARY_MAP = Map.ofEntries(
        Map.entry("Emerald Blade",            new LegendaryDefinition("\uE000")),
        Map.entry("Aiglos",                   new LegendaryDefinition("\uE001")),
        Map.entry("Armadillo Detonator",      new LegendaryDefinition("\uE002")),
        Map.entry("Artemis Bow",              new LegendaryDefinition("\uE003")),
        Map.entry("Beehive Blaster",          new LegendaryDefinition("\uE004")),
        Map.entry("Crimson Chainsword",       new LegendaryDefinition("\uE005")),
        Map.entry("Cloud Sword",              new LegendaryDefinition("\uE006")),
        Map.entry("Corrupted Crossbow",       new LegendaryDefinition("\uE007")),
        Map.entry("Death Note",               new LegendaryDefinition("\uE008")),
        Map.entry("Reinforced Elytra",        new LegendaryDefinition("\uE009")),
        Map.entry("Horn of Winter",           new LegendaryDefinition("\uE00A")),
        Map.entry("Enderbow",                 new LegendaryDefinition("\uE00B")),
        Map.entry("Evoker Wand",              new LegendaryDefinition("\uE00C")),
        Map.entry("Excalibur",                new LegendaryDefinition("\uE00D")),
        Map.entry("Gerald the Sniffer",       new LegendaryDefinition("\uE00E")),
        Map.entry("Ghastly Whistle",          new LegendaryDefinition("\uE00F")),
        Map.entry("Golem Hammer",             new LegendaryDefinition("\uE010")),
        Map.entry("Gruntilda",                new LegendaryDefinition("\uE011")),
        Map.entry("Guardian Cannon",          new LegendaryDefinition("\uE012")),
        Map.entry("Harpoon Launcher",         new LegendaryDefinition("\uE013")),
        Map.entry("Phantom Longbow",          new LegendaryDefinition("\uE014")),
        Map.entry("Hypnosis Staff",           new LegendaryDefinition("\uE015")),
        Map.entry("Jim the Sorcerer",         new LegendaryDefinition("\uE016")),
        Map.entry("Dragon Katana",            new LegendaryDefinition("\uE017")),
        Map.entry("Kim the Transmuter",       new LegendaryDefinition("\uE018")),
        Map.entry("Sculkweaver's Lantern",    new LegendaryDefinition("\uE019")),
        Map.entry("Lich Staff",               new LegendaryDefinition("\uE01A")),
        Map.entry("Magma Club",               new LegendaryDefinition("\uE01B")),
        Map.entry("Midas Sword",              new LegendaryDefinition("\uE01C")),
        Map.entry("Mjolnir",                  new LegendaryDefinition("\uE01D")),
        Map.entry("Poseidon's Trident",       new LegendaryDefinition("\uE01E")),
        Map.entry("Pufferfish Cannon",        new LegendaryDefinition("\uE01F")),
        Map.entry("Ravager Horn",             new LegendaryDefinition("\uE020")),
        Map.entry("Reaper Scythe",            new LegendaryDefinition("\uE021")),
        Map.entry("Ribbit Reel",              new LegendaryDefinition("\uE022")),
        Map.entry("Shadow Blade",             new LegendaryDefinition("\uE023")),
        Map.entry("Shrink Ray",               new LegendaryDefinition("\uE024")),
        Map.entry("Sonic Crossbow",           new LegendaryDefinition("\uE025")),
        Map.entry("Soul Gauntlet",            new LegendaryDefinition("\uE026")),
        Map.entry("Villager Wand",            new LegendaryDefinition("\uE027")),
        Map.entry("Void Staff",               new LegendaryDefinition("\uE028")),
        Map.entry("War Pick",                 new LegendaryDefinition("\uE029")),
        Map.entry("Wither Sickles",           new LegendaryDefinition("\uE02A")),
        Map.entry("Eagle Eye Bow",            new LegendaryDefinition("\uE02B")),
        Map.entry("Freezing Chakram",         new LegendaryDefinition("\uE02C")),
        Map.entry("Headhunter's Chestpiece",  new LegendaryDefinition("\uE02D")),
        Map.entry("Magma Cannon",             new LegendaryDefinition("\uE02E")),
        Map.entry("Chrono Sword",             new LegendaryDefinition("\uE02F")),
        Map.entry("Sakura Tessen",            new LegendaryDefinition("\uE030")),
        Map.entry("Elder Eye of Possession",  new LegendaryDefinition("\uE031")),
        Map.entry("Dragon Sceptre",           new LegendaryDefinition("\uE032")),
        Map.entry("Sceptre of Arachne",       new LegendaryDefinition("\uE033")),
        Map.entry("Vampire Sabre",            new LegendaryDefinition("\uE034")),
        Map.entry("Ceramic Greataxe",         new LegendaryDefinition("\uE035")),
        Map.entry("Creaking Staff",           new LegendaryDefinition("\uE036")),
        Map.entry("Hellfire Halberd",         new LegendaryDefinition("\uE037"))
    );

    private static final List<EnglishName> LOCALIZED_ENGLISH_NAMES = Stream.concat(
                LEGENDARY_MAP.keySet().stream(), LEGENDARY_ALIASES.keySet().stream())
            .sorted(Comparator.comparingInt(String::length).reversed())
            .map(name -> new EnglishName(Pattern.compile(
                    "(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])",
                    Pattern.CASE_INSENSITIVE), getCanonicalName(name)))
            .toList();

    public static Text getDisplay(String itemName) {
        LegendaryDefinition legendary = LEGENDARY_MAP.get(itemName);
        if (legendary != null && legendary.hasIcon()) {
            //? if >=1.21.9 {
            StyleSpriteSource font = LegendwatchConfig.transparentIconsEnabled.get()
                    ? TRANSPARENT_ICON_FONT : ICON_FONT;
            //?} else {
            /*Identifier font = LegendwatchConfig.transparentIconsEnabled.get()
                    ? TRANSPARENT_ICON_FONT : ICON_FONT;*/
            //?}
            return Text.literal(legendary.codepoint())
                    .styled(style -> style.withFont(font)
                                         .withColor(0xFFFFFF));
        }
        return Text.literal(itemName).formatted(Formatting.GOLD);
    }

    public static boolean hasIcon(String itemName) {
        LegendaryDefinition legendary = LEGENDARY_MAP.get(itemName);
        return legendary != null && legendary.hasIcon();
    }

    public static int iconIndex(String itemName) {
        String canonicalName = getCanonicalName(itemName);
        LegendaryDefinition legendary = canonicalName == null ? null : LEGENDARY_MAP.get(canonicalName);
        return legendary != null && legendary.hasIcon() ? legendary.codepoint().codePointAt(0) - 0xE000 : -1;
    }

    public static boolean isKnownLegendary(String itemName) {
        return LEGENDARY_MAP.containsKey(itemName);
    }

    public static String getCanonicalName(String itemName) {
        if (itemName == null) return null;
        if (LEGENDARY_MAP.containsKey(itemName)) return itemName;
        return LEGENDARY_ALIASES.get(itemName);
    }

    public static String findNameByTranslationKey(String itemName) {
        if (itemName == null) return null;
        var matcher = ITEM_NAME_KEY.matcher(itemName.strip());
        if (!matcher.matches()) return null;

        String id = matcher.group(1);
        String artifactName = HopliteArtifactIds.displayName(id);
        if (!artifactName.equals(id)) return getCanonicalName(artifactName);

        String spacedId = id.replace('_', ' ');
        return Stream.concat(LEGENDARY_MAP.keySet().stream(), LEGENDARY_ALIASES.keySet().stream())
                .filter(spacedId::equalsIgnoreCase)
                .findFirst()
                .map(LegendaryIcons::getCanonicalName)
                .orElse(null);
    }

    public static String findLocalizedCanonicalName(String itemName) {
        if (itemName == null) return null;

        String normalized = Normalizer.normalize(itemName, Normalizer.Form.NFKC)
                .replace('\u2018', '\'')
                .replace('\u2019', '\'');
        normalized = LOCALIZED_WHITESPACE.matcher(normalized).replaceAll(" ").trim();
        String chineseName = LOCALIZED_NAME_SEPARATOR.matcher(normalized).replaceAll(" - ");
        String canonicalName = CHINESE_ALIASES.get(chineseName);
        if (canonicalName != null) return canonicalName;

        for (EnglishName englishName : LOCALIZED_ENGLISH_NAMES) {
            if (englishName.pattern().matcher(normalized).find()) {
                return englishName.canonicalName();
            }
        }
        return null;
    }
}
