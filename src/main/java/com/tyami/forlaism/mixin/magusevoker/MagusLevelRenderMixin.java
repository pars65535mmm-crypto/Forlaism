package com.tyami.forlaism.mixin.magusevoker;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tyami.forlaism.magusevoker.MagusClientRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * LevelRenderer#renderLevel の末尾から直接ワールド描画を行う。
 * Forgeの RenderLevelStageEvent を経由しないため、イベント解除系メタの影響を受けない。
 */
@Mixin(value = LevelRenderer.class, priority = 30000)
public abstract class MagusLevelRenderMixin {

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void forlaism$renderMagusEvoker(
            PoseStack poseStack,
            float partialTick,
            long finishNanoTime,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        MagusClientRenderer.render(poseStack, partialTick, camera);
    }
}
