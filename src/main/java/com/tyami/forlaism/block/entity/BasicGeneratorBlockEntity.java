package com.tyami.forlaism.block.entity;

import com.tyami.forlaism.registry.BlockEntities;
import com.tyami.forlaism.util.CustomEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 基本発電機（Tier 1）。石炭・木炭・溶岩等のわかりやすい燃料で発電する。
 * 内部蓄電 + 全面出力。FE/t は 10〜60 帯（既定 {@link #FE_PER_TICK}）。
 */
public class BasicGeneratorBlockEntity extends BlockEntity {

    public static final int ENERGY_CAPACITY = 10_000; // Tier1 目安
    public static final int FE_PER_TICK = 40;         // 10〜60 FE/t 帯
    public static final int MAX_EXTRACT = 1000;

    protected final ItemStackHandler fuelHandler = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return isFuel(stack); }
    };

    protected CustomEnergyStorage energyStorage = new CustomEnergyStorage(ENERGY_CAPACITY, 0, MAX_EXTRACT);

    protected int burnTime;
    protected int burnDuration;

    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.empty();
    private LazyOptional<IItemHandler> itemCap = LazyOptional.empty();

    public BasicGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.BASIC_GENERATOR.get(), pos, state);
    }

    public static boolean isFuel(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.LAVA_BUCKET)) return true; // 溶岩バケツも燃料
        return ForgeHooks.getBurnTime(stack, null) > 0; // 石炭・木炭・木材等
    }

    public static int fuelBurnTime(ItemStack stack) {
        if (stack.is(Items.LAVA_BUCKET)) return 20_000; // 溶岩は長燃焼
        int t = ForgeHooks.getBurnTime(stack, null);
        return t > 0 ? t : 0;
    }

    public boolean isBurning() { return burnTime > 0; }

    public CustomEnergyStorage getEnergyStorage() { return energyStorage; }

    public ItemStackHandler getFuelHandler() { return fuelHandler; }

    public static void tick(Level level, BlockPos pos, BlockState state, BasicGeneratorBlockEntity gen) {
        if (level.isClientSide) return;

        boolean changed = false;

        if (gen.burnTime <= 0 && gen.energyStorage.getEnergyStored() < gen.energyStorage.getMaxEnergyStored()) {
            ItemStack fuel = gen.fuelHandler.getStackInSlot(0);
            int duration = fuelBurnTime(fuel);
            if (duration > 0) {
                // 溶岩バケツは空バケツを返す
                if (fuel.is(Items.LAVA_BUCKET)) gen.fuelHandler.setStackInSlot(0, new ItemStack(Items.BUCKET));
                else fuel.shrink(1);
                gen.burnTime = duration;
                gen.burnDuration = duration;
                changed = true;
            }
        }

        if (gen.burnTime > 0 && gen.energyStorage.getEnergyStored() < gen.energyStorage.getMaxEnergyStored()) {
            gen.burnTime--;
            gen.energyStorage.receiveEnergyInternal(FE_PER_TICK, false);
            changed = true;
        }

        if (pushEnergy(level, pos, gen)) changed = true;

        if (changed) gen.setChanged();
    }

    /** 全面で隣接の IEnergyStorage へ FE をプッシュ。 */
    private static boolean pushEnergy(Level level, BlockPos pos, BasicGeneratorBlockEntity gen) {
        if (gen.energyStorage.getEnergyStored() <= 0) return false;
        boolean moved = false;
        for (Direction dir : Direction.values()) {
            int available = gen.energyStorage.extractEnergy(MAX_EXTRACT, true);
            if (available <= 0) break;
            var target = level.getBlockEntity(pos.relative(dir));
            if (target == null) continue;
            LazyOptional<IEnergyStorage> cap = target.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite());
            if (!cap.isPresent()) continue;
            IEnergyStorage storage = cap.orElse(null);
            if (storage == null || !storage.canReceive()) continue;
            int accepted = storage.receiveEnergy(available, false);
            if (accepted > 0) {
                gen.energyStorage.extractEnergy(accepted, false);
                moved = true;
            }
        }
        return moved;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) return itemCap.cast();
        return super.getCapability(cap, side);
    }

    @Override public void onLoad() { super.onLoad(); energyCap = LazyOptional.of(() -> energyStorage); itemCap = LazyOptional.of(() -> fuelHandler); }

    @Override public void invalidateCaps() { super.invalidateCaps(); energyCap.invalidate(); itemCap.invalidate(); }

    @Override protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("fuel", fuelHandler.serializeNBT());
        tag.putInt("energy", energyStorage.getEnergyStored());
        tag.putInt("burnTime", burnTime);
        tag.putInt("burnDuration", burnDuration);
    }

    @Override public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        fuelHandler.deserializeNBT(tag.getCompound("fuel"));
        energyStorage.setEnergy(tag.getInt("energy"));
        burnTime = tag.getInt("burnTime");
        burnDuration = tag.getInt("burnDuration");
    }

    public void drops() {
        if (level == null) return;
        net.minecraft.world.Containers.dropContents(level, worldPosition, new net.minecraft.world.SimpleContainer(fuelHandler.getStackInSlot(0)));
    }
}
