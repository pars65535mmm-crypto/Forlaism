package com.tyami.forlaism.mixin;

import com.tyami.forlaism.annihilation.TrialHaloState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PersistentEntitySectionManager.class, priority = 30000)
public abstract class TrialHaloEntityManagerMixin {

    private static boolean forlaism$isTarget(EntityAccess entity) {
        return entity instanceof Entity target && TrialHaloState.isTarget(target);
    }

    @Inject(method = "addEntityUuid", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloBlockUuid(EntityAccess entity, CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$isTarget(entity)) cir.setReturnValue(false);
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloBlockAdd(EntityAccess entity, boolean worldGen,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (forlaism$isTarget(entity)) cir.setReturnValue(false);
    }

@Inject(
        method = "addNewEntity",
        at = @At("HEAD"),
        cancellable = true
)
private void forlaism$trialHaloBlockManagerAdd(
        EntityAccess entity,
        CallbackInfoReturnable<Boolean> cir
) {
    if (entity instanceof Entity minecraftEntity
            && TrialHaloState.isTarget(minecraftEntity)) {
        cir.setReturnValue(false);
    }
}

    @Inject(method = "startTracking", at = @At("HEAD"), cancellable = true)
    private void forlaism$trialHaloBlockTracking(EntityAccess entity, CallbackInfo ci) {
        if (forlaism$isTarget(entity)) ci.cancel();
    }

}
