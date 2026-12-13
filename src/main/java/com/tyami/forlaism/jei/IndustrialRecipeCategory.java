package com.tyami.forlaism.jei;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.recipe.IndustrialRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

/**
 * 工業加工レシピ（{@code forlaism:industrial_processing}）の JEI カテゴリ。
 * JSON データパックの全工業レシピを自動表示する。
 */
public class IndustrialRecipeCategory implements IRecipeCategory<IndustrialRecipe> {

    /** JEI レシピタイプ。 */
    public static final RecipeType<IndustrialRecipe> TYPE =
            RecipeType.create(Forlaism.MOD_ID, "industrial_processing", IndustrialRecipe.class);

    private static final ResourceLocation BACKGROUND =
            new ResourceLocation(Forlaism.MOD_ID, "textures/gui/container/jeiyou.png");

    private final IDrawable background;
    private final IDrawable icon;

    public IndustrialRecipeCategory(IGuiHelper helper, ItemStack iconStack) {
        this.background = helper.createDrawable(BACKGROUND, 0, 0, 176, 86);
        this.icon = helper.createDrawableItemStack(iconStack);
    }

    @Override public RecipeType<IndustrialRecipe> getRecipeType() { return TYPE; }

    @Override public Component getTitle() { return Component.translatable("jei.forlaism.industrial_processing"); }

    @Override public IDrawable getBackground() { return background; }

    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, IndustrialRecipe recipe, IFocusGroup focuses) {
        // 入力アイテム
        builder.addSlot(RecipeIngredientRole.INPUT, 62, 35).addIngredients(recipe.input());
        // 出力アイテム
        builder.addSlot(RecipeIngredientRole.OUTPUT, 116, 35).addItemStack(recipe.result());

        // 液体入力
        FluidStack fluidIn = recipe.fluidInput();
        if (fluidIn != null) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 35).addFluidStack(fluidIn.getFluid(), fluidIn.getAmount());
        } else if (recipe.fluidPerOperation() > 0) {
            // 従来の FO 消費表記
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 35)
                    .addFluidStack(com.tyami.forlaism.registry.Fluids.FO.get(), recipe.fluidPerOperation());
        }

        // 液体出力
        FluidStack fluidOut = recipe.fluidOutput();
        if (fluidOut != null) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 152, 35).addFluidStack(fluidOut.getFluid(), fluidOut.getAmount());
        }

        // 副産物
        ItemStack byproduct = recipe.byproduct();
        if (!byproduct.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 116, 55).addItemStack(byproduct);
        }
    }

    /** RecipeManager から全工業レシピを取得。 */
    public static List<IndustrialRecipe> getAllRecipes() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        return mc.level.getRecipeManager()
                .getAllRecipesFor(com.tyami.forlaism.registry.ModRecipes.INDUSTRIAL_PROCESSING.get());
    }
}
