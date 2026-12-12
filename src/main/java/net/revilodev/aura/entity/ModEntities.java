package net.revilodev.aura.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.entity.projectile.BurstCubeProjectile;
import net.revilodev.aura.entity.effect.SmallLightningStrikeEntity;
import net.revilodev.aura.soul.SoulBottleProjectile;
import net.revilodev.aura.soul.SoulOrb;

// mod entities
public final class ModEntities {
    private ModEntities() {}

    public static final DeferredRegister<EntityType<?>> REGISTER = DeferredRegister.create(Registries.ENTITY_TYPE, CodexMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<BurstCubeProjectile>> BURST_CUBE = REGISTER.register(
            "burst_cube",
            () -> EntityType.Builder.<BurstCubeProjectile>of(BurstCubeProjectile::new, MobCategory.MISC)
                    .sized(0.2F, 0.2F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "burst_cube")))
    );

    public static final DeferredHolder<EntityType<?>, EntityType<SmallLightningStrikeEntity>> SMALL_LIGHTNING_STRIKE = REGISTER.register(
            "small_lightning_strike",
            () -> EntityType.Builder.<SmallLightningStrikeEntity>of(SmallLightningStrikeEntity::new, MobCategory.MISC)
                    .sized(0.1F, 1.8F)
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "small_lightning_strike")))
    );

    public static final DeferredHolder<EntityType<?>, EntityType<SoulOrb>> SOUL_ORB = REGISTER.register(
            "soul_orb",
            () -> EntityType.Builder.<SoulOrb>of(SoulOrb::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "soul_orb")))
    );

    public static final DeferredHolder<EntityType<?>, EntityType<SoulBottleProjectile>> SOUL_BOTTLE = REGISTER.register(
            "soul_bottle",
            () -> EntityType.Builder.<SoulBottleProjectile>of(SoulBottleProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "soul_bottle")))
    );

    public static void register(IEventBus modBus) {
        REGISTER.register(modBus);
    }
}
