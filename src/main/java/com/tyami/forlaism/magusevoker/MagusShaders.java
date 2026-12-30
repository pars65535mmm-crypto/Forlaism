package com.tyami.forlaism.magusevoker;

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
 * 魔術師エヴォーカーの七色雷・魔法陣用シェーダー登録。
 */
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public final class MagusShaders {

    private static ShaderInstance rainbowLightningShader;
    private static ShaderInstance chaosBeamShader;

    private MagusShaders() {}

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            new ResourceLocation("forlaism", "rainbow_lightning"),
                            DefaultVertexFormat.POSITION_COLOR_TEX
                    ),
                    s -> rainbowLightningShader = s
            );
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            new ResourceLocation("forlaism", "chaos_beam"),
                            DefaultVertexFormat.POSITION_COLOR_TEX
                    ),
                    s -> chaosBeamShader = s
            );
        } catch (IOException e) {
            System.err.println("[Forlaism] Failed to load rainbow_lightning shader: " + e.getMessage());
        }
    }

    @Nullable
    public static ShaderInstance getRainbowLightningShader() {
        return rainbowLightningShader;
    }

    @Nullable
    public static ShaderInstance getChaosBeamShader() {
        return chaosBeamShader;
    }

    public static void applyUniforms(float time, float alpha) {
        applyTo(rainbowLightningShader, time, alpha);
    }

    public static void applyChaosUniforms(float time, float alpha) {
        applyTo(chaosBeamShader, time, alpha);
    }

    private static void applyTo(@Nullable ShaderInstance shader, float time, float alpha) {
        if (shader == null) return;
        AbstractUniform t = shader.safeGetUniform("EffectTime");
        if (t != null) t.set(time);
        AbstractUniform a = shader.safeGetUniform("EffectAlpha");
        if (a != null) a.set(alpha);
    }
}
