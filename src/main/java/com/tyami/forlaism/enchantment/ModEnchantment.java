package com.tyami.forlaism.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

import java.util.function.Predicate;

/**
 * 汎用エンチャント基底クラス。
 * 最大レベルやコスト計算、付与可能アイテムのカスタム条件を柔軟に設定可能。
 */
public class ModEnchantment extends Enchantment {

    private final int maxLevel;
    private final int minCostBase;
    private final int minCostPerLevel;
    private final int maxCostOffset;
    private final Predicate<ItemStack> customCanEnchant;
    private final boolean isTreasure;

    public ModEnchantment(
            Rarity rarity,
            EnchantmentCategory category,
            EquipmentSlot[] slots,
            int maxLevel,
            int minCostBase,
            int minCostPerLevel,
            int maxCostOffset,
            Predicate<ItemStack> customCanEnchant,
            boolean isTreasure
    ) {
        super(rarity, category, slots);
        this.maxLevel = maxLevel;
        this.minCostBase = minCostBase;
        this.minCostPerLevel = minCostPerLevel;
        this.maxCostOffset = maxCostOffset;
        this.customCanEnchant = customCanEnchant;
        this.isTreasure = isTreasure;
    }

    public static Builder builder(Rarity rarity, EnchantmentCategory category, EquipmentSlot... slots) {
        return new Builder(rarity, category, slots);
    }

    @Override
    public int getMaxLevel() {
        return this.maxLevel;
    }

    @Override
    public int getMinCost(int level) {
        return this.minCostBase + (level - 1) * this.minCostPerLevel;
    }

    @Override
    public int getMaxCost(int level) {
        return this.getMinCost(level) + this.maxCostOffset;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        if (this.customCanEnchant != null) {
            return this.customCanEnchant.test(stack);
        }
        return super.canEnchant(stack);
    }

    @Override
    public boolean isTreasureOnly() {
        return this.isTreasure;
    }

    public static class Builder {
        private final Rarity rarity;
        private final EnchantmentCategory category;
        private final EquipmentSlot[] slots;
        private int maxLevel = 1;
        private int minCostBase = 10;
        private int minCostPerLevel = 10;
        private int maxCostOffset = 20;
        private Predicate<ItemStack> customCanEnchant = null;
        private boolean isTreasure = false;

        public Builder(Rarity rarity, EnchantmentCategory category, EquipmentSlot[] slots) {
            this.rarity = rarity;
            this.category = category;
            this.slots = slots;
        }

        public Builder maxLevel(int maxLevel) {
            this.maxLevel = maxLevel;
            return this;
        }

        public Builder cost(int base, int perLevel, int offset) {
            this.minCostBase = base;
            this.minCostPerLevel = perLevel;
            this.maxCostOffset = offset;
            return this;
        }

        public Builder canEnchant(Predicate<ItemStack> predicate) {
            this.customCanEnchant = predicate;
            return this;
        }

        public Builder treasure(boolean isTreasure) {
            this.isTreasure = isTreasure;
            return this;
        }

        public ModEnchantment build() {
            return new ModEnchantment(
                    this.rarity, this.category, this.slots,
                    this.maxLevel, this.minCostBase, this.minCostPerLevel,
                    this.maxCostOffset, this.customCanEnchant, this.isTreasure
            );
        }
    }
}
