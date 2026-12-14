package dev.asia.client.itemscale;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class HopliteArtifactIds {
    private static final List<Artifact> ARTIFACTS = List.of(
        new Artifact("aiglos", "Aiglos", "minecraft:bow", 7.0f),
        new Artifact("armadillo_detonator", "Armadillo Detonator", "minecraft:crossbow", 5.0f),
        new Artifact("artemis_bow", "Artemis Bow", "minecraft:bow", 3.0f),
        new Artifact("beehive_blaster", "Beehive Blaster", "minecraft:bow", 9.0f),
        new Artifact("ceramic_greataxe", "Ceramic Greataxe", "minecraft:netherite_axe", 10.0f),
        new Artifact("chrono_sword", "Chrono Sword", "minecraft:iron_sword", 10.0f),
        new Artifact("cloud_sword", "Cloud Sword", "minecraft:diamond_sword", 7.0f),
        new Artifact("corrupted_crossbow", "Corrupted Crossbow", "minecraft:crossbow", 4.0f),
        new Artifact("creaking_staff", "Creaking Staff", "minecraft:stone_sword", 21.0f),
        new Artifact("crimson_chainsword", "Crimson Chainsword", "minecraft:diamond_sword", 8.0f),
        new Artifact("dragon_katana", "Dragon Katana", "minecraft:netherite_sword", 1.0f),
        new Artifact("dragonight_staff", "Dragon Sceptre", "minecraft:stone_sword", 14.0f),
        new Artifact("eagle_eye_bow", "Eagle Eye Bow", "minecraft:bow", 28.0f),
        new Artifact("elder_eye_of_possession", "Elder Eye of Possession", "minecraft:coal", 556.0f),
        new Artifact("emerald_sword", "Emerald Blade", "minecraft:diamond_sword", 3.0f),
        new Artifact("enderbow", "Enderbow", "minecraft:bow", 2.0f),
        new Artifact("evoker_wand", "Evoker Wand", "minecraft:stone_sword", 7.0f),
        new Artifact("excalibur", "Excalibur", "minecraft:netherite_sword", 3.0f),
        new Artifact("expert_evoker", "Jim the Sorcerer", "minecraft:iron_ingot", 1.0f),
        new Artifact("freezing_chakram", "Freezing Chakram", "minecraft:diamond_sword", 13.0f),
        new Artifact("ghastly_whistle", "Ghastly Whistle", "minecraft:blaze_rod", 18.0f),
        new Artifact("golem_hammer", "Golem Hammer", "minecraft:stone_axe", 3.0f),
        new Artifact("grimoire", "Grimoire", "minecraft:enchanted_book", 1.0f),
        new Artifact("gruntilda", "Gruntilda", "minecraft:iron_ingot", 4.0f),
        new Artifact("guardian_cannon", "Guardian Cannon", "minecraft:blaze_rod", 7.0f),
        new Artifact("harpoon_launcher", "Harpoon Launcher", "minecraft:blaze_rod", 8.0f),
        new Artifact("headhunters_might", "Headhunter's Chestpiece", "minecraft:diamond_chestplate", 1.0f),
        new Artifact("hellfire_halberd", "Hellfire Halberd", "minecraft:diamond_sword", 30.0f),
        new Artifact("horn_of_winter", "Horn of Winter", "minecraft:blaze_rod", 9.0f),
        new Artifact("hypnosis_staff", "Hypnosis Staff", "minecraft:stone_sword", 6.0f),
        new Artifact("kim_the_transmuter", "Kim the Transmuter", "minecraft:iron_ingot", 3.0f),
        new Artifact("lich_staff", "Lich Staff", "minecraft:stone_sword", 2.0f),
        new Artifact("magma_cannon", "Magma Cannon", "minecraft:blaze_rod", 25.0f),
        new Artifact("magma_club", "Magma Club", "minecraft:diamond_sword", 5.0f),
        new Artifact("midas_sword", "Midas Sword", "minecraft:diamond_sword", 1.0f),
        new Artifact("mjolnir", "Mjolnir", "minecraft:stone_axe", 1.0f),
        new Artifact("phantom_bow", "Phantom Longbow", "minecraft:bow", 22.0f),
        new Artifact("poseidons_trident", "Poseidon's Trident", "minecraft:bow", 8.0f),
        new Artifact("pufferfish_cannon", "Pufferfish Cannon", "minecraft:wooden_shovel", 5.0f),
        new Artifact("ravager_horn", "Ravager Horn", "minecraft:goat_horn", 1.0f),
        new Artifact("reaper_scythe", "Reaper Scythe", "minecraft:stone_hoe", 2.0f),
        new Artifact("reinforced_elytra", "Reinforced Elytra", "minecraft:elytra", 1.0f),
        new Artifact("ribbit_reel", "Ribbit Reel", "minecraft:crossbow", 6.0f),
        new Artifact("sakura_tessen", "Sakura Tessen", "minecraft:diamond_sword", 20.0f),
        new Artifact("sceptre_of_arachne", "Sceptre of Arachne", "minecraft:bow", 30.0f),
        new Artifact("sculkweavers_lantern", "Sculkweaver's Lantern", "minecraft:fishing_rod", 5.0f),
        new Artifact("shadow_blade", "Shadow Blade", "minecraft:diamond_sword", 4.0f),
        new Artifact("shrink_ray", "Shrink Ray", "minecraft:blaze_rod", 10.0f),
        new Artifact("sonic_crossbow", "Sonic Crossbow", "minecraft:crossbow", 1.0f),
        new Artifact("vampire_sabre", "Vampire Sabre", "minecraft:diamond_sword", 22.0f),
        new Artifact("villager_wand", "Villager Wand", "minecraft:stone_sword", 11.0f),
        new Artifact("void_staff", "Void Staff", "minecraft:stone_sword", 4.0f),
        new Artifact("war_pick", "War Pick", "minecraft:diamond_pickaxe", 1.0f),
        new Artifact("wither_sickles", "Wither Sickles", "minecraft:stone_hoe", 3.0f)
    );

    public static final List<String> IDS = ARTIFACTS.stream().map(Artifact::id).toList();

    private static final Map<String, Artifact> ARTIFACTS_BY_ID = ARTIFACTS.stream()
        .collect(Collectors.toUnmodifiableMap(Artifact::id, artifact -> artifact));

    private HopliteArtifactIds() {
    }

    public static String displayName(String id) {
        Artifact artifact = id == null ? null : ARTIFACTS_BY_ID.get(id);
        return artifact == null ? id : artifact.name();
    }

    public static String findNameByModel(String itemId, int modelData) {
        if (itemId == null || modelData == 0) return null;
        Identifier id = Identifier.tryParse(itemId.toLowerCase(Locale.ROOT));
        if (id == null) return null;
        String normalizedId = id.toString();
        for (Artifact artifact : ARTIFACTS) {
            if (artifact.modelData() == modelData && artifact.itemId().equals(normalizedId)) {
                return artifact.name();
            }
        }
        return null;
    }

    public static ItemStack previewStack(String id) {
        Artifact artifact = id == null ? null : ARTIFACTS_BY_ID.get(id);
        if (artifact == null) return ItemStack.EMPTY;

        ItemStack stack = new ItemStack(Registries.ITEM.get(Identifier.of(artifact.itemId())));
        stack.set(DataComponentTypes.CUSTOM_NAME,
            Text.literal(artifact.name()).styled(style -> style.withColor(0xFFB300).withItalic(false)));
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
            new CustomModelDataComponent(List.of(artifact.modelData()), List.of(), List.of(), List.of()));
        return stack;
    }

    private record Artifact(String id, String name, String itemId, float modelData) {
    }
}
