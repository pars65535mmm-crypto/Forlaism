package com.tyami.forlaism.screen;

import com.tyami.forlaism.block.entity.AltarBlockEntity;
import com.tyami.forlaism.recipe.AltarCraftRecipe;
import com.tyami.forlaism.recipe.AltarCraftRecipeManager;
import com.tyami.forlaism.registry.Blocks;
import com.tyami.forlaism.registry.MenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 儀式祭壇 7x7 クラフト用 ContainerMenu。
 *
 * スロット構成:
 *   0〜48: 7x7 グリッド (49スロット)
 *   49: クラフト結果スロット (1スロット)
 *   50〜76: プレイヤーメインインベントリ (27スロット)
 *   77〜85: プレイヤーホットバー (9スロット)
 */
public class AltarCraftMenu extends AbstractContainerMenu {

    public static final int GRID_SIZE = 7;
    public static final int GRID_SLOTS = 49;
    public static final int RESULT_SLOT = 49;

    public static final int INV_START = 50;
    public static final int INV_END = 77;
    public static final int HOTBAR_START = 77;
    public static final int HOTBAR_END = 86;

    private final AltarBlockEntity altar;
    private final Level level;
    private final Player player;
    private final Container resultContainer = new SimpleContainer(1);

    /** レスポンシブ用レシピキャッシュ */
    private AltarCraftRecipe activeRecipe = null;

    // クライアント側コンストラクタ（パケット受信時）
    public AltarCraftMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, playerInventory.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    // サーバー・クライアント共通コンストラクタ
    public AltarCraftMenu(int containerId, Inventory playerInventory, BlockEntity entity) {
        super(MenuTypes.ALTAR_CRAFT_MENU.get(), containerId);
        this.altar = (AltarBlockEntity) entity;
        this.level = playerInventory.player.level();
        this.player = playerInventory.player;

        // =========================================================
        // 1. 7x7 グリッドスロット (0〜48)
        // =========================================================
        int gridStartX = 14;
        int gridStartY = 18;
        for (int row = 0; row < GRID_SIZE; row++) {
            for (int col = 0; col < GRID_SIZE; col++) {
                int index = row * GRID_SIZE + col;
                int x = gridStartX + col * 18;
                int y = gridStartY + row * 18;

                this.addSlot(new Slot(new AltarGridContainer(altar), index, x, y) {
                    @Override
                    public void setChanged() {
                        super.setChanged();
                        AltarCraftMenu.this.slotsChanged(container);
                    }
                });
            }
        }

        // =========================================================
        // 2. クラフト結果スロット (49)
        // =========================================================
        int resultX = 186;
        int resultY = 72;
        this.addSlot(new Slot(resultContainer, 0, resultX, resultY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player pPlayer, ItemStack pStack) {
                pStack.onCraftedBy(pPlayer.level(), pPlayer, pStack.getCount());
                AltarCraftMenu.this.onTakeCraftResult(pPlayer, pStack);
                super.onTake(pPlayer, pStack);
            }
        });

