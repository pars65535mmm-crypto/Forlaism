package com.tyami.forlaism.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** {@link IndustrialRecipe} の JSON / ネットワーク読み書き。 */
public class IndustrialRecipeSerializer implements RecipeSerializer<IndustrialRecipe> {

    public static final IndustrialRecipeSerializer INSTANCE = new IndustrialRecipeSerializer();

    @Override
    public IndustrialRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
        String machine = GsonHelper.getAsString(json, "machine", "");
        if (machine.isEmpty()) throw new JsonSyntaxException("industrial recipe requires 'machine'");

        JsonElement inputJson = json.get("input");
        if (inputJson == null) throw new JsonSyntaxException("industrial recipe requires 'input'");
        Ingredient input = Ingredient.fromJson(inputJson);
        int inputCount = GsonHelper.getAsInt(json, "input_count", 1);

        FluidStack fluidInput = readFluid(json, "fluid_input");

        if (!json.has("result")) throw new JsonSyntaxException("industrial recipe requires 'result'");
        ItemStack result = CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, "result"), true);

        FluidStack fluidOutput = readFluid(json, "fluid_output");

        ItemStack byproduct = ItemStack.EMPTY;
        if (json.has("byproduct")) {
            byproduct = CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, "byproduct"), true);
        }
        float byproductChance = GsonHelper.getAsFloat(json, "byproduct_chance", 1.0f);

        int processingTime = GsonHelper.getAsInt(json, "processing_time", 100);
        int energyPerTick = GsonHelper.getAsInt(json, "energy_per_tick", 20);
        int fluidPerOperation = GsonHelper.getAsInt(json, "fluid_per_operation", 0);

        return new IndustrialRecipe(recipeId, machine, input, inputCount, fluidInput, result, fluidOutput,
                byproduct, byproductChance, processingTime, energyPerTick, fluidPerOperation);
    }

    @Nullable
    private static FluidStack readFluid(JsonObject json, String key) {
        if (!json.has(key)) return null;
        JsonObject obj = GsonHelper.getAsJsonObject(json, key);
        String fluidName = GsonHelper.getAsString(obj, "fluid");
        int amount = GsonHelper.getAsInt(obj, "amount", 1000);
        net.minecraft.world.level.material.Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(fluidName));
        if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) {
            throw new JsonSyntaxException("unknown fluid: " + fluidName);
        }
        return new FluidStack(fluid, Math.max(1, amount));
    }

    @Override
    public @Nullable IndustrialRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
        String machine = buf.readUtf();
        Ingredient input = Ingredient.fromNetwork(buf);
        int inputCount = buf.readVarInt();
        FluidStack fluidInput = buf.readBoolean() ? FluidStack.readFromPacket(buf) : null;
        ItemStack result = buf.readItem();
        FluidStack fluidOutput = buf.readBoolean() ? FluidStack.readFromPacket(buf) : null;
        ItemStack byproduct = buf.readItem();
        float byproductChance = buf.readFloat();
        int processingTime = buf.readVarInt();
        int energyPerTick = buf.readVarInt();
        int fluidPerOperation = buf.readVarInt();
        return new IndustrialRecipe(recipeId, machine, input, inputCount, fluidInput, result, fluidOutput,
                byproduct, byproductChance, processingTime, energyPerTick, fluidPerOperation);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf, IndustrialRecipe recipe) {
        buf.writeUtf(recipe.machine());
        recipe.input().toNetwork(buf);
        buf.writeVarInt(recipe.inputCount());
        FluidStack fluidInput = recipe.fluidInput();
        buf.writeBoolean(fluidInput != null);
        if (fluidInput != null) fluidInput.writeToPacket(buf);
        buf.writeItem(recipe.result());
        FluidStack fluidOutput = recipe.fluidOutput();
        buf.writeBoolean(fluidOutput != null);
        if (fluidOutput != null) fluidOutput.writeToPacket(buf);
        buf.writeItem(recipe.byproduct());
        buf.writeFloat(recipe.byproductChance());
        buf.writeVarInt(recipe.processingTime());
        buf.writeVarInt(recipe.energyPerTick());
        buf.writeVarInt(recipe.fluidPerOperation());
    }
}
