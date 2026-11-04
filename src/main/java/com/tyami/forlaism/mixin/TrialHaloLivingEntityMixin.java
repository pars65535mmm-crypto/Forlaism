package com.tyami.forlaism.mixin;

import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import com.tyami.forlaism.annihilation.TrialHaloState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class TrialHaloLivingEntityMixin {

    /**
     * 攻撃対象のダメージ処理に介入する。
     */
    @Inject(
        method = "hurt",
        at = @At("HEAD"),
        cancellable = true
    )
    private void forlaism$trialHaloHurt(
            DamageSource source,
            float amount,
            CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity self = (LivingEntity) (Object) this;

        // 自己参照DamageSourceは即死処理へ渡さない。
        if (source.getEntity() == self) {
            cir.setReturnValue(false);
            return;
        }

        if (!TrialHaloState.isTarget(self)) {
            return;
        }

        // 通常のhurt処理に依存せず、体力を直接変更する。
        self.setHealth(0.0F);

        // 元のhurt処理を実行せず、成功として返す。
        cir.setReturnValue(true);
    }

    /**
     * 死亡処理にも独立して介入する。
     */
    @Inject(
        method = "die",
        at = @At("HEAD")
    )
    private void forlaism$trialHaloDie(
            DamageSource source,
            CallbackInfo ci
    ) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (!TrialHaloState.isTarget(self)) {
            return;
        }

        self.setHealth(0.0F);
    }

    /**
     * 死亡アニメーション中の更新処理にも介入する。
     */
    @Inject(
        method = "tickDeath",
        at = @At("HEAD")
    )
    private void forlaism$trialHaloTickDeath(
            CallbackInfo ci
    ) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (!TrialHaloState.isTarget(self)) {
            return;
        }

        self.setHealth(0.0F);
    }
}
