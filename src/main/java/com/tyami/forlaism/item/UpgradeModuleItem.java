package com.tyami.forlaism.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 工業機械の右外付けスロットに装着するアップグレードモジュール共通クラス。
 */
public class UpgradeModuleItem extends Item {

    private final String descKey;

    public UpgradeModuleItem(Properties properties, String descKey) {
        super(properties);
        this.descKey = descKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(descKey).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.forlaism.upgrade_usage").withStyle(ChatFormatting.GRAY));
    }
}
