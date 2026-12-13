package com.tyami.forlaism.recipe;

import com.tyami.forlaism.registry.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * 工業加工レシピ。JSON データパック（{@code data/forlaism/recipes/...}）で定義する。
 *
 * <p>従来ハードコードされていたレシピ（{@code ReactorRecipes} 等の直書き、および
 * {@code Tier2MachineBlockEntity} のコンストラクタ引数による直書き）を
 * データパック JSON へ移行できるようにするための共通 {@link RecipeType}。
 *
 * <p>JSON スキーマ:
 * <pre>{@code
 * {
 *   "type": "forlaism:industrial_processing",
 *   "machine": "forlaism:forlaism_reactor",        // 対象機械のブロックID
 *   "input": { "item": "forlaism:incomplete_forlaism_star_core" },   // または { "tag": "..." }
 *   "input_count": 1,
 *   "fluid_input": { "fluid": "forlaism:fo", "amount": 10000 },      // 省略可
 *   "result": { "item": "forlaism:forlaism_star_core", "count": 1 },
 *   "fluid_output": { "fluid": "forlaism:fo", "amount": 100 },       // 省略可
 *   "byproduct": { "item": "forlaism:forlaism_dust", "count": 1 },   // 省略可
 *   "byproduct_chance": 0.1,                                          // 省略可 (0.0-1.0)
 *   "processing_time": 1280,      // ticks (アップグレードで短縮)
 *   "energy_per_tick": 20000,     // FE/t (アップグレードで増減)
 *   "fluid_per_operation": 10000  // 1回処理あたり液体消費 mB
 * }
 * }</pre>
 */
public class IndustrialRecipe implements Recipe<Container> {

    private final ResourceLocation id;
    private final String machine;
    private final Ingredient input;
    private final int inputCount;
    @Nullable
    private final FluidStack fluidInput;
    private final ItemStack result;
    @Nullable
    private final FluidStack fluidOutput;
    private final ItemStack byproduct;
    private final float byproductChance;
    private final int processingTime;
    private final int energyPerTick;
    private final int fluidPerOperation;

    public IndustrialRecipe(ResourceLocation id, String machine, Ingredient input, int inputCount,
                            @Nullable FluidStack fluidInput, ItemStack result, @Nullable FluidStack fluidOutput,
                            ItemStack byproduct, float byproductChance,
                            int processingTime, int energyPerTick, int fluidPerOperation) {
        this.id = id;
        this.machine = machine;
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.fluidInput = fluidInput != null && !fluidInput.isEmpty() ? fluidInput.copy() : null;
        this.result = result.copy();
        this.fluidOutput = fluidOutput != null && !fluidOutput.isEmpty() ? fluidOutput.copy() : null;
        this.byproduct = byproduct == null ? ItemStack.EMPTY : byproduct.copy();
        this.byproductChance = Math.max(0.0f, Math.min(1.0f, byproductChance));
        this.processingTime = Math.max(1, processingTime);
        this.energyPerTick = Math.max(0, energyPerTick);
        this.fluidPerOperation = Math.max(0, fluidPerOperation);
    }

    // ---- accessors ----

    public String machine() { return machine; }

    public Ingredient input() { return input; }

    public int inputCount() { return inputCount; }

    @Nullable
    public FluidStack fluidInput() { return fluidInput == null ? null : fluidInput.copy(); }

    public ItemStack result() { return result.copy(); }

    @Nullable
    public FluidStack fluidOutput() { return fluidOutput == null ? null : fluidOutput.copy(); }

    public ItemStack byproduct() { return byproduct.copy(); }

    public float byproductChance() { return byproductChance; }

    public int processingTime() { return processingTime; }

    public int energyPerTick() { return energyPerTick; }

    public int fluidPerOperation() { return fluidPerOperation; }

    /** このレシピが指定マシン ID 向けか。 */
    public boolean forMachine(String machineId) { return this.machine.equals(machineId); }

    /** 指定アイテムがこのレシピの入力に合致するか（個数込み）。 */
    public boolean matchesInput(ItemStack stack) {
        return !stack.isEmpty() && input.test(stack) && stack.getCount() >= inputCount;
    }

    // ---- Recipe implementation ----

    @Override
    public boolean matches(Container container, Level level) {
        // 工業機械は自前でスロット管理するため、入力スロットが空でなく材料を満たすことのみ確認する。
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (matchesInput(container.getItem(i))) return true;
        }
        return false;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return true; }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) { return result.copy(); }

    /** 後方互換: レジストリアクセスなしの結果取得。 */
    public ItemStack getResultItem() { return result.copy(); }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public ResourceLocation getId() { return id; }

    @Override
    public RecipeSerializer<?> getSerializer() { return ModRecipes.INDUSTRIAL_PROCESSING_SERIALIZER.get(); }

    @Override
    public RecipeType<?> getType() { return ModRecipes.INDUSTRIAL_PROCESSING.get(); }

    @Override
    public boolean isSpecial() { return true; }
}
