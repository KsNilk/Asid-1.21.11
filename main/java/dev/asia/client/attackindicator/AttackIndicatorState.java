package dev.asia.client.attackindicator;

import dev.asia.client.attackindicator.AttackIndicatorSettings.Channel;
import dev.asia.client.mixin.attackindicator.BlockBreakingProgressAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.KineticWeaponComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public final class AttackIndicatorState {
    public record Sample(float progress, boolean targetReady, ItemStack icon, boolean vanillaAttack,
                         boolean active, boolean showReadyMark) {
    }

    private record Reading(Channel channel, Hand hand, Sample sample, boolean soundEligible) {
        private boolean sameSource(Reading other) {
            return channel == other.channel && hand == other.hand && sample.vanillaAttack == other.sample.vanillaAttack
                && sample.icon.getItem() == other.sample.icon.getItem();
        }
    }

    private static final ItemStack SLEEP_ICON = new ItemStack(Items.RED_BED);
    private static ClientPlayerEntity previousPlayer;
    private static int previousSlot;
    private static Reading previousMainHand;
    private static Reading previousOffHand;

    private AttackIndicatorState() {
    }

    public static Sample current(MinecraftClient client, float tickDelta) {
        Reading reading = read(client, tickDelta);
        return reading == null ? null : reading.sample;
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        AttackIndicatorSettings settings = canRead(client, player) ? AttackIndicatorSettings.get() : null;
        if (settings == null || (settings.vanillaSound == AttackIndicatorSettings.Sound.OFF
            && settings.customSound == AttackIndicatorSettings.Sound.OFF)) {
            previousPlayer = null;
            previousMainHand = null;
            previousOffHand = null;
            return;
        }

        int selectedSlot = player.getInventory().getSelectedSlot();
        Reading mainHand = readHand(client, player, settings, Hand.MAIN_HAND, 0.5F);
        Reading offHand = readHand(client, player, settings, Hand.OFF_HAND, 0.5F);
        if (previousPlayer == player) {
            if (selectedSlot == previousSlot) playWhenReady(settings, previousMainHand, mainHand);
            playWhenReady(settings, previousOffHand, offHand);
        }
        previousPlayer = player;
        previousSlot = selectedSlot;
        previousMainHand = mainHand;
        previousOffHand = offHand;
    }

    private static void playWhenReady(AttackIndicatorSettings settings, Reading previous, Reading current) {
        if (previous == null || current == null || !previous.sample.active || !current.soundEligible
            || !current.sameSource(previous) || ready(previous.sample) || !ready(current.sample)) return;
        boolean weaponSound = current.sample.vanillaAttack || current.channel == Channel.TRIDENT || current.channel == Channel.SPEAR;
        settings.playSound(weaponSound ? settings.vanillaSound : settings.customSound);
    }

    private static boolean ready(Sample sample) {
        return sample.progress >= 1.0F || sample.showReadyMark;
    }

    private static boolean canRead(MinecraftClient client, ClientPlayerEntity player) {
        return player != null && client.world != null && !player.isSpectator() && AttackIndicatorSettings.isEnabled();
    }

    private static Reading read(MinecraftClient client, float tickDelta) {
        ClientPlayerEntity player = client.player;
        if (!canRead(client, player)) return null;
        AttackIndicatorSettings settings = AttackIndicatorSettings.get();

        if (settings.channels.contains(Channel.SLEEP) && player.isSleeping()) {
            return custom(Channel.SLEEP, null, SLEEP_ICON, player.getSleepTimer() / (float) PlayerEntity.SLEEP_DURATION,
                true, false, false);
        }
        if (settings.channels.contains(Channel.BLOCK_BREAKING) && client.interactionManager != null
            && client.interactionManager.isBreakingBlock() && client.crosshairTarget instanceof BlockHitResult hit
            && hit.getType() == HitResult.Type.BLOCK) {
            ItemStack blockIcon = client.world.getBlockState(hit.getBlockPos()).getBlock().asItem().getDefaultStack();
            float progress = ((BlockBreakingProgressAccessor) client.interactionManager).asia$getBlockBreakingProgress();
            return custom(Channel.BLOCK_BREAKING, null, blockIcon, progress, true, false, false);
        }

        Reading mainHand = readHand(client, player, settings, Hand.MAIN_HAND, tickDelta);
        if (mainHand != null && mainHand.sample.active && mainHand.channel != Channel.STORAGE) return mainHand;
        Reading offHand = readHand(client, player, settings, Hand.OFF_HAND, tickDelta);
        if (offHand != null && offHand.sample.active && offHand.channel != Channel.STORAGE) return offHand;
        if (mainHand != null && mainHand.sample.targetReady) return mainHand;
        if (mainHand == null) return offHand;
        if (mainHand.sample.active || offHand == null || !offHand.sample.active) return mainHand;
        return offHand;
    }

    private static Reading readHand(MinecraftClient client, ClientPlayerEntity player, AttackIndicatorSettings settings,
                                    Hand hand, float tickDelta) {
        ItemStack stack = player.getStackInHand(hand);
        Item item = stack.getItem();
        boolean using = player.isUsingItem() && player.getActiveHand() == hand;
        float usedTicks = using ? player.getItemUseTime(tickDelta) : 0.0F;
        KineticWeaponComponent kinetic = stack.get(DataComponentTypes.KINETIC_WEAPON);

        if (settings.channels.contains(Channel.BOW)) {
            if (item instanceof BowItem) {
                return custom(Channel.BOW, hand, stack, usedTicks / 20.0F, using, using && usedTicks >= 20, true);
            }
            if (item instanceof CrossbowItem) {
                boolean charged = CrossbowItem.isCharged(stack);
                float progress = charged ? 1.0F : usedTicks / (CrossbowItem.getPullTime(stack, player) + 3.0F);
                return custom(Channel.BOW, hand, stack, progress, using || charged, charged, true);
            }
        }
        if (settings.channels.contains(Channel.TRIDENT) && stack.isOf(Items.TRIDENT) && using) {
            return custom(Channel.TRIDENT, hand, stack, usedTicks / 10.0F, true, usedTicks >= 10, true);
        }
        if (settings.channels.contains(Channel.SPEAR) && kinetic != null && using) {
            return readSpear(kinetic, stack, hand, usedTicks);
        }

        Channel cooldown = itemCooldownChannel(stack);
        if (cooldown != null && settings.channels.contains(cooldown)) {
            float remaining = player.getItemCooldownManager().getCooldownProgress(stack, tickDelta);
            if (remaining > 0 || !using || cooldown != Channel.CHORUS_FRUIT
                || !settings.channels.contains(Channel.CONSUMABLE)) {
                return custom(cooldown, hand, stack, 1.0F - remaining, remaining > 0, false, true);
            }
        }
        if (settings.channels.contains(Channel.CONSUMABLE)
            && (stack.getUseAction() == UseAction.EAT || stack.getUseAction() == UseAction.DRINK)) {
            float remaining = 1.0F - usedTicks / Math.max(1, stack.getMaxUseTime(player));
            return custom(Channel.CONSUMABLE, hand, stack, remaining, using, false, false);
        }
        if (settings.channels.contains(Channel.STORAGE)) {
            Reading storage = readStorage(stack, hand);
            if (storage != null) return storage;
        }
        if (hand != Hand.MAIN_HAND) return null;

        Channel melee = meleeChannel(stack);
        if (!settings.channels.contains(melee)) return null;
        float progress = player.getAttackCooldownProgress(tickDelta);
        boolean targetReady = progress >= 1.0F && player.getAttackCooldownProgressPerTick() > 5.0F
            && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target
            && target.isAlive() && isInAttackRange(player, hit);
        ItemStack icon = melee == Channel.NON_WEAPONS ? ItemStack.EMPTY : stack;
        return new Reading(melee, hand, new Sample(progress, targetReady, icon, true, progress < 1.0F, false),
            melee != Channel.NON_WEAPONS);
    }

    private static boolean isInAttackRange(ClientPlayerEntity player, EntityHitResult hit) {
        AttackRangeComponent range = player.getActiveOrMainHandStack().get(DataComponentTypes.ATTACK_RANGE);
        return range == null || range.isWithinRange(player, hit.getPos());
    }

    private static Reading readSpear(KineticWeaponComponent kinetic, ItemStack stack, Hand hand, float usedTicks) {
        int charge = kinetic.delayTicks();
        int damageWindow = kinetic.damageConditions().map(KineticWeaponComponent.Condition::maxDurationTicks)
            .orElse(kinetic.getUseTicks() - charge);
        int readyWindow = kinetic.dismountConditions().map(KineticWeaponComponent.Condition::maxDurationTicks).orElse(0);
        boolean ready = usedTicks >= charge && usedTicks <= charge + readyWindow;
        float progress = usedTicks < charge
            ? usedTicks / Math.max(1, charge)
            : 1.0F - (usedTicks - charge) / Math.max(1, damageWindow);
        return custom(Channel.SPEAR, hand, stack, progress, true, ready, true);
    }

    private static Reading readStorage(ItemStack stack, Hand hand) {
        BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
        if (bundle != null) {
            return custom(Channel.STORAGE, hand, stack, bundle.getOccupancy().floatValue(), true, false, false);
        }
        ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
        if (container == null) return null;
        float filled = (float) container.streamNonEmpty()
            .mapToDouble(content -> content.getCount() / (double) Math.max(1, content.getMaxCount())).sum();
        return custom(Channel.STORAGE, hand, stack, filled / 27.0F, true, false, false);
    }

    private static Reading custom(Channel channel, Hand hand, ItemStack icon, float progress, boolean active,
                                  boolean ready, boolean soundEligible) {
        return new Reading(channel, hand, new Sample(Math.clamp(progress, 0.0F, 1.0F), false, icon, false, active, ready),
            soundEligible);
    }

    private static Channel itemCooldownChannel(ItemStack stack) {
        if (stack.isOf(Items.ENDER_PEARL)) return Channel.ENDER_PEARL;
        if (stack.isOf(Items.CHORUS_FRUIT)) return Channel.CHORUS_FRUIT;
        if (stack.isOf(Items.SHIELD)) return Channel.SHIELD;
        if (stack.isOf(Items.WIND_CHARGE)) return Channel.WIND_CHARGE;
        return null;
    }

    private static Channel meleeChannel(ItemStack stack) {
        if (stack.isIn(ItemTags.SWORDS)) return Channel.SWORDS;
        if (stack.isIn(ItemTags.AXES)) return Channel.AXES;
        if (stack.isIn(ItemTags.PICKAXES)) return Channel.PICKAXES;
        if (stack.isIn(ItemTags.SHOVELS)) return Channel.SHOVELS;
        if (stack.isOf(Items.TRIDENT)) return Channel.TRIDENT;
        if (stack.isIn(ItemTags.SPEARS)) return Channel.SPEAR;
        return Channel.NON_WEAPONS;
    }
}
