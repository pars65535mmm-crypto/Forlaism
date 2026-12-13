package com.tyami.forlaism.mixin;

import com.tyami.forlaism.annihilation.TrialHaloState;
import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class TrialHaloServerLevelMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void forlaism$trialHaloSweep(java.util.function.BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        TrialHaloEngine.sweep((ServerLevel) (Object) this);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void forlaism$trialHaloClientSync(java.util.function.BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        for (net.minecraft.server.level.ServerPlayer player : level.players()) {
            if (!TrialHaloState.isProtectedActivator(player)) continue;

            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHealthPacket(
                    player.getHealth(),
                    player.getFoodData().getFoodLevel(),
                    player.getFoodData().getSaturationLevel()
            ));
        }
    }

    @Inject(
            method = "addFreshEntity",
            at = @At("HEAD"),
            cancellable = true
    )
    private void forlaism$trialHaloBlockReadd(
            Entity entity,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (TrialHaloState.isTarget(entity)) {
            TrialHaloEngine.erase((ServerLevel) (Object) this, entity);
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "addWithUUID",
            at = @At("HEAD"),
            cancellable = true
    )
    private void forlaism$trialHaloBlockUuidReadd(
            Entity entity,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (TrialHaloState.isTarget(entity)) {
            TrialHaloEngine.erase((ServerLevel) (Object) this, entity);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloBlockAdd(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (TrialHaloState.isTarget(entity)) {
            TrialHaloEngine.erase((ServerLevel) (Object) this, entity);
            cir.setReturnValue(false);
        }
    }
}
