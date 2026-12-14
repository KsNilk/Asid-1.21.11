package dev.asia.client.confirmedhit;

// Default hit sound combinations adapted from BetterHitreg (Apache-2.0).

import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.List;

enum HitType {
    WEAK(SoundEvents.ENTITY_PLAYER_ATTACK_WEAK),
    KNOCKBACK(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG),
    CRITICAL(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT),
    SWEEP(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP),
    STRONG(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG),
    PARTIAL();

    final List<SoundEvent> sounds;

    HitType(SoundEvent... sounds) {
        this.sounds = List.of(sounds);
    }
}
