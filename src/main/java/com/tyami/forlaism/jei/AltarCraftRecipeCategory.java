package com.tyami.forlaism.jei;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.recipe.AltarCraftRecipe;
import com.tyami.forlaism.registry.Blocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * 儀式祭壇 7x7 クラフト用 JEI カテゴリ。
 */
public class AltarCraftRecipeCategory implements IRecipeCategory<AltarCraftRecipe> {

    public static final RecipeType<AltarCraftRecipe> TYPE =
            RecipeType.create(Forlaism.MOD_ID, "altar_craft", AltarCraftRecipe.class);

    private static final int WIDTH = 180;
    private static final int HEIGHT = 134;

    private static final int COL_BG            = 0xFF18181E;
    private static final int COL_INNER_BG      = 0xFF22222C;
    private static final int COL_BORDER        = 0xFF3E3B54;
    private static final int COL_SLOT_BG       = 0xFF0D0D12;
    private static final int COL_SLOT_BORDER   = 0xFF2E2C3D;
    private static final int COL_RESULT_BG     = 0xFF1E172E;
    private static final int COL_RESULT_BORDER = 0xFF9E68D9;
    private static final int COL_ARROW         = 0xFFB48DEF;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component title;

    public AltarCraftRecipeCategory(IGuiHelper helper) {
        this.background = helper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = helper.createDrawableItemStack(new ItemStack(Blocks.RITUAL_ALTAR.get()));
        this.title = Component.translatable("gui.forlaism.altar_craft");
    }

    @Override
    public RecipeType<AltarCraftRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void draw(AltarCraftRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        // 背景全体の塗りつぶし
        guiGraphics.fill(0, 0, WIDTH, HEIGHT, COL_BG);
        drawBorder(guiGraphics, 0, 0, WIDTH, HEIGHT, COL_BORDER);

        // 7x7 グリッドエリア背景
        int gridX = 2;
        int gridY = 3;
        int gridW = 7 * 18 + 2;
        int gridH = 7 * 18 + 2;
        guiGraphics.fill(gridX, gridY, gridX + gridW, gridY + gridH, COL_INNER_BG);
        drawBorder(guiGraphics, gridX, gridY, gridW, gridH, COL_BORDER);

        // 7x7 スロット枠
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 7; col++) {
                int sx = gridX + 1 + col * 18;
                int sy = gridY + 1 + row * 18;
                drawSlot(guiGraphics, sx, sy, COL_SLOT_BG, COL_SLOT_BORDER);
            }
        }

        // 矢印
        int arrowX = 134;
        int arrowY = 62;
        guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font, "➔", arrowX, arrowY, COL_ARROW, false);

        // 結果スロット枠
        int rx = 152;
        int ry = 58;
        drawSlot(guiGraphics, rx, ry, COL_RESULT_BG, COL_RESULT_BORDER);
        drawBorder(guiGraphics, rx - 2, ry - 2, 20, 20, 0x44B48DEF);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AltarCraftRecipe recipe, IFocusGroup focuses) {
        int gridStartX = 3;
        int gridStartY = 4;

        if (recipe.getType() == AltarCraftRecipe.Type.SHAPED) {
            String[] pattern = recipe.getPattern();
            Map<Character, ItemStack> key = recipe.getKey();

            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 7; col++) {
                    char c = pattern[row].charAt(col);
                    if (c != ' ') {
                        ItemStack stack = key.get(c);
                        if (stack != null && !stack.isEmpty()) {
                            int x = gridStartX + col * 18;
                            int y = gridStartY + row * 18;
                            builder.addSlot(RecipeIngredientRole.INPUT, x + 1, y + 1)
                                    .addItemStack(stack);
                        }
                    }
                }
            }
        } else {
            List<ItemStack> inputs = recipe.getShapelessInputs();
            int index = 0;
            for (ItemStack input : inputs) {
                if (index >= 49) break;
                int row = index / 7;
                int col = index % 7;
                int x = gridStartX + col * 18;
                int y = gridStartY + row * 18;
                builder.addSlot(RecipeIngredientRole.INPUT, x + 1, y + 1)
                        .addItemStack(input);
                index++;
            }
        }

        // 結果スロット
        builder.addSlot(RecipeIngredientRole.OUTPUT, 153, 59)
                .addItemStack(recipe.getOutput());
    }

    private static void drawSlot(GuiGraphics g, int x, int y, int bgColor, int borderColor) {
        g.fill(x, y, x + 16, y + 16, bgColor);
        g.fill(x - 1, y - 1, x + 17, y, borderColor);
        g.fill(x - 1, y - 1, x, y + 17, borderColor);
        g.fill(x - 1, y + 16, x + 17, y + 17, borderColor);
        g.fill(x + 16, y - 1, x + 17, y + 17, borderColor);
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
