package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.MagusEvokerManager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * ServerLevel#tick から直接 MagusEvokerManager を駆動する。
 * Forgeのイベントバスが破壊されてもボスの処理は止まらない。
 */
@Mixin(value = ServerLevel.class, priority = 30000)
public abstract class MagusEvokerServerLevelMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void forlaism$tickMagusEvoker(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        MagusEvokerManager.onServerLevelTick((ServerLevel) (Object) this);
    }
}
