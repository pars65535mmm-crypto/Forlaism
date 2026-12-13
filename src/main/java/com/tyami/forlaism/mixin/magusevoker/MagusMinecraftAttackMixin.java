package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.MagusAttackPacket;
import com.tyami.forlaism.magusevoker.MagusClientState;
import com.tyami.forlaism.network.FactotumPacketHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * プレイヤーが左クリック攻撃した際、自前レイキャストで魔術師エヴォーカーへのヒットを判定する。
 * イベントバスではなく Minecraft#startAttack に直接フックするため、イベント解除系メタの影響を受けない。
 */
@Mixin(value = Minecraft.class, priority = 30000)
public abstract class MagusMinecraftAttackMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void forlaism$magusRaycastAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (MagusClientState.getBosses().isEmpty()) return;

        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        double reach = player.isCreative() ? 5.0D : 4.5D;

        MagusClientState.ClientBoss hitBoss = MagusClientState.raycastBoss(eye, look, reach);
        if (hitBoss != null) {
            player.swing(InteractionHand.MAIN_HAND);
            FactotumPacketHandler.CHANNEL.sendToServer(new MagusAttackPacket(hitBoss.id));
            cir.setReturnValue(false);
        }
    }
}
