package com.tyami.forlaism.magusevoker;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class MagusAttackPacket {

    private final UUID bossId;

    public MagusAttackPacket(UUID bossId) {
        this.bossId = bossId;
    }

    public MagusAttackPacket(FriendlyByteBuf buf) {
        this.bossId = buf.readUUID();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(bossId);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                MagusEvokerManager.handlePlayerAttack(player, bossId);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
