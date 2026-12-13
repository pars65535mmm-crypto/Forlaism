package com.tyami.forlaism.item;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

public final class IndustrialAlloyTier implements Tier {
    private final Supplier<Item> repair;
    private final int uses;
    private final float speed;
    private final int level;
    private final int enchantmentValue;

    public IndustrialAlloyTier(Supplier<Item> repair, int uses, float speed, int level, int enchantmentValue) {
        this.repair = repair;
        this.uses = uses;
        this.speed = speed;
        this.level = level;
        this.enchantmentValue = enchantmentValue;
    }
    @Override public int getUses() { return uses; }
    @Override public float getSpeed() { return speed; }
    @Override public float getAttackDamageBonus() { return 0.0F; }
    @Override public int getLevel() { return level; }
    @Override public int getEnchantmentValue() { return enchantmentValue; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(repair.get()); }
}
