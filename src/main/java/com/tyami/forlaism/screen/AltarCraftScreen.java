package com.tyami.forlaism.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * 儀式祭壇 7x7 クラフト GUI スクリーン。
 *
 * 画像テクスチャは一切使用せず、全描画をコード（GuiGraphics）で行う。
 */
public class AltarCraftScreen extends AbstractContainerScreen<AltarCraftMenu> {

    // カラーパレット
    private static final int COL_BG            = 0xFF18181E; // メイン背景色
    private static final int COL_INNER_BG      = 0xFF22222C; // パネル内背景色
    private static final int COL_OUTER_BORDER  = 0xFF635985; // メイン枠線
    private static final int COL_INNER_BORDER  = 0xFF3E3B54; // 内側境界線
    private static final int COL_SLOT_BG       = 0xFF0D0D12; // スロット内背景
    private static final int COL_SLOT_BORDER   = 0xFF2E2C3D; // スロット枠線
    private static final int COL_RESULT_BORDER = 0xFF9E68D9; // 結果スロット枠線（紫系）
    private static final int COL_RESULT_BG     = 0xFF1E172E; // 結果スロット背景
    private static final int COL_TITLE         = 0xFFE0D8F0; // タイトル文字
    private static final int COL_LABEL         = 0xFF9D97B5; // ラベル文字
    private static final int COL_ARROW         = 0xFFB48DEF; // 矢印色

    public AltarCraftScreen(AltarCraftMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 240;
        this.imageHeight = 246;
        this.titleLabelX = 14;
        this.titleLabelY = 6;
        this.inventoryLabelX = 39;
        this.inventoryLabelY = 145;
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // 1. 全体背景 & 外枠
        guiGraphics.fill(x, y, x + imageWidth, y + imageHeight, COL_BG);
        drawBorder(guiGraphics, x, y, imageWidth, imageHeight, COL_OUTER_BORDER);
        drawBorder(guiGraphics, x + 2, y + 2, imageWidth - 4, imageHeight - 4, COL_INNER_BORDER);

        // 2. 7x7 グリッドエリア背景
        int gridX = x + 13;
        int gridY = y + 17;
        int gridW = 7 * 18 + 2;
        int gridH = 7 * 18 + 2;
        guiGraphics.fill(gridX, gridY, gridX + gridW, gridY + gridH, COL_INNER_BG);
        drawBorder(guiGraphics, gridX, gridY, gridW, gridH, COL_INNER_BORDER);

        // 7x7 スロット枠描画
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 7; col++) {
                int sx = x + 14 + col * 18;
                int sy = y + 18 + row * 18;
                drawSlot(guiGraphics, sx, sy, COL_SLOT_BG, COL_SLOT_BORDER);
            }
        }

        // 3. クラフト進行矢印 / 記号
        int arrowX = x + 152;
        int arrowY = y + 76;
        guiGraphics.drawString(this.font, "➔", arrowX, arrowY, COL_ARROW, false);

        // 4. クラフト結果スロットエリア
        int rx = x + 186;
        int ry = y + 72;
        drawSlot(guiGraphics, rx, ry, COL_RESULT_BG, COL_RESULT_BORDER);
        // 結果スロットを際立たせるための外枠発光エフェクト風
        drawBorder(guiGraphics, rx - 2, ry - 2, 20, 20, 0x44B48DEF);

        // 5. プレイヤーインベントリエリア背景
        int invX = x + 38;
        int invY = y + 155;
        int invW = 9 * 18 + 2;
        int invH = 3 * 18 + 2;
        guiGraphics.fill(invX, invY, invX + invW, invY + invH, COL_INNER_BG);
        drawBorder(guiGraphics, invX, invY, invW, invH, COL_INNER_BORDER);

        // インベントリ 3x9 スロット枠描画
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = x + 39 + col * 18;
                int sy = y + 156 + row * 18;
                drawSlot(guiGraphics, sx, sy, COL_SLOT_BG, COL_SLOT_BORDER);
            }
        }

        // 6. ホットバーエリア背景
        int hotbarY = y + 213;
        int hotbarH = 18 + 2;
        guiGraphics.fill(invX, hotbarY, invX + invW, hotbarY + hotbarH, COL_INNER_BG);
        drawBorder(guiGraphics, invX, hotbarY, invW, hotbarH, COL_INNER_BORDER);

        // ホットバースロット 1x9 枠描画
        for (int col = 0; col < 9; col++) {
            int sx = x + 39 + col * 18;
            int sy = y + 214;
            drawSlot(guiGraphics, sx, sy, COL_SLOT_BG, COL_SLOT_BORDER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TITLE, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_LABEL, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    /** 1スロット分（16x16 + 1px枠 = 18x18）を描画 */
    private static void drawSlot(GuiGraphics g, int x, int y, int bgColor, int borderColor) {
        g.fill(x, y, x + 16, y + 16, bgColor);
        // 上・左に暗い枠、下・右にやや明るい枠（立体スロット感）
        g.fill(x - 1, y - 1, x + 17, y, borderColor);
        g.fill(x - 1, y - 1, x, y + 17, borderColor);
        g.fill(x - 1, y + 16, x + 17, y + 17, borderColor);
        g.fill(x + 16, y - 1, x + 17, y + 17, borderColor);
    }

    /** 1pxの長方形ボーダーを描画 */
    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }
}
