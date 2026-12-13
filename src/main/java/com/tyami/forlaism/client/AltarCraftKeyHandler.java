package com.tyami.forlaism.client;

import com.tyami.forlaism.block.entity.AltarBlockEntity;
import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.network.RequestOpenAltarCraftGuiPacket;
import com.tyami.forlaism.registry.KeyBindings;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 儀式祭壇を見ながら M キーを押したときに
 * 7x7 クラフト GUI を開くリクエストをサーバーへ送る。
 */
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class AltarCraftKeyHandler {

    private AltarCraftKeyHandler() {}

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.screen != null) return; // 他のGUIが開いている場合は無視

        if (!KeyBindings.ALTAR_CRAFT_GUI.consumeClick()) return;

        BlockPos altarPos = findAltarUnderCrosshair(mc);
        if (altarPos == null) return;

        // サーバーにGUI開放リクエストを送信
        FactotumPacketHandler.CHANNEL.sendToServer(
                new RequestOpenAltarCraftGuiPacket(altarPos)
        );
    }

    private static BlockPos findAltarUnderCrosshair(Minecraft mc) {
        Vec3 eye  = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Vec3 end  = eye.add(look.scale(6.0));

        BlockHitResult hit = mc.level.clip(new ClipContext(
                eye, end,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        if (hit.getType() != HitResult.Type.BLOCK) return null;

        BlockPos pos = hit.getBlockPos();
        BlockEntity be = mc.level.getBlockEntity(pos);
        return (be instanceof AltarBlockEntity) ? pos : null;
    }
}
