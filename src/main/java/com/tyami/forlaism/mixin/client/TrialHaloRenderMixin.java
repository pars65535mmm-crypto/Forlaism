package com.tyami.forlaism.mixin.client;

import com.tyami.forlaism.annihilation.TrialHaloState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityRenderDispatcher.class, priority = 30000)
public abstract class TrialHaloRenderMixin {

    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private <T extends Entity> void forlaism$trialHaloHide(T entity, double x, double y, double z,
            float yaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource buffers, int packedLight,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (TrialHaloState.isClientTarget(entity.getUUID()) || entity.isRemoved()) ci.cancel();
    }
}
