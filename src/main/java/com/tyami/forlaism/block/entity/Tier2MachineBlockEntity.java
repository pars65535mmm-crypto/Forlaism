package com.tyami.forlaism.block.entity;

import com.tyami.forlaism.recipe.IndustrialRecipe;
import com.tyami.forlaism.registry.Fluids;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * 共通 Tier 2 加工機械。{@link BaseIndustrialBlockEntity} を継承し、
 * 入力 → 出力 + FO 消費 + FE/t 消費 + 進捗の標準加工ループを提供する。
 *
 * <p>レシピは以下の優先順で解決する:
 * <ol>
 *   <li>JSON データパック {@code forlaism:industrial_processing}（{@code data/forlaism/recipes/}）</li>
 *   <li>後方互換のコンストラクタ引数（inputPredicate + output + maxProgress + ...）フォールバック</li>
 * </ol>
 */
public abstract class Tier2MachineBlockEntity extends BaseIndustrialBlockEntity {

    public static final int ENERGY_CAPACITY = 50000;
    public static final int MAX_ENERGY_RECEIVE = 1000;
    public static final int FLUID_CAPACITY = 10000;

    protected final int maxProgress;
    protected final int energyPerTick;
    protected final int fluidPerOperation;
    protected final Predicate<ItemStack> inputPredicate;
    protected final ItemStack output;
    private final String translationKey;

