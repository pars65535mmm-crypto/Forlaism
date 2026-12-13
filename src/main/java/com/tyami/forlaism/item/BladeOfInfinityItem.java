package com.tyami.forlaism.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

import com.tyami.watelib.effect.GradientDirection;
import com.tyami.watelib.item.IAnimatedItemVisual;
import com.tyami.watelib.item.IAnimatedTextItem;
import com.tyami.watelib.text.AnimatedText;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.UseAnim;

/**
 * infinity of blade.
 *
 * 儀式祭壇の7x7グリッドで、無限を剣の形に並べて作る剣。
 *
 * 性能:
 *   - 攻撃力: 1E+308（通常の攻撃力では到達できないため、攻撃時に対象を消滅させる）
 *   - 攻撃速度: 64
 *   - 耐久値: 壊れない（isDamageable=false）
 *
 * ツールチップ:
 *   「限りがあるものって虚しいよね」
 *   それは彼が言った言葉の一つだった
 */
public class BladeOfInfinityItem extends SwordItem
        implements IAnimatedTextItem, IAnimatedItemVisual {

    /** 攻撃力。バニラの属性上限を超えるため、実際の撃破はイベントで補完する。 */
    public static final double ATTACK_DAMAGE = 1.0E308D;

    /** 攻撃速度（最終値）。バニラの基礎値4.0を含めて64にする。 */
    public static final double ATTACK_SPEED = 64.0D;

    /** プレイヤーの基礎攻撃速度（Player#createAttributes の Attack Speed = 4.0）。 */
    public static final double BASE_ATTACK_SPEED = 4.0D;

    /** ATTACK_SPEED属性に加算する修正値。4.0 + 60.0 = 64.0。 */
    public static final double ATTACK_SPEED_MODIFIER = ATTACK_SPEED - BASE_ATTACK_SPEED;

    /** クライアント表示用の攻撃力文字列。 */
    public static final String ATTACK_DAMAGE_TEXT = "1E+308";

    public BladeOfInfinityItem(Properties properties) {
        super(
                infinityTier(),
                0,
                0.0F,
                properties.stacksTo(1).fireResistant().rarity(Rarity.EPIC)
        );
    }

    /**
     * 壊れない剣として扱うため、取り回し用のTierはネザライトを流用する。
     * 耐久値は {@link #isDamageable(ItemStack)} で無効化する。
     */
    private static Tier infinityTier() {
        return Tiers.NETHERITE;
    }

    // =========================================================
    // 属性
    // =========================================================

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND) {
            return super.getDefaultAttributeModifiers(slot);
        }

        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();

        // 攻撃力 1E+308。
        // バニラの Attack Damage 属性は内部で上限クランプされるため、
        // 実際の撃破は BladeOfInfinityEvents / hurtEnemy で補完する。
        builder.put(
                Attributes.ATTACK_DAMAGE,
                new AttributeModifier(
                        BASE_ATTACK_DAMAGE_UUID,
                        "Weapon modifier",
                        ATTACK_DAMAGE,
                        AttributeModifier.Operation.ADDITION
                )
        );

        // 攻撃速度 64（基礎4.0 + 修正60.0）。
        builder.put(
                Attributes.ATTACK_SPEED,
                new AttributeModifier(
                        BASE_ATTACK_SPEED_UUID,
                        "Weapon modifier",
                        ATTACK_SPEED_MODIFIER,
                        AttributeModifier.Operation.ADDITION
                )
        );

        return builder.build();
    }

    // =========================================================
    // 攻撃力 1E+308
    // =========================================================

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // バニラの通常攻撃力では1E+308を表現できない。
        // 有限体力の対象は、攻撃力1E+308を受けたものとして撃破する。
        if (!attacker.level().isClientSide) {
            applyInfinityDamage(target);
        }

        // 耐久値は消費しない。
        return true;
    }

    /**
     * 1E+308攻撃力による撃破を適用する。
     * 呼び出し側でサーバー側かどうかを確認すること。
     */
    public static void applyInfinityDamage(LivingEntity target) {
        if (target == null || target.isRemoved() || !target.isAlive()) {
            return;
        }

        // kill() は hurt(OUT_OF_WORLD, Float.MAX_VALUE) に相当し、
        // 無敵や耐性がある対象も撃破する。
        target.kill();
    }

    // =========================================================
    // 耐久値 壊れない
    // =========================================================

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return 0;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return false;
    }

    // =========================================================
    // 1秒右クリック → 宇宙空間 + 無限時間 → 永遠に動かない
    // =========================================================

    /** 右クリック開始から発動までの時間。1秒 = 20tick。 */
    public static final int CHARGE_TICKS = 20;

    /** 発動後のクールタイム。10秒 = 200tick。 */
    public static final int COOLDOWN_TICKS = 200;

    /** 効果半径。 */
    public static final double RADIUS = 30.0D;

    @Override
    public int getUseDuration(ItemStack stack) {
        return CHARGE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public boolean useOnRelease(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            player.startUsingItem(hand);
        } else {
            player.startUsingItem(hand);
        }

        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        int usedTicks = getUseDuration(stack) - timeLeft;
        if (usedTicks < CHARGE_TICKS) {
            return;
        }

        if (level.isClientSide) {
            return;
        }

        if (!(livingEntity instanceof ServerPlayer player)) {
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return;
        }

        com.tyami.forlaism.world.InfinityCosmosManager.activate(serverLevel, player, RADIUS);

        // 10秒クールタイム
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
    }

    // =========================================================
    // wavetextlib (watelib): グラデーション名 + アニメツールチップ
    // =========================================================

    /** 深い夜空の青。 */
    private static final int COLOR_NIGHT = 0x0A0A2E;

    /** 遥か彼方の青。 */
    private static final int COLOR_AZURE = 0x3355CC;

    /** 静寂の白。 */
    private static final int COLOR_WHITE = 0xFFFFFF;

    /** 星の金。 */
    private static final int COLOR_STAR = 0xFFD966;

    @Override
    public AnimatedText createAnimatedName(ItemStack stack) {
        return AnimatedText.translatable(this.getDescriptionId(stack))
                // タイプライター: 4tickごとに1文字、初回10tick待つ
                .typewriter(4, 10)
                // 深い夜空 → 遥か彼方の青 → 白 → 星の金
                .gradient(COLOR_NIGHT, COLOR_AZURE, COLOR_WHITE, COLOR_STAR)
                // ゆっくり流れる
                .gradientSpeed(0.20F)
                .gradientPhase(0.6F)
                // ほんのり白光
                .glow(0x40FFFFFF, 1);
    }

    @Override
    public AnimatedText createAnimatedTooltip(ItemStack stack, int lineIndex) {
        // 1行目
        if (lineIndex == 1) {
            return AnimatedText.translatable(this.getDescriptionId(stack) + ".animated_tooltip.1")
                    // タイプライター: 2tickごとに1文字、初回15tick
                    .typewriter(2, 15)
                    .gradient(GradientDirection.CENTER_OUT, COLOR_AZURE, COLOR_STAR, COLOR_WHITE)
                    .gradientSpeed(0.15F)
                    .gradientPhase(0.5F)
                    .outline(0x80000000, 1);
        }

        // 2行目
        if (lineIndex == 2) {
            return AnimatedText.translatable(this.getDescriptionId(stack) + ".animated_tooltip.2")
                    // タイプライター（もっとゆっくり）
                    .typewriter(3, 40)
                    .gradient(COLOR_NIGHT, COLOR_WHITE)
                    .gradientSpeed(0.10F)
                    .glow(0x30FFD966, 1);
        }

        return null;
    }
}
