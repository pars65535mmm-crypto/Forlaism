package com.tyami.forlaism.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.world.InfinityCosmosManager;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * infinity of blade 宇宙空間のシェーダー描画。
 *
 * 視界に張り付くフルスクリーンではなく、
 * Cherenkov Meta Adamanedium Railgun のように、
 * 発動点を中心とした半径30マスの球体/円形空間として描画する。
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(
        modid = Forlaism.MOD_ID,
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class InfinityCosmosRenderer {

    private static final int LAT = 48;
    private static final int LON = 92;

    private InfinityCosmosRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        ShaderInstance shader = InfinityCosmosShader.getShader();
        if (shader == null) return;

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        float partial = event.getPartialTick();
        float gameTime = level.getGameTime() + partial;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(() -> shader);

        for (InfinityCosmosManager.CosmosRegion region : InfinityCosmosManager.getRenderRegions()) {
            if (region.dimension() != level.dimension()) continue;
            if (level.getGameTime() > region.renderUntilGameTime()) continue;

            renderCosmosSphere(
                    pose,
                    shader,
                    region.center(),
                    (float) region.radius(),
                    camPos,
                    gameTime
            );
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();

        pose.popPose();
    }

    private static void renderCosmosSphere(
            PoseStack pose,
            ShaderInstance shader,
            Vec3 center,
            float radius,
            Vec3 camPos,
            float gameTime
    ) {
        pose.pushPose();
        pose.translate(
                center.x - camPos.x,
                center.y - camPos.y,
                center.z - camPos.z
        );

        Matrix4f m = pose.last().pose();

        InfinityCosmosShader.applyUniforms(radius, gameTime * 0.1F, center);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        drawSphere(buf, m, radius);

        BufferUploader.drawWithShader(buf.end());

        pose.popPose();
    }

    // =========================================================
    // 球体メッシュ（Cherenkov Railgun / VoidField と同じ円形空間）
    // =========================================================

    private static void drawSphere(BufferBuilder buf, Matrix4f m, float radius) {
        for (int i = 0; i < LAT; i++) {
            float v0 = i / (float) LAT;
            float v1 = (i + 1) / (float) LAT;
            float phi0 = (float) (v0 * Math.PI);
            float phi1 = (float) (v1 * Math.PI);

            for (int j = 0; j < LON; j++) {
                float u0 = j / (float) LON;
                float u1 = (j + 1) / (float) LON;
                float theta0 = (float) (u0 * Math.PI * 2);
                float theta1 = (float) (u1 * Math.PI * 2);

                float x00 = (float) (Math.sin(phi0) * Math.cos(theta0)) * radius;
                float y00 = (float) Math.cos(phi0) * radius;
                float z00 = (float) (Math.sin(phi0) * Math.sin(theta0)) * radius;

                float x10 = (float) (Math.sin(phi1) * Math.cos(theta0)) * radius;
                float y10 = (float) Math.cos(phi1) * radius;
                float z10 = (float) (Math.sin(phi1) * Math.sin(theta0)) * radius;

                float x11 = (float) (Math.sin(phi1) * Math.cos(theta1)) * radius;
                float y11 = (float) Math.cos(phi1) * radius;
                float z11 = (float) (Math.sin(phi1) * Math.sin(theta1)) * radius;

                float x01 = (float) (Math.sin(phi0) * Math.cos(theta1)) * radius;
                float y01 = (float) Math.cos(phi0) * radius;
                float z01 = (float) (Math.sin(phi0) * Math.sin(theta1)) * radius;

                vertex(buf, m, x00, y00, z00, u0, v0);
                vertex(buf, m, x10, y10, z10, u0, v1);
                vertex(buf, m, x11, y11, z11, u1, v1);
                vertex(buf, m, x01, y01, z01, u1, v0);
            }
        }
    }

    private static void vertex(BufferBuilder buf, Matrix4f m,
                                float x, float y, float z,
                                float u, float v) {
        buf.vertex(m, x, y, z)
                .color(1.0F, 1.0F, 1.0F, 1.0F)
                .uv(u, v)
                .endVertex();
    }
}