        // =========================================================
        // 3. プレイヤーインベントリ (50〜76)
        // =========================================================
        int invStartX = 39;
        int invStartY = 156;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, invStartX + col * 18, invStartY + row * 18));
            }
        }

        // =========================================================
        // 4. プレイヤーホットバー (77〜85)
        // =========================================================
        int hotbarY = invStartY + 3 * 18 + 4;
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, invStartX + col * 18, hotbarY));
        }

        // 初期レシピ判定
        updateCraftingResult();
    }

    @Override
    public void slotsChanged(Container pContainer) {
        super.slotsChanged(pContainer);
        updateCraftingResult();
    }

    /** レシピ判定＆結果スロット更新 */
    public void updateCraftingResult() {
        ItemStack[] grid = altar.getCraftGrid();
        AltarCraftRecipe match = null;
        for (AltarCraftRecipe recipe : AltarCraftRecipeManager.getAll()) {
            if (recipe.matches(grid)) {
                match = recipe;
                break;
            }
        }

        this.activeRecipe = match;
        if (match != null) {
            resultContainer.setItem(0, match.getOutput().copy());
        } else {
            resultContainer.setItem(0, ItemStack.EMPTY);
        }
    }

    /** 結果を受け取ったときの素材消費処理 */
    private void onTakeCraftResult(Player pPlayer, ItemStack craftedStack) {
        if (!pPlayer.level().isClientSide && pPlayer.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.tyami.forlaism.recipe.AltarCraftEffects.play(serverLevel, altar.getBlockPos(), craftedStack);
        }
        if (activeRecipe != null) {
            ItemStack[] grid = altar.getCraftGrid();
            activeRecipe.consume(grid);
            for (int i = 0; i < GRID_SLOTS; i++) {
                altar.setCraftGridItem(i, grid[i]);
            }
        } else {
            // フォールバック: 各スロット1個ずつ消費
            ItemStack[] grid = altar.getCraftGrid();
            for (int i = 0; i < GRID_SLOTS; i++) {
                if (!grid[i].isEmpty()) {
                    ItemStack item = grid[i];
                    ItemStack remainder = item.getCraftingRemainingItem();
                    item.shrink(1);
                    altar.setCraftGridItem(i, item.isEmpty() ? remainder : item);
                }
            }
        }

        // 状態更新
        updateCraftingResult();
        this.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(level, altar.getBlockPos()), player, Blocks.RITUAL_ALTAR.get());
    }

    @Override
    public ItemStack quickMoveStack(Player playerIn, int index) {
        Slot sourceSlot = slots.get(index);
        if (sourceSlot == null || !sourceSlot.hasItem()) return ItemStack.EMPTY;

        ItemStack sourceStack = sourceSlot.getItem();
        ItemStack copyOfSourceStack = sourceStack.copy();

        // 1. 結果スロットからのシフトクリック
        if (index == RESULT_SLOT) {
            if (!this.moveItemStackTo(sourceStack, INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
            sourceSlot.onQuickCraft(sourceStack, copyOfSourceStack);
            sourceSlot.onTake(playerIn, sourceStack);
        }
        // 2. プレイヤーインベントリ / ホットバーからのシフトクリック -> 7x7 グリッドへ
        else if (index >= INV_START && index < HOTBAR_END) {
            if (!this.moveItemStackTo(sourceStack, 0, GRID_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }
        // 3. 7x7 グリッドからのシフトクリック -> プレイヤーインベントリへ
        else if (index >= 0 && index < GRID_SLOTS) {
            if (!this.moveItemStackTo(sourceStack, INV_START, HOTBAR_END, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (sourceStack.isEmpty()) {
            sourceSlot.set(ItemStack.EMPTY);
        } else {
            sourceSlot.setChanged();
        }

        if (sourceStack.getCount() == copyOfSourceStack.getCount()) {
            return ItemStack.EMPTY;
        }

        sourceSlot.onTake(playerIn, sourceStack);
        return copyOfSourceStack;
    }

    public AltarBlockEntity getAltar() {
        return altar;
    }

    /**
     * AltarBlockEntity の craftGrid[49] を Container としてラップするアダプタークラス
     */
    private static class AltarGridContainer implements Container {
        private final AltarBlockEntity altar;

        public AltarGridContainer(AltarBlockEntity altar) {
            this.altar = altar;
        }

        @Override
        public int getContainerSize() {
            return AltarBlockEntity.CRAFT_GRID_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : altar.getCraftGrid()) {
                if (!stack.isEmpty()) return false;
            }
            return true;
        }

        @Override
        public ItemStack getItem(int pSlot) {
            return altar.getCraftGridItem(pSlot);
        }

        @Override
        public ItemStack removeItem(int pSlot, int pAmount) {
            ItemStack current = altar.getCraftGridItem(pSlot);
            if (current.isEmpty()) return ItemStack.EMPTY;

            ItemStack split = current.split(pAmount);
            if (current.isEmpty()) {
                altar.setCraftGridItem(pSlot, ItemStack.EMPTY);
            } else {
                altar.setCraftGridItem(pSlot, current);
            }
            return split;
        }

        @Override
        public ItemStack removeItemNoUpdate(int pSlot) {
            ItemStack current = altar.getCraftGridItem(pSlot);
            altar.setCraftGridItem(pSlot, ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int pSlot, ItemStack pStack) {
            altar.setCraftGridItem(pSlot, pStack);
        }

        @Override
        public void setChanged() {
            altar.setChanged();
        }

        @Override
        public boolean stillValid(Player pPlayer) {
            return true;
        }

        @Override
        public void clearContent() {
            altar.clearCraftGrid();
        }
    }
}
