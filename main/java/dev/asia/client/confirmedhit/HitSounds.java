package dev.asia.client.confirmedhit;

// Damage and sound correlation adapted from BetterHitreg (Apache-2.0).

import dev.asia.client.confirmedhit.ConfirmedHit.Attack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Iterator;

public final class HitSounds {
    private static final double FIGHT_SOUND_RADIUS = 5.5;
    private static final long SOUND_RECENCY_MS = 50;
    private static final ArrayDeque<HeldSound> heldSounds = new ArrayDeque<>();
    private static long lastReceivedDamage = -1;

    private HitSounds() {
    }

    static void playPredicted(ClientWorld world, Vec3d position, SoundEvent sound) {
        world.playSoundClient(position.x, position.y, position.z, sound, SoundCategory.PLAYERS, 1, 1, false);
    }

    public static void playServerSound(ClientWorld world, SoundEvent event, Entity attached, Vec3d position,
                                       long time, Runnable vanilla) {
        if (ConfirmedHit.active(world)) {
            String name = event.id().getPath();
            boolean attackSound = name.startsWith("entity.player.attack.");
            if (attackSound || name.contains("hurt")) {
                Sound sound = new Sound(name, attackSound, attached, position, time);
                if (sound.name.endsWith(".nodamage")) {
                    Attack swing = ConfirmedHit.lastSwing();
                    if (swing != null && swing.replaced && sound.canBelongTo(swing, ConfirmedHit.GHOST_WINDOW_MS)) return;
                } else {
                    for (Attack attack : ConfirmedHit.recentAttacks()) {
                        if (!sound.canBelongTo(attack, ConfirmedHit.FEEDBACK_WINDOW_MS + SOUND_RECENCY_MS)) continue;
                        if (!attack.replaced) break;
                        if (attack.damageAt >= 0 && Math.abs(time - attack.damageAt) <= SOUND_RECENCY_MS) {
                            if (sound.belongsTo(attack) && !sound.isUnpredictedCrit(attack)) return;
                            break;
                        }
                        if (attack.damageAt < 0 && time - attack.time <= ConfirmedHit.GHOST_WINDOW_MS) {
                            heldSounds.addLast(new HeldSound(sound, attack, vanilla));
                            return;
                        }
                    }
                }
            }
        }
        vanilla.run();
    }

    static void receivedDamage(long time) {
        lastReceivedDamage = time;
    }

    static void confirm(Attack attack) {
        Iterator<HeldSound> iterator = heldSounds.iterator();
        while (iterator.hasNext()) {
            HeldSound held = iterator.next();
            if (held.attack != attack) continue;
            iterator.remove();
            if (Math.abs(held.sound.time - attack.damageAt) > ConfirmedHit.SOUND_HOLD_MS
                || !held.sound.belongsTo(attack) || held.sound.isUnpredictedCrit(attack)) held.play.run();
        }
    }

    static void tick(long now) {
        while (!heldSounds.isEmpty() && now - heldSounds.peekFirst().sound.time > ConfirmedHit.SOUND_HOLD_MS) {
            heldSounds.removeFirst().play.run();
        }
    }

    static void reset(boolean replay) {
        if (replay) heldSounds.forEach(sound -> sound.play.run());
        heldSounds.clear();
        lastReceivedDamage = -1;
    }

    private record HeldSound(Sound sound, Attack attack, Runnable play) {
    }

    private record Sound(String name, boolean attackSound, Entity attached, Vec3d position, long time) {
        boolean canBelongTo(Attack attack, long window) {
            if (time < attack.time || time - attack.time > window) return false;
            if (attached != null) return attached == expectedSource(attack);
            double attackerDistance = attackerDistance(attack);
            double targetDistance = targetDistance(attack);
            if (attackSound) return attackerDistance <= FIGHT_SOUND_RADIUS && attackerDistance <= targetDistance + 1;
            return targetDistance <= FIGHT_SOUND_RADIUS && targetDistance <= attackerDistance + 1;
        }

        boolean belongsTo(Attack attack) {
            if (attached != null) return attached == expectedSource(attack);
            double attackerDistance = attackerDistance(attack);
            double targetDistance = targetDistance(attack);
            double sourceDistance = attackSound ? attackerDistance : targetDistance;
            double otherDistance = attackSound ? targetDistance : attackerDistance;
            return sourceDistance + 1 < otherDistance || lastReceivedDamage < 0
                || Math.abs(time - attack.damageAt) <= Math.abs(time - lastReceivedDamage);
        }

        boolean isUnpredictedCrit(Attack attack) {
            return name.equals("entity.player.attack.crit") && attack.type != HitType.CRITICAL;
        }

        private Entity expectedSource(Attack attack) {
            return attackSound ? ConfirmedHit.player() : attack.target;
        }

        private double attackerDistance(Attack attack) {
            return Math.min(position.distanceTo(attack.position), position.distanceTo(ConfirmedHit.player().getEntityPos()));
        }

        private double targetDistance(Attack attack) {
            return Math.min(position.distanceTo(attack.target.getEntityPos()),
                position.distanceTo(attack.target.getTrackedPosition().getPos()));
        }
    }
}
