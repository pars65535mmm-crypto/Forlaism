package com.tyami.forlaism.magusevoker;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class MagusLightningPacket {

    private final double x, y, z;
    private final boolean isBlack;

    public MagusLightningPacket(double x, double y, double z) {
        this(x, y, z, false);
    }

    public MagusLightningPacket(double x, double y, double z, boolean isBlack) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.isBlack = isBlack;
    }

    public MagusLightningPacket(FriendlyByteBuf buf) {
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
        this.isBlack = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeBoolean(isBlack);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MagusClientState.addLightning(x, y, z, isBlack))
        );
        ctx.get().setPacketHandled(true);
    }
}
