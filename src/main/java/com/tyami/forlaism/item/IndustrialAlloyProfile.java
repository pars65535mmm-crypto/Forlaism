package com.tyami.forlaism.item;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import java.util.function.Supplier;

public final class IndustrialAlloyProfile {
    public enum Ability { PRISM_BREAK, AURORA_DASH, EMBER_FELL, VOID_TILL, STELLAR_PHASE }
    public final String id;
    public final Supplier<Item> repair;
    public final MobEffect hitEffect;
    public final int hitAmplifier;
    public final MobEffect setEffect;
    public final int setAmplifier;
    public final IndustrialAlloyTier tier;
    public final IndustrialAlloyArmorMaterial armor;
    public final Ability ability;
    public final int swordDamage;
    public final float axeDamage;
    public final float shovelDamage;

    public IndustrialAlloyProfile(String id, Supplier<Item> repair, int uses, float speed, int level,
                                  int enchantmentValue, MobEffect hitEffect, int hitAmplifier,
                                  MobEffect setEffect, int setAmplifier, Ability ability,
                                  int swordDamage, float axeDamage, float shovelDamage,
                                  int[] defense, float toughness, float knockbackResistance) {
        this.id = id;
        this.repair = repair;
        this.hitEffect = hitEffect;
        this.hitAmplifier = hitAmplifier;
        this.setEffect = setEffect;
        this.setAmplifier = setAmplifier;
        this.ability = ability;
        this.swordDamage = swordDamage;
        this.axeDamage = axeDamage;
        this.shovelDamage = shovelDamage;
        this.tier = new IndustrialAlloyTier(repair, uses, speed, level, enchantmentValue);
        this.armor = new IndustrialAlloyArmorMaterial(this, defense, toughness, knockbackResistance);
    }
}
