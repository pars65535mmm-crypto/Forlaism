package com.tyami.forlaism.network;

import com.tyami.forlaism.block.entity.AltarBlockEntity;
import com.tyami.forlaism.screen.AltarCraftMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;

import java.util.function.Supplier;

/**
 * クライアント → サーバー: 儀式祭壇 7x7 クラフト GUI を開くリクエスト。
 * サーバー側で検証後、NetworkHooks.openScreen でコンテナ画面を開く。
 */
public class RequestOpenAltarCraftGuiPacket {

    private final BlockPos pos;

    public RequestOpenAltarCraftGuiPacket(BlockPos pos) {
        this.pos = pos;
    }

    public RequestOpenAltarCraftGuiPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            // 距離チェック（6ブロック以内）
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64) return;

            BlockEntity be = player.level().getBlockEntity(pos);
            if (!(be instanceof AltarBlockEntity altar)) return;

            // 7x7 クラフト用 ContainerMenu を開く
            NetworkHooks.openScreen(
                    player,
                    new SimpleMenuProvider(
                            (id, inv, p) -> new AltarCraftMenu(id, inv, altar),
                            Component.literal("儀式祭壇 7x7 クラフト")
                    ),
                    pos
            );
        });
        ctx.get().setPacketHandled(true);
    }
}
