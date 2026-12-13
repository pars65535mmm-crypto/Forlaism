package com.tyami.forlaism.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraftの世界範囲外・int/block座標の壊れた位置から、巨大なチャンク生成要求が来てもサーバーを落とさない。
 * 通常のワールド内チャンク要求には何もしない。
 */
@Mixin(Level.class)
public abstract class WorldChunkBoundsMixin {

    @Inject(
            method = "getChunk(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void forlaism$safeChunkBounds(
            int chunkX,
            int chunkZ,
            ChunkStatus chunkStatus,
            boolean requireChunk,
            CallbackInfoReturnable<ChunkAccess> cir
    ) {
        if (isWithinWorldChunkBounds(chunkX, chunkZ)) return;

        if (!requireChunk) {
            cir.setReturnValue(null);
            return;
        }

        // nullや別チャンクの偽装で呼び出し側を壊さず、安全な既存spawnチャンクへ退避する。
        // 0,0はisWithinWorldChunkBoundsを通るため、再帰してもここへは戻らない。
        Level self = (Level) (Object) this;
        cir.setReturnValue(self.getChunk(0, 0, chunkStatus, true));
    }

    private static boolean isWithinWorldChunkBounds(int chunkX, int chunkZ) {
        long minBlockX = (long) chunkX * 16;
        long minBlockZ = (long) chunkZ * 16;

        return minBlockX >= -Level.MAX_LEVEL_SIZE
                && minBlockX < Level.MAX_LEVEL_SIZE
                && minBlockZ >= -Level.MAX_LEVEL_SIZE
                && minBlockZ < Level.MAX_LEVEL_SIZE;
    }
}
