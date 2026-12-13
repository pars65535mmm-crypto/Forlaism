package com.tyami.forlaism.magusevoker;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class MagusLightningPacket {

    private final double x, y, z;

    public MagusLightningPacket(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public MagusLightningPacket(FriendlyByteBuf buf) {
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MagusClientState.addLightning(x, y, z))
        );
        ctx.get().setPacketHandled(true);
    }
}
