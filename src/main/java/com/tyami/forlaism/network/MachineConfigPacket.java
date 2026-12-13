package com.tyami.forlaism.network;

import com.tyami.forlaism.block.entity.BaseIndustrialBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 工業機械の設定変更パケット（サーバー行き）。 */
public class MachineConfigPacket {

    /** action=0: 自動搬出トグル, action=1: 面モード巡回 */
    public static final int TOGGLE_AUTO_EJECT = 0;
    public static final int CYCLE_SIDE_MODE = 1;

    private final BlockPos pos;
    private final int action;
    private final int sideOrdinal;

    public MachineConfigPacket(BlockPos pos, int action, int sideOrdinal) {
        this.pos = pos;
        this.action = action;
        this.sideOrdinal = sideOrdinal;
    }

    public MachineConfigPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.action = buf.readInt();
        this.sideOrdinal = buf.readInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        buf.writeInt(this.action);
        buf.writeInt(this.sideOrdinal);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            // 遠く離れたブロックの操作は禁止
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) return;
            if (!(player.level().getBlockEntity(pos) instanceof BaseIndustrialBlockEntity machine)) return;
            if (!player.mayBuild()) return;

            switch (action) {
                case TOGGLE_AUTO_EJECT -> machine.toggleAutoEject();
                case CYCLE_SIDE_MODE -> {
                    Direction[] dirs = Direction.values();
                    if (sideOrdinal >= 0 && sideOrdinal < dirs.length) machine.cycleSideMode(dirs[sideOrdinal]);
                }
                default -> { }
            }
        });
        context.setPacketHandled(true);
    }
}
