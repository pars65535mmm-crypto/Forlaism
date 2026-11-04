package com.tyami.forlaism.event;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.annihilation.TrialHaloEngine;
import com.tyami.forlaism.annihilation.TrialHaloState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Mixinを迂回するForgeイベント経路からの攻撃・再加入を封鎖する。 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID)
public final class TrialHaloAbsoluteGuard {
    private TrialHaloAbsoluteGuard() {}

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        Entity source = event.getSource().getEntity();
        if (source == victim || TrialHaloState.isTarget(source)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity source = event.getSource().getEntity();
        if (source == victim || TrialHaloState.isTarget(source)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity entity = event.getEntity();
        if (TrialHaloState.isTarget(entity)) {
            event.setCanceled(true);
            TrialHaloEngine.erase(level, entity);
        }
    }
}
