package net.revilodev.aura.abilities.logic;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilitySpecialization;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.abilities.event.AbilityUseEvent;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.effect.CodexMobEffects;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillsAttachments;
import net.revilodev.aura.stats.CodexStats;
import net.revilodev.aura.entity.projectile.BurstCubeProjectile;
import net.revilodev.aura.particle.FireAuraEffectConfig;
import net.revilodev.aura.particle.FireAuraEffectSettings;
import net.revilodev.aura.particle.ModParticles;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class AbilityLogic {
    private static final Map<UUID, UUID> BLOOD_DRAIN_TARGETS = new HashMap<>();
    private static final Map<UUID, BloodfireCleanseState> BLOODFIRE_CLEANSES = new HashMap<>();
    private static final Map<UUID, ShockwaveState> FORCE_SHOCKWAVES = new HashMap<>();
    private static final Map<UUID, LungeState> WIND_LUNGES = new HashMap<>();
    private static final Map<UUID, FireAuraCookState> FIRE_AURA_COOK_TICKS = new HashMap<>();
    private static final ThreadLocal<AbilityElement> DAMAGE_ELEMENT = new ThreadLocal<>();
    private static final ThreadLocal<ServerPlayer> DAMAGE_ATTACKER = new ThreadLocal<>();

    private AbilityLogic() {}

    public static boolean tryActivate(ServerPlayer player, AbilityId id) {
        if (player == null || id == null || !id.isSpecialization()) return false;
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        PlayerSkills skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        int effectiveRank = effectiveRank(player, abilities, id);
        int effectiveCoreRank = effectiveCoreRank(player, abilities, id);
        if (!AbilityConfig.enabled(id) || AbilityConfig.affinityLocked(abilities, id) || effectiveCoreRank <= 0) return false;
        if (id == AbilityId.FORCE_AEGIS && abilities.activeTicks(id) > 0) {
            abilities.setActiveTicks(id, 0);
            if (!player.isCreative()) {
                abilities.setCooldown(id, AbilityScaling.cooldownTicks(id, effectiveCoreRank, skills, player));
            }
            player.removeEffect(MobEffects.SLOWNESS);
            return true;
        }
        if ((!player.isCreative() && abilities.cooldownTicks(id) > 0)
                || (id == AbilityId.WIND_LEAP && abilities.activeTicks(id) > 0)) return false;
        int xpCost = AbilityConfig.abilityXpCost(effectiveRank);

        double abilityPower = CodexAttributes.abilityPower(player, id);
        AbilityUseEvent.Pre preEvent = new AbilityUseEvent.Pre(player, id, effectiveRank, skills, abilityPower);
        if (NeoForge.EVENT_BUS.post(preEvent).isCanceled()) return false;

        int coreRank = Math.max(1, effectiveCoreRank);
        boolean finalForm = isFinalForm(abilities, id);
        int soulCost = AbilityScaling.soulCost(id, coreRank, preEvent.getAbilityPower());
        if (!player.isCreative() && AbilityConfig.soulbarEnabled() && abilities.souls() < soulCost) return false;
        if (!player.isCreative() && !AbilityConfig.soulbarEnabled() && AbilityConfig.abilityXpConsumptionEnabled()
                && availableExperience(player) < xpCost) return false;
        if (!execute(player, id, coreRank, preEvent.getAbilityPower(), finalForm)) return false;
        if (!player.isCreative() && AbilityConfig.soulbarEnabled()) abilities.consumeSouls(soulCost);
        else if (!player.isCreative() && AbilityConfig.abilityXpConsumptionEnabled()) player.giveExperiencePoints(-xpCost);
        if (player.isCreative()) abilities.setCooldown(id, 0);
        else if (id != AbilityId.FORCE_AEGIS && id != AbilityId.WIND_LEAP) abilities.setCooldown(id, AbilityScaling.cooldownTicks(id, coreRank, skills, player));
        if (player.gameMode.isSurvival() && AbilityConfig.switchCooldownsEnabled()) {
            abilities.setSwitchCooldownTicks(id.core(), AbilityConfig.survivalSwitchCooldownTicks());
        }
        abilities.markUsed(id);
        player.awardStat(CodexStats.ABILITIES_USED);
        player.awardStat(CodexStats.abilityUse(id));
        NeoForge.EVENT_BUS.post(new AbilityUseEvent.Post(player, id, effectiveRank, skills, preEvent.getAbilityPower()));
        return true;
    }

    private static int availableExperience(ServerPlayer player) {
        int level = player.experienceLevel;
        int levelExperience = level <= 16
                ? level * level + 6 * level
                : level <= 31
                        ? (int) (2.5D * level * level - 40.5D * level + 360.0D)
                        : (int) (4.5D * level * level - 162.5D * level + 2220.0D);
        return levelExperience + (int) (player.experienceProgress * player.getXpNeededForNextLevel());
    }

    public static int effectiveRank(ServerPlayer player, PlayerAbilities abilities, AbilityId id) {
        if (abilities == null || id == null) return 0;
        return Math.max(0, abilities.rank(id) + CodexAttributes.abilityBonus(player, id));
    }

    public static int effectiveCoreRank(ServerPlayer player, PlayerAbilities abilities, AbilityId id) {
        if (abilities == null || id == null) return 0;
        AbilityId core = id.core();
        int coreRank = effectiveRank(player, abilities, core);
        if (id.isSpecialization() && effectiveRank(player, abilities, id) > 0) {
            coreRank = Math.max(1, coreRank);
        }
        return coreRank;
    }

    public static boolean isFinalForm(PlayerAbilities abilities, AbilityId id) {
        if (abilities == null || id == null) return false;
        AbilityId core = id.core();
        return AbilityConfig.ultimateAbilitiesEnabled() && abilities.rank(core) >= core.maxRank();
    }

    public static AbilityElement currentDamageElement() {
        return DAMAGE_ELEMENT.get();
    }

    public static ServerPlayer currentDamageAttacker() {
        return DAMAGE_ATTACKER.get();
    }

    private static boolean execute(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        if (id == AbilityId.BLOOD_HEAL) return bloodHeal(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.BLOOD_CLEANSE) return bloodCleanse(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.BLOOD_BURST) return bloodBurst(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.BLOOD_DRAIN) return bloodDrain(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.WIND_DASH) return windDash(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.WIND_LEAP) return windLeap(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.WIND_LUNGE) return windLunge(player, id, coreRank, abilityPower, finalForm);
        if (id == AbilityId.FORCE_SHOCKWAVE) return forceShockwave(player, id, coreRank, abilityPower, finalForm);
        return switch (id.specialization()) {
            case BURST -> burst(player, id, coreRank, abilityPower, finalForm);
            case NOVA -> aura(player, id, coreRank, abilityPower, finalForm);
            case IMPLODE -> implode(player, id, coreRank, abilityPower, finalForm);
            case STORM -> storm(player, id, coreRank, abilityPower, finalForm);
            case PIERCE -> pierce(player, id, coreRank, abilityPower, finalForm);
            case GLACIER -> glacier(player, id, coreRank, abilityPower, finalForm);
            case STRIKE -> strike(player, id, coreRank, abilityPower, finalForm);
            case DRAIN -> bloodDrain(player, id, coreRank, abilityPower, finalForm);
            case ZAP -> zap(player, id, coreRank, abilityPower, finalForm);
            case AEGIS -> aegis(player, id, coreRank, abilityPower, finalForm);
            case RAMPAGE -> rampage(player, id, coreRank, abilityPower, finalForm);
            case SHOCKWAVE -> forceShockwave(player, id, coreRank, abilityPower, finalForm);
            case BASH -> bash(player, id, coreRank, abilityPower);
            default -> false;
        };
    }

    private static boolean bloodHeal(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        player.heal(Math.max(1.0F, AbilityScaling.damage(id, coreRank, abilityPower) * 0.6F));
        if (finalForm) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, true, true));
            for (LivingEntity target : nearby(player, 5.0D)) target.igniteForSeconds(10);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ModParticles.FIRE.get(), player.getX(), player.getY() + 0.9D, player.getZ(), 36, 0.7D, 0.8D, 0.7D, 0.12D);
                level.sendParticles(ModParticles.SOULFIRE.get(), player.getX(), player.getY() + 0.9D, player.getZ(), 20, 0.55D, 0.65D, 0.55D, 0.09D);
            }
        }
        fx(player, ParticleTypes.HEART, SoundEvents.TOTEM_USE);
        return true;
    }

    private static boolean bloodCleanse(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        List<MobEffectInstance> harmful = List.copyOf(player.getActiveEffects()).stream()
                .filter(effect -> !effect.getEffect().value().isBeneficial())
                .toList();
        for (MobEffectInstance effect : harmful) {
            if (!effect.getEffect().value().isBeneficial()) player.removeEffect(effect.getEffect());
        }
        if (finalForm) {
            for (LivingEntity target : nearby(player, 4.0D)) {
                for (MobEffectInstance effect : harmful) target.addEffect(new MobEffectInstance(effect));
            }
            player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, 20);
            BLOODFIRE_CLEANSES.put(player.getUUID(), new BloodfireCleanseState());
        }
        if (player.isOnFire()) player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0, false, true, true));
        player.heal(Math.max(1.0F, AbilityScaling.damage(id, coreRank, abilityPower) * 0.35F));
        fx(player, ParticleTypes.WAX_OFF, SoundEvents.GENERIC_DRINK.value());
        return true;
    }

    private static boolean bloodBurst(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        float cost = Math.min(Math.max(0.0F, player.getHealth() - 1.0F), Math.max(1.0F, AbilityScaling.damage(id, coreRank, abilityPower)));
        if (cost <= 0.0F) return false;

        player.setHealth(player.getHealth() - cost);
        launchBurstProjectiles(player, id, coreRank, cost, abilityPower, finalForm);
        return true;
    }

    private static boolean bloodDrain(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        double range = 10.0D;
        LivingEntity target = firstHitOnRay(player, player.getEyePosition(), player.getLookAngle().normalize(), range, 0.75D);
        if (target == null) {
            fx(player, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.BEACON_ACTIVATE);
            return true;
        }
        if (finalForm) target.igniteForSeconds(10);

        BLOOD_DRAIN_TARGETS.put(player.getUUID(), target.getUUID());
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, Math.max(40, AbilityScaling.durationTicks(id, coreRank, abilityPower)));
        spawnBloodBeam(player, player.getEyePosition(), target.position().add(0.0D, target.getBbHeight() * 0.30D, 0.0D), finalForm);
        fx(player, ModParticles.FIRE_AURA_EMBER_DARK.get(), SoundEvents.BEACON_ACTIVATE);
        return true;
    }

    private static boolean windDash(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        Vec3 look = player.getLookAngle();
        double ap = powerScale(abilityPower);
        double boost = (finalForm ? 1.5D : 1.0D) * AbilityScaling.masteryPowerMultiplier(AbilityElement.WIND, coreRank);
        Vec3 direction = look.normalize();
        double forward = (0.50D + coreRank * 0.08D) * ap * boost;
        double upward = Mth.clamp(0.48D + direction.y * 0.48D, 0.28D, 0.90D) * ap * boost;
        player.setDeltaMovement(direction.x * forward, Math.max(player.getDeltaMovement().y, upward), direction.z * forward);
        player.needsSync = true;
        fx(player, ParticleTypes.CLOUD, SoundEvents.BREEZE_WIND_CHARGE_BURST.value());
        if (finalForm) tempestBlast(player, coreRank, abilityPower);
        return true;
    }

    private static boolean windLeap(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int extraJumps = coreRank >= id.core().maxRank() ? 2 : 1;
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, extraJumps);
        return true;
    }

    public static boolean tryLeapBurst(ServerPlayer player) {
        if (player == null || player.onGround() || player.isInWater() || player.isInLava()) return false;
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        int remaining = abilities.activeTicks(AbilityId.WIND_LEAP);
        if (remaining <= 0) return false;

        int coreRank = Math.max(1, effectiveCoreRank(player, abilities, AbilityId.WIND_LEAP));
        double abilityPower = CodexAttributes.abilityPower(player, AbilityId.WIND_LEAP);
        applyWindLeap(player, coreRank);
        abilities.setActiveTicks(AbilityId.WIND_LEAP, remaining - 1);
        if (remaining == 1 && !player.isCreative()) {
            PlayerSkills skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
            abilities.setCooldown(AbilityId.WIND_LEAP, AbilityScaling.cooldownTicks(AbilityId.WIND_LEAP, coreRank, skills, player));
        }
        return true;
    }

    private static void applyWindLeap(ServerPlayer player, int coreRank) {
        double jumpMultiplier = 1.0D + Math.min(0.50D, Math.max(0, coreRank - 1) * 0.10D);
        double jumpVelocity = (0.42D + player.getJumpBoostPower()) * jumpMultiplier;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, jumpVelocity, motion.z);
        player.needsSync = true;
    }

    private static boolean windLunge(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        LivingEntity target = nearby(player, AbilityScaling.radius(id, coreRank, abilityPower) + 4.0D).stream().filter(e -> inFront(player, e)).findFirst().orElse(null);
        double ap = powerScale(abilityPower);
        Vec3 toward = target == null
                ? player.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize()
                : target.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        double boost = (finalForm ? 1.5D : 1.0D) * AbilityScaling.masteryPowerMultiplier(AbilityElement.WIND, coreRank);
        player.setDeltaMovement(toward.x * 1.12D * ap * boost, Math.max(player.getDeltaMovement().y, 0.26D * ap * boost), toward.z * 1.12D * ap * boost);
        player.needsSync = true;
        if (target != null) {
            hurtWithAbility(player, target, AbilityElement.WIND, player.damageSources().playerAttack(player), AbilityScaling.damage(id, coreRank, abilityPower) * (finalForm ? 1.75F : 1.25F));
        }
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, 20);
        WIND_LUNGES.put(player.getUUID(), new LungeState(coreRank, abilityPower, finalForm));
        fx(player, ParticleTypes.SWEEP_ATTACK, SoundEvents.PLAYER_ATTACK_KNOCKBACK);
        if (finalForm) tempestBlast(player, coreRank, abilityPower);
        return true;
    }

    private static boolean burst(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        if (id == AbilityId.FORCE_BURST) {
            double radius = AbilityScaling.radius(id, coreRank, abilityPower) + 1.5D;
            List<LivingEntity> targets = nearby(player, radius);
            float damage = AbilityScaling.damage(id, coreRank, abilityPower) * (finalForm ? 1.6F : 1.25F);
            double ap = powerScale(abilityPower);
            for (LivingEntity target : targets) {
                hurtWithAbility(player, target, AbilityElement.FORCE, player.damageSources().magic(), damage);
                pushAwayFrom(player, target, (1.05D + coreRank * 0.06D) * ap * (finalForm ? 1.75D : 1.0D));
            }
            if (player.level() instanceof ServerLevel level) {
                spawnElementBurst(level, player.position().add(0.0D, 0.6D, 0.0D), AbilityElement.FORCE, finalForm, radius);
            }
            fx(player, particleForElement(AbilityElement.FORCE, finalForm), SoundEvents.GENERIC_EXPLODE.value());
            return true;
        }

        float damage = AbilityScaling.damage(id, coreRank, abilityPower) * (finalForm && id.element() == AbilityElement.FIRE ? 1.5F : 1.0F);
        launchBurstProjectiles(player, id, coreRank, damage, abilityPower, finalForm);
        return true;
    }

    private static boolean forceShockwave(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        Vec3 origin = player.position().add(0.0D, 0.2D, 0.0D);
        Vec3 forward = player.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize();
        if (forward.lengthSqr() < 1.0E-6D) return false;

        double distance = AbilityScaling.shockwaveDistance(coreRank, abilityPower, finalForm);
        double width = AbilityScaling.radius(id, coreRank, abilityPower) * (finalForm ? 1.25D : 1.0D);
        int waveCount = Math.max(1, coreRank);
        int waveDuration = AbilityScaling.shockwaveDurationTicks(coreRank, finalForm);
        int totalDuration = waveDuration + (waveCount - 1) * 4;
        FORCE_SHOCKWAVES.put(player.getUUID(), new ShockwaveState(origin, forward, coreRank, abilityPower, finalForm,
                distance, width, waveCount, waveDuration, totalDuration, new HashSet<>()));
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, totalDuration);
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9F, 0.8F);
        }
        return true;
    }

    private static void launchBurstProjectiles(ServerPlayer player, AbilityId id, int coreRank, float damage, double abilityPower, boolean finalForm) {
        int projectiles = AbilityScaling.burstProjectiles(id, coreRank, finalForm);
        double stepDeg = 15.0D;
        double half = (projectiles - 1) * 0.5D;
        Vec3 look = player.getLookAngle().normalize();
        int duration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        for (int i = 0; i < projectiles; i++) {
            double angle = (i - half) * stepDeg;
            Vec3 dir = rotateYaw(look, angle).normalize();
            BurstCubeProjectile projectile = new BurstCubeProjectile(player.level(), player, id.element(), damage, duration, finalForm);
            projectile.shoot(dir.x, dir.y, dir.z, 1.32F, 0.0F);
            player.level().addFreshEntity(projectile);
        }
        fx(player, particleForElement(id.element(), finalForm), SoundEvents.BLAZE_SHOOT);
    }

    private static boolean aura(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int duration = AbilityScaling.auraDurationTicks(coreRank, finalForm);
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, duration);
        fx(player, particleForElement(id.element(), finalForm), SoundEvents.BEACON_ACTIVATE);
        return true;
    }

    private static boolean implode(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        double radius = AbilityScaling.radius(id, coreRank, abilityPower) + 1.0D;
        List<LivingEntity> targets = nearby(player, radius);
        float damageScale = id.element() == AbilityElement.FORCE ? 0.75F : 1.0F;
        double pullStrength = id.element() == AbilityElement.FORCE ? (0.3D + coreRank * 0.03D) : (0.5D + coreRank * 0.05D);
        pullStrength *= powerScale(abilityPower);
        for (LivingEntity target : targets) {
            if (finalForm && id.element() == AbilityElement.FIRE) pushAwayFrom(player, target, pullStrength * 1.35D);
            else pullToward(player, target, pullStrength);
            applyElementHit(player, id.element(), target, AbilityScaling.damage(id, coreRank, abilityPower) * damageScale, AbilityScaling.durationTicks(id, coreRank, abilityPower), finalForm);
            if (id == AbilityId.LIGHTNING_IMPLODE && player.level() instanceof ServerLevel level) strikeLightning(level, target.getX(), target.getY(), target.getZ(), finalForm);
        }
        if (id.element() == AbilityElement.FORCE && player.level() instanceof ServerLevel level) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(radius))) {
                pullEntityToward(player, item, pullStrength);
            }
        }
        if (id == AbilityId.POISON_IMPLODE && player.level() instanceof ServerLevel level) {
            ParticleOptions poisonParticle = finalForm ? ModParticles.TOXIN.get() : ModParticles.POISON.get();
            level.sendParticles(poisonParticle, player.getX(), player.getY() + 0.8D, player.getZ(), 48, 0.9D, 0.75D, 0.9D, 0.14D);
        }
        ParticleOptions implosionParticle = auraParticle(id.element(), finalForm, 0.25D, FireAuraEffectConfig.settings());
        if (player.level() instanceof ServerLevel level) {
            if (id.element() == AbilityElement.FORCE) {
                spawnImplosionSphere(level, player.position().add(0.0D, 0.6D, 0.0D), id.element(), finalForm, radius);
            } else {
                spawnElementBurst(level, player.position().add(0.0D, 0.6D, 0.0D), id.element(), finalForm, radius);
            }
        }
        fx(player, implosionParticle, SoundEvents.GENERIC_EXPLODE.value());
        return true;
    }

    private static boolean storm(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int duration = Math.max(60, AbilityScaling.durationTicks(id, coreRank, abilityPower));
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, duration);
        fx(player, particleForElement(id.element(), finalForm), SoundEvents.LIGHTNING_BOLT_THUNDER);
        return true;
    }

    private static boolean pierce(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int projectiles = AbilityScaling.pierceProjectiles(coreRank);
        int pierceCount = Math.max(1, coreRank);
        Vec3 look = player.getLookAngle().normalize();
        float damage = AbilityScaling.damage(id, coreRank, abilityPower);
        int duration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        for (int i = 0; i < projectiles; i++) {
            double angle = (i - (projectiles - 1) * 0.5D) * 5.0D;
            Vec3 direction = rotateYaw(look, angle).normalize();
            BurstCubeProjectile projectile = new BurstCubeProjectile(player.level(), player, id.element(), damage, duration, finalForm, pierceCount);
            projectile.shoot(direction.x, direction.y, direction.z, 1.6F, 0.0F);
            player.level().addFreshEntity(projectile);
        }
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.45F, 1.35F);
        }
        return true;
    }

    private static boolean glacier(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        List<LivingEntity> targets = nearby(player, AbilityScaling.radius(id, coreRank, abilityPower) + 2.0D);
        int duration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        for (LivingEntity target : targets) {
            hurtWithAbility(player, target, AbilityElement.ICE, player.damageSources().magic(), AbilityScaling.damage(id, coreRank, abilityPower));
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, 3, false, true, true));
            if (finalForm) target.addEffect(new MobEffectInstance(CodexMobEffects.PERMAFROST, 120, 0, false, true, true));
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.ITEM_SNOWBALL, target.getX(), target.getY(), target.getZ(), 6, 0.15D, 0.7D, 0.15D, 0.01D);
            }
        }
        fx(player, ParticleTypes.SNOWFLAKE, SoundEvents.GLASS_BREAK);
        return true;
    }

    private static boolean strike(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        LivingEntity target = nearby(player, AbilityScaling.radius(id, coreRank, abilityPower) + 2.0D).stream().filter(e -> inFront(player, e)).findFirst().orElse(null);
        Vec3 strikePosition = target == null
                ? player.getEyePosition().add(player.getLookAngle().normalize().scale(AbilityScaling.radius(id, coreRank, abilityPower) + 2.0D))
                : target.position();
        if (target != null) {
            applyElementHit(player, id.element(), target, AbilityScaling.damage(id, coreRank, abilityPower) * 1.2F, AbilityScaling.durationTicks(id, coreRank, abilityPower), finalForm);
        }
        if (id.element() == AbilityElement.LIGHTNING && player.level() instanceof ServerLevel level) {
            strikeLightningNoFire(level, strikePosition.x, strikePosition.y, strikePosition.z, finalForm);
            level.sendParticles(lightningStrikeParticle(finalForm), strikePosition.x, strikePosition.y + 1.0D, strikePosition.z, 24, 0.22D, 0.55D, 0.22D, 0.02D);
        }
        fx(player, ParticleTypes.CRIT, SoundEvents.PLAYER_ATTACK_CRIT);
        return true;
    }

    private static boolean zap(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int count = 2 + (Math.max(0, coreRank) * 2);
        List<LivingEntity> targets = nearby(player, AbilityScaling.radius(id, coreRank, abilityPower) + 3.0D).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(player))).limit(count).toList();
        float damage = AbilityScaling.damage(id, coreRank, abilityPower) * 0.5F;
        int duration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.45F, 1.35F);
        }
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity target = targets.get(i);
            applyElementHit(player, AbilityElement.LIGHTNING, target, damage, duration, finalForm);
            if (player.level() instanceof ServerLevel level) {
                spawnSmallLightningParticles(level, target.position().add(0.0D, 1.8D, 0.0D), target.position().add(0.0D, 0.3D, 0.0D), lightningStrikeParticle(finalForm));
            }
        }
        fx(player, particleForElement(AbilityElement.LIGHTNING, finalForm), SoundEvents.LIGHTNING_BOLT_IMPACT);
        return true;
    }

    private static boolean aegis(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).setActiveTicks(id, AbilityScaling.aegisCharges(coreRank));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, false, true, true));
        fx(player, ParticleTypes.TOTEM_OF_UNDYING, SoundEvents.SHIELD_BLOCK.value());
        return true;
    }

    private static boolean rampage(ServerPlayer player, AbilityId id, int coreRank, double abilityPower, boolean finalForm) {
        int duration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        player.addEffect(new MobEffectInstance(finalForm ? CodexMobEffects.SINGULARITY_RAMPAGE : CodexMobEffects.RAMPAGING,
                duration, Math.max(0, coreRank - (finalForm ? 0 : 1)), false, true, true));
        fx(player, ParticleTypes.ANGRY_VILLAGER, SoundEvents.RAID_HORN.value());
        return true;
    }

    private static boolean bash(ServerPlayer player, AbilityId id, int coreRank, double abilityPower) {
        LivingEntity target = nearby(player, AbilityScaling.radius(id, coreRank, abilityPower) + 1.5D).stream().filter(e -> inFront(player, e)).findFirst().orElse(null);
        if (target != null) {
            hurtWithAbility(player, target, id.element(), player.damageSources().playerAttack(player), AbilityScaling.damage(id, coreRank, abilityPower) * 1.4F);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30 + coreRank * 8, 4, false, true, true));
            pullToward(target, player, 0.8D + coreRank * 0.06D);
        }
        fx(player, ParticleTypes.SWEEP_ATTACK, SoundEvents.MACE_SMASH_GROUND_HEAVY);
        return true;
    }

    private static List<LivingEntity> nearby(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), e -> e != player && e.isAlive());
    }

    private static boolean inFront(ServerPlayer player, LivingEntity target) {
        Vec3 facing = player.getLookAngle().normalize();
        Vec3 to = target.position().subtract(player.position()).normalize();
        return facing.dot(to) > 0.1D;
    }

    public static void applyElementHit(ServerPlayer player, AbilityElement element, LivingEntity target, float damage, int duration, boolean finalForm) {
        float appliedDamage = finalForm && element == AbilityElement.LIGHTNING ? damage * 1.5F : damage;
        hurtWithAbility(player, target, element, player.damageSources().magic(), appliedDamage);
        switch (element) {
            case FIRE -> {
                target.igniteForSeconds(Math.max(1, duration / 20) * (finalForm ? 2 : 1));
                if (player.level() instanceof ServerLevel level) {
                    level.sendParticles(finalForm ? ModParticles.SOULFIRE.get() : ModParticles.FIRE.get(), target.getX(), target.getY() + 0.8D, target.getZ(), finalForm ? 10 : 6, 0.3D, 0.5D, 0.3D, 0.01D);
                }
            }
            case ICE -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, 2, false, true, true));
                if (finalForm) target.addEffect(new MobEffectInstance(CodexMobEffects.PERMAFROST, 120, 0, false, true, true));
            }
            case LIGHTNING -> {
                target.addEffect(new MobEffectInstance(CodexMobEffects.ELECTROCUTED, duration, finalForm ? 1 : 0, false, true, true));
                if (player.level() instanceof ServerLevel level) {
                    level.sendParticles(lightningStrikeParticle(finalForm), target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 16, 0.3D, 0.45D, 0.3D, 0.025D);
                }
                if (finalForm) plasmaExplosion(player, target, damage * 0.5F, duration);
            }
            case POISON -> {
                target.addEffect(new MobEffectInstance(finalForm ? CodexMobEffects.TOXIN : MobEffects.POISON, duration, finalForm ? 0 : 1, false, true, true));
                if (player.level() instanceof ServerLevel level) {
                    ParticleOptions poisonParticle = finalForm ? ModParticles.TOXIN.get() : ModParticles.POISON.get();
                    level.sendParticles(poisonParticle, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 18, 0.38D, 0.55D, 0.38D, 0.015D);
                    if (finalForm) {
                        level.sendParticles(ModParticles.POISON.get(), target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 8, 0.3D, 0.45D, 0.3D, 0.01D);
                    }
                }
            }
            case FORCE -> pullToward(player, target, 0.6D);
            case BLOOD -> {
                if (finalForm) target.igniteForSeconds(10);
            }
            case WIND -> pullToward(target, player, 0.65D);
        }
    }

    public static void applyElementHit(ServerPlayer player, AbilityElement element, LivingEntity target, float damage, int duration) {
        applyElementHit(player, element, target, damage, duration, false);
    }

    private static void plasmaExplosion(ServerPlayer player, LivingEntity primary, float damage, int duration) {
        if (!(player.level() instanceof ServerLevel level)) return;
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, primary.getBoundingBox().inflate(2.5D),
                entity -> entity != player && entity != primary && entity.isAlive())) {
            hurtWithAbility(player, nearby, AbilityElement.LIGHTNING, player.damageSources().magic(), damage);
            nearby.addEffect(new MobEffectInstance(CodexMobEffects.ELECTROCUTED, duration, 1, false, true, true));
        }
        level.sendParticles(ModParticles.PLASMA_BLAST.get(), primary.getX(), primary.getY() + 0.8D, primary.getZ(), 72, 2.5D, 2.5D, 2.5D, 0.08D);
        level.sendParticles(ModParticles.PLASMA_STRIKE.get(), primary.getX(), primary.getY() + 0.8D, primary.getZ(), 36, 2.0D, 2.0D, 2.0D, 0.06D);
    }

    private static void pullToward(LivingEntity anchor, LivingEntity target, double strength) {
        Vec3 dir = anchor.position().subtract(target.position());
        Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
        if (horiz.lengthSqr() < 1.0E-5D) return;
        Vec3 impulse = horiz.normalize().scale(strength);
        target.push(impulse.x, 0.08D, impulse.z);
        target.needsSync = true;
    }

    private static void pullEntityToward(LivingEntity anchor, net.minecraft.world.entity.Entity target, double strength) {
        Vec3 direction = anchor.position().subtract(target.position());
        if (direction.lengthSqr() < 1.0E-5D) return;
        Vec3 impulse = direction.normalize().scale(strength);
        target.push(impulse.x, impulse.y * 0.35D, impulse.z);
        target.needsSync = true;
    }

    private static void pushAwayFrom(LivingEntity anchor, LivingEntity target, double strength) {
        Vec3 dir = target.position().subtract(anchor.position());
        Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
        if (horiz.lengthSqr() < 1.0E-5D) return;
        Vec3 impulse = horiz.normalize().scale(strength);
        target.push(impulse.x, 0.12D, impulse.z);
        target.needsSync = true;
    }

    private static void tempestBlast(ServerPlayer player, int coreRank, double abilityPower) {
        if (!(player.level() instanceof ServerLevel level)) return;
        double radius = 4.0D;
        float damage = Math.max(4.0F, coreRank * 0.8F) * (float) powerScale(abilityPower);
        for (LivingEntity target : nearby(player, radius)) {
            hurtWithAbility(player, target, AbilityElement.WIND, player.damageSources().magic(), damage);
            pushAwayFrom(player, target, 1.35D * powerScale(abilityPower));
        }
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI * 0.5D * i;
            double x = player.getX() + Math.cos(angle) * 1.2D;
            double z = player.getZ() + Math.sin(angle) * 1.2D;
            level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, x, player.getY() + 0.5D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 0.85F);
    }

    private static void fx(ServerPlayer player, ParticleOptions particle, SoundEvent sound) {
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(particle, player.getX(), player.getY() + 1.0D, player.getZ(), 16, 0.6D, 0.3D, 0.6D, 0.01D);
            level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    public static void tickActive(ServerPlayer player, PlayerAbilities abilities, PlayerSkills skills) {
        for (AbilityId id : AbilityId.values()) {
            int active = abilities.activeTicks(id);
            if (active <= 0) continue;
            if (id == AbilityId.FORCE_AEGIS) {
                tickAegis(player, abilities, active);
                continue;
            }
            if (id == AbilityId.WIND_LUNGE) {
                tickWindLunge(player, abilities, active);
                continue;
            }
            if (id == AbilityId.BLOOD_CLEANSE) {
                tickBloodfireCleanse(player, abilities, active);
                continue;
            }
            abilities.setActiveTicks(id, active - 1);
            if (id.specialization() == AbilitySpecialization.STORM) {
                tickStorm(player, id, abilities, skills);
            } else if (id.specialization() == AbilitySpecialization.NOVA) {
                tickAura(player, id, abilities);
            } else if (id == AbilityId.BLOOD_DRAIN) {
                tickBloodDrain(player, id, abilities, skills);
            } else if (id == AbilityId.FORCE_SHOCKWAVE) {
                tickForceShockwave(player, abilities);
            }
        }
        if (abilities.activeTicks(AbilityId.BLOOD_DRAIN) <= 0) {
            BLOOD_DRAIN_TARGETS.remove(player.getUUID());
        }
        if (abilities.activeTicks(AbilityId.FORCE_SHOCKWAVE) <= 0) {
            FORCE_SHOCKWAVES.remove(player.getUUID());
        }
        if (abilities.activeTicks(AbilityId.WIND_LUNGE) <= 0) {
            WIND_LUNGES.remove(player.getUUID());
        }
        if (abilities.activeTicks(AbilityId.BLOOD_CLEANSE) <= 0) {
            BLOODFIRE_CLEANSES.remove(player.getUUID());
        }
        AbilityCombatEvents.tickPlayer(player);
    }

    private static void tickAegis(ServerPlayer player, PlayerAbilities abilities, int charges) {
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, false, true, true));
        if (AbilityConfig.soulbarEnabled() && player.level().getGameTime() % 20L == 0L && !player.isCreative()
                && !abilities.consumeSouls(1)) {
            abilities.setActiveTicks(AbilityId.FORCE_AEGIS, 0);
            int coreRank = effectiveCoreRank(player, abilities, AbilityId.FORCE_AEGIS);
            PlayerSkills skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
            abilities.setCooldown(AbilityId.FORCE_AEGIS, AbilityScaling.cooldownTicks(AbilityId.FORCE_AEGIS, coreRank, skills, player));
            player.removeEffect(MobEffects.SLOWNESS);
            AbilitySyncEvents.markDirty(player);
            return;
        }
        if (AbilityConfig.soulbarEnabled() && player.level().getGameTime() % 20L == 0L && !player.isCreative()) {
            AbilitySyncEvents.markDirty(player);
        }
        if (!(player.level() instanceof ServerLevel level)) return;
        ParticleOptions particle = isFinalForm(player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()), AbilityId.FORCE_AEGIS)
                ? ModParticles.AEGIS_MAX.get()
                : ModParticles.AEGIS.get();
        double phase = level.getGameTime() * 0.08D;
        for (int charge = 0; charge < charges; charge++) {
            double angle = phase + (Math.PI * 2.0D * charge) / charges;
            double radius = 0.68D * (1.0D + Math.sin(level.getGameTime() * 0.10D) * 0.10D);
            level.sendParticles(particle, player.getX() + Math.cos(angle) * radius,
                    player.getY() + 0.38D + Math.sin(level.getGameTime() * 0.10D) * 0.06D,
                    player.getZ() + Math.sin(angle) * radius, 0, 0.0D, 0.0D, 0.0D, 1.0D);
        }
    }

    private static void tickWindLunge(ServerPlayer player, PlayerAbilities abilities, int active) {
        LungeState state = WIND_LUNGES.get(player.getUUID());
        if (state == null) {
            abilities.setActiveTicks(AbilityId.WIND_LUNGE, 0);
            return;
        }
        if (!player.onGround()) {
            state.leftGround = true;
        } else if (state.leftGround) {
            if (player.level() instanceof ServerLevel level) {
                Vec3 impact = player.position();
                double radius = 2.2D + state.coreRank * 0.15D;
                float damage = AbilityScaling.damage(AbilityId.WIND_LUNGE, state.coreRank, state.abilityPower)
                        * (state.finalForm ? 1.15F : 0.7F);
                spawnPulseRing(level, impact.add(0.0D, 0.12D, 0.0D), radius, ParticleTypes.GUST);
                for (LivingEntity target : nearby(player, radius)) {
                    hurtWithAbility(player, target, AbilityElement.WIND, player.damageSources().magic(), damage);
                    pushAwayFrom(player, target, (0.7D + state.coreRank * 0.08D) * powerScale(state.abilityPower));
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.7F, 1.15F);
            }
            abilities.setActiveTicks(AbilityId.WIND_LUNGE, 0);
            return;
        }
        abilities.setActiveTicks(AbilityId.WIND_LUNGE, active - 1);
    }

    private static void tickBloodfireCleanse(ServerPlayer player, PlayerAbilities abilities, int active) {
        BloodfireCleanseState state = BLOODFIRE_CLEANSES.get(player.getUUID());
        if (!(player.level() instanceof ServerLevel level) || state == null) {
            abilities.setActiveTicks(AbilityId.BLOOD_CLEANSE, 0);
            return;
        }
        double radius = 4.0D * (21 - active) / 20.0D;
        spawnAuraPulseRing(level, player, radius, 4.0D, AbilityElement.FIRE, true);
        for (LivingEntity target : nearby(player, radius)) {
            if (state.ignited.add(target.getUUID())) target.igniteForSeconds(10);
        }
        abilities.setActiveTicks(AbilityId.BLOOD_CLEANSE, active - 1);
    }

    private static void tickForceShockwave(ServerPlayer player, PlayerAbilities abilities) {
        if (!(player.level() instanceof ServerLevel level)) return;
        ShockwaveState state = FORCE_SHOCKWAVES.get(player.getUUID());
        if (state == null) {
            abilities.setActiveTicks(AbilityId.FORCE_SHOCKWAVE, 0);
            return;
        }

        int elapsed = state.totalDuration - abilities.activeTicks(AbilityId.FORCE_SHOCKWAVE) - 1;
        Vec3 right = new Vec3(-state.forward.z, 0.0D, state.forward.x);
        for (int wave = 0; wave < state.waveCount; wave++) {
            int waveElapsed = elapsed - wave * 4;
            if (waveElapsed < 0 || waveElapsed >= state.waveDuration) continue;

            double progress = state.waveDuration <= 1 ? 1.0D : waveElapsed / (double) (state.waveDuration - 1);
            double frontDistance = state.distance * progress;
            double currentWidth = state.width * (0.25D + progress * 0.75D);
            Vec3 center = state.origin.add(state.forward.scale(frontDistance));
            spawnShockwaveArc(level, center, right, currentWidth, state.finalForm);

            double band = Math.max(0.8D, state.distance / state.waveDuration * 1.4D);
            for (LivingEntity target : nearby(player, state.distance + state.width)) {
                ShockwaveHit hit = new ShockwaveHit(wave, target.getUUID());
                if (state.hits.contains(hit)) continue;
                Vec3 offset = target.getBoundingBox().getCenter().subtract(state.origin);
                double forwardDistance = offset.dot(state.forward);
                if (Math.abs(forwardDistance - frontDistance) > band) continue;
                double lateralDistance = Math.abs(offset.dot(right));
                if (lateralDistance > currentWidth + target.getBbWidth() * 0.5D) continue;

                double falloff = Math.max(0.25D, 1.0D - 0.7D * Mth.clamp(forwardDistance / state.distance, 0.0D, 1.0D));
                float damage = AbilityScaling.damage(AbilityId.FORCE_SHOCKWAVE, state.coreRank, state.abilityPower)
                        * (float) falloff * (state.finalForm ? 1.5F : 1.0F);
                double push = (0.7D + state.coreRank * 0.08D) * powerScale(state.abilityPower)
                        * falloff * (state.finalForm ? 1.4D : 1.0D);
                hurtWithAbility(player, target, AbilityElement.FORCE, player.damageSources().magic(), damage);
                pushAwayFrom(player, target, push);
                state.hits.add(hit);
            }
        }
    }

    private static void spawnShockwaveArc(ServerLevel level, Vec3 center, Vec3 right, double width, boolean finalForm) {
        int points = Math.max(7, (int) Math.ceil(width * 3.0D));
        ParticleOptions primary = auraParticle(AbilityElement.FORCE, finalForm, 0.25D, FireAuraEffectConfig.settings());
        for (int point = 0; point < points; point++) {
            double offset = points == 1 ? 0.0D : Mth.lerp(point / (double) (points - 1), -width, width);
            Vec3 position = center.add(right.scale(offset)).add(0.0D, Math.sin(point * 0.8D) * 0.08D, 0.0D);
            level.sendParticles(primary, position.x, position.y, position.z, 0, 0.0D, 0.03D, 0.0D, 1.0D);
        }
    }

    private static void tickAura(ServerPlayer player, AbilityId id, PlayerAbilities abilities) {
        if (!(player.level() instanceof ServerLevel level)) return;
        int coreRank = Math.max(1, effectiveCoreRank(player, abilities, id));
        boolean finalForm = isFinalForm(abilities, id);
        int totalDuration = AbilityScaling.auraDurationTicks(coreRank, finalForm);
        int elapsed = Math.max(1, totalDuration - abilities.activeTicks(id));
        double maxRadius = AbilityScaling.auraRadius(coreRank, finalForm);
        double pulseRadius = maxRadius * ((((elapsed - 1) % 20) + 1) / 20.0D);
        spawnAuraPulseRing(level, player, pulseRadius, maxRadius, id.element(), finalForm);
        if (elapsed % 4 == 0) {
            spawnAuraAccentRing(level, player.position().add(0.0D, 0.18D, 0.0D), 1.05D, id.element(), finalForm);
        }
        if (id.element() == AbilityElement.FIRE) {
            tickFireAuraCooking(level, player, maxRadius);
        }
        if (elapsed % 20 != 0) return;

        double abilityPower = CodexAttributes.abilityPower(player, id);
        float damage = AbilityScaling.damage(id, coreRank, abilityPower) * 0.45F;
        if (finalForm && id.element() == AbilityElement.FIRE) damage *= 2.0F;
        int effectDuration = AbilityScaling.durationTicks(id, coreRank, abilityPower);
        for (LivingEntity target : nearby(player, maxRadius)) {
            if (!auraCanReach(player, target.getBoundingBox().getCenter())) continue;
            applyElementHit(player, id.element(), target, damage, effectDuration, finalForm);
            spawnAuraAccentRing(level, target.position().add(0.0D, 0.10D, 0.0D),
                    Math.max(0.55D, target.getBbWidth() * 0.7D), id.element(), finalForm);
        }
    }

    private static void tickFireAuraCooking(ServerLevel level, ServerPlayer player, double radius) {
        long gameTime = level.getGameTime();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(radius),
                entity -> entity.isAlive() && entity.getItem().is(Items.CHICKEN))) {
            if (!auraCanReach(player, item.position())) continue;

            FireAuraCookState previous = FIRE_AURA_COOK_TICKS.get(item.getUUID());
            int exposedTicks = previous == null ? 1
                    : previous.lastExposedTick() == gameTime ? previous.exposedTicks()
                    : previous.lastExposedTick() == gameTime - 1L ? previous.exposedTicks() + 1 : 1;
            if (exposedTicks < 60) {
                FIRE_AURA_COOK_TICKS.put(item.getUUID(), new FireAuraCookState(gameTime, exposedTicks));
                continue;
            }

            ItemStack chicken = item.getItem();
            item.setItem(new ItemStack(Items.COOKED_CHICKEN, chicken.getCount()));
            FIRE_AURA_COOK_TICKS.remove(item.getUUID());
            level.sendParticles(ParticleTypes.FLAME, item.getX(), item.getY() + 0.12D, item.getZ(), 8, 0.12D, 0.06D, 0.12D, 0.01D);
            level.sendParticles(ParticleTypes.SMOKE, item.getX(), item.getY() + 0.15D, item.getZ(), 5, 0.10D, 0.05D, 0.10D, 0.01D);
            level.playSound(null, item.blockPosition(), SoundEvents.GENERIC_BURN, SoundSource.PLAYERS, 0.45F, 1.25F);
        }
        FIRE_AURA_COOK_TICKS.entrySet().removeIf(entry -> entry.getValue().lastExposedTick() < gameTime - 200L);
    }

    private static boolean auraCanReach(ServerPlayer player, Vec3 target) {
        Vec3 origin = player.position().add(0.0D, 0.25D, 0.0D);
        Vec3 destination = new Vec3(target.x, origin.y, target.z);
        if (origin.distanceToSqr(destination) < 1.0E-4D) return true;
        BlockHitResult hit = player.level().clip(new ClipContext(origin, destination,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static void tickBloodDrain(ServerPlayer player, AbilityId id, PlayerAbilities abilities, PlayerSkills skills) {
        if (!(player.level() instanceof ServerLevel level)) return;

        LivingEntity target = bloodDrainTarget(player, level);
        if (target == null) {
            abilities.setActiveTicks(id, 0);
            BLOOD_DRAIN_TARGETS.remove(player.getUUID());
            return;
        }

        int coreRank = Math.max(1, effectiveCoreRank(player, abilities, id));
        double abilityPower = CodexAttributes.abilityPower(player, id);
        double range = 10.0D;
        if (target.distanceToSqr(player) > range * range) {
            abilities.setActiveTicks(id, 0);
            BLOOD_DRAIN_TARGETS.remove(player.getUUID());
            return;
        }

        Vec3 from = player.getEyePosition();
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        spawnBloodBeam(player, from, to.add(0.0D, -target.getBbHeight() * 0.20D, 0.0D), isFinalForm(abilities, id));
        if (abilities.activeTicks(id) % 10 != 0) return;

        float damage = Math.max(1.0F, AbilityScaling.damage(id, coreRank, abilityPower) * 0.35F);
        float before = target.getHealth();
        if (hurtWithAbility(player, target, AbilityElement.BLOOD, player.damageSources().magic(), damage)) {
            float drained = Math.max(0.0F, before - target.getHealth());
            if (drained > 0.0F) player.heal(drained * 0.5F);
        }
        if (isFinalForm(abilities, id)) target.igniteForSeconds(10);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.30D, target.getZ(), 4, 0.18D, 0.25D, 0.18D, 0.01D);
    }

    private static LivingEntity bloodDrainTarget(ServerPlayer player, ServerLevel level) {
        UUID targetId = BLOOD_DRAIN_TARGETS.get(player.getUUID());
        if (targetId == null) return null;
        var entity = level.getEntity(targetId);
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private static void tickStorm(ServerPlayer player, AbilityId id, PlayerAbilities abilities, PlayerSkills skills) {
        if (!(player.level() instanceof ServerLevel level)) return;
        int coreRank = Math.max(1, effectiveCoreRank(player, abilities, id));
        double abilityPower = CodexAttributes.abilityPower(player, id);
        int active = abilities.activeTicks(id);
        boolean finalForm = isFinalForm(abilities, id);
        Vec3 center = player.position().add(0.0D, 4.2D, 0.0D);
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 32, 2.1D, 0.35D, 2.1D, 0.015D);
        ParticleOptions cloudAccent = auraParticle(id.element(), finalForm, 0.35D, FireAuraEffectConfig.settings());
        level.sendParticles(cloudAccent, center.x, center.y, center.z, 7, 1.9D, 0.28D, 1.9D, 0.01D);
        if (active % 2 == 0) {
            spawnPulseRing(level, center, 2.7D + Math.sin(active * 0.18D) * 0.45D, particleForElement(id.element(), finalForm));
        }
        if (active % 3 == 0) {
            spawnStormPrecipitation(level, center, id.element(), finalForm);
        }

        if (active % 10 != 0) return;
        double radius = AbilityScaling.radius(id, coreRank, abilityPower) + 2.5D;
        List<LivingEntity> targets = nearby(player, radius).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(player))).limit(6).toList();
        for (LivingEntity target : targets) {
            float tickDamage = AbilityScaling.damage(id, coreRank, abilityPower) * 0.6F;
            if (id == AbilityId.LIGHTNING_STORM) {
                // Tick interval is 10 ticks (0.5s), so 2.5 damage per tick ~= 5 DPS.
                tickDamage = 2.5F;
            }
            applyElementHit(player, id.element(), target, tickDamage, AbilityScaling.durationTicks(id, coreRank, abilityPower), finalForm);
            if (id.element() == AbilityElement.LIGHTNING) {
                ParticleOptions strikeParticle = lightningStrikeParticle(finalForm);
                spawnSmallLightningParticles(level, center, target.position().add(0.0D, 0.2D, 0.0D), strikeParticle);
                spawnLightningBoltParticles(level, center, target.position().add(0.0D, 0.2D, 0.0D), strikeParticle);
                level.sendParticles(strikeParticle, target.getX(), target.getY() + 1.0D, target.getZ(), 18, 0.22D, 0.45D, 0.22D, 0.015D);
            } else if (id.element() == AbilityElement.FIRE) {
                spawnRainParticles(level, center, target.position().add(0.0D, 0.3D, 0.0D), particleForElement(id.element(), finalForm));
            } else if (id.element() == AbilityElement.ICE) {
                spawnRainParticles(level, center, target.position().add(0.0D, 0.3D, 0.0D), ParticleTypes.SNOWFLAKE);
            }
        }
    }

    private static void spawnStormPrecipitation(ServerLevel level, Vec3 center, AbilityElement element, boolean finalForm) {
        double y = center.y - 0.4D;
        if (element == AbilityElement.LIGHTNING) {
            level.sendParticles(ParticleTypes.RAIN, center.x, y, center.z, 10, 2.0D, 0.1D, 2.0D, 0.02D);
        } else if (element == AbilityElement.ICE) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, y, center.z, 8, 2.0D, 0.1D, 2.0D, 0.02D);
            level.sendParticles(ModParticles.ICICLE.get(), center.x, y, center.z, 5, 2.0D, 0.1D, 2.0D, 0.02D);
        } else if (element == AbilityElement.FIRE) {
            level.sendParticles(ParticleTypes.FALLING_LAVA, center.x, y, center.z, 6, 2.0D, 0.1D, 2.0D, 0.02D);
            level.sendParticles(finalForm ? ModParticles.SOUL_FIRE_EMBER.get() : ModParticles.FIRE_EMBER.get(),
                    center.x, y, center.z, 8, 2.0D, 0.1D, 2.0D, 0.02D);
        }
    }

    private static ParticleOptions particleForElement(AbilityElement element, boolean finalForm) {
        return switch (element) {
            case ICE -> ParticleTypes.SNOWFLAKE;
            case POISON -> finalForm ? ModParticles.TOXIN.get() : ModParticles.POISON.get();
            case LIGHTNING -> finalForm ? ModParticles.PLASMA_BLAST.get() : ModParticles.LIGHTNING_STRIKE.get();
            case FORCE -> finalForm ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.CRIT;
            case BLOOD -> ParticleTypes.DAMAGE_INDICATOR;
            case WIND -> finalForm ? ParticleTypes.GUST : ParticleTypes.CLOUD;
            case FIRE -> finalForm ? ModParticles.SOUL_FIRE_EMBER.get() : ModParticles.FIRE_EMBER.get();
        };
    }

    private static ParticleOptions lightningStrikeParticle(boolean finalForm) {
        return finalForm ? ModParticles.PLASMA_STRIKE.get() : ModParticles.LIGHTNING_STRIKE.get();
    }

    private static void spawnPulseRing(ServerLevel level, Vec3 center, double radius, ParticleOptions particle) {
        int points = Math.max(16, (int) Math.ceil(radius * 6.0D));
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0D * i) / points;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            spawnSpinningRingParticle(level, particle, x, center.y, z, angle, 0.11D, 0.025D);
        }
    }

    private static void spawnElementBurst(ServerLevel level, Vec3 center, AbilityElement element, boolean finalForm, double radius) {
        FireAuraEffectSettings settings = FireAuraEffectConfig.settings();
        ParticleOptions particle = auraParticle(element, finalForm, 0.25D, settings);
        int points = Math.max(360, (int) Math.ceil(radius * 128.0D));
        for (int point = 0; point < points; point++) {
            double y = 1.0D - 2.0D * (point + 0.5D) / points;
            double ring = Math.sqrt(1.0D - y * y);
            double angle = Math.PI * (3.0D - Math.sqrt(5.0D)) * point;
            Vec3 direction = new Vec3(Math.cos(angle) * ring, y, Math.sin(angle) * ring);
            Vec3 start = center.add(direction.scale(radius));
            double speed = 0.10D + (point % 4) * 0.015D;
            level.sendParticles(particle, start.x, start.y, start.z, 0,
                    direction.x * speed, direction.y * speed, direction.z * speed, 1.0D);
        }
    }

    private static void spawnImplosionSphere(ServerLevel level, Vec3 center, AbilityElement element, boolean finalForm, double radius) {
        ParticleOptions particle = auraParticle(element, finalForm, 0.25D, FireAuraEffectConfig.settings());
        int points = Math.max(360, (int) Math.ceil(radius * 128.0D));
        for (int point = 0; point < points; point++) {
            double y = 1.0D - 2.0D * (point + 0.5D) / points;
            double ring = Math.sqrt(1.0D - y * y);
            double angle = Math.PI * (3.0D - Math.sqrt(5.0D)) * point;
            Vec3 direction = new Vec3(Math.cos(angle) * ring, y, Math.sin(angle) * ring);
            Vec3 start = center.add(direction.scale(radius));
            level.sendParticles(particle, start.x, start.y, start.z, 0,
                    -direction.x * 0.22D, -direction.y * 0.22D, -direction.z * 0.22D, 1.0D);
        }
    }

    private static void spawnAuraPulseRing(ServerLevel level, ServerPlayer player, double radius, double maxRadius,
                                           AbilityElement element, boolean finalForm) {
        Vec3 center = player.position();
        FireAuraEffectSettings settings = FireAuraEffectConfig.settings();
        int points = Math.max(settings.minimumRingPoints(), (int) Math.ceil(radius * settings.ringPointsPerBlock()));
        ParticleOptions particle = auraParticle(element, finalForm, radius / maxRadius, settings);
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0D * i) / points;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            Vec3 surface = auraWaveSurface(level, player, center, x, z);
            if (surface == null) continue;

            double spinSpeed = 0.11D;
            double outwardSpeed = settings.particleSpeed();
            double velocityX = Math.cos(angle) * outwardSpeed - Math.sin(angle) * spinSpeed;
            double velocityZ = Math.sin(angle) * outwardSpeed + Math.cos(angle) * spinSpeed;
            level.sendParticles(particle, surface.x, surface.y + 0.025D, surface.z, 0,
                    velocityX, 0.0D, velocityZ, 1.0D);
        }
    }

    private static Vec3 auraWaveSurface(ServerLevel level, ServerPlayer player, Vec3 center, double x, double z) {
        Vec3 waveHeight = center.add(0.0D, 0.25D, 0.0D);
        BlockHitResult wallHit = level.clip(new ClipContext(waveHeight, new Vec3(x, waveHeight.y, z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wallHit.getType() == HitResult.Type.BLOCK) return null;

        BlockHitResult groundHit = level.clip(new ClipContext(new Vec3(x, center.y + 2.0D, z), new Vec3(x, center.y - 8.0D, z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return groundHit.getType() == HitResult.Type.BLOCK ? groundHit.getLocation() : null;
    }

    private static ParticleOptions auraParticle(AbilityElement element, boolean finalForm, double waveProgress, FireAuraEffectSettings settings) {
        int band = waveProgress < settings.lightBandEnd() ? 0 : waveProgress < settings.midBandEnd() ? 1 : 2;
        return switch (element) {
            case FIRE -> finalForm ? auraParticleBand(band, ModParticles.SOUL_FIRE_AURA_EMBER_LIGHT.get(), ModParticles.SOUL_FIRE_AURA_EMBER_MID.get(), ModParticles.SOUL_FIRE_AURA_EMBER_DARK.get())
                    : auraParticleBand(band, ModParticles.FIRE_AURA_EMBER_LIGHT.get(), ModParticles.FIRE_AURA_EMBER_MID.get(), ModParticles.FIRE_AURA_EMBER_DARK.get());
            case ICE -> finalForm ? auraParticleBand(band, ModParticles.FROST_AURA_EMBER_LIGHT.get(), ModParticles.FROST_AURA_EMBER_MID.get(), ModParticles.FROST_AURA_EMBER_DARK.get())
                    : auraParticleBand(band, ModParticles.ICE_AURA_EMBER_LIGHT.get(), ModParticles.ICE_AURA_EMBER_MID.get(), ModParticles.ICE_AURA_EMBER_DARK.get());
            case LIGHTNING -> finalForm ? auraParticleBand(band, ModParticles.PLASMA_AURA_EMBER_LIGHT.get(), ModParticles.PLASMA_AURA_EMBER_MID.get(), ModParticles.PLASMA_AURA_EMBER_DARK.get())
                    : auraParticleBand(band, ModParticles.LIGHTNING_AURA_EMBER_LIGHT.get(), ModParticles.LIGHTNING_AURA_EMBER_MID.get(), ModParticles.LIGHTNING_AURA_EMBER_DARK.get());
            case POISON -> finalForm ? auraParticleBand(band, ModParticles.TOXIN_AURA_EMBER_LIGHT.get(), ModParticles.TOXIN_AURA_EMBER_MID.get(), ModParticles.TOXIN_AURA_EMBER_DARK.get())
                    : auraParticleBand(band, ModParticles.POISON_AURA_EMBER_LIGHT.get(), ModParticles.POISON_AURA_EMBER_MID.get(), ModParticles.POISON_AURA_EMBER_DARK.get());
            case FORCE -> auraParticleBand(band, ModParticles.ICE_AURA_EMBER_LIGHT.get(), ModParticles.ICE_AURA_EMBER_MID.get(), ModParticles.ICE_AURA_EMBER_DARK.get());
            case BLOOD -> auraParticleBand(band, ModParticles.FIRE_AURA_EMBER_LIGHT.get(), ModParticles.FIRE_AURA_EMBER_MID.get(), ModParticles.FIRE_AURA_EMBER_DARK.get());
            default -> particleForElement(element, finalForm);
        };
    }

    private static ParticleOptions auraParticleBand(int band, ParticleOptions light, ParticleOptions mid, ParticleOptions dark) {
        return switch (band) {
            case 0 -> light;
            case 1 -> mid;
            default -> dark;
        };
    }

    private static void spawnAuraAccentRing(ServerLevel level, Vec3 center, double radius, AbilityElement element, boolean finalForm) {
        ParticleOptions particle = switch (element) {
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> finalForm ? ModParticles.PLASMA_STRIKE.get() : ParticleTypes.ELECTRIC_SPARK;
            case POISON -> finalForm ? ModParticles.TOXIN.get() : ModParticles.POISON.get();
            default -> null;
        };
        if (particle == null) return;

        int points = Math.max(10, (int) Math.ceil(radius * 12.0D));
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0D * i) / points;
            spawnSpinningRingParticle(level, particle, center.x + Math.cos(angle) * radius, center.y,
                    center.z + Math.sin(angle) * radius, angle, 0.12D, 0.015D);
        }
    }

    private static void spawnNovaRing(ServerPlayer player, double radius, ParticleOptions particle) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 center = player.position().add(0.0D, 0.2D, 0.0D);
        for (int i = 0; i < 48; i++) {
            double angle = (Math.PI * 2.0D * i) / 48.0D;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            spawnSpinningRingParticle(level, particle, x, center.y, z, angle, 0.11D, 0.03D);
        }
    }

    private static void spawnSpinningRing(ServerLevel level, Vec3 center, double radius, double phase,
                                          ParticleOptions particle, double spinSpeed) {
        int points = Math.max(10, (int) Math.ceil(radius * 14.0D));
        for (int point = 0; point < points; point++) {
            double angle = phase + (Math.PI * 2.0D * point) / points;
            spawnSpinningRingParticle(level, particle, center.x + Math.cos(angle) * radius, center.y,
                    center.z + Math.sin(angle) * radius, angle, spinSpeed, 0.012D);
        }
    }

    private static void spawnSpinningRingParticle(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                                                  double angle, double spinSpeed, double verticalSpeed) {
        level.sendParticles(particle, x, y, z, 0,
                -Math.sin(angle) * spinSpeed, verticalSpeed, Math.cos(angle) * spinSpeed, 1.0D);
    }

    private static Vec3 rotateYaw(Vec3 direction, double yawDegrees) {
        double rad = Math.toRadians(yawDegrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec3(direction.x * cos - direction.z * sin, direction.y, direction.x * sin + direction.z * cos);
    }

    private static LivingEntity firstHitOnRay(ServerPlayer player, Vec3 origin, Vec3 direction, double range, double hitRadius) {
        List<LivingEntity> all = nearby(player, range + 2.0D);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : all) {
            double t = projectionT(origin, direction, e.getBoundingBox().getCenter());
            if (t < 0.0D || t > range) continue;
            Vec3 point = origin.add(direction.scale(t));
            double distance = e.getBoundingBox().distanceToSqr(point);
            if (distance > hitRadius * hitRadius) continue;
            if (t < bestDist) {
                bestDist = t;
                best = e;
            }
        }
        return best;
    }

    private static List<LivingEntity> hitsOnRay(ServerPlayer player, Vec3 origin, Vec3 direction, double range, double hitRadius, int limit) {
        return nearby(player, range + 2.0D).stream()
                .filter(e -> {
                    double t = projectionT(origin, direction, e.getBoundingBox().getCenter());
                    if (t < 0.0D || t > range) return false;
                    Vec3 point = origin.add(direction.scale(t));
                    return e.getBoundingBox().distanceToSqr(point) <= hitRadius * hitRadius;
                })
                .sorted(Comparator.comparingDouble(e -> projectionT(origin, direction, e.getBoundingBox().getCenter())))
                .limit(limit)
                .toList();
    }

    private static double projectionT(Vec3 origin, Vec3 direction, Vec3 point) {
        return point.subtract(origin).dot(direction);
    }

    private static void spawnRayParticles(ServerPlayer player, Vec3 start, Vec3 end, ParticleOptions particle) {
        if (!(player.level() instanceof ServerLevel level)) return;
        for (int i = 0; i <= 10; i++) {
            Vec3 p = start.lerp(end, i / 10.0D);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnBloodBeam(ServerPlayer player, Vec3 start, Vec3 end, boolean bloodfire) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 direction = end.subtract(start);
        if (direction.lengthSqr() < 1.0E-4D) return;
        Vec3 sideways = direction.normalize().cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (sideways.lengthSqr() < 1.0E-4D) sideways = new Vec3(1.0D, 0.0D, 0.0D);
        sideways = sideways.normalize().scale(0.035D);
        ParticleOptions core = bloodfire ? ModParticles.SOUL_FIRE_AURA_EMBER_LIGHT.get() : ModParticles.FIRE_AURA_EMBER_LIGHT.get();
        ParticleOptions glow = bloodfire ? ModParticles.SOUL_FIRE_AURA_EMBER_DARK.get() : ModParticles.FIRE_AURA_EMBER_DARK.get();
        for (int point = 0; point <= 40; point++) {
            Vec3 position = start.lerp(end, point / 40.0D);
            level.sendParticles(core, position.x, position.y, position.z, 0, 0.0D, 0.0D, 0.0D, 1.0D);
            if ((point & 1) == 0) {
                level.sendParticles(glow, position.x + sideways.x, position.y, position.z + sideways.z, 0, 0.0D, 0.0D, 0.0D, 1.0D);
            }
        }
    }

    private static void spawnRainParticles(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        for (int i = 0; i <= 8; i++) {
            Vec3 p = from.lerp(to, i / 8.0D);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    private static void spawnSmallLightningParticles(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        for (int i = 0; i <= 10; i++) {
            Vec3 p = from.lerp(to, i / 10.0D);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.04D, 0.04D, 0.04D, 0.0D);
        }
    }

    private static void spawnLightningBoltParticles(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0E-6D) return;

        int segments = 14;
        Vec3 prev = from;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments;
            Vec3 base = from.lerp(to, t);
            double jitter = 0.22D * (1.0D - Math.abs(0.5D - t) * 1.5D);
            Vec3 next = base.add(
                    (level.getRandom().nextDouble() - 0.5D) * jitter,
                    (level.getRandom().nextDouble() - 0.5D) * jitter,
                    (level.getRandom().nextDouble() - 0.5D) * jitter
            );
            for (int s = 0; s <= 2; s++) {
                Vec3 p = prev.lerp(next, s / 2.0D);
                level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
            }
            prev = next;
        }
    }

    private static void strikeLightning(ServerLevel level, double x, double y, double z, boolean plasma) {
        spawnColoredLightning(level, x, y, z, plasma);
    }

    private static void strikeLightningNoFire(ServerLevel level, double x, double y, double z, boolean plasma) {
        spawnColoredLightning(level, x, y, z, plasma);
    }

    private static void spawnColoredLightning(ServerLevel level, double x, double y, double z, boolean plasma) {
        LightningBolt bolt = (LightningBolt) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("lightning_bolt"))
                .create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setPos(x, y, z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }

        ParticleOptions glow = plasma ? ModParticles.PLASMA_AURA_EMBER_LIGHT.get() : ModParticles.LIGHTNING_AURA_EMBER_LIGHT.get();
        for (int segment = 0; segment < 12; segment++) {
            double progress = segment / 11.0D;
            double spread = 0.16D * (1.0D - progress);
            level.sendParticles(glow, x + (level.getRandom().nextDouble() - 0.5D) * spread, y + 3.0D - progress * 3.0D,
                    z + (level.getRandom().nextDouble() - 0.5D) * spread, 0, 0.0D, 0.0D, 0.0D, 1.0D);
        }
    }

    private static double powerScale(double abilityPower) {
        return 0.85D + (Math.max(0.0D, abilityPower) * 0.15D);
    }

    private record ShockwaveHit(int wave, UUID targetId) {}

    private static final class LungeState {
        private final int coreRank;
        private final double abilityPower;
        private final boolean finalForm;
        private boolean leftGround;

        private LungeState(int coreRank, double abilityPower, boolean finalForm) {
            this.coreRank = coreRank;
            this.abilityPower = abilityPower;
            this.finalForm = finalForm;
        }
    }

    private static final class BloodfireCleanseState {
        private final Set<UUID> ignited = new HashSet<>();
    }

    private static final class ShockwaveState {
        private final Vec3 origin;
        private final Vec3 forward;
        private final int coreRank;
        private final double abilityPower;
        private final boolean finalForm;
        private final double distance;
        private final double width;
        private final int waveCount;
        private final int waveDuration;
        private final int totalDuration;
        private final Set<ShockwaveHit> hits;

        private ShockwaveState(Vec3 origin, Vec3 forward, int coreRank, double abilityPower, boolean finalForm,
                               double distance, double width, int waveCount, int waveDuration, int totalDuration,
                               Set<ShockwaveHit> hits) {
            this.origin = origin;
            this.forward = forward;
            this.coreRank = coreRank;
            this.abilityPower = abilityPower;
            this.finalForm = finalForm;
            this.distance = distance;
            this.width = width;
            this.waveCount = waveCount;
            this.waveDuration = waveDuration;
            this.totalDuration = totalDuration;
            this.hits = hits;
        }
    }

    private record FireAuraCookState(long lastExposedTick, int exposedTicks) {
    }

    private static boolean hurtWithAbility(ServerPlayer player, LivingEntity target, AbilityElement element, DamageSource source, float damage) {
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        int masteryRank = abilities.rank(AbilityId.valueOf(element.name()));
        float scaledDamage = damage * (float) (1.0D + AbilityScaling.masteryDamageBonus(masteryRank));
        AbilityElement previous = DAMAGE_ELEMENT.get();
        ServerPlayer previousAttacker = DAMAGE_ATTACKER.get();
        DAMAGE_ELEMENT.set(element);
        DAMAGE_ATTACKER.set(player);
        try {
            return target.hurtOrSimulate(source, scaledDamage);
        } finally {
            if (previous == null) DAMAGE_ELEMENT.remove();
            else DAMAGE_ELEMENT.set(previous);
            if (previousAttacker == null) DAMAGE_ATTACKER.remove();
            else DAMAGE_ATTACKER.set(previousAttacker);
        }
    }
}
