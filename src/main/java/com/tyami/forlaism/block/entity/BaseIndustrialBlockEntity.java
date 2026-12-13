package com.tyami.forlaism.block.entity;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.recipe.IndustrialRecipe;
import com.tyami.forlaism.registry.Items;
import com.tyami.forlaism.registry.ModRecipes;
import com.tyami.forlaism.util.CustomEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Predicate;

/**
 * すべての工業機械の統一基底クラス。
 *
 * <p>提供するもの:
 * <ul>
 *   <li>エネルギー（FE, {@link CustomEnergyStorage}）</li>
 *   <li>液体（{@link FluidTank}）</li>
 *   <li>アイテム I/O（入力スロット + 出力スロット + アップグレードスロット）</li>
 *   <li>進捗（progress / maxProgress）</li>
 *   <li>アップグレードスロット（共通 3 枠: 速度 / 効率 / 搬出自動化）</li>
 *   <li>面ごとの搬入/搬出設定（{@link SideMode}）+ 自動搬出トグル</li>
 *   <li>Forge Capability（{@link ForgeCapabilities#ITEM_HANDLER} /
 *       {@link ForgeCapabilities#FLUID_HANDLER} / {@link ForgeCapabilities#ENERGY}）の完全対応</li>
 *   <li>JSON データパックレシピ（{@link IndustrialRecipe}, {@code forlaism:industrial_processing}）の検索</li>
 * </ul>
 */
public abstract class BaseIndustrialBlockEntity extends BlockEntity implements MenuProvider {

    /** 共通アップグレードスロット数（速度 / 効率 / 搬出自動化）。 */
    public static final int UPGRADE_SLOTS = 3;

    /** 面ごとの搬入/搬出モード。 */
    public enum SideMode {
        /** 搬入・搬出とも不可。 */
        NONE,
        /** 搬入のみ可。 */
        INPUT,
        /** 搬出のみ可。 */
        OUTPUT,
        /** 搬入・搬出両方可。 */
        BOTH,
        /** 燃料・液体の搬入のみ可（アイテム出力は不可）。 */
        FUEL;

        public boolean canInsert() { return this == INPUT || this == BOTH || this == FUEL; }
        public boolean canExtract() { return this == OUTPUT || this == BOTH; }
    }

    protected final int inputSlots;
    protected final int outputSlots;
    protected final int upgradeSlots;

    /** アップグレードスロットはインベントリ末尾。 */
    protected final ItemStackHandler itemHandler;
    protected CustomEnergyStorage energyStorage;
    protected final FluidTank fluidTank;

    protected int progress;
    protected final net.minecraft.world.inventory.ContainerData data;

    private final EnumMap<Direction, SideMode> sideModes = new EnumMap<>(Direction.class);
    private boolean autoEject;

    private LazyOptional<IItemHandler> itemCapability = LazyOptional.empty();
    private LazyOptional<IEnergyStorage> energyCapability = LazyOptional.empty();
    private LazyOptional<IFluidHandler> fluidCapability = LazyOptional.empty();
    private final EnumMap<Direction, LazyOptional<IItemHandler>> sidedItemCaps = new EnumMap<>(Direction.class);
    private final EnumMap<Direction, LazyOptional<IFluidHandler>> sidedFluidCaps = new EnumMap<>(Direction.class);

