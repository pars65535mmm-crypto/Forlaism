package com.tyami.forlaism.mixin;

import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import com.tyami.forlaism.annihilation.TrialHaloState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, priority = 30000)
public abstract class TrialHaloEntityMixin {

    @Inject(
            method = "isInvulnerableTo",
            at = @At("HEAD"),
            cancellable = true
    )
    private void forlaism$trialHaloInvulnerability(
            DamageSource source,
            CallbackInfoReturnable<Boolean> cir
    ) {
        Entity self = (Entity) (Object) this;

        // 【界臨の光輪 発動者の絶対無敵】
        if (TrialHaloState.isProtectedActivator(self)) {
            cir.setReturnValue(true);
            return;
        }

        if (TrialHaloState.isTarget(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "remove",
            at = @At("HEAD")
    )
    private void forlaism$trialHaloRemove(
            Entity.RemovalReason reason,
            CallbackInfo ci
    ) {
        Entity self = (Entity) (Object) this;

        if (TrialHaloState.isTarget(self)) {
            // 対象が削除処理へ入ったことを記録する。
            // 削除自体はキャンセルせず、通常の管理処理を継続する。
        }
    }

    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloNoCollision(CallbackInfoReturnable<Boolean> cir) {
        if (TrialHaloState.isTarget((Entity) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloNotPickable(CallbackInfoReturnable<Boolean> cir) {
        if (TrialHaloState.isTarget((Entity) (Object) this)) cir.setReturnValue(false);
    }
}
