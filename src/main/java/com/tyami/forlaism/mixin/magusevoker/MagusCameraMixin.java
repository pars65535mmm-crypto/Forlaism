package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.MagusClientState;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 最終形態の上空視点演出用 Camera Mixin。
 */
@Mixin(value = Camera.class, priority = 30000)
public abstract class MagusCameraMixin {

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void forlaism$magusOverheadCamera(BlockGetter level, Entity entity, boolean detached,
                                              boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (entity == null) return;
        boolean overhead = MagusClientState.getBosses().stream().anyMatch(b -> b.forceOverheadCamera);
        if (overhead) {
            this.setPosition(entity.getX(), entity.getY() + 18.0D, entity.getZ());
            this.setRotation(entity.getYRot(), 82.0F);
        }
    }
}
