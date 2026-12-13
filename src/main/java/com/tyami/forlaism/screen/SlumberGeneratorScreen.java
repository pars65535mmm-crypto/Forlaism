package com.tyami.forlaism.screen;

import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.network.MachineConfigPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Optional;

/**
 * 微睡生成機 GUI スクリーン（完全コード描画）。
 */
public class SlumberGeneratorScreen extends AbstractContainerScreen<SlumberGeneratorMenu> {

    private Button ejectButton;

    public SlumberGeneratorScreen(SlumberGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    private String ejectLabel() {
        return menu.isAutoEject() ? "Auto-Eject: ON" : "Auto-Eject: OFF";
    }

    @Override
    protected void init() {
        super.init();
        inventoryLabelY = 72;
        titleLabelY = 6;
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        ejectButton = Button.builder(Component.literal(ejectLabel()), b ->
                        FactotumPacketHandler.CHANNEL.sendToServer(
                                new MachineConfigPacket(
                                        menu.getBlockEntity().getBlockPos(),
                                        MachineConfigPacket.TOGGLE_AUTO_EJECT, -1)))
                .pos(x + imageWidth - 78, y + 4)
                .size(74, 14)
                .build();
        addRenderableWidget(ejectButton);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        // 1. メインパネル（バニラ風立体グレー）
        drawPanel(g, x, y, imageWidth, imageHeight);

        // 2. 右外付けアップグレードパネル
        UpgradePanelHelper.drawUpgradePanel(g, x, y, imageWidth, menu.getBlockEntity().getUpgradeSlots());

        // 3. 左側 FE ゲージ枠 & バー (x+15, y+17, 10x52)
        drawSunkenBox(g, x + 14, y + 16, 12, 54, 0xFF1E1E1E);
        int energyH = menu.getScaledEnergy();
        if (energyH > 0) {
            g.fill(x + 15, y + 69 - energyH, x + 25, y + 69, 0xFFE53935);
            g.fill(x + 15, y + 69 - energyH, x + 18, y + 69, 0xFFFF6F60);
        }

        // 4. 中央 出力スロット枠 (80, 35) + 紫アクセント
        g.fill(x + 77, y + 32, x + 99, y + 54, 0xFF7B4BB7);
        drawSlot(g, x + 79, y + 34);

        // 5. プログレスバー (x+44, y+58, 幅88, 高さ8)
        drawSunkenBox(g, x + 44, y + 58, 88, 8, 0xFF261C33);
        int maxP = menu.getMaxProgress();
        int curP = menu.getProgress();
        int fillW = maxP > 0 ? Math.min(86, (int) ((long) curP * 86 / maxP)) : 0;
        if (fillW > 0) {
            g.fill(x + 45, y + 59, x + 45 + fillW, y + 65, 0xFFB366FF);
            g.fill(x + 45, y + 59, x + 45 + fillW, y + 61, 0xFFD9A6FF);
        }

        // 6. 残り時間表示
        int remainTicks = Math.max(0, maxP - curP);
        String timeText = String.format("%.1fs", remainTicks / 20.0);
        g.drawCenteredString(font, timeText, x + 88, y + 22, 0xFF4A2C7A);

        // 7. プレイヤーインベントリ (3x9) & ホットバー (1x9) スロット枠
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlot(g, x + 7 + col * 18, y + 83 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlot(g, x + 7 + col * 18, y + 141);
        }
    }

    private static void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 2, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFFC6C6C6);
    }

    private static void drawSunkenBox(GuiGraphics g, int x, int y, int w, int h, int innerColor) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, innerColor);
    }

    private static void drawSlot(GuiGraphics g, int x, int y) {
        drawSunkenBox(g, x, y, 18, 18, 0xFF8B8B8B);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (ejectButton != null) ejectButton.setMessage(Component.literal(ejectLabel()));
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        if (mouseX >= x + 14 && mouseX <= x + 26 && mouseY >= y + 16 && mouseY <= y + 70) {
            graphics.renderTooltip(font,
                    List.of(Component.literal("FE: " + menu.getEnergyStored() + " / " + menu.getMaxEnergyStored() + " FE")),
                    Optional.empty(), mouseX, mouseY);
        }
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        if (UpgradePanelHelper.isInsidePanel(mouseX, mouseY, guiLeft, guiTop, imageWidth, menu.getBlockEntity().getUpgradeSlots())) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }
}
