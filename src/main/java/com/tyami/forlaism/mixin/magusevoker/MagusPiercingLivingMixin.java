package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.MagusPiercingDamage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 魔術師エヴォーカーの貫通ダメージが他ModのMixin防具に妨害されないようにする保護Mixin。
 */
@Mixin(value = LivingEntity.class, priority = 30000)
public abstract class MagusPiercingLivingMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void forlaism$magusEnforceCap(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && !player.level().isClientSide) {
            MagusPiercingDamage.enforceHealthCapOnTick(player);
        }
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void forlaism$magusForceDeadCheck(CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(MagusPiercingDamage.PIERCING_ACTIVE.get())) {
            LivingEntity self = (LivingEntity) (Object) this;
            if (self.getHealth() <= 0.0F) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void forlaism$magusEnsureDieNotCancelled(DamageSource source, CallbackInfo ci) {
        if (Boolean.TRUE.equals(MagusPiercingDamage.PIERCING_ACTIVE.get())) {
            LivingEntity self = (LivingEntity) (Object) this;
            if (self.getHealth() > 0.0F) {
                MagusPiercingDamage.forceSetRawHealth(self, 0.0F);
            }
        }
    }
}
