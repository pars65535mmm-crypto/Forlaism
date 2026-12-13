package com.tyami.forlaism.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.List;

/**
 * 【遊戯者の剣 宇宙宿しレンダラー (Cosmic Blade Renderer)】
 *
 * <p>Avaritia の CosmicItemRenderer を参考に、背後の板ポリゴンではなく
 * 剣のモデルメッシュそのものを宇宙シェーダーで再描画する。
 *
 * <p>改良点: 生の Tesselator ではなく {@link MultiBufferSource} と
 * カスタム {@link CosmicRenderType} を通して描画するため、
 * <b>常に剣の変換（PoseStack）に追従</b>し、振りまわし・保持・GUI・地面・額縁など
 * あらゆる表示文脈で剣にぴったり合わせて描画される（謎の位置に飛ばない）。
 */
@OnlyIn(Dist.CLIENT)
public final class CosmicBladeRenderer {

    private CosmicBladeRenderer() {}

    /**
     * 剣の刃そのものに動く宇宙シェーダーを投影して描画する。
     */
    public static void renderCosmicOverlay(
            ItemStack stack,
            ItemDisplayContext context,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int combinedLight,
            int combinedOverlay
    ) {
        ShaderInstance shader = CosmicBladeShader.getShader();
        if (shader == null) return;

        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
        if (model == null) return;

        // 時間ユニフォームを設定
        CosmicBladeShader.applyUniforms();

        poseStack.pushPose();
        // バニラ ItemRenderer と同じ変換を再適用して、剣のメッシュとぴったり重ねる（謎の位置に飛ばない）
        net.minecraftforge.client.ForgeHooksClient.handleCameraTransforms(poseStack, model, context, leftHand);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        // ごくわずかに前面へ出してブレンド（剣のテクスチャと二重にならない程度）
        poseStack.translate(0.0D, 0.0D, 0.0005D);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = buffer.getBuffer(CosmicRenderType.COSMIC);

        RandomSource random = RandomSource.create();
        for (Direction direction : Direction.values()) {
            random.setSeed(42L);
            putQuads(consumer, matrix, model.getQuads(null, direction, random));
        }

        random.setSeed(42L);
        putQuads(consumer, matrix, model.getQuads(null, null, random));

        poseStack.popPose();
    }

    private static void putQuads(VertexConsumer consumer, Matrix4f matrix, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            int[] vertices = quad.getVertices();
            // 1クワッド = 4頂点 (各8 int: x, y, z, color, u, v, normal, padding)
            for (int i = 0; i < 4; i++) {
                int offset = i * 8;
                float x = Float.intBitsToFloat(vertices[offset]);
                float y = Float.intBitsToFloat(vertices[offset + 1]);
                float z = Float.intBitsToFloat(vertices[offset + 2]);
                float u = Float.intBitsToFloat(vertices[offset + 4]);
                float v = Float.intBitsToFloat(vertices[offset + 5]);

                consumer.vertex(matrix, x, y, z)
                        .color(1.0F, 1.0F, 1.0F, 1.0F)
                        .uv(u, v)
                        .endVertex();
            }
        }
    }
}
