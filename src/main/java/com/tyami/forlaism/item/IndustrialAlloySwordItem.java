package com.tyami.forlaism.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.Level;

public final class IndustrialAlloySwordItem extends SwordItem {
    private final IndustrialAlloyProfile profile;
    public IndustrialAlloySwordItem(IndustrialAlloyProfile profile, Properties properties) {
        super(profile.tier, profile.swordDamage, -2.4F, properties);
        this.profile = profile;
    }
    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide) target.addEffect(new MobEffectInstance(profile.hitEffect, 80, profile.hitAmplifier));
        return super.hurtEnemy(stack, target, attacker);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (profile.ability != IndustrialAlloyProfile.Ability.AURORA_DASH || level.isClientSide) return InteractionResultHolder.pass(stack);
        var look = player.getLookAngle();
        player.push(look.x * 1.8D, 0.35D + Math.max(0.0D, look.y * 0.5D), look.z * 1.8D);
        player.hurtMarked = true;
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        player.getCooldowns().addCooldown(this, 35);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
