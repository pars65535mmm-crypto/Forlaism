package com.tyami.forlaism.mixin;

import com.tyami.forlaism.annihilation.TrialHaloState;
import com.tyami.forlaism.item.HaloOfTheAdventAbility;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

@Mixin(LivingEntity.class)
public abstract class TrialHaloLivingEntityMixin {

    @Shadow
    @Final
    private static EntityDataAccessor<Float> DATA_HEALTH_ID;

    @Shadow
    protected boolean dead;

    @Shadow
    public int deathTime;

    @Shadow
    public int hurtTime;

    @Shadow
    public int hurtDuration;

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

        // 【界臨の光輪 発動者の真・絶対防御】あらゆるダメージパイプラインを入口で完全拒絶
        if (TrialHaloState.isProtectedActivator(self)) {
            forlaism$repairProtectedState();
            cir.setReturnValue(false);
            return;
        }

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
        at = @At("HEAD"),
        cancellable = true
    )
    private void forlaism$trialHaloDie(
            DamageSource source,
            CallbackInfo ci
    ) {
        LivingEntity self = (LivingEntity) (Object) this;

        // 【界臨の光輪 発動者の真・絶対防御】死亡処理突入を絶対拒絶
        if (TrialHaloState.isProtectedActivator(self)) {
            ci.cancel();
            forlaism$repairProtectedState();
            return;
        }

        if (!TrialHaloState.isTarget(self)) {
            return;
        }

        self.setHealth(0.0F);
    }

    /**
     * 【界臨の光輪 発動者のHPロック防御】
     * 外部modが同期データ・内部フィールド・独自deltaを壊しても、公開HPを健全な値として返す。
     */
    @Inject(
        method = "getHealth",
        at = @At("RETURN"),
        cancellable = true
    )
    private void forlaism$trialHaloGetHealthLock(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!TrialHaloState.isProtectedActivator(self)) return;

        float val = cir.getReturnValue();
        if (!forlaism$isValidHealth(val)) {
            cir.setReturnValue(forlaism$safeHealth(self));
        }
    }

    /**
     * 【界臨の光輪 発動者のHP書き換え遮断】
     * 0・負数・NaN・無限大を拒絶し、すでに壊れた値ならその場で原状復帰する。
     */
    @Inject(
        method = "setHealth",
        at = @At("HEAD"),
        cancellable = true
    )
    private void forlaism$trialHaloSetHealthGuard(float health, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!TrialHaloState.isProtectedActivator(self)) return;

        // OmniMobs等がsetHealthではなく別経路を使っていても、負数入力の拒絶時には再同期する。
        if (!forlaism$isValidHealth(health)) {
            ci.cancel();
            forlaism$repairProtectedState();
        }
    }

    /**
     * 【界臨の光輪 マイナスHP・操作不能フリーズの毎tick強制解除】
     * HP、死亡フラグ、死亡アニメーション、独自HP補正を毎tick復元する。
     * プレイヤーの破棄/リスポーン用removeは妨げない。
     */
    @Inject(
        method = "tick",
        at = @At("HEAD")
    )
    private void forlaism$trialHaloTickRecovery(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (TrialHaloState.isProtectedActivator(self)) {
            forlaism$repairProtectedState();
        }
    }

    /**
     * 死亡アニメーション中の更新処理にも介入する。
     */
    @Inject(
        method = "tickDeath",
        at = @At("HEAD"),
        cancellable = true
    )
    private void forlaism$trialHaloTickDeath(
            CallbackInfo ci
    ) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (TrialHaloState.isProtectedActivator(self)) {
            forlaism$repairProtectedState();
            ci.cancel();
            return;
        }

        if (!TrialHaloState.isTarget(self)) {
            return;
        }

        self.setHealth(0.0F);
    }

    @Unique
    private static boolean forlaism$isValidHealth(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }

    @Unique
    private static float forlaism$safeHealth(LivingEntity self) {
        float max = self.getMaxHealth();
        if (Float.isNaN(max) || max <= 0.0F) {
            return HaloOfTheAdventAbility.SAFE_HEALTH;
        }
        if (max == Float.POSITIVE_INFINITY || max >= HaloOfTheAdventAbility.SAFE_HEALTH) {
            return HaloOfTheAdventAbility.SAFE_HEALTH;
        }
        return max;
    }

    @Unique
    private void forlaism$repairProtectedState() {
        LivingEntity self = (LivingEntity) (Object) this;
        float target = forlaism$safeHealth(self);

        // Vanillaの実HPそのものを復元する。setHealthの別modフックへは依存しない。
        if (self.getEntityData() != null) {
            self.getEntityData().set(DATA_HEALTH_ID, target);
        }

        // 外部modが追加するgetHealth補正(delta)も、存在する場合だけ0へ戻す。
        forlaism$resetExternalHealthDelta(self);

        dead = false;
        deathTime = 0;
        hurtTime = 0;
        hurtDuration = 0;

        Vec3 movement = self.getDeltaMovement();
        if (movement != null
                && (!Double.isFinite(movement.x)
                || !Double.isFinite(movement.y)
                || !Double.isFinite(movement.z))) {
            self.setDeltaMovement(Vec3.ZERO);
        }
        if (!Float.isFinite(self.fallDistance)) {
            self.resetFallDistance();
        }

        if (self.isRemoved()) {
            self.revive();
        }
    }

    @Unique
    private static void forlaism$resetExternalHealthDelta(LivingEntity self) {
        try {
            Class<?> util = Class.forName("flashfur.omnimobs.util.GetHealthModifyUtil");
            Method setHealthDelta = util.getMethod("setHealthDelta", LivingEntity.class, float.class);
            setHealthDelta.invoke(null, self, 0.0F);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 追加HP補正が無い環境では何もしない。他のHP破壊チェックは独立して働く。
        }
    }
}
