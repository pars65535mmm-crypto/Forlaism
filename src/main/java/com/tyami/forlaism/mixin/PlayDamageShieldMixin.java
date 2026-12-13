package com.tyami.forlaism.mixin;

import com.tyami.forlaism.playdamage.PlayDamageShield;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【遊戯者の剣 干渉遮断 (Entity)】
 *
 * <p>遊戯者の剣で殴った敵（{@link PlayDamageShield#isProtected(Entity)}）に対し、
 * <b>このMod自身のMixinを含むあらゆる外部呼び出し</b>による
 * 消滅・破棄・テレポート・ノックバック・状態改変・NBT読込 等の干渉を遮断する。
 *
 * <p>遊戯者の剣自身（{@link PlayDamageShield#runAsSelf(Runnable)}）の処理中は通す。
 *
 * <p>注意: raw {@code Unsafe} による直接メモリ書き換えや、外部Java Agent/ASMによる
 * バイトコード再変換は、JVMの仕様上、本Mixinでは完全には遮断できない。
 */
@Mixin(value = Entity.class, priority = 32000)
public abstract class PlayDamageShieldMixin {

    // ---------------- 消滅・削除 ----------------

    @Inject(method = "remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldRemove(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "discard()V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldDiscard(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "kill()V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldKill(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    // ---------------- テレポート・移動干渉 ----------------

    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldTeleport(double x, double y, double z, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "restoreFrom(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldRestoreFrom(Entity entity, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    // ---------------- ノックバック ----------------

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldPushEntity(Entity entity, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "push(DDD)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldPushVec(double x, double y, double z, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldAddDelta(Vec3 v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    // ---------------- 状態改変 ----------------

    @Inject(method = "setAirSupply(I)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetAirSupply(int air, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setNoGravity(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetNoGravity(boolean v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setInvulnerable(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetInvulnerable(boolean v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setSilent(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetSilent(boolean v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setGlowingTag(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetGlowing(boolean v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setCustomName(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetCustomName(Component name, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setCustomNameVisible(Z)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetCustomNameVisible(boolean v, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "setPose(Lnet/minecraft/world/entity/Pose;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldSetPose(Pose pose, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    // ---------------- NBT読込 ----------------

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldLoad(CompoundTag tag, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    // ---------------- 搭乗 ----------------

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldStartRiding(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) cir.setReturnValue(false);
    }

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldStartRidingForce(Entity entity, boolean force, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) cir.setReturnValue(false);
    }

    @Inject(method = "stopRiding()V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldStopRiding(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }

    @Inject(method = "removeVehicle()V", at = @At("HEAD"), cancellable = true)
    private void forlaism$shieldRemoveVehicle(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (PlayDamageShield.shouldBlock(self)) ci.cancel();
    }
}
