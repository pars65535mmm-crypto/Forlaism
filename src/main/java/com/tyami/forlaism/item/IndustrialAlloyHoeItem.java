package com.tyami.forlaism.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;

public final class IndustrialAlloyHoeItem extends HoeItem {
    private final IndustrialAlloyProfile profile;
    public IndustrialAlloyHoeItem(IndustrialAlloyProfile p, Properties props) { super(p.tier, -4, 0.0F, props); this.profile = p; }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (profile.ability != IndustrialAlloyProfile.Ability.VOID_TILL || context.getLevel().isClientSide) return super.useOn(context);
        BlockPos center = context.getClickedPos(); int changed = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos pos = center.offset(x, 0, z);
            if (context.getLevel().getBlockState(pos).is(Blocks.DIRT) || context.getLevel().getBlockState(pos).is(Blocks.GRASS_BLOCK) || context.getLevel().getBlockState(pos).is(Blocks.COARSE_DIRT)) {
                context.getLevel().setBlock(pos, Blocks.FARMLAND.defaultBlockState(), 11); changed++;
            }
        }
        if (changed > 0) context.getItemInHand().hurtAndBreak(changed, context.getPlayer(), p -> p.broadcastBreakEvent(context.getHand()));
        return changed > 0 ? InteractionResult.sidedSuccess(false) : super.useOn(context);
    }
}
