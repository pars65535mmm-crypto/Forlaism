package com.tyami.forlaism.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public final class IndustrialAlloyArmorMaterial implements ArmorMaterial {
    private final IndustrialAlloyProfile profile;
    private final int[] defense;
    private final float toughness;
    private final float knockbackResistance;
    public IndustrialAlloyArmorMaterial(IndustrialAlloyProfile profile, int[] defense, float toughness, float knockbackResistance) { this.profile = profile; this.defense = defense; this.toughness = toughness; this.knockbackResistance = knockbackResistance; }
    @Override public int getDurabilityForType(ArmorItem.Type type) { return new int[]{429, 495, 528, 561}[type.getSlot().getIndex()] * (profile.tier.getUses() / 1000); }
    @Override public int getDefenseForType(ArmorItem.Type type) { return defense[type.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return 18 + profile.tier.getEnchantmentValue() / 3; }
    @Override public net.minecraft.sounds.SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(profile.repair.get()); }
    @Override public String getName() { return "forlaism:" + profile.id; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return knockbackResistance; }
}
