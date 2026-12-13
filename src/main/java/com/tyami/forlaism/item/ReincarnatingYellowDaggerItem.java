package com.tyami.forlaism.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.tyami.forlaism.client.magiceffect.IMagicEffectItem;
import com.tyami.forlaism.client.magiceffect.MagicEffectStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 甦り廻す黃の短剣 (reincarnating_yellow_dagger)
 *
 * - 攻撃力 18
 * - 攻撃速度 2
 * - 耐久値 inf (壊れない)
 * - 使用できない
 * - エンドシティのチェストに 0.1% で出現
 */
public class ReincarnatingYellowDaggerItem extends SwordItem implements IMagicEffectItem {

    // 輪廻と反復を感じさせる高速回転する幾重もの黄金リングエフェクト
    public static final MagicEffectStyle EFFECT_STYLE = MagicEffectStyle.builder()
            .color(0x90FFD700) // 黄金・イエローゴールド
            .intensity(1.5f)
            .scale(1.0f)
            .speed(2.2f) // 高速で回転・反復する
            .ringCount(6) // 多重のリングが重なり廻る
            .particleCount(16)
            .flares(true)
            .coreGlow(true)
            .build();

    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    public ReincarnatingYellowDaggerItem(Properties properties) {
        super(Tiers.NETHERITE, 3, -2.4F, properties.stacksTo(1).fireResistant());

        // 攻撃力 18 (基本1.0 + 17.0), 攻撃速度 2 (基本4.0 - 2.0)
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", 17.0D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Weapon modifier", -2.0D, AttributeModifier.Operation.ADDITION));
        this.defaultModifiers = builder.build();
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.defaultModifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public MagicEffectStyle getMagicEffect(@NotNull ItemStack stack) {
        return EFFECT_STYLE;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return false;
    }

    /**
     * 使用できないため、攻撃をキャンセルする。
     */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.literal("この短剣は使用できないようだ…")
                    .withStyle(ChatFormatting.GOLD), true);
        }
        return true; // バニラの通常攻撃処理をキャンセル
    }

    /**
     * 右クリック使用も不可。
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            player.displayClientMessage(Component.literal("この短剣は使用できないようだ…")
                    .withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResultHolder.fail(itemstack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.literal("何度も繰り返す").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("何度もやり直す").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("何度も始める").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("終わるのは一度だけである").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("§c※使用できない"));
    }
}
