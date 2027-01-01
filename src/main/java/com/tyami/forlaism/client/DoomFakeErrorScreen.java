package com.tyami.forlaism.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 卵の段階1〜3で出る偽エラー画面。
 * 1 = Minecraft Launcher風ポップアップ / 2 = Java(Swing)風ダイアログ / 3 = macOS風アラート
 * 全部自前描画。MCデフォルトボタンは使わない。
 */
@OnlyIn(Dist.CLIENT)
public class DoomFakeErrorScreen extends Screen {

    private enum Style {WHITE_PILL, DARK_PILL, SWING, MAC_BLUE, MAC_LIGHT}

    private record Line(int color, FormattedCharSequence text) {
    }

    private static final class Btn {
        final String label;
        final int x;
        final int y;
        final int w;
        final int h;
        final Style style;
        final Runnable action;

        Btn(String label, int x, int y, int w, int h, Style style, Runnable action) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.style = style;
            this.action = action;
        }
    }

    private final int stage;
    private final List<Line> bodyLines = new ArrayList<>();
    private final List<Line> detailLines = new ArrayList<>();
    private final List<Line> footerLines = new ArrayList<>();
    private final List<Line> traceLines = new ArrayList<>();
    private final List<Btn> buttons = new ArrayList<>();

    private int panelW = 340;
    private int panelH = 160;
    private boolean detailsOpen = false;
    private Btn pressedBtn = null;
    private String errorCode = "";
    private final List<FormattedCharSequence> macTitleLines = new ArrayList<>();
    private int macBodyTop = 100;

    // 段階2: テキストエリア（パネル相対座標）
    private int areaX;
    private int areaY;
    private int areaW;
    private int areaH;
    private int scrollOffset = 0;

    // 段階3: レポート送信中シート
    private long reportStartMillis = 0L;

    // 演出用
    private final long createdAtMillis = System.currentTimeMillis();
    private long wiggleStartMillis = 0L;

    // 草ブロックの斑点（描画ごとにブレないよう事前生成）
    private final List<int[]> grassSpeckles = new ArrayList<>();

    public DoomFakeErrorScreen(int stage) {
        super(Component.literal(stage == 2 ? "Java Virtual Machine Launcher" : stage == 3 ? "Minecraft" : "Minecraft Launcher"));
        this.stage = stage;
        Random rnd = new Random(20240101L);
        for (int i = 0; i < 26; i++) {
            grassSpeckles.add(new int[]{2 + rnd.nextInt(42), 19 + rnd.nextInt(24), rnd.nextBoolean() ? 0 : 1});
        }
    }

    // =========================================================
    // レイアウト
    // =========================================================

    @Override
    protected void init() {
        super.init();
        layoutAll();
    }

    private void layoutAll() {
        bodyLines.clear();
        detailLines.clear();
        footerLines.clear();
        traceLines.clear();
        buttons.clear();
        pressedBtn = null;

        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"));
        String javaVer = System.getProperty("java.version", "?");
        String osName = System.getProperty("os.name", "?");
        long pid = ProcessHandle.current().pid();

        switch (stage) {
            case 2 -> layoutJava(now, javaVer);
            case 3 -> layoutMac(now, pid);
            default -> layoutLauncher(now, javaVer, osName, pid);
        }
    }

    private void addWrapped(List<Line> out, String[] raws, int[] colors, int width) {
        for (int i = 0; i < raws.length; i++) {
            for (FormattedCharSequence seq : font.split(Component.literal(raws[i]), width)) {
                out.add(new Line(colors[i], seq));
            }
        }
    }

    private void layoutLauncher(String now, String javaVer, String osName, long pid) {
        panelW = 340;
        addWrapped(bodyLines, new String[]{
                        "Minecraft で予期しないエラーが発生したため、処理を続行できませんでした。",
                        "",
                        "ゲームを安全に終了するには [OK] を押してください。"
                },
                new int[]{0xFFCCCCCC, 0xFFCCCCCC, 0xFFCCCCCC}, panelW - 64 - 18);

        long usedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576L;
        long maxMb = Runtime.getRuntime().maxMemory() / 1048576L;
        String gameDir = Minecraft.getInstance() != null && Minecraft.getInstance().gameDirectory != null
                ? Minecraft.getInstance().gameDirectory.getAbsolutePath()
                : System.getProperty("user.dir", "?");
        addWrapped(detailLines, new String[]{
                        "時刻: " + now,
                        "Java: " + javaVer + " (" + System.getProperty("java.vm.name", "") + ")",
                        "OS: " + osName + " " + System.getProperty("os.version", ""),
                        "ヒープ: 使用中 " + usedMb + " MB / 最大 " + maxMb + " MB",
                        "プロセスID: " + pid,
                        "ゲームディレクトリ: " + gameDir,
                        "Minecraft 1.20.1 / Forge 47.4.10"
                },
                new int[]{0xFF9E9E9E, 0xFF9E9E9E, 0xFF9E9E9E, 0xFF9E9E9E, 0xFF9E9E9E, 0xFF9E9E9E, 0xFF9E9E9E},
                panelW - 32 - 16);

        // renderLauncher の描画位置と一致させる
        int ty = 68 + bodyLines.size() * 11;
        if (detailsOpen) {
            int boxH = detailLines.size() * 11 + 12;
            ty = ty + 2 + boxH + 2;
        }
        int chipY = ty + 8;
        int buttonsY = chipY + 38;
        panelH = buttonsY + 24 + 14;

        String hex = String.format("%08X", (System.nanoTime() ^ (pid << 16)) & 0xFFFFFFFFL);
        buttons.add(new Btn(detailsOpen ? "詳細を閉じる" : "詳細を表示", 16, buttonsY, 116, 24, Style.DARK_PILL, () -> {
            detailsOpen = !detailsOpen;
            layoutAll();
        }));
        buttons.add(new Btn("OK", panelW - 16 - 92, buttonsY, 92, 24, Style.WHITE_PILL, this::onClose));

        // 下部小書き（幅に合う範囲で詰める）
        String footer = "Java " + javaVer + " / " + osName + " / PID " + pid;
        while (font.width(footer) > panelW - 32 && footer.contains(" / ")) {
            footer = footer.substring(0, footer.lastIndexOf(" / "));
        }
        footerLines.add(new Line(0xFF8A8A8A, Component.literal(footer).getVisualOrderText()));
        errorCode = hex;
    }

    private void layoutJava(String now, String javaVer) {
        panelW = 360;
        addWrapped(bodyLines, new String[]{
                        "java.lang.OutOfMemoryError: Java heap space",
                        "JVM が正常に終了しました。メモリが不足している可能性があります。"
                },
                new int[]{0xFF1A1A1A, 0xFF333333}, panelW - 56 - 16);

        String[] trace = new String[]{
                "Exception in thread \"Render thread\" java.lang.OutOfMemoryError: Java heap space",
                "        at java.base/java.util.Arrays.copyOf(Arrays.java:3536)",
                "        at java.base/java.util.ArrayList.grow(ArrayList.java:256)",
                "        at net.minecraft.client.renderer.LevelRenderer.renderChunkLayer(LevelRenderer.java:1232)",
                "        at net.minecraft.world.item.Item.use(Item.java:4242)",
                "        at net.minecraft.client.Minecraft.runTick(Minecraft.java:1098)",
                "        at net.minecraft.client.Minecraft.run(Minecraft.java:689)",
                "        at java.base/java.lang.Thread.run(Thread.java:1583)",
                "Caused by: java.lang.OutOfMemoryError: Metaspace",
                "        ... 42 more",
                "",
                "Java version: " + javaVer + " (" + System.getProperty("java.vm.name", "") + ")",
                "発生時刻: " + now
        };
        int[] traceColors = new int[trace.length];
        java.util.Arrays.fill(traceColors, 0xFF222222);
        traceColors[0] = 0xFFB3261E;
        traceColors[8] = 0xFFB3261E;
        areaW = panelW - 32;
        areaH = 92;
        addWrapped(traceLines, trace, traceColors, areaW - 12 - 22);
        areaX = 16;
        areaY = 44 + bodyLines.size() * 11 + 12;
        int buttonsY = areaY + areaH + 12;
        panelH = buttonsY + 22 + 12;
        buttons.add(new Btn("OK", panelW - 16 - 88, buttonsY, 88, 22, Style.SWING, this::onClose));
    }

    private void layoutMac(String now, long pid) {
        panelW = 352;
        macTitleLines.clear();
        macTitleLines.addAll(font.split(
                Component.literal("Minecraftは予期せず終了しました。"), panelW - 76 - 16));
        addWrapped(bodyLines, new String[]{
                        "この問題に関するレポートを Apple に送信すると、問題の改善に役立ちます。",
                        "レポートの内容は問題の説明にのみ使用されます。"
                },
                new int[]{0xFF1D1D1F, 0xFF1D1D1F}, panelW - 76 - 16);
        addWrapped(footerLines, new String[]{
                        "プロセス: java (PID: " + pid + ") / 日時: " + now
                },
                new int[]{0xFF6E6E73}, panelW - 36);

        int titleBottom = 50 + macTitleLines.size() * 13;
        macBodyTop = Math.max(100, titleBottom + 4);
        int footerTop = macBodyTop + bodyLines.size() * 11 + 12;
        int buttonsY = footerTop + footerLines.size() * 11 + 10;
        panelH = buttonsY + 26 + 14;

        buttons.add(new Btn("レポート…", panelW - 16 - 196, buttonsY, 96, 26, Style.MAC_LIGHT, () -> {
            if (reportStartMillis == 0L) {
                reportStartMillis = System.currentTimeMillis();
            }
        }));
        buttons.add(new Btn("OK", panelW - 16 - 92, buttonsY, 92, 26, Style.MAC_BLUE, this::onClose));
    }

    private int panelX() {
        return (width - panelW) / 2;
    }

    private int panelY() {
        return (height - panelH) / 2;
    }

    private int introSlideY() {
        long elapsed = System.currentTimeMillis() - createdAtMillis;
        float p = Math.min(1.0F, elapsed / 200.0F);
        float eased = 1.0F - (1.0F - p) * (1.0F - p);
        return Math.round((1.0F - eased) * -10.0F);
    }

    private int wiggleX() {
        if (wiggleStartMillis == 0L) {
            return 0;
        }
        long elapsed = System.currentTimeMillis() - wiggleStartMillis;
        if (elapsed >= 350L) {
            return 0;
        }
        double decay = 1.0 - elapsed / 350.0;
        return (int) Math.round(Math.sin(elapsed / 350.0 * Math.PI * 3.0) * 3.0 * decay);
    }

    // =========================================================
    // 描画
    // =========================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int x = panelX() + wiggleX();
        int y = panelY() + introSlideY();

        switch (stage) {
            case 2 -> renderJava(graphics, x, y);
            case 3 -> renderMac(graphics, x, y);
            default -> renderLauncher(graphics, x, y);
        }
        for (Btn b : buttons) {
            drawButton(graphics, b, x + b.x, y + b.y, mouseX, mouseY);
        }
        if (stage == 3) {
            renderReportSheet(graphics, x, y);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderLauncher(GuiGraphics g, int x, int y) {
        drawPanelShadow(g, x, y, panelW, panelH, 10);
        fillRounded(g, x, y, panelW, panelH, 10, 0xFF242424);
        g.fill(x + 1, y + 1, x + panelW - 1, y + 2, 0x22FFFFFF);

        // 左上: ランチャー名と閉じる×
        fillRounded(g, x + 16, y + 11, 12, 12, 3, 0xFF5B8C3E);
        g.fill(x + 18, y + 11, x + 26, y + 15, 0xFF7BC74D);
        g.fill(x + 18, y + 19, x + 26, y + 21, 0xFF8A5F3C);
        g.drawString(font, "Minecraft Launcher", x + 34, y + 13, 0xFFBDBDBD, false);
        drawCloseHint(g, x + panelW - 26, y + 11, 0xFFBDBDBD);

        // アイコンと見出し
        drawCircle(g, x + 38, y + 58, 17, 0xFFD13438);
        drawExclamation(g, x + 38, y + 58, 0xFFFFFFFF);
        drawBold(g, "問題が発生しました", x + 64, y + 50, 0xFFFFFFFF);

        int ty = y + 68;
        for (Line line : bodyLines) {
            g.drawString(font, line.text(), x + 64, ty, line.color(), false);
            ty += 11;
        }

        if (detailsOpen) {
            int boxTop = ty + 2;
            int boxH = detailLines.size() * 11 + 12;
            fillRounded(g, x + 16, boxTop, panelW - 32, boxH, 6, 0xFF3A3A3A);
            fillRounded(g, x + 17, boxTop + 1, panelW - 34, boxH - 2, 5, 0xFF141414);
            int dy = boxTop + 6;
            for (Line line : detailLines) {
                g.drawString(font, line.text(), x + 24, dy, line.color(), false);
                dy += 11;
            }
            ty = boxTop + boxH + 2;
        }

        // エラーコードチップ
        String code = "コード: 0x" + errorCode;
        int chipW = font.width(code) + 18;
        int chipY = ty + 8;
        fillRounded(g, x + 16, chipY, chipW, 18, 9, 0xFF333333);
        g.drawString(font, code, x + 25, chipY + 5, 0xFFE8EAED, false);

        if (!footerLines.isEmpty()) {
            g.drawString(font, footerLines.get(0).text(), x + 16, chipY + 24, footerLines.get(0).color(), false);
        }
    }

    private void renderJava(GuiGraphics g, int x, int y) {
        drawPanelShadow(g, x, y, panelW, panelH, 2);
        g.fillGradient(x, y, x + panelW, y + panelH, 0xFFE3E0DB, 0xFFD6D3CE);
        g.fill(x, y, x + panelW, y + 1, 0xFF5A564C);
        g.fill(x, y + panelH - 1, x + panelW, y + panelH, 0xFF5A564C);
        g.fill(x, y, x + 1, y + panelH, 0xFF5A564C);
        g.fill(x + panelW - 1, y, x + panelW, y + panelH, 0xFF5A564C);

        drawCircle(g, x + 34, y + 36, 16, 0xFFD13438);
        drawCross(g, x + 34, y + 36, 9, 0xFFFFFFFF);
        drawBold(g, "Java Virtual Machine Launcher", x + 58, y + 24, 0xFF1A1A1A);

        int ty = y + 44;
        for (Line line : bodyLines) {
            g.drawString(font, line.text(), x + 58, ty, line.color(), false);
            ty += 11;
        }

        // テキストエリア（沈んだ枠）
        int ax = x + areaX;
        int ay = y + areaY;
        g.fill(ax, ay, ax + areaW, ay + areaH, 0xFFFFFFFF);
        g.fill(ax, ay, ax + areaW, ay + 1, 0xFF716C60);
        g.fill(ax, ay + 1, ax + 1, ay + areaH, 0xFF716C60);
        g.fill(ax, ay + areaH - 1, ax + areaW, ay + areaH, 0xFFFFFFFF);
        g.fill(ax + areaW - 1, ay, ax + areaW, ay + areaH, 0xFFFFFFFF);

        int visible = Math.max(1, (areaH - 12) / 11);
        int maxScroll = Math.max(0, traceLines.size() - visible);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
        int ly = ay + 6;
        for (int i = scrollOffset; i < Math.min(traceLines.size(), scrollOffset + visible); i++) {
            Line line = traceLines.get(i);
            g.drawString(font, line.text(), ax + 8, ly, line.color(), false);
            ly += 11;
        }

        // スクロールバー
        int trackX = ax + areaW - 12;
        g.fill(trackX, ay + 1, ax + areaW - 1, ay + areaH - 1, 0xFFEDE9E2);
        int trackH = areaH - 2;
        int thumbH = Math.max(12, (int) ((double) trackH * visible / Math.max(1, traceLines.size())));
        thumbH = Math.min(thumbH, trackH);
        int thumbY = ay + 1 + (maxScroll == 0 ? 0 : (trackH - thumbH) * scrollOffset / maxScroll);
        fillRounded(g, trackX + 1, thumbY, 10, thumbH, 4, 0xFFBDB4A6);
    }

    private void renderMac(GuiGraphics g, int x, int y) {
        drawPanelShadow(g, x, y, panelW, panelH, 10);
        fillRounded(g, x, y, panelW, panelH, 10, 0xFFF6F6F6);
        g.fill(x + 1, y + 1, x + panelW - 1, y + 2, 0x55FFFFFF);

        // タイトルバー区切りと信号機ボタン
        g.fill(x + 1, y + 33, x + panelW - 1, y + 34, 0xFFD8D8D8);
        drawCircle(g, x + 20, y + 17, 6, 0xFFFF5F57);
        drawCircle(g, x + 38, y + 17, 6, 0xFFFEBC2E);
        drawCircle(g, x + 56, y + 17, 6, 0xFF28C840);
        g.fill(x + 18, y + 14, x + 21, y + 15, 0x66FFFFFF);
        g.fill(x + 36, y + 14, x + 39, y + 15, 0x66FFFFFF);
        g.fill(x + 54, y + 14, x + 57, y + 15, 0x66FFFFFF);

        // 草ブロック風アイコン
        int ix = x + 18;
        int iy = y + 48;
        fillRounded(g, ix, iy, 46, 46, 10, 0xFF8A5F3C);
        fillRounded(g, ix, iy, 46, 17, 10, 0xFF5CA93C);
        g.fill(ix, iy + 12, ix + 46, iy + 17, 0xFF5CA93C);
        g.fill(ix, iy + 17, ix + 46, iy + 19, 0xFF4E8F31);
        for (int[] s : grassSpeckles) {
            g.fill(ix + s[0], iy + s[1], ix + s[0] + 3, iy + s[1] + 3, s[2] == 0 ? 0xFF6B4527 : 0xFFA67C52);
        }
        g.fill(ix + 8, iy + 4, ix + 10, iy + 10, 0xFF3E7A26);
        g.fill(ix + 22, iy + 3, ix + 24, iy + 9, 0xFF3E7A26);
        g.fill(ix + 35, iy + 5, ix + 37, iy + 11, 0xFF3E7A26);

        // タイトルと本文
        int ty = y + 50;
        for (FormattedCharSequence seq : macTitleLines) {
            drawBoldSeq(g, seq, x + 76, ty, 0xFF1D1D1F);
            ty += 13;
        }
        ty = y + macBodyTop;
        for (Line line : bodyLines) {
            g.drawString(font, line.text(), x + 76, ty, line.color(), false);
            ty += 11;
        }
        ty += 12;
        for (Line line : footerLines) {
            g.drawString(font, line.text(), x + 18, ty, line.color(), false);
            ty += 11;
        }
    }

    private void renderReportSheet(GuiGraphics g, int x, int y) {
        if (reportStartMillis == 0L) {
            return;
        }
        long elapsed = System.currentTimeMillis() - reportStartMillis;
        float progress = Math.min(1.0F, elapsed / 1400.0F);

        int bw = 270;
        int bh = 92;
        int bx = x + (panelW - bw) / 2;
        int by = y + (panelH - bh) / 2;
        drawPanelShadow(g, bx, by, bw, bh, 10);
        fillRounded(g, bx, by, bw, bh, 10, 0xFFF6F6F6);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0xFFFFFFFF);

        String label = "問題レポートを送信しています…";
        g.drawString(font, label, bx + (bw - font.width(label)) / 2, by + 22, 0xFF1D1D1F, false);

        int barX = bx + 35;
        int barY = by + 48;
        int barW = bw - 70;
        fillRounded(g, barX, barY, barW, 8, 4, 0xFFE3E3E6);
        int fillW = Math.max(8, (int) (barW * progress));
        fillRounded(g, barX, barY, Math.min(fillW, barW), 8, 4, 0xFF007AFF);

        String pct = Math.round(progress * 100.0F) + "%";
        g.drawString(font, pct, bx + (bw - font.width(pct)) / 2, by + 62, 0xFF6E6E73, false);

        if (progress >= 1.0F) {
            reportStartMillis = -1L;
            onClose();
        }
    }

    // =========================================================
    // ボタン・図形ヘルパー
    // =========================================================

    private void drawButton(GuiGraphics g, Btn b, int x, int y, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + b.w && mouseY >= y && mouseY < y + b.h;
        boolean pressed = pressedBtn == b;
        int textColor;

        switch (b.style) {
            case WHITE_PILL -> {
                int c = pressed ? 0xFFD8D8D8 : hover ? 0xFFEDEDED : 0xFFFFFFFF;
                fillRounded(g, x, y, b.w, b.h, b.h / 2, c);
                textColor = 0xFF1A1A1A;
            }
            case DARK_PILL -> {
                int c = pressed ? 0xFF242424 : hover ? 0xFF3A3A3A : 0xFF2E2E2E;
                fillRounded(g, x, y, b.w, b.h, b.h / 2, 0xFF55555A);
                fillRounded(g, x + 1, y + 1, b.w - 2, b.h - 2, (b.h - 2) / 2, c);
                textColor = 0xFFFFFFFF;
            }
            case SWING -> {
                int base = pressed ? 0xFFCFCBC4 : hover ? 0xFFE1DED8 : 0xFFD6D3CE;
                g.fill(x, y, x + b.w, y + b.h, base);
                int light = pressed ? 0xFF8A8578 : 0xFFFFFFFF;
                int dark = pressed ? 0xFFFFFFFF : 0xFF4A453F;
                int mid = pressed ? 0xFFFFFFFF : 0xFF8A8578;
                g.fill(x, y, x + b.w, y + 1, light);
                g.fill(x, y, x + 1, y + b.h, light);
                g.fill(x, y + b.h - 1, x + b.w, y + b.h, dark);
                g.fill(x + b.w - 1, y, x + b.w, y + b.h, dark);
                g.fill(x + 1, y + b.h - 2, x + b.w - 1, y + b.h - 1, mid);
                g.fill(x + b.w - 2, y + 1, x + b.w - 1, y + b.h - 1, mid);
                textColor = 0xFF1A1A1A;
            }
            case MAC_BLUE -> {
                int c = pressed ? 0xFF0066D6 : hover ? 0xFF0A84FF : 0xFF007AFF;
                fillRounded(g, x, y, b.w, b.h, 6, c);
                textColor = 0xFFFFFFFF;
            }
            case MAC_LIGHT -> {
                int c = pressed ? 0xFFE8E8E8 : hover ? 0xFFF5F5F7 : 0xFFFFFFFF;
                fillRounded(g, x, y, b.w, b.h, 6, 0xFFB9B9B9);
                fillRounded(g, x + 1, y + 1, b.w - 2, b.h - 2, 5, c);
                textColor = 0xFF1D1D1F;
            }
            default -> textColor = 0xFFFFFFFF;
        }
        int tx = x + (b.w - font.width(b.label)) / 2;
        int tyy = y + (b.h - font.lineHeight) / 2 + 1;
        g.drawString(font, b.label, tx, tyy, textColor, false);
    }

    private void drawPanelShadow(GuiGraphics g, int x, int y, int w, int h, int r) {
        for (int i = 6; i >= 1; i--) {
            int alpha = (7 - i) * 9;
            fillRounded(g, x + i / 2, y + i, w, h, r, (alpha << 24));
        }
    }

    private void fillRounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        r = Math.min(r, Math.min(w, h) / 2);
        for (int row = 0; row < h; row++) {
            int inset = 0;
            int dTop = r - row;
            if (dTop > 0) {
                double v = (double) r * r - (double) dTop * dTop;
                inset = r - (int) Math.floor(Math.sqrt(Math.max(0.0, v)));
            }
            int dBot = r - (h - 1 - row);
            if (dBot > 0) {
                double v = (double) r * r - (double) dBot * dBot;
                inset = Math.max(inset, r - (int) Math.floor(Math.sqrt(Math.max(0.0, v))));
            }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    private void drawCircle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.floor(Math.sqrt((double) r * r - (double) dy * dy));
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private void drawCross(GuiGraphics g, int cx, int cy, int half, int color) {
        for (int i = -half; i <= half; i++) {
            g.fill(cx + i - 1, cy + i - 1, cx + i + 2, cy + i + 2, color);
            g.fill(cx + i - 1, cy - i - 1, cx + i + 2, cy - i + 2, color);
        }
    }

    private void drawExclamation(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 9, cx + 3, cy + 2, color);
        g.fill(cx - 2, cy + 4, cx + 3, cy + 9, color);
    }

    private void drawCloseHint(GuiGraphics g, int x, int y, int color) {
        for (int i = 0; i < 9; i++) {
            g.fill(x + i, y + i, x + i + 2, y + i + 2, color);
            g.fill(x + i, y + (8 - i), x + i + 2, y + (10 - i), color);
        }
    }

    private void drawBold(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
        g.drawString(font, text, x + 1, y, color, false);
    }

    private void drawBoldSeq(GuiGraphics g, FormattedCharSequence text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
        g.drawString(font, text, x + 1, y, color, false);
    }

    // =========================================================
    // 入力
    // =========================================================

    private Btn buttonAt(double mouseX, double mouseY) {
        if (reportStartMillis > 0L) {
            return null;
        }
        int x = panelX() + wiggleX();
        int y = panelY() + introSlideY();
        for (Btn b : buttons) {
            int bx = x + b.x;
            int by = y + b.y;
            if (mouseX >= bx && mouseX < bx + b.w && mouseY >= by && mouseY < by + b.h) {
                return b;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            Btn hit = buttonAt(mouseX, mouseY);
            if (hit != null) {
                pressedBtn = hit;
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
                return true;
            }
            if (stage == 3 && reportStartMillis == 0L) {
                int x = panelX() + wiggleX();
                int y = panelY() + introSlideY();
                double dRed = sq(mouseX - (x + 20)) + sq(mouseY - (y + 17));
                double dYellow = sq(mouseX - (x + 38)) + sq(mouseY - (y + 17));
                double dGreen = sq(mouseX - (x + 56)) + sq(mouseY - (y + 17));
                if (dRed <= 36.0) {
                    onClose();
                    return true;
                }
                if (dYellow <= 36.0 || dGreen <= 36.0) {
                    wiggleStartMillis = System.currentTimeMillis();
                    return true;
                }
            }
            if (stage == 1) {
                int x = panelX() + wiggleX();
                int y = panelY() + introSlideY();
                if (mouseX >= x + panelW - 28 && mouseX < x + panelW - 8
                        && mouseY >= y + 6 && mouseY < y + 26) {
                    onClose();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static double sq(double v) {
        return v * v;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && pressedBtn != null) {
            Btn target = pressedBtn;
            pressedBtn = null;
            if (buttonAt(mouseX, mouseY) == target) {
                target.action.run();
                return true;
            }
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (stage == 2) {
            int visible = Math.max(1, (areaH - 12) / 11);
            int maxScroll = Math.max(0, traceLines.size() - visible);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(delta) * 3));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
