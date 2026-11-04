package com.tyami.forlaism.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

public class AwakeningEnchantment extends Enchantment {

    private static final EnchantmentCategory ALL_ITEMS =
            EnchantmentCategory.create(
                    "forlaism_awakening",
                    item -> true
            );

    public AwakeningEnchantment() {
        super(
                Rarity.COMMON,
                ALL_ITEMS,
                EquipmentSlot.values()
        );
    }

    @Override
    public int getMaxLevel() {
        return 1;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        return true;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return true;
    }
}