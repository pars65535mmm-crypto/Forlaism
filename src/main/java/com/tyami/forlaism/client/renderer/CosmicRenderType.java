package com.tyami.forlaism.client.renderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 遊戯者の剣「宇宙」レイヤー用のカスタム {@link RenderType}。
 *
 * <p>Avaritia の CosmicRenderShader のように、剣モデル自体を宇宙シェーダーで再描画する。
 * 生の Tesselator ではなく {@code MultiBufferSource} 経由で描画することで、
 * 常に剣の変換（PoseStack）に追従し、振りまわし時などでもずれない。
 */
@OnlyIn(Dist.CLIENT)
public final class CosmicRenderType extends RenderType {

    /** 剣に被せる宇宙レイヤー。 */
    public static final RenderType COSMIC = create(
            "forlaism:cosmic_blade",
            DefaultVertexFormat.POSITION_COLOR_TEX,
            VertexFormat.Mode.QUADS,
            256,
            false, // affectsCrumbling
            true,  // sortOnUpload
            CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(CosmicBladeShader::getShader))
                    .setTextureState(new RenderStateShard.TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setOverlayState(NO_OVERLAY)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(true)
    );

    /** 撃破（死亡）エンティティの再描画レイヤー（テクスチャは対象自身のものを使う）。 */
    public static final RenderType KILL = create(
            "forlaism:kill_shader",
            DefaultVertexFormat.POSITION_COLOR_TEX,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(CosmicBladeShader::getShader))
                    .setTextureState(NO_TEXTURE)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setOverlayState(NO_OVERLAY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(true)
    );

    private CosmicRenderType() {
        super("", DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }
}
