package com.tyami.forlaism.screen;

import net.minecraft.client.gui.GuiGraphics;

/**
 * 工業機械 GUI の右側外付けアップグレードパネル描画ヘルパー。
 * 本体 GUI (176x166) を圧迫せずに 18x18 スロットを縦に並べて描画する。
 */
public final class UpgradePanelHelper {

    public static final int PANEL_OFFSET_X = 0;
    public static final int PANEL_OFFSET_Y = 6;
    public static final int PANEL_WIDTH = 26;
    public static final int SLOT_OFFSET_X = 5;
    public static final int SLOT_OFFSET_Y = 13;

    private UpgradePanelHelper() {}

    public static int panelHeight(int slotCount) {
        return 14 + slotCount * 18;
    }

    public static void drawUpgradePanel(GuiGraphics g, int guiLeft, int guiTop, int imageWidth, int slotCount) {
        int px = guiLeft + imageWidth + PANEL_OFFSET_X;
        int py = guiTop + PANEL_OFFSET_Y;
        int pw = PANEL_WIDTH;
        int ph = panelHeight(slotCount);

        // バニラ風パネル背景 (外枠・ハイライト・本体・シャドウ)
        g.fill(px, py, px + pw, py + ph, 0xFF555555);
        g.fill(px, py, px + pw - 1, py + ph - 1, 0xFFFFFFFF);
        g.fill(px + 1, py + 1, px + pw, py + ph, 0xFF555555);
        g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFFC6C6C6);

        // 各スロット枠 (18x18)
        for (int i = 0; i < slotCount; i++) {
            int sx = guiLeft + imageWidth + SLOT_OFFSET_X;
            int sy = guiTop + SLOT_OFFSET_Y + i * 18;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF373737);
            g.fill(sx + 1, sy + 1, sx + 18, sy + 18, 0xFFFFFFFF);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF8B8B8B);
        }
    }

    public static boolean isInsidePanel(double mouseX, double mouseY, int guiLeft, int guiTop, int imageWidth, int slotCount) {
        int px = guiLeft + imageWidth + PANEL_OFFSET_X;
        int py = guiTop + PANEL_OFFSET_Y;
        int ph = panelHeight(slotCount);
        return mouseX >= px && mouseX < px + PANEL_WIDTH && mouseY >= py && mouseY < py + ph;
    }
}
