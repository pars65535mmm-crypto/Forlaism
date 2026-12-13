package com.tyami.forlaism.mixin;

import net.minecraft.world.level.levelgen.Aquifer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 世界外へ移動されたEntity等が、ワールド生成用の固定配列を配列外へ押し出してサーバーを落とさないようにする。
 * 正常なチャンク生成では元のindexをそのまま返すため、挙動を変えない。
 */
@Mixin(Aquifer.NoiseBasedAquifer.class)
public abstract class NoiseBasedAquiferBoundsMixin {

    @Shadow
    protected int minGridX;

    @Shadow
    protected int minGridY;

    @Shadow
    protected int minGridZ;

    @Shadow
    protected int gridSizeX;

    @Shadow
    protected int gridSizeZ;

    @Shadow
    protected Aquifer.FluidStatus[] aquiferCache;

    @Inject(method = "getIndex", at = @At("HEAD"), cancellable = true)
    private void forlaism$safeAquiferIndex(
            int x,
            int y,
            int z,
            CallbackInfoReturnable<Integer> cir
    ) {
        long localX = (long) x - minGridX;
        long localY = (long) y - minGridY;
        long localZ = (long) z - minGridZ;

        boolean inside = localX >= 0L && localX < gridSizeX
                && localY >= 0L
                && localZ >= 0L && localZ < gridSizeZ;

        long originalIndex = inside && gridSizeX > 0 && gridSizeZ > 0
                ? ((localY * gridSizeZ + localZ) * gridSizeX + localX)
                : -1L;

        boolean allocated = aquiferCache != null && aquiferCache.length > 0;
        if (inside && allocated && originalIndex >= 0L && originalIndex < aquiferCache.length) {
            cir.setReturnValue((int) originalIndex);
        } else {
            // 破壊的な外部mod等から異常座標が来ても、確保済み範囲のslotへ退避する。
            // ここでは例外よりサーバー生存を優先し、最初のslotを返す。
            cir.setReturnValue(0);
        }
    }
}
