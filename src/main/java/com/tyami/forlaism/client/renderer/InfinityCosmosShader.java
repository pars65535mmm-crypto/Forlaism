package com.tyami.forlaism.client.renderer;

import com.mojang.blaze3d.shaders.AbstractUniform;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * infinity of blade 宇宙空間用シェーダー。
 */
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public final class InfinityCosmosShader {

    private static ShaderInstance shader;
    private static final long START_TIME = System.nanoTime();

    private InfinityCosmosShader() {}

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            new ResourceLocation("forlaism", "infinity_cosmos"),
                            DefaultVertexFormat.POSITION_COLOR_TEX
                    ),
                    s -> shader = s
            );
        } catch (IOException e) {
            System.err.println("[Forlaism] Failed to load infinity_cosmos shader: " + e.getMessage());
        }
    }

    @Nullable
    public static ShaderInstance getShader() {
        return shader;
    }

    public static float elapsedSeconds() {
        return (System.nanoTime() - START_TIME) / 1_000_000_000.0f;
    }

    public static void applyUniforms(float radius, float time, net.minecraft.world.phys.Vec3 centerVec) {
        if (shader == null) return;

        AbstractUniform t = shader.safeGetUniform("EffectTime");
        if (t != null) t.set(time);

        AbstractUniform r = shader.safeGetUniform("Radius");
        if (r != null) r.set(radius);

        AbstractUniform center = shader.safeGetUniform("Center");
        if (center != null) {
            center.set((float) centerVec.x, (float) centerVec.y, (float) centerVec.z);
        }

        AbstractUniform color = shader.safeGetUniform("EffectColor");
        if (color != null) color.set(0.4F, 0.8F, 1.0F, 1.0F);
    }
}
