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
        } catch (IOException e) {
            System.err.println("[Forlaism] Failed to load rainbow_lightning shader: " + e.getMessage());
        }
    }

    @Nullable
    public static ShaderInstance getRainbowLightningShader() {
        return rainbowLightningShader;
    }

    public static void applyUniforms(float time, float alpha) {
        if (rainbowLightningShader == null) return;
        AbstractUniform t = rainbowLightningShader.safeGetUniform("EffectTime");
        if (t != null) t.set(time);
        AbstractUniform a = rainbowLightningShader.safeGetUniform("EffectAlpha");
        if (a != null) a.set(alpha);
    }
}
