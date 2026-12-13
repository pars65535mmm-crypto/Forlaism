package com.tyami.forlaism.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;

public final class IndustrialAlloyShovelItem extends ShovelItem {
    private final IndustrialAlloyProfile profile;
    public IndustrialAlloyShovelItem(IndustrialAlloyProfile p, Properties props) { super(p.tier, p.shovelDamage, -3.0F, props); this.profile = p; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (profile.ability != IndustrialAlloyProfile.Ability.STELLAR_PHASE || level.isClientSide) return InteractionResultHolder.pass(stack);
        var look = player.getLookAngle();
        double x = player.getX(), y = player.getY(), z = player.getZ();
        for (int i = 1; i <= 8; i++) {
            double nx = x + look.x * i, ny = y + look.y * i, nz = z + look.z * i;
            if (level.getBlockState(new net.minecraft.core.BlockPos((int)nx, (int)ny, (int)nz)).isSolid()) break;
            if (i == 8) { player.teleportTo(nx, ny, nz); stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand)); }
        }
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
