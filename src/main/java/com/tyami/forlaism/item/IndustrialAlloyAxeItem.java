package com.tyami.forlaism.item;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import java.util.ArrayDeque;
import java.util.HashSet;

public final class IndustrialAlloyAxeItem extends AxeItem {
    private final IndustrialAlloyProfile profile;
    public IndustrialAlloyAxeItem(IndustrialAlloyProfile p, Properties props) { super(p.tier, p.axeDamage, -3.0F, props); this.profile = p; }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (profile.ability != IndustrialAlloyProfile.Ability.EMBER_FELL || context.getLevel().isClientSide) return super.useOn(context);
        BlockPos origin = context.getClickedPos();
        if (!context.getLevel().getBlockState(origin).is(BlockTags.LOGS)) return super.useOn(context);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        HashSet<BlockPos> seen = new HashSet<>(); open.add(origin);
        int broken = 0;
        while (!open.isEmpty() && broken < 64) {
            BlockPos pos = open.removeFirst();
            if (!seen.add(pos) || !context.getLevel().getBlockState(pos).is(BlockTags.LOGS)) continue;
            context.getLevel().destroyBlock(pos, true, context.getPlayer()); broken++;
            for (BlockPos next : BlockPos.withinManhattan(pos, 1, 1, 1)) if (!seen.contains(next)) open.add(next);
        }
        context.getItemInHand().hurtAndBreak(broken, context.getPlayer(), p -> p.broadcastBreakEvent(context.getHand()));
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
