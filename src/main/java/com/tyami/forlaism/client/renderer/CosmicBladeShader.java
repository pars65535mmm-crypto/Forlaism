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
 * 遊戯者の剣 専用の宇宙（Cosmic）シェーダー。
 */
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public final class CosmicBladeShader {

    private static ShaderInstance shader;
    private static final long START_TIME = System.nanoTime();

    private CosmicBladeShader() {}

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            new ResourceLocation("forlaism", "cosmic_blade"),
                            DefaultVertexFormat.POSITION_COLOR_TEX
                    ),
                    s -> shader = s
            );
        } catch (IOException e) {
            System.err.println("[Forlaism] Failed to load cosmic_blade shader: " + e.getMessage());
        }
    }

    @Nullable
    public static ShaderInstance getShader() {
        return shader;
    }

    public static float elapsedSeconds() {
        return (System.nanoTime() - START_TIME) / 1_000_000_000.0f;
    }

    public static void applyUniforms() {
        if (shader == null) return;
        AbstractUniform u = shader.safeGetUniform("EffectTime");
        if (u != null) u.set(elapsedSeconds());
    }
}
