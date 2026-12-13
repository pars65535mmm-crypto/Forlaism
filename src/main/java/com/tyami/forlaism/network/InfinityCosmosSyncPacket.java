package com.tyami.forlaism.network;

import com.tyami.forlaism.world.InfinityCosmosManager;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * サーバー → クライアント: infinity of blade 宇宙空間を同期する。
 */
public class InfinityCosmosSyncPacket {

    private final InfinityCosmosManager.CosmosRegion region;

    public InfinityCosmosSyncPacket(InfinityCosmosManager.CosmosRegion region) {
        this.region = region;
    }

    public InfinityCosmosSyncPacket(FriendlyByteBuf buf) {
        String dim = buf.readUtf();
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(dim));
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        double radius = buf.readDouble();
        long renderUntil = buf.readLong();
        UUID caster = buf.readUUID();
        this.region = new InfinityCosmosManager.CosmosRegion(
                dimension,
                new Vec3(x, y, z),
                radius,
                renderUntil,
                caster
        );
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(region.dimension().location().toString());
        buf.writeDouble(region.center().x);
        buf.writeDouble(region.center().y);
        buf.writeDouble(region.center().z);
        buf.writeDouble(region.radius());
        buf.writeLong(region.renderUntilGameTime());
        buf.writeUUID(region.casterUUID());
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context ctx = contextSupplier.get();
        ctx.enqueueWork(() -> InfinityCosmosManager.addClientRegion(this.region));
        ctx.setPacketHandled(true);
    }
}
