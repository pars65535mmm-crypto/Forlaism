package com.tyami.forlaism.event;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.item.BladeOfInfinityItem;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * infinity of blade の攻撃力1E+308をバニラの属性クランプを回避して適用する。
 *
 * バニラの Attack Damage 属性は内部で上限クランプされ、ダメージはfloatで扱われる。
 * 通常の攻撃力では1E+308を実現できないため、本イベントで攻撃をキャンセルし、
 * 対象を1E+308ダメージ相当として撃破する。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BladeOfInfinityEvents {

    private BladeOfInfinityEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.isCanceled()) {
            return;
        }

        // kill() が発生させる OUT_OF_WORLD ダメージ等は、攻撃者が無限の剣を持つ攻撃ではない。
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) {
            return;
        }

        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof BladeOfInfinityItem)) {
            return;
        }

        LivingEntity target = event.getEntity();
        if (target == null || target.isRemoved() || !target.isAlive()) {
            return;
        }

        // バニラの通常攻撃力では1E+308を表現できないため、通常ダメージ処理を止める。
        event.setCanceled(true);

        // 攻撃力1E+308を受けたものとして撃破する。
        BladeOfInfinityItem.applyInfinityDamage(target);
    }
}
