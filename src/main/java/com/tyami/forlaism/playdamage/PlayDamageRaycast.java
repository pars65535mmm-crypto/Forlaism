package com.tyami.forlaism.playdamage;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * 戯ダメージ専用の独自仕様レイキャスト。
 *
 * バニラのイベントやProjectileUtilに依存せず、
 * 純粋な幾何ベクトル計算により視線方向 10.0 マス以内のターゲット Entity を直接検知する。
 */
public final class PlayDamageRaycast {

    public static final double MAX_REACH = 10.0D;

    private PlayDamageRaycast() {}

    /**
     * 視線方向10マス以内で最も手前にある交差Entityを取得する。
     */
    public static Entity findTarget(Player player) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 lookVec = player.getViewVector(1.0F);
        Vec3 reachEnd = eyePos.add(lookVec.scale(MAX_REACH));

        AABB searchBox = new AABB(eyePos, reachEnd).inflate(2.0D);
        List<Entity> candidateEntities = player.level().getEntities(
                player,
                searchBox,
                entity -> entity != null && entity.isAlive() && !entity.isSpectator()
        );

        Entity closestTarget = null;
        double closestDistanceSqr = MAX_REACH * MAX_REACH;

        for (Entity candidate : candidateEntities) {
            // 当たり判定を少し拡張（当たりやすさ・貫通性の向上）
            AABB boundingBox = candidate.getBoundingBox().inflate(0.35D);
            Optional<Vec3> hitResult = boundingBox.clip(eyePos, reachEnd);

            if (hitResult.isPresent()) {
                double distanceSqr = eyePos.distanceToSqr(hitResult.get());
                if (distanceSqr < closestDistanceSqr) {
                    closestDistanceSqr = distanceSqr;
                    closestTarget = candidate;
                }
            } else {
                // 中心線に極めて近い場合の補助判定（点と線分の距離）
                Vec3 center = candidate.position().add(0, candidate.getBbHeight() * 0.5D, 0);
                Vec3 toCenter = center.subtract(eyePos);
                double projection = toCenter.dot(lookVec);
                if (projection > 0 && projection <= MAX_REACH) {
                    Vec3 closestPointOnRay = eyePos.add(lookVec.scale(projection));
                    double distToRaySqr = center.distanceToSqr(closestPointOnRay);
                    double radius = Math.max(candidate.getBbWidth(), candidate.getBbHeight()) * 0.75D;
                    if (distToRaySqr <= radius * radius) {
                        double distSqr = eyePos.distanceToSqr(center);
                        if (distSqr < closestDistanceSqr) {
                            closestDistanceSqr = distSqr;
                            closestTarget = candidate;
                        }
                    }
                }
            }
        }

        return closestTarget;
    }
}
