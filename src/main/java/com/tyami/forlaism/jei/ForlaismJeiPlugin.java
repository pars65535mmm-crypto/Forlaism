package com.tyami.forlaism.jei;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.recipe.AltarCraftRecipeManager;
import com.tyami.forlaism.registry.Blocks;
import com.tyami.forlaism.registry.Items;
import com.tyami.forlaism.screen.AltarCraftScreen;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Forlaism JEI プラグイン。
 *
 * <p>工業レシピは {@link IndustrialRecipeCategory} 1 カテゴリに集約し、
 * {@code forlaism:industrial_processing} の JSON データパックレシピを
 * RecipeManager から自動取得して全て表示する。
 * 儀式（AltarCraft）は専用カテゴリを維持。
 */
@JeiPlugin
public class ForlaismJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID =
            new ResourceLocation(Forlaism.MOD_ID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {

        var h = registration.getJeiHelpers().getGuiHelper();

        registration.addRecipeCategories(
                // 工業加工（全工業レシピを自動表示）
                new IndustrialRecipeCategory(h, new ItemStack(Items.FORLAISM_ALLOY_MACHINE.get())),
                // 儀式祭壇 (7x7)
                new AltarCraftRecipeCategory(h)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {

        // =========================================================
        // 工業加工レシピ（JSON データパックを RecipeManager から自動取得）
        // =========================================================
        registration.addRecipes(
                IndustrialRecipeCategory.TYPE,
                IndustrialRecipeCategory.getAllRecipes()
        );

        // =========================================================
        // Altar Craft (7x7)
        // =========================================================
        registration.addRecipes(
                AltarCraftRecipeCategory.TYPE,
                AltarCraftRecipeManager.getAll()
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        // 工業加工の触媒
        registration.addRecipeCatalyst(new ItemStack(Items.FORLAISM_ALLOY_MACHINE.get()), IndustrialRecipeCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.FORLAISM_CONCENTRATOR.get()), IndustrialRecipeCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.FORLAISM_REACTOR.get()), IndustrialRecipeCategory.TYPE);
        // 儀式
        registration.addRecipeCatalyst(new ItemStack(Blocks.RITUAL_ALTAR.get()), AltarCraftRecipeCategory.TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(AltarCraftScreen.class, 150, 74, 20, 16, AltarCraftRecipeCategory.TYPE);
    }
}
