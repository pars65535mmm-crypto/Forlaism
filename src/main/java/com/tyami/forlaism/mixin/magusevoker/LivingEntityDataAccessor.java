package com.tyami.forlaism.mixin.magusevoker;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityDataAccessor {
    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> forlaism$getDataHealthId() {
        throw new AssertionError();
    }
}
