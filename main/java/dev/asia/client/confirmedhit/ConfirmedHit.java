package dev.asia.client.confirmedhit;

// Hit timing and feedback adapted from BetterHitreg (Apache-2.0).

import dev.asia.client.AsiaClient;
import dev.asia.client.mixin.confirmedhit.HurtSoundAccessor;
import dev.asia.client.mixin.confirmedhit.LocalSprintAccessor;
import dev.asia.client.module.ClientModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Util;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class ConfirmedHit {
    public static final String MODULE_ID = "confirmed_hit";
    public static final String ENABLE_HITREG = "Enable Hitreg";
    public static final String HITREG_DELAY = "Hitreg Delay (ms)";

    static final long GHOST_WINDOW_MS = 500;
    static final long FEEDBACK_WINDOW_MS = 1_000;
    static final long SOUND_HOLD_MS = 150;

    private static final ArrayDeque<Attack> attacks = new ArrayDeque<>();
    private static ClientPlayerEntity player;
    private static ClientWorld world;
    private static Attack lastAttack;
    private static Attack lastSwing;
    private static Entity localParticleTarget;
    private static volatile boolean trackingPackets;
    private static boolean wasGhosted;
    private static boolean sentSprinting;
    private static boolean serverSprinting;
    private static int ticksSinceBlockInteraction;
    private static LivingEntity feedbackTarget;
    private static DamageSource feedbackSource;
    private static long feedbackSession;

    private ConfirmedHit() {
    }

    public static boolean enabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    private static ClientModule module() {
        AsiaClient client = AsiaClient.get();
        return client == null ? null : client.modules().get(MODULE_ID);
    }

    private static boolean hitregEnabled() {
        ClientModule module = module();
        return module != null && module.enabled() && module.setting(ENABLE_HITREG, true);
    }

    public static boolean tracksPackets() {
        return trackingPackets;
    }

    public static void tick(MinecraftClient client) {
        boolean sameWorld = world != null && world == client.world && player == client.player;
        if (!enabled() || client.world == null || client.player == null) {
            if (world != null) reset(sameWorld);
            return;
        }
        if (!sameWorld) {
            reset(false);
            player = client.player;
            world = client.world;
            trackingPackets = true;
        }

        long now = Util.getMeasuringTimeMs();
        updateGhostState(now);
        HitSounds.tick(now);
        updateSprint();

        boolean holdingBlock = player.getMainHandStack().getItem() instanceof BlockItem
            || player.getOffHandStack().getItem() instanceof BlockItem;
        boolean usingBlock = client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.BLOCK
            && (client.options.attackKey.isPressed() || client.options.useKey.isPressed() && holdingBlock);
        ticksSinceBlockInteraction = usingBlock ? 0 : Math.min(ticksSinceBlockInteraction + 1, 11);
    }

    public static void attack(PlayerEntity attacker, Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule module = module();
        localParticleTarget = null;
        if (module == null || !module.enabled() || attacker != client.player || client.world == null
            || !attacker.isAlive() || attacker.isSpectator()
            || !(entity instanceof LivingEntity target) || target instanceof ArmorStandEntity
            || !target.isAlive() || target.isSpectator()) {
            lastSwing = null;
            return;
        }

        if (player != attacker || world != client.world) {
            reset(false);
            player = client.player;
            world = client.world;
            trackingPackets = true;
        }
        updateSprint();

        long now = Util.getMeasuringTimeMs();
        updateGhostState(now);
        long sinceLastAttack = lastAttack == null ? Long.MAX_VALUE : now - lastAttack.time;
        Vec3d position = player.getEntityPos();
        boolean tooEarly = sinceLastAttack < 475;
        boolean charged = player.getAttackCooldownProgress(0.5F) > 0.9F;
        HitType type = classify(client, tooEarly, charged);
        boolean replace = hitregEnabled()
            && lastAttack != null && lastAttack.target == target && !wasGhosted
            && position.squaredDistanceTo(lastAttack.position) < 2_500
            && !(target.timeUntilRegen > 10 && sinceLastAttack >= 1_000)
            && player.squaredDistanceTo(target) <= 900 && !target.isBlocking();
        if (tooEarly) replace = replace && lastAttack.replaced;

        boolean sharpness = player.getMainHandStack().getEnchantments().getEnchantments().stream()
            .anyMatch(enchantment -> enchantment.matchesKey(Enchantments.SHARPNESS));
        Attack swing = new Attack(target, position, now, type, replace, sharpness);
        lastSwing = swing;
        if (!tooEarly) {
            attacks.addLast(swing);
            lastAttack = swing;
            if (charged || player.getMainHandStack().getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(Enchantments.KNOCKBACK))) {
                serverSprinting = false;
            }
        }

        if (replace) {
            localParticleTarget = target;
            scheduleFeedback(client, swing, tooEarly, (long) module.number(HITREG_DELAY, 0));
        }
    }

    private static void scheduleFeedback(MinecraftClient client, Attack attack, boolean tooEarly, long delay) {
        if (delay == 0) {
            playFeedback(client, attack, tooEarly);
            return;
        }

        long session = feedbackSession;
        CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS, client).execute(() -> {
            if (session == feedbackSession && client.world == world && client.player == player && hitregEnabled()) {
                playFeedback(client, attack, tooEarly);
            }
        });
    }

    private static void updateSprint() {
        boolean sent = ((LocalSprintAccessor) player).asia$getLastSprinting();
        if (sent != sentSprinting) serverSprinting = sent;
        sentSprinting = sent;
    }

    private static HitType classify(MinecraftClient client, boolean tooEarly, boolean charged) {
        if (tooEarly) return HitType.WEAK;
        if (!charged) return HitType.PARTIAL;
        if (ticksSinceBlockInteraction <= 10) return HitType.STRONG;
        if (serverSprinting) return HitType.KNOCKBACK;
        if (player.fallDistance > 0 && !player.isOnGround() && !player.isClimbing() && !player.isTouchingWater()
            && !player.hasVehicle() && !player.hasBlindnessEffect()) return HitType.CRITICAL;
        double sweepSpeed = player.getMovementSpeed() * 2.5;
        if (player.isOnGround() && player.getMainHandStack().isIn(ItemTags.SWORDS) && !client.options.forwardKey.isPressed()
            && player.getMovement().horizontalLengthSquared() < sweepSpeed * sweepSpeed) return HitType.SWEEP;
        return HitType.STRONG;
    }

    private static void playFeedback(MinecraftClient client, Attack attack, boolean tooEarly) {
        LivingEntity target = attack.target;
        Vec3d position = target.getLerpedPos(client.getRenderTickCounter().getTickProgress(true));
        if (!tooEarly) {
            target.limbAnimator.setSpeed(1.5F);
            target.maxHurtTime = 10;
            target.hurtTime = 10;
        }
        for (SoundEvent sound : attack.type.sounds) HitSounds.playPredicted(world, position, sound);
        if (!tooEarly) {
            SoundEvent hurtSound = ((HurtSoundAccessor) target).asia$getHurtSound(target.getDamageSources().generic());
            if (hurtSound != null) HitSounds.playPredicted(world, position, hurtSound);
        }
        if (attack.type == HitType.CRITICAL) playParticles(ParticleTypes.CRIT, target, position);
        if (attack.sharpness) playParticles(ParticleTypes.ENCHANTED_HIT, target, position);
    }

    private static void playParticles(SimpleParticleType particle, LivingEntity target, Vec3d position) {
        for (int index = 0; index < 20; index++) {
            Vec3d offset = new Vec3d(Math.random() - 0.5, Math.random() - 0.5, Math.random() - 0.5);
            Vec3d velocity = offset.normalize().multiply(0.5);
            world.addParticleClient(particle, position.x + offset.x, position.y + target.getHeight() / 2 + offset.y,
                position.z + offset.z, velocity.x, velocity.y, velocity.z);
        }
    }

    public static void damage(Entity entity, DamageSource source, long now, Runnable vanilla) {
        if (!(entity instanceof LivingEntity target) || !active(target.getEntityWorld())) {
            vanilla.run();
            return;
        }
        if (target == player) HitSounds.receivedDamage(now);

        boolean ownAttack = source.getAttacker() == player && source.isIn(DamageTypeTags.IS_PLAYER_ATTACK)
            && (source.getSource() == player || source.getSource() == null);
        Attack attack = ownAttack || source.getAttacker() == null ? findDamageMatch(target, now, ownAttack) : null;
        if (attack != null) attack.damageAt = now;
        if (attack == null || !attack.replaced || !ownAttack) {
            vanilla.run();
            return;
        }

        HitSounds.confirm(attack);
        LivingEntity previousTarget = feedbackTarget;
        DamageSource previousSource = feedbackSource;
        feedbackTarget = target;
        feedbackSource = source;
        try {
            vanilla.run();
        } finally {
            feedbackTarget = previousTarget;
            feedbackSource = previousSource;
        }
    }

    private static Attack findDamageMatch(LivingEntity target, long now, boolean ownAttack) {
        Attack late = null;
        for (Attack attack : attacks) {
            if (attack.target != target || attack.damageAt >= 0 || now < attack.time) continue;
            long elapsed = now - attack.time;
            if (elapsed <= GHOST_WINDOW_MS) return attack;
            if (ownAttack && attack.replaced && elapsed <= FEEDBACK_WINDOW_MS) late = attack;
        }
        return late;
    }

    public static boolean replacesDamageFeedback(LivingEntity target) {
        return target == feedbackTarget;
    }

    public static boolean replacesDamageFeedback(LivingEntity target, DamageSource source) {
        return replacesDamageFeedback(target) && source == feedbackSource;
    }

    public static boolean replacesLocalParticles(Entity target) {
        return localParticleTarget == target;
    }

    public static void finishAttack() {
        localParticleTarget = null;
    }

    public static boolean replacesServerParticles(Entity target, boolean critical) {
        if (!active(target.getEntityWorld())) return false;
        Attack attack = lastAttack;
        return attack != null && attack.target == target && attack.replaced
            && Util.getMeasuringTimeMs() - attack.time <= FEEDBACK_WINDOW_MS
            && (critical ? attack.type == HitType.CRITICAL : attack.sharpness);
    }

    static boolean active(net.minecraft.world.World currentWorld) {
        return world != null && world == currentWorld && enabled();
    }

    static ClientPlayerEntity player() {
        return player;
    }

    static Attack lastSwing() {
        return lastSwing;
    }

    static Iterable<Attack> recentAttacks() {
        return attacks::descendingIterator;
    }

    private static void updateGhostState(long now) {
        for (Attack attack : attacks) {
            if (now - attack.time < GHOST_WINDOW_MS) break;
            if (!attack.ghostChecked) {
                wasGhosted = attack.damageAt < 0 || attack.damageAt - attack.time > GHOST_WINDOW_MS;
                attack.ghostChecked = true;
            }
        }
        while (!attacks.isEmpty() && now - attacks.peekFirst().time > FEEDBACK_WINDOW_MS + SOUND_HOLD_MS) {
            attacks.removeFirst();
        }
    }

    private static void reset(boolean replaySounds) {
        feedbackSession++;
        trackingPackets = false;
        HitSounds.reset(replaySounds);
        attacks.clear();
        lastAttack = null;
        lastSwing = null;
        localParticleTarget = null;
        player = null;
        world = null;
        wasGhosted = false;
        serverSprinting = false;
        sentSprinting = false;
        ticksSinceBlockInteraction = 11;
    }

    static final class Attack {
        final LivingEntity target;
        final Vec3d position;
        final long time;
        final HitType type;
        final boolean replaced;
        final boolean sharpness;
        long damageAt = -1;
        private boolean ghostChecked;

        Attack(LivingEntity target, Vec3d position, long time, HitType type, boolean replaced, boolean sharpness) {
            this.target = target;
            this.position = position;
            this.time = time;
            this.type = type;
            this.replaced = replaced;
            this.sharpness = sharpness;
        }
    }
}
