package com.tyami.forlaism.block.entity;

import com.tyami.forlaism.registry.BlockEntities;
import com.tyami.forlaism.registry.Items;
import com.tyami.forlaism.screen.SlumberGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 微睡生成機 BlockEntity。
 * 644秒 (12,880 tick) で 1つ「微睡む九十九の夢」を生成する。
 * アップグレード（速度 / 効率 / 搬出 / ランク）に対応。
 */
public class SlumberGeneratorBlockEntity extends BaseIndustrialBlockEntity {

    public static final int BASE_MAX_PROGRESS = 644 * 20; // 12,880 ticks = 644 秒
    public static final int BASE_ENERGY_PER_TICK = 40;
    public static final int ENERGY_CAPACITY = 200_000;
    public static final int MAX_ENERGY_RECEIVE = 10_000;

    public SlumberGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.SLUMBER_GENERATOR.get(), pos, state,
                0, 1, UPGRADE_SLOTS, ENERGY_CAPACITY, MAX_ENERGY_RECEIVE, 0);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.forlaism.slumber_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new SlumberGeneratorMenu(id, inv, this, data);
    }

    @Override
    public int getMaxProgress() {
        return getEffectiveMaxProgress(BASE_MAX_PROGRESS);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SlumberGeneratorBlockEntity be) {
        if (level.isClientSide) return;

        boolean changed = false;
        int effectiveMax = be.getMaxProgress();
        int energyPerTick = be.getEffectiveEnergyPerTick(BASE_ENERGY_PER_TICK);

        if (be.canOutput() && be.energyStorage.getEnergyStored() >= energyPerTick) {
            be.energyStorage.extractEnergyInternal(energyPerTick, false);
            be.progress++;
            changed = true;

            if (be.progress >= effectiveMax) {
                be.produceMadoromu();
                be.progress = 0;
            }
        } else if (!be.canOutput() && be.progress > 0) {
            be.progress = 0;
            changed = true;
        }

        be.ejectOutputs(level, pos);
        if (changed) setChanged(level, pos, state);
    }

    private boolean canOutput() {
        ItemStack out = itemHandler.getStackInSlot(0);
        if (out.isEmpty()) return true;
        return out.is(Items.MADOROMU.get()) && out.getCount() < out.getMaxStackSize();
    }

    private void produceMadoromu() {
        ItemStack out = itemHandler.getStackInSlot(0);
        if (out.isEmpty()) {
            itemHandler.setStackInSlot(0, new ItemStack(Items.MADOROMU.get(), 1));
        } else if (out.is(Items.MADOROMU.get()) && out.getCount() < out.getMaxStackSize()) {
            out.grow(1);
        }
    }
}