    protected BaseIndustrialBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                        int inputSlots, int outputSlots, int upgradeSlots,
                                        int energyCapacity, int maxEnergyReceive, int fluidCapacity) {
        super(type, pos, state);
        this.inputSlots = Math.max(0, inputSlots);
        this.outputSlots = Math.max(0, outputSlots);
        this.upgradeSlots = Math.max(0, upgradeSlots);

        for (Direction d : Direction.values()) {
            sideModes.put(d, defaultSideMode(d));
            sidedItemCaps.put(d, LazyOptional.empty());
            sidedFluidCaps.put(d, LazyOptional.empty());
        }

        int totalSlots = this.inputSlots + this.outputSlots + this.upgradeSlots;
        this.itemHandler = new ItemStackHandler(totalSlots) {
            @Override
            protected void onContentsChanged(int slot) { setChanged(); }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                if (slot < inputSlots) return isInputValid(slot, stack);
                if (slot < inputSlots + outputSlots) return false; // 出力スロットは自動充填のみ
                return isValidUpgrade(stack); // アップグレードスロット
            }
        };

        this.energyStorage = new CustomEnergyStorage(Math.max(1, energyCapacity), Math.max(0, maxEnergyReceive));
        this.fluidTank = new FluidTank(Math.max(0, fluidCapacity)) {
            @Override
            protected void onContentsChanged() { setChanged(); }

            @Override
            public boolean isFluidValid(FluidStack stack) { return isFluidValidForTank(stack); }
        };

        this.data = new net.minecraft.world.inventory.ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> getMaxProgress();
                    case 2 -> energyStorage.getEnergyStored();
                    case 3 -> energyStorage.getMaxEnergyStored();
                    case 4 -> fluidTank.getFluidAmount();
                    case 5 -> fluidTank.getCapacity();
                    case 6 -> isAutoEject() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) progress = value;
                else if (index == 2) energyStorage.setEnergy(value);
            }

            @Override
            public int getCount() { return 7; }
        };
    }

    /** GUI 同期用 ContainerData。 */
    public net.minecraft.world.inventory.ContainerData getData() { return data; }

    // ---- サブクラス向けフック ----

    /** 入力スロットへの投入可否。 */
    protected boolean isInputValid(int slot, ItemStack stack) { return true; }

    /** タンクへの液体投入可否。デフォルトは何でも可。 */
    protected boolean isFluidValidForTank(FluidStack stack) { return true; }

    /** デフォルトの面モード。上面=入力、下面=出力、側面=燃料/液体（両方可）だが、後方互換のため BOTH。 */
    protected SideMode defaultSideMode(Direction direction) { return SideMode.BOTH; }

    public static boolean isUpgradeItem(ItemStack stack) {
        return stack.is(Items.SPEED_UPGRADE.get())
                || stack.is(Items.EFFICIENCY_UPGRADE.get())
                || stack.is(Items.EJECT_UPGRADE.get())
                || stack.is(Items.RANK_UPGRADE.get());
    }

    /** アップグレードスロットに入れられるアイテムか。 */
    public boolean isValidUpgrade(ItemStack stack) {
        return isUpgradeItem(stack);
    }

    /** 工業レシピの対象機械 ID（ブロック ID）。 */
    public String getMachineId() {
        BlockState state = getBlockState();
        ResourceLocation key = state == null ? null : ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key == null ? Forlaism.MOD_ID + ":unknown" : key.toString();
    }

    // ---- アップグレード ----

    public int getUpgradeSlots() { return upgradeSlots; }

    public int getInputSlots() { return inputSlots; }

    public int getOutputSlots() { return outputSlots; }

    /** アップグレード領域で、指定アイテムが何個入っているか。 */
    public int countUpgrade(net.minecraft.world.item.Item item) {
        int count = 0;
        int start = inputSlots + outputSlots;
        for (int i = start; i < start + upgradeSlots; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    /** 速度モジュール個数。 */
    public int getSpeedUpgrades() { return countUpgrade(Items.SPEED_UPGRADE.get()); }

    /** 効率モジュール個数。 */
    public int getEfficiencyUpgrades() { return countUpgrade(Items.EFFICIENCY_UPGRADE.get()); }

    /** 搬出自動化モジュールが入っているか。 */
    public boolean hasEjectUpgrade() { return countUpgrade(Items.EJECT_UPGRADE.get()) > 0; }

    /** ランクモジュール個数。 */
    public int getRankUpgrades() { return countUpgrade(Items.RANK_UPGRADE.get()); }

    /** 速度・ランクモジュール込みの実処理時間。 */
    public int getEffectiveMaxProgress(int baseMaxProgress) {
        int speed = getSpeedUpgrades();
        int rank = getRankUpgrades();
        return Math.max(1, (int) Math.ceil(baseMaxProgress / (1.0 + 0.5 * speed + 0.35 * rank)));
    }

    /** 効率・速度・ランクモジュール込みの実 FE/t。速度で消費増、効率とランクで消費減。 */
    public int getEffectiveEnergyPerTick(int baseEnergyPerTick) {
        int speed = getSpeedUpgrades();
        int efficiency = getEfficiencyUpgrades();
        int rank = getRankUpgrades();
        double multiplier = (1.0 + 0.5 * speed) * Math.max(0.1, 1.0 - 0.15 * efficiency - 0.10 * rank);
        return Math.max(0, (int) Math.ceil(baseEnergyPerTick * multiplier));
    }

    // ---- 自動搬出 ----

    public boolean isAutoEject() { return autoEject || hasEjectUpgrade(); }

    public boolean isAutoEjectToggleEnabled() { return autoEject; }

    public void setAutoEject(boolean autoEject) { this.autoEject = autoEject; setChanged(); syncToClient(); }

    public boolean toggleAutoEject() { this.autoEject = !this.autoEject; setChanged(); syncToClient(); return this.autoEject; }

    /** ブロック更新パケットをクライアントへ送信して表示状態を同期する。 */
    protected void syncToClient() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** 出力スロットの内容を隣接ブロック（チェスト/機械等）へ自動プッシュする。 */
    public void ejectOutputs(Level level, BlockPos pos) {
        if (level == null || level.isClientSide || outputSlots <= 0) return;
        if (!isAutoEject()) return;

        for (Direction direction : Direction.values()) {
            if (!sideModes.get(direction).canExtract()) continue;
            BlockPos targetPos = pos.relative(direction);
            LazyOptional<IItemHandler> target = null;
            var targetEntity = level.getBlockEntity(targetPos);
            if (targetEntity != null) {
                target = targetEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, direction.getOpposite());
            }
            if (target == null || !target.isPresent()) continue;
            IItemHandler handler = target.orElse(null);
            if (handler == null) continue;

            for (int out = inputSlots; out < inputSlots + outputSlots; out++) {
                ItemStack stack = itemHandler.getStackInSlot(out);
                if (stack.isEmpty()) continue;
                ItemStack remaining = stack.copy();
                for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
                    remaining = handler.insertItem(slot, remaining, false);
                }
                itemHandler.setStackInSlot(out, remaining);
            }
        }
    }

    // ---- 面ごとの搬入/搬出設定 ----

    public SideMode getSideMode(Direction direction) { return sideModes.getOrDefault(direction, SideMode.BOTH); }

    public void setSideMode(Direction direction, SideMode mode) {
        if (direction == null || mode == null) return;
        sideModes.put(direction, mode);
        setChanged();
        syncToClient();
    }

    /** 面モードを巡回切り替え。 */
    public SideMode cycleSideMode(Direction direction) {
        SideMode[] values = SideMode.values();
        SideMode next = values[(getSideMode(direction).ordinal() + 1) % values.length];
        setSideMode(direction, next);
        return next;
    }

    // ---- 進捗 ----

    public int getProgress() { return progress; }

    public void setProgress(int progress) { this.progress = progress; }

    public int getMaxProgress() { return 1; }

    public CustomEnergyStorage getEnergyStorage() { return energyStorage; }

    public FluidTank getFluidTank() { return fluidTank; }

    public ItemStackHandler getItemHandler() { return itemHandler; }

    // ---- レシピ検索（JSON データパック + 後方互換） ----

    /** この機械・この入力に合致する JSON 工業レシピを探す。 */
    @Nullable
    public IndustrialRecipe findRecipe(@Nullable Level level, ItemStack input) {
        if (level == null || input.isEmpty()) return null;
        String machineId = getMachineId();
        List<IndustrialRecipe> recipes = level.getRecipeManager().getAllRecipesFor(ModRecipes.INDUSTRIAL_PROCESSING.get());
        for (IndustrialRecipe recipe : recipes) {
            if (recipe.forMachine(machineId) && recipe.matchesInput(input)) return recipe;
        }
        return null;
    }

    // ---- Capability ----

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (side == null) return itemCapability.cast();
            LazyOptional<IItemHandler> sided = sidedItemCaps.get(side);
            return (sided == null ? itemCapability : sided).cast();
        }
        if (cap == ForgeCapabilities.ENERGY) return energyCapability.cast();
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            if (side == null) return fluidCapability.cast();
            LazyOptional<IFluidHandler> sided = sidedFluidCaps.get(side);
            return (sided == null ? fluidCapability : sided).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        itemCapability = LazyOptional.of(() -> itemHandler);
        energyCapability = LazyOptional.of(() -> energyStorage);
        fluidCapability = LazyOptional.of(() -> fluidTank);
        for (Direction d : Direction.values()) {
            sidedItemCaps.put(d, LazyOptional.of(() -> new SidedItemHandler(this, d)));
            sidedFluidCaps.put(d, LazyOptional.of(() -> new SidedFluidHandler(this, d)));
        }
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag() {
        net.minecraft.nbt.CompoundTag tag = super.getUpdateTag();
        // saveAdditional を通して状態をクライアントへ
        saveAdditional(tag);
        return tag;
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        // itemCapability / energyCapability / fluidCapability はコンストラクタで生成するため破棄しない。
        // 面別ラッパは onLoad で生成するためここで破棄する。
        for (Direction d : Direction.values()) {
            LazyOptional<IItemHandler> item = sidedItemCaps.get(d);
            LazyOptional<IFluidHandler> fluid = sidedFluidCaps.get(d);
            if (item != null) item.invalidate();
            if (fluid != null) fluid.invalidate();
        }
    }

    // ---- NBT ----

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("inventory", itemHandler.serializeNBT());
        tag.putInt("energy", energyStorage.getEnergyStored());
        tag.putInt("progress", progress);
        fluidTank.writeToNBT(tag);
        CompoundTag sides = new CompoundTag();
        for (Direction d : Direction.values()) sides.putString(d.getName(), getSideMode(d).name());
        tag.put("sideModes", sides);
        tag.putBoolean("autoEject", autoEject);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        itemHandler.deserializeNBT(tag.getCompound("inventory"));
        energyStorage.setEnergy(tag.getInt("energy"));
        progress = tag.getInt("progress");
        fluidTank.readFromNBT(tag);
        CompoundTag sides = tag.getCompound("sideModes");
        for (Direction d : Direction.values()) {
            String name = sides.getString(d.getName());
            if (!name.isEmpty()) {
                try { sideModes.put(d, SideMode.valueOf(name)); } catch (IllegalArgumentException ignored) { }
            }
        }
        autoEject = tag.getBoolean("autoEject");
    }

    /** ブロック破壊時にインベントリ内容をドロップ。 */
    public void drops() {
        if (level == null) return;
        SimpleContainer container = new SimpleContainer(itemHandler.getSlots());
        for (int i = 0; i < itemHandler.getSlots(); i++) container.setItem(i, itemHandler.getStackInSlot(i));
        Containers.dropContents(level, worldPosition, container);
    }

    // ---- 面別ラッパ ----

    /** 面ごとの搬入/搬出制限を適用する IItemHandler ラッパ。入力は入力スロット、出力は出力スロットのみ。 */
    public static final class SidedItemHandler implements IItemHandler {
        private final BaseIndustrialBlockEntity owner;
        private final Direction side;

        public SidedItemHandler(BaseIndustrialBlockEntity owner, Direction side) {
            this.owner = owner;
            this.side = side;
        }

        private SideMode mode() { return owner.getSideMode(side); }

        private boolean isInputSlot(int slot) { return slot >= 0 && slot < owner.inputSlots; }

        private boolean isOutputSlot(int slot) {
            return slot >= owner.inputSlots && slot < owner.inputSlots + owner.outputSlots;
        }

        @Override public int getSlots() { return owner.inputSlots + owner.outputSlots; }

        @Override public @NotNull ItemStack getStackInSlot(int slot) { return owner.itemHandler.getStackInSlot(slot); }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!mode().canInsert()) return stack;
            if (!isInputSlot(slot)) return stack; // アイテムは入力スロットのみ搬入可
            return owner.itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!mode().canExtract()) return ItemStack.EMPTY;
            if (!isOutputSlot(slot)) return ItemStack.EMPTY; // 出力スロットのみ搬出可
            return owner.itemHandler.extractItem(slot, amount, simulate);
        }

        @Override public int getSlotLimit(int slot) { return owner.itemHandler.getSlotLimit(slot); }

        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return mode().canInsert() && isInputSlot(slot) && owner.itemHandler.isItemValid(slot, stack);
        }
    }

    /** 面ごとの搬入/搬出制限を適用する IFluidHandler ラッパ。 */
    public static final class SidedFluidHandler implements IFluidHandler {
        private final BaseIndustrialBlockEntity owner;
        private final Direction side;

        public SidedFluidHandler(BaseIndustrialBlockEntity owner, Direction side) {
            this.owner = owner;
            this.side = side;
        }

        private SideMode mode() { return owner.getSideMode(side); }

        @Override public int getTanks() { return owner.fluidTank.getTanks(); }

        @Override public @NotNull FluidStack getFluidInTank(int tank) { return owner.fluidTank.getFluidInTank(tank); }

        @Override public int getTankCapacity(int tank) { return owner.fluidTank.getTankCapacity(tank); }

        @Override public boolean isFluidValid(int tank, @NotNull FluidStack stack) { return owner.fluidTank.isFluidValid(tank, stack); }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!mode().canInsert()) return 0;
            return owner.fluidTank.fill(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (!mode().canExtract()) return FluidStack.EMPTY;
            return owner.fluidTank.drain(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            if (!mode().canExtract()) return FluidStack.EMPTY;
            return owner.fluidTank.drain(maxDrain, action);
        }
    }

    /** IItemHandlerModifiable へのアクセスが必要な場合のヘルパ。 */
    public IItemHandlerModifiable getModifiableItemHandler() { return itemHandler; }

    /** 述語に合致する最初の入力スロット番号を返す（無ければ -1）。 */
    public int findInputSlot(Predicate<ItemStack> predicate) {
        for (int i = 0; i < inputSlots; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && predicate.test(stack)) return i;
        }
        return -1;
    }
}
