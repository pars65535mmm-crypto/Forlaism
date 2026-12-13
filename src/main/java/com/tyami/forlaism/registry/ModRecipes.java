package com.tyami.forlaism.registry;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.recipe.IndustrialRecipe;
import com.tyami.forlaism.recipe.IndustrialRecipeSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 工業レシピの {@link RecipeType} / {@link RecipeSerializer} 登録。 */
public class ModRecipes {

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Forlaism.MOD_ID);

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, Forlaism.MOD_ID);

    /** 工業加工レシピタイプ ID: {@code forlaism:industrial_processing} */
    public static final RegistryObject<RecipeType<IndustrialRecipe>> INDUSTRIAL_PROCESSING =
            RECIPE_TYPES.register("industrial_processing", () -> new RecipeType<IndustrialRecipe>() {
                @Override
                public String toString() { return Forlaism.MOD_ID + ":industrial_processing"; }
            });

    public static final RegistryObject<RecipeSerializer<IndustrialRecipe>> INDUSTRIAL_PROCESSING_SERIALIZER =
            RECIPE_SERIALIZERS.register("industrial_processing", () -> IndustrialRecipeSerializer.INSTANCE);
}
