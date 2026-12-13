package com.tyami.forlaism.screen;

import com.tyami.forlaism.block.entity.BaseIndustrialBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.SlotItemHandler;

import java.util.List;

/**
 * 工業機械の統一基底メニュー。
 *
 * <p>入力スロット + 出力スロット（取り出しのみ）+ アップグレードスロット（共通3枠）+
 * プレイヤーインベントリ + {@link ContainerData} 同期 + 汎用 quickMove を提供する。
 *
 * <p>ContainerData レイアウト（{@link BaseIndustrialBlockEntity} と一致）:
 * <ul>
 *   <li>0: progress</li>
 *   <li>1: maxProgress（実効値、アップグレード込み）</li>
 *   <li>2: FE stored</li>
 *   <li>3: FE max</li>
 *   <li>4: fluid amount mB</li>
 *   <li>5: fluid capacity mB</li>
 * </ul>
 */
public abstract class BaseIndustrialMenu extends AbstractContainerMenu {

    public static final int DATA_COUNT = 7;
    public static final int IMAGE_WIDTH = 176;
    public static final int PLAYER_INVENTORY_Y = 84;
    public static final int HOTBAR_Y = 142;

    protected final BaseIndustrialBlockEntity blockEntity;
    protected final Level level;
    protected final ContainerData data;

    protected final int machineSlotCount;
    protected final int firstMachineSlot = 0;
    protected final int firstPlayerSlot;

    protected BaseIndustrialMenu(MenuType<?> type, int id, Inventory playerInventory,
                                 BaseIndustrialBlockEntity blockEntity, ContainerData data,
                                 int inputX, int inputY, int outputX, int outputY,
                                 int upgradeX, int upgradeY) {
        super(type, id);
        this.blockEntity = blockEntity;
        this.level = playerInventory.player.level();
        this.data = data;

        int inputs = blockEntity.getInputSlots();
        int outputs = blockEntity.getOutputSlots();
        int upgrades = blockEntity.getUpgradeSlots();
        var handler = blockEntity.getItemHandler();

        checkContainerSize(playerInventory, 1);

        int slot = 0;
        // 入力スロット
        for (int i = 0; i < inputs; i++) {
            addSlot(new SlotItemHandler(handler, slot++, inputX + i * 18, inputY));
        }
        // 出力スロット（取り出しのみ）
        for (int i = 0; i < outputs; i++) {
            addSlot(new OutputSlot(handler, slot++, outputX + i * 18, outputY));
        }
        // アップグレードスロット（共通、縦に並べる）
        for (int i = 0; i < upgrades; i++) {
            addSlot(new UpgradeSlot(handler, slot++, upgradeX, upgradeY + i * 18));
        }

        this.machineSlotCount = slot;
        this.firstPlayerSlot = slot;

        addPlayerInventory(playerInventory, PLAYER_INVENTORY_Y);
        addPlayerHotbar(playerInventory, HOTBAR_Y);
        addDataSlots(data);
    }

    /** 簡易コンストラクタ（標準レイアウト）。 */
    protected BaseIndustrialMenu(MenuType<?> type, int id, Inventory playerInventory,
                                 BaseIndustrialBlockEntity blockEntity, ContainerData data) {
        this(type, id, playerInventory, blockEntity, data, 44, 35, 116, 35, IMAGE_WIDTH - 18, 12);
    }

    /** クライアント側用の空 ContainerData。 */
    protected static ContainerData emptyData() { return new SimpleContainerData(DATA_COUNT); }

    public BaseIndustrialBlockEntity getBlockEntity() { return blockEntity; }

    // ---- 同期データアクセス ----

    public boolean isCrafting() { return data.get(0) > 0; }

    public int getProgress() { return data.get(0); }

    public int getMaxProgress() { return data.get(1); }

    public int getScaledProgress() { return data.get(1) == 0 ? 0 : data.get(0) * 24 / data.get(1); }

    public int getEnergyStored() { return data.get(2); }

    public int getMaxEnergyStored() { return data.get(3); }

    public int getFluidAmount() { return data.get(4); }

    public int getFluidCapacity() { return data.get(5); }

    public int getScaledEnergy() { return getMaxEnergyStored() == 0 ? 0 : (int) ((long) getEnergyStored() * 52 / getMaxEnergyStored()); }

    public int getScaledFluid() { return getFluidCapacity() == 0 ? 0 : getFluidAmount() * 52 / getFluidCapacity(); }

    /** 自動搬出が有効か（アップグレード込み）。 */
    public boolean isAutoEject() { return data.get(6) != 0; }

    // ---- quickMove ----

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot sourceSlot = slots.get(index);
        if (sourceSlot == null || !sourceSlot.hasItem()) return ItemStack.EMPTY;
        ItemStack sourceStack = sourceSlot.getItem();
        ItemStack copyOfSourceStack = sourceStack.copy();

        int playerEnd = firstPlayerSlot + 36;

        if (index < firstPlayerSlot) {
            // 機械スロット -> プレイヤー
            if (!moveItemStackTo(sourceStack, firstPlayerSlot, playerEnd, true)) return ItemStack.EMPTY;
        } else {
            // プレイヤー -> 機械（アップグレードはアップグレードスロット優先）
            boolean moved = false;
            if (blockEntity.isValidUpgrade(sourceStack)) {
                int upStart = firstMachineSlot + blockEntity.getInputSlots() + blockEntity.getOutputSlots();
                int upEnd = upStart + blockEntity.getUpgradeSlots();
                moved = moveItemStackTo(sourceStack, upStart, upEnd, false);
            }
            if (!moved) {
                moved = moveItemStackTo(sourceStack, firstMachineSlot, firstMachineSlot + blockEntity.getInputSlots(), false);
            }
            if (!moved) return ItemStack.EMPTY;
        }

        if (sourceStack.isEmpty()) sourceSlot.set(ItemStack.EMPTY);
        else sourceSlot.setChanged();
        sourceSlot.onTake(player, sourceStack);
        return copyOfSourceStack;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(level, blockEntity.getBlockPos()),
                player, blockEntity.getBlockState().getBlock());
    }

    // ---- ヘルパ ----

    public List<Slot> machineSlots() { return slots.subList(0, machineSlotCount); }

    protected void addPlayerInventory(Inventory playerInventory, int y) {
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, y + row * 18));
            }
        }
    }

    protected void addPlayerHotbar(Inventory playerInventory, int y) {
        for (int col = 0; col < 9; ++col) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, y));
        }
    }
}
