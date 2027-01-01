package com.tyami.forlaism.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 卵の段階を右クリックしたプレイヤーのクライアントへ送る。
 * 1〜3: 偽エラーを表示 / 4: 保存済みなのでタイトルへ / 5: 白黒化して負荷クラッシュ
 */
public class DoomEggPacket {

    private final int stage;

    public DoomEggPacket(int stage) {
        this.stage = stage;
    }

    public DoomEggPacket(FriendlyByteBuf buf) {
        this.stage = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(stage);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(
                        Dist.CLIENT,
                        () -> () -> com.tyami.forlaism.client.DoomEggClientHandler.handleStage(stage)
                )
        );
        ctx.get().setPacketHandled(true);
    }
}
