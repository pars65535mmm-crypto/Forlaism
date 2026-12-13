package com.tyami.forlaism.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class IndustrialAlloyArmorItem extends ArmorItem {
    private final IndustrialAlloyProfile profile;
    public IndustrialAlloyArmorItem(IndustrialAlloyProfile profile, Type type, Properties properties) {
        super(profile.armor, type, properties);
        this.profile = profile;
    }
    @Override public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (level.isClientSide || !hasFullSet(player)) return;
        player.addEffect(new MobEffectInstance(profile.setEffect, 45, profile.setAmplifier, true, false));
    }
    private boolean hasFullSet(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            if (!(stack.getItem() instanceof IndustrialAlloyArmorItem armor) || armor.profile != profile) return false;
        }
        return true;
    }
}
