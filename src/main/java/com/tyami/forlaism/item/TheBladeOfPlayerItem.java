package com.tyami.forlaism.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.tyami.forlaism.playdamage.PlayDamageSkillExecutor;
import com.tyami.watelib.item.IAnimatedTextItem;
import com.tyami.watelib.text.AnimatedText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 【遊戯者の剣 (The Blade of the Player)】
 *
 * 攻撃力: 28
 * ダメージ経路: 戯ダメージ (Play Damage)
 *
 * 特徴:
 *   - 左クリック: 10マス独自レイキャスト検知 & 戯ダメージ執行（kumorizoraneko等も物理抹消）。バニラ攻撃は抑止（二重ダメージなし）
 *   - 右クリック: 単一の独特な領域効果「絶対領域（遊戯の理）」を発動（スキル選択なし。クールダウンあり）
 *   - 名前グラデーション: 弱い黒と白 (波なし)
 *   - ツールチップ: 特殊配置 (中央揃え / 左寄り中央揃え / 左揃え)
 */
public class TheBladeOfPlayerItem extends SwordItem implements IAnimatedTextItem {

    public static final float ATTACK_DAMAGE = 28.0F;
    /** 攻撃速度ボーナス。基礎4.0 + 素体-2.4 + 本値 = 3.2/s まで高速化。 */
    public static final double ATTACK_SPEED = 1.6D;

    private static final UUID ATK_UUID = UUID.fromString("7b22f811-2222-3333-4444-555555555501");
    private static final UUID SPD_UUID = UUID.fromString("7b22f811-2222-3333-4444-555555555502");

    public TheBladeOfPlayerItem(Properties properties) {
        super(
                Tiers.NETHERITE,
                0,
                -2.4F,
                properties.stacksTo(1).fireResistant().rarity(Rarity.EPIC)
        );
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 右クリック: 単一の「絶対領域」を発動（スキル選択なし。クールダウンあり）
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            PlayDamageSkillExecutor.executeDomain(serverPlayer);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> original = super.getDefaultAttributeModifiers(slot);
        if (slot != EquipmentSlot.MAINHAND) {
            return original;
        }

        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        original.forEach(builder::put);

        // 素体(1.0 + ネザライト4.0)を含め、総攻撃力がちょうど ATTACK_DAMAGE になるよう補正
        double baseAttackDamage = 1.0D + Tiers.NETHERITE.getAttackDamageBonus();
        builder.put(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ATK_UUID, "blade_of_player_attack", ATTACK_DAMAGE - baseAttackDamage, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED,
                new AttributeModifier(SPD_UUID, "blade_of_player_speed", ATTACK_SPEED, AttributeModifier.Operation.ADDITION));

        return builder.build();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // 戯ダメージは PlayDamageAttackPacket + PlayDamageEngine で厳密に1回だけ適用する。
        // バニラ攻撃はキャンセル済み。ここで二重適用しない。
        return true;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("遊戯者の剣");
    }

    @Override
    public AnimatedText createAnimatedName(ItemStack stack) {
        return AnimatedText.translatable(this.getDescriptionId(stack))
                .gradient(0xFF4A4A4A, 0xFFE0E0E0);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.add(Component.literal("        これは遊びだ。        ").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    君主はそう言った").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("それは彼が君主として言った最初の言葉となった").withStyle(ChatFormatting.GRAY));
    }
}
