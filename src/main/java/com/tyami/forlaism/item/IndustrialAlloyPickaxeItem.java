package com.tyami.forlaism.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.Level;

public final class IndustrialAlloyPickaxeItem extends PickaxeItem {
    public IndustrialAlloyPickaxeItem(IndustrialAlloyProfile p, Properties props) { super(p.tier, 1, -2.8F, props); }
    @Override public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, Player player) {
        if (!player.isShiftKeyDown() || player.level().isClientSide) return super.onBlockStartBreak(stack, pos, player);
        Level level = player.level();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            BlockPos target = pos.offset(x, 0, z);
            if (level.getBlockState(target).getDestroySpeed(level, target) >= 0) {
                level.destroyBlock(target, true, player);
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
            }
        }
        return super.onBlockStartBreak(stack, pos, player);
    }
}
