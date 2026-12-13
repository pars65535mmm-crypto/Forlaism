package com.tyami.forlaism.annihilation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public final class TrialHaloEngine {

    public static final double RADIUS = 59_999_968.0D;

    private TrialHaloEngine() {
    }

    public static void execute(ServerLevel level, Player activator) {
        Vec3 origin = activator.position();
        TrialHaloState.addZone(level, origin, activator.getUUID());

        AABB area = new AABB(
                origin.x - RADIUS,
                origin.y - RADIUS,
                origin.z - RADIUS,
                origin.x + RADIUS,
                origin.y + RADIUS,
                origin.z + RADIUS
        );

        List<Entity> targets = new ArrayList<>(level.getEntities((Entity) null, area));
        for (Entity target : targets) {
            if (target == activator) {
                continue;
            }

            if (target.position().distanceToSqr(origin)
                    > RADIUS * RADIUS) {
                continue;
            }

            TrialHaloState.activate(target);
            erase(level, target);
        }
    }

    /** kill/discard/die の実装やMixinに依存しない、管理層まで含む物理削除。 */
    public static void erase(ServerLevel level, Entity target) {
        if (target == null) return;
        TrialHaloState.activate(target);
        try { target.invalidateCaps(); } catch (Throwable ignored) {}

        // MKR標的ロックされているクラスなら、HPも直接0にして徹底追撃
        if (com.tyami.forlaism.aaitoka.mkr.MkrTargetRegistry.isLocked(target)) {
            try {
                if (target instanceof net.minecraft.world.entity.LivingEntity living) {
                    living.setHealth(0.0F);
                }
            } catch (Throwable ignored) {}
        }

        try { GMBAnnihilation.forceRemove(level, target); } catch (Throwable ignored) {
            try { target.setRemoved(Entity.RemovalReason.KILLED); } catch (Throwable ignoredAgain) {}
            try { target.discard(); } catch (Throwable ignoredAgain) {}
        }
    }

    public static void sweep(ServerLevel level) {
        for (Vec3 origin : TrialHaloState.zones(level)) {
            AABB area = new AABB(origin, origin).inflate(RADIUS);
            for (Entity entity : new ArrayList<>(level.getEntities((Entity) null, area))) {
                if (TrialHaloState.isProtectedActivator(entity)) {
                    // 発動者だけは自分の掃討領域に入っていても保護する。
                    continue;
                }
                if (entity.position().distanceToSqr(origin) <= RADIUS * RADIUS) {
                    TrialHaloState.activate(entity);
                    erase(level, entity);
                }
            }
        }
    }
}
