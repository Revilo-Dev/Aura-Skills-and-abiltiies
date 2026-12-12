package net.revilodev.aura.soul;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.revilodev.aura.entity.ModEntities;
import net.revilodev.aura.item.ModItems;

public final class SoulBottleProjectile extends ThrowableItemProjectile {
    public SoulBottleProjectile(EntityType<? extends SoulBottleProjectile> entityType, Level level) {
        super(entityType, level);
    }

    public SoulBottleProjectile(Level level, LivingEntity shooter) {
        super(ModEntities.SOUL_BOTTLE.get(), shooter, level, new ItemStack(ModItems.SOUL_BOTTLE.get()));
    }

    public SoulBottleProjectile(Level level, double x, double y, double z) {
        super(ModEntities.SOUL_BOTTLE.get(), x, y, z, level, new ItemStack(ModItems.SOUL_BOTTLE.get()));
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.SOUL_BOTTLE.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.07D;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel level) {
            level.levelEvent(2002, blockPosition(), 0x8A2BE2);
            int amount = 3 + level.getRandom().nextInt(5) + level.getRandom().nextInt(5);
            SoulEvents.spawnSoulOrbs(level, position(), amount);
            discard();
        }
    }
}
