package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.MagusClientRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ForgeGui#render の末尾に独自ボスバーおよび時間停止画面エフェクトを描画する。
 * Forgeのイベントバスに依存しないため、イベント解除系メタの影響を受けない。
 */
@Mixin(value = ForgeGui.class, priority = 30000)
public abstract class MagusGuiMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void forlaism$renderMagusOverlay(GuiGraphics guiGraphics, float partialTick, CallbackInfo ci) {
        MagusClientRenderer.renderBossBarHud(guiGraphics);
    }
}