    protected Tier2MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                      Predicate<ItemStack> inputPredicate, ItemStack output, int maxProgress,
                                      int energyPerTick, int fluidPerOperation, String translationKey) {
        this(type, pos, state, inputPredicate, output, maxProgress, energyPerTick, fluidPerOperation,
                translationKey, ENERGY_CAPACITY, MAX_ENERGY_RECEIVE, FLUID_CAPACITY);
    }

    protected Tier2MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                      Predicate<ItemStack> inputPredicate, ItemStack output, int maxProgress,
                                      int energyPerTick, int fluidPerOperation, String translationKey,
                                      int energyCapacity, int maxEnergyReceive, int fluidCapacity) {
        super(type, pos, state, 1, 1, UPGRADE_SLOTS, energyCapacity, maxEnergyReceive, fluidCapacity);
        this.inputPredicate = inputPredicate;
        this.output = output;
        this.maxProgress = Math.max(1, maxProgress);
        this.energyPerTick = energyPerTick;
        this.fluidPerOperation = fluidPerOperation;
        this.translationKey = translationKey;
    }

    // ---- 名称 / GUI ----

    @Override
    public Component getDisplayName() { return Component.translatable(translationKey); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new com.tyami.forlaism.screen.Tier2MachineMenu(menuType(), id, inv, this, data);
    }

    /** この機械の MenuType。サブクラスで上書き可能。 */
    protected net.minecraft.world.inventory.MenuType<?> menuType() { return menuTypeFor(this); }

    public static net.minecraft.world.inventory.MenuType<?> menuTypeFor(Tier2MachineBlockEntity be) {
        if (be instanceof AlloyMachineBlockEntity) return com.tyami.forlaism.registry.MenuTypes.FORLAISM_ALLOY_MACHINE_MENU.get();
        if (be instanceof ConcentratorBlockEntity) return com.tyami.forlaism.registry.MenuTypes.FORLAISM_CONCENTRATOR_MENU.get();
        return com.tyami.forlaism.registry.MenuTypes.FORLAISM_REACTOR_MENU.get();
    }

    // ---- 液体 ----

    @Override
    protected boolean isFluidValidForTank(FluidStack stack) { return stack.getFluid() == Fluids.FO.get(); }

    // ---- 進捗 / 入力検証 ----

    @Override
    protected boolean isInputValid(int slot, ItemStack stack) { return inputPredicate.test(stack); }

    @Override
    public int getMaxProgress() {
        return getEffectiveMaxProgress(currentMaxProgress());
    }

    /** 進行中の基準となる maxProgress（JSON レシピが優先）。 */
    public int currentMaxProgress() {
        IndustrialRecipe recipe = findRecipe(level, currentInput());
        if (recipe != null) return recipe.processingTime();
        return maxProgress;
    }

    public int currentEnergyPerTick() {
        IndustrialRecipe recipe = findRecipe(level, currentInput());
        int base = recipe != null ? recipe.energyPerTick() : energyPerTick;
        return getEffectiveEnergyPerTick(base);
    }

    public int currentFluidPerOperation() {
        IndustrialRecipe recipe = findRecipe(level, currentInput());
        return recipe != null ? recipe.fluidPerOperation() : fluidPerOperation;
    }

    private ItemStack currentInput() { return itemHandler.getStackInSlot(0); }

    // ---- 後方互換アクセサ ----

    public IItemHandlerModifiable getRawItemHandler() { return itemHandler; }

    protected ItemStack getOutputForInput(ItemStack input) { return output; }

    // ---- メインティック ----

    public static void tick(Level level, BlockPos pos, BlockState state, Tier2MachineBlockEntity machine) {
        if (level.isClientSide) return;

        ItemStack input = machine.itemHandler.getStackInSlot(0);
        ItemStack result = machine.itemHandler.getStackInSlot(1);

        // JSON データパックレシピを優先、なければコンストラクタ指定のフォールバックを使う
        IndustrialRecipe recipe = machine.findRecipe(level, input);

        // 1回の加工で消費する入力個数
        int inputCount = recipe != null ? recipe.inputCount() : 1;

        // 今回の加工結果
        ItemStack operationOutput = recipe != null ? recipe.result() : machine.getOutputForInput(input);

        int effectiveFluidPerOperation = recipe != null ? recipe.fluidPerOperation() : machine.fluidPerOperation;
        int effectiveEnergyPerTick = machine.getEffectiveEnergyPerTick(recipe != null ? recipe.energyPerTick() : machine.energyPerTick);
        int effectiveMaxProgress = machine.getEffectiveMaxProgress(recipe != null ? recipe.processingTime() : machine.maxProgress);

        // 液体入力（JSON レシピの fluid_input）
        FluidStack requiredFluid = recipe != null ? recipe.fluidInput() : null;
        int fluidCost = requiredFluid != null ? requiredFluid.getAmount() : effectiveFluidPerOperation;

        boolean canOutput = canFit(machine.itemHandler, 1, operationOutput);

        boolean inputOk = !input.isEmpty()
                && (recipe != null ? recipe.matchesInput(input) : machine.inputPredicate.test(input))
                && input.getCount() >= inputCount;

        boolean fluidOk = machine.fluidTank.getFluidAmount() >= fluidCost
                && (requiredFluid == null || machine.fluidTank.getFluid().isFluidEqual(requiredFluid) || machine.fluidTank.isEmpty());

        boolean energyOk = machine.energyStorage.getEnergyStored() >= effectiveEnergyPerTick;

        // 液体出力スペース確認（JSON レシピの fluid_output）
        FluidStack fluidOutput = recipe != null ? recipe.fluidOutput() : null;
        boolean fluidOutputOk = fluidOutput == null
                || machine.fluidTank.getCapacity() - machine.fluidTank.getFluidAmount() >= fluidOutput.getAmount();

        if (inputOk && canOutput && fluidOk && energyOk && fluidOutputOk) {

            machine.energyStorage.extractEnergyInternal(effectiveEnergyPerTick, false);

            machine.progress++;

            if (machine.progress >= effectiveMaxProgress) {
                // 入力消費
                machine.itemHandler.extractItem(0, inputCount, false);

                // 液体入力消費
                if (fluidCost > 0) {
                    machine.fluidTank.drain(fluidCost, IFluidHandler.FluidAction.EXECUTE);
                }

                // アイテム出力
                insertOutput(machine.itemHandler, 1, operationOutput);

                // 副産物（確率）
                if (recipe != null && !recipe.byproduct().isEmpty()
                        && level.random.nextFloat() < recipe.byproductChance()) {
                    insertOutput(machine.itemHandler, 1, recipe.byproduct());
                }

                // 液体出力
                if (fluidOutput != null) {
                    machine.fluidTank.fill(fluidOutput.copy(), IFluidHandler.FluidAction.EXECUTE);
                }

                machine.progress = 0;
            }

            setChanged(level, pos, state);

        } else if (machine.progress > 0) {
            machine.progress = 0;
            setChanged(level, pos, state);
        }

        // 自動搬出
        machine.ejectOutputs(level, pos);
    }

    private static boolean canFit(IItemHandlerModifiable handler, int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        ItemStack existing = handler.getStackInSlot(slot);
        if (existing.isEmpty()) return true;
        if (!ItemStack.isSameItemSameTags(existing, stack)) return false;
        return existing.getCount() + stack.getCount() <= existing.getMaxStackSize();
    }

    private static void insertOutput(IItemHandlerModifiable handler, int slot, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack existing = handler.getStackInSlot(slot);
        if (existing.isEmpty()) {
            handler.setStackInSlot(slot, stack.copy());
        } else if (ItemStack.isSameItemSameTags(existing, stack)) {
            existing.grow(stack.getCount());
            handler.setStackInSlot(slot, existing);
        }
    }
}
