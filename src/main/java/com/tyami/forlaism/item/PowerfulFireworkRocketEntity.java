package com.tyami.forlaism.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PowerfulFireworkRocketEntity extends FireworkRocketEntity {

    private static final float BONUS_DAMAGE = 21.0F;
    private static final double DAMAGE_RADIUS = 5.0;

    private boolean bonusDamageApplied = false;

    public PowerfulFireworkRocketEntity(
            Level level,
            ItemStack stack,
            LivingEntity shooter,
            double x,
            double y,
            double z
    ) {
        super(level, stack, shooter, x, y, z, true);
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide || !isRemoved() || bonusDamageApplied) {
            return;
        }

        bonusDamageApplied = true;
        applyBonusDamage();
    }

    private void applyBonusDamage() {
        Entity owner = getOwner();

        for (LivingEntity target : level().getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(DAMAGE_RADIUS)
        )) {
            if (target == owner || !target.isAlive()) {
                continue;
            }

            double distance = distanceTo(target);

            if (distance > DAMAGE_RADIUS) {
                continue;
            }

            float multiplier = (float) Math.sqrt(
                    (DAMAGE_RADIUS - distance) / DAMAGE_RADIUS
            );

            float damage = BONUS_DAMAGE * multiplier;

            if (damage > 0.0F) {
                target.hurt(
                        level().damageSources().fireworks(this, owner),
                        damage
                );
            }
        }
    }
}