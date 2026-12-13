package com.tyami.forlaism.mixin;

import com.tyami.forlaism.playdamage.PlayDamageShield;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【遊戯者の剣 干渉遮断 (LivingEntity)】
 *
 * <p>遊戯者の剣で殴った敵に対し、
 * ダメージ・回復・死亡・ノックバック・状態異常・被弾記録・装備/状態改変・NBT読込
 * 等の<b>あらゆる干渉</b>を遮断する。遊戯者の剣自身の処理中は通す。
 *
 * <p>注意: raw {@code Unsafe} による直接メモリ書き換えや、外部Java Agent/ASMによる
 * バイトコード再変換、このMixinより後に適用される最高優先度Mixinは、JVMの仕様上、完全には遮断できない。
 */
@Mixin(value = LivingEntity.class, priority = 32000)
public abstract class PlayDamageShieldLivingMixin {

    private boolean forlaism$blocked() {
        LivingEntity self = (LivingEntity) (Object) this;
        return PlayDamageShield.shouldBlock(self);
    }

    // ---------------- ダメージ・回復 ----------------

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$blocked()) cir.setReturnValue(false);
    }

    @Inject(method = "setHealth(F)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetHealth(float health, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "heal(F)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldHeal(float amount, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    // ---------------- 死亡 ----------------

    @Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldDie(DamageSource source, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "kill()V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldKill(CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    // ---------------- ノックバック ----------------

    @Inject(method = "knockback(DDD)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldKnockback(double strength, double ratioX, double ratioZ, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    // ---------------- 状態異常 ----------------

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldAddEffect(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$blocked()) cir.setReturnValue(false);
    }

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldAddEffectSourced(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$blocked()) cir.setReturnValue(false);
    }

    @Inject(method = "forceAddEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldForceAddEffect(MobEffectInstance effect, Entity source, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "removeEffect(Lnet/minecraft/world/effect/MobEffect;)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldRemoveEffect(MobEffect effect, CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$blocked()) cir.setReturnValue(false);
    }

    @Inject(method = "removeAllEffects()Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldRemoveAllEffects(CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$blocked()) cir.setReturnValue(false);
    }

    // ---------------- 被弾記録 ----------------

    @Inject(method = "setLastHurtByPlayer(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetLastHurtByPlayer(Player player, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "setLastHurtByMob(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetLastHurtByMob(LivingEntity entity, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "setLastHurtMob(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetLastHurtMob(Entity entity, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    // ---------------- 状態改変 ----------------

    // setPose は Entity 側の PlayDamageShieldMixin で遮断する（LivingEntityには宣言されていない）

    @Inject(method = "setJumping(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetJumping(boolean jumping, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    @Inject(method = "setSprinting(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetSprinting(boolean sprinting, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }

    // ---------------- NBT読込 ----------------

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldReadAdditionalSaveData(CompoundTag tag, CallbackInfo ci) {
        if (forlaism$blocked()) ci.cancel();
    }
}
