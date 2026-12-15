package com.tyami.forlaism.mixin.magusevoker;

import com.tyami.forlaism.magusevoker.ApostasiaRuntime;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * ServerLevel#tick の TAIL が潰された場合の予備駆動。
 * 通常は MagusEvokerServerLevelMixin が先に回るので二重には動かない。
 */
@Mixin(value = MinecraftServer.class, priority = 30000)
public abstract class MagusMinecraftServerMixin {

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void forlaism$fallbackTickMagusEvoker(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        ApostasiaRuntime.onServerTick((MinecraftServer) (Object) this);
    }
}
