package dev.asia.client.particlechanger;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class ParticleChanger {
    public static final String MODULE_ID = "particle_changer";
    private static final String ALWAYS_ENCHANT = "Always Enchant Strikes";
    private static final String HIDE_FIRST_PERSON = "Hide First Person Particles";
    private static final String HIDE_BLOCK_BREAK = "Hide Block Break Particles";
    private static final String HIDE_ALL = "Hide All Particles";
    private static final String OVERLAY = "Overlay";
    private static final String RECOLOR = "Recolor";
    private static final Map<ParticleType<?>, ParticleSettings> particleSettings = new HashMap<>();
    private static final BloodSettings blood = new BloodSettings();
    private static HitPosition lastHit;

    private ParticleChanger() {
    }

    public static ClientModule createModule() {
        ClientModule module = new ClientModule(MODULE_ID, "Particle Changer",
            "Customize particle appearance and behavior", ModuleCategory.VISUALS, false);
        particleSettings.clear();
        addGroup(module, ParticleTypes.CRIT, "Critical Hit", "Adjust the sparks from critical hits.");
        addGroup(module, ParticleTypes.ENCHANTED_HIT, "Enchanted Hit", "Adjust the sparks from Sharpness and other bonus enchantment damage.");
        module.setting(ALWAYS_ENCHANT, "Show Sharpness sparks on ordinary attacks, even with an unenchanted weapon.", false);
        module.group("Blood", "Show red fragments when entities take damage.",
            blood.particles.options(blood.players, blood.entities, blood.self));
        addGroup(module, ParticleTypes.EXPLOSION, "Large Explosion", "Adjust the cloud from explosions such as TNT and end crystals.");
        module.setting(HIDE_FIRST_PERSON, "Hide your own status effect and blood particles in first person.", false)
            .setting(HIDE_BLOCK_BREAK, "Hide dust from mining and breaking blocks", false)
            .setting(HIDE_ALL, "Hide all particles", false);
        return module;
    }

    private static void addGroup(ClientModule module, ParticleType<?> type, String name, String description) {
        ParticleSettings settings = new ParticleSettings();
        particleSettings.put(type, settings);
        module.group(name, description, settings.options());
    }

    public static ClientModule activeModule() {
        AsiaClient client = AsiaClient.get();
        ClientModule module = client == null ? null : client.modules().get(MODULE_ID);
        return module != null && module.enabled() ? module : null;
    }

    private static boolean option(String name) {
        ClientModule module = activeModule();
        return module != null && module.setting(name, false);
    }

    public static boolean hidesAll(ClientModule module) {
        return module.setting(HIDE_ALL, false);
    }

    public static boolean hidesAll() {
        return option(HIDE_ALL);
    }

    public static boolean hidesBlockBreak() {
        return option(HIDE_BLOCK_BREAK);
    }

    public static boolean hidesFirstPersonEffects(LivingEntity entity) {
        if (!option(HIDE_FIRST_PERSON)) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        return client.getCameraEntity() == entity && client.options.getPerspective().isFirstPerson();
    }

    public static ParticleSettings settings(ParticleType<?> type) {
        ParticleSettings settings = particleSettings.get(type);
        return settings != null && settings.enabled.enabled() ? settings : null;
    }

    public static void attack(PlayerEntity player, Entity target) {
        ClientModule module = activeModule();
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (module == null || hidesAll(module) || player == null || client.player != player || world == null || player.isSpectator()
            || !(target instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()) return;

        lastHit = client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == target
            ? new HitPosition(new WeakReference<>(living), hit.getPos(), world.getTime()) : null;
        if (module.setting(ALWAYS_ENCHANT, false)) client.particleManager.addEmitter(target, ParticleTypes.ENCHANTED_HIT);
    }

    public static void damaged(LivingEntity entity) {
        ClientModule module = activeModule();
        if (module == null || hidesAll(module) || !blood.particles.enabled.enabled()
            || !(entity.getEntityWorld() instanceof ClientWorld world) || !entity.isAlive() || entity.isInvisible()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientSetting visibility = entity == client.player ? blood.self : entity instanceof PlayerEntity ? blood.players : blood.entities;
        if (!visibility.enabled() || hidesFirstPersonEffects(entity)) return;

        Vec3d position = entity.getEntityPos().add(0, entity.getHeight() / 2.0, 0);
        if (lastHit != null && lastHit.entity().get() == entity) {
            if (world.getTime() - lastHit.tick() <= 5) position = lastHit.position();
            lastHit = null;
        }
        if (blood.particles.hidden()) return;
        BlockState state = (blood.particles.replacesColor() ? Blocks.SMOOTH_STONE : Blocks.REDSTONE_BLOCK).getDefaultState();

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int index = 0; index < 27; index++) {
            int count = blood.particles.count(random);
            for (int copy = 0; copy < count; copy++) {
                Particle particle = new BlockDustParticle(world, position.x, position.y, position.z,
                    random.nextDouble(-1, 1), random.nextDouble(-1, 1), random.nextDouble(-1, 1), state);
                client.particleManager.addParticle(blood.particles.apply(particle));
            }
        }
    }

    private record HitPosition(WeakReference<LivingEntity> entity, Vec3d position, long tick) {
    }

    public static final class ParticleSettings {
        private final ClientSetting enabled = new ClientSetting("Enabled", "Enable customization for this particle", false);
        private final ClientSetting scale = ClientSetting.number("Scale", "Particle size", 1.0, 0.25, 2.0, 0.05);
        private final ClientSetting multiplier = ClientSetting.number("Particle Multiplier", "Number of particles", 1.0, 0.25, 10.0, 0.05);
        private final ClientSetting hidden = new ClientSetting("Hide Particle", "Hide this particle", false);
        private final ClientSetting overlay = new ClientSetting("Overlay Color", "Use a custom particle color", false);
        private final ClientSetting color = ClientSetting.color("Particle Color", "Custom particle color", 0xFFFFFFFF);
        private final ClientSetting colorMode = ClientSetting.enumValue("Color Mode", "Multiply or replace the original color",
            OVERLAY, OVERLAY, RECOLOR);

        private ClientSetting[] options(ClientSetting... extraSettings) {
            var options = new ArrayList<ClientSetting>();
            options.add(enabled);
            options.add(hidden);
            options.addAll(List.of(extraSettings));
            options.addAll(List.of(multiplier, scale, overlay, color, colorMode));
            return options.toArray(ClientSetting[]::new);
        }

        private boolean replacesColor() {
            return overlay.enabled() && RECOLOR.equals(colorMode.option());
        }

        public int count(ThreadLocalRandom random) {
            double value = multiplier.number();
            int whole = (int) value;
            return value > whole && random.nextDouble() < value - whole ? whole + 1 : whole;
        }

        public boolean hidden() {
            return hidden.enabled();
        }

        public Particle apply(Particle particle) {
            if (particle == null) return null;
            float size = (float) scale.number();
            if (size != 1.0F) particle.scale(size);
            if (overlay.enabled() && particle instanceof ParticleTint tint) {
                tint.asia$setParticleTint(color.color(), RECOLOR.equals(colorMode.option()));
            }
            return particle;
        }
    }

    private static final class BloodSettings {
        private final ParticleSettings particles = new ParticleSettings();
        private final ClientSetting players = new ClientSetting("Player Blood Particles", "Show blood from other players", true);
        private final ClientSetting entities = new ClientSetting("Entity Blood Particles", "Show blood from other living entities", true);
        private final ClientSetting self = new ClientSetting("Self Blood Particles", "Show blood when you are hurt", true);
    }
}
