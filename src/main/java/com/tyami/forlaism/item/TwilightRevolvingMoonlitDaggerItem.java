package com.tyami.forlaism.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.tyami.forlaism.animation.TwilightDaggerAnimations;
import com.tyami.forlaism.client.magiceffect.IMagicEffectItem;
import com.tyami.forlaism.client.magiceffect.MagicEffectStyle;
import com.tyami.watelib.animation.AnimationNetwork;
import com.tyami.watelib.animation.PlayerAnimationController;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 黄昏れ廻る月夜の短剣 (twilight_revolving_moonlit_dagger)
 *
 * - 攻撃力: 18 (18回多段連続攻撃)
 * - 攻撃速度: 16
 * - 耐久値: Infinity (壊れない)
 * - 右手「黃昏る々紫の短剣」＋左手「甦り廻す黃の短剣」を持って Y <= -60 に到達することで覚醒入手
 * - WaveTextLib アニメーションによる双剣の構え・連撃・特殊乱舞
 * - 特殊能力: 右クリック1秒チャージで「黄昏月夜・十八重輪廻」発動
 */
public class TwilightRevolvingMoonlitDaggerItem extends SwordItem implements IMagicEffectItem {

    // 黄昏の紫と月光の黄金が共鳴する幻想的なエフェクト
    public static final MagicEffectStyle EFFECT_STYLE = MagicEffectStyle.builder()
            .color(0x90B388FF) // 月光と黄昏の神秘的な淡い紫金
            .intensity(1.6f)
            .scale(1.2f)
            .speed(1.6f)
            .ringCount(5)
            .particleCount(18)
            .flares(true)
            .coreGlow(true)
            .build();

    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    public TwilightRevolvingMoonlitDaggerItem(Properties properties) {
        super(Tiers.NETHERITE, 3, -2.4F, properties.stacksTo(1).fireResistant());

        // 攻撃力 18 (基本1.0 + 17.0), 攻撃速度 16 (基本4.0 + 12.0)
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", 17.0D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Weapon modifier", 12.0D, AttributeModifier.Operation.ADDITION));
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
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    /**
     * 通常攻撃ヒット時: 18回連続攻撃（1回目のバニラ攻撃＋17回の超高速追撃）
     */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker instanceof Player player) {
            ServerLevel serverLevel = (ServerLevel) attacker.level();

            // 17回の追撃を実行（計18回攻撃）
            for (int i = 1; i <= 17; i++) {
                if (!target.isAlive()) break;

                // 無敵時間をリセットしてダメージを通す
                target.invulnerableTime = 0;
                target.hurt(attacker.level().damageSources().playerAttack(player), 18.0F);

                // 斬撃パーティクル
                double px = target.getX() + (attacker.getRandom().nextDouble() - 0.5) * 1.2;
                double py = target.getY() + target.getBbHeight() * 0.5 + (attacker.getRandom().nextDouble() - 0.5) * 0.8;
                double pz = target.getZ() + (attacker.getRandom().nextDouble() - 0.5) * 1.2;

                serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK, px, py, pz, 1, 0, 0, 0, 0);
                if (i % 2 == 0) {
                    serverLevel.sendParticles(ParticleTypes.PORTAL, px, py, pz, 3, 0.2, 0.2, 0.2, 0.1);
                } else {
                    serverLevel.sendParticles(ParticleTypes.CRIT, px, py, pz, 2, 0.2, 0.2, 0.2, 0.2);
                }
            }

            // サウンド
            serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2F, 1.4F);
            serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.BLAZE_HURT, SoundSource.PLAYERS, 0.7F, 1.8F);

            // 双剣乱舞アニメーションの再生 & ブロードキャスト
            try {
                PlayerAnimationController.play(player, TwilightDaggerAnimations.DUAL_SLASH);
                AnimationNetwork.broadcast(player, TwilightDaggerAnimations.ID_SLASH);
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    /**
     * 右クリックチャージ開始
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        player.startUsingItem(hand);

        if (!level.isClientSide) {
            try {
                PlayerAnimationController.play(player, TwilightDaggerAnimations.CHARGE_STANCE);
                AnimationNetwork.broadcast(player, TwilightDaggerAnimations.ID_CHARGE);
            } catch (Throwable ignored) {
            }
        }

        return InteractionResultHolder.consume(itemstack);
    }

    /**
     * チャージ中の処理（1秒＝20tick）
     */
    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int count) {
        int used = getUseDuration(stack) - count;

        if (level.isClientSide && living instanceof Player) {
            // クライアント側でチャージ粒子（紫と黃の光が集まる）
            Vec3 pos = living.position().add(0, 1.0, 0);
            for (int i = 0; i < 3; i++) {
                double angle = living.getRandom().nextDouble() * Math.PI * 2;
                double dist = 1.2 + living.getRandom().nextDouble() * 0.8;
                double ox = Math.cos(angle) * dist;
                double oz = Math.sin(angle) * dist;
                level.addParticle(
                        new DustParticleOptions(new Vector3f(0.7f, 0.2f, 0.9f), 1.0f),
                        pos.x + ox, pos.y + (living.getRandom().nextDouble() - 0.5), pos.z + oz,
                        -ox * 0.1, 0, -oz * 0.1
                );
                level.addParticle(
                        new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.2f), 1.0f),
                        pos.x - ox, pos.y + (living.getRandom().nextDouble() - 0.5), pos.z - oz,
                        ox * 0.1, 0, oz * 0.1
                );
            }
        }

        // 20 tick (ちょうど1秒) 経過した瞬間にチャージ完了サウンド
        if (used == 20) {
            level.playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 1.8F);
            level.playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.6F);

            if (living instanceof Player player && !level.isClientSide) {
                player.displayClientMessage(Component.literal("§d§l黄昏月夜§7の刃に力が満ちた…！"), true);
            }
        }
    }

    /**
     * チャージ解放時: 1秒以上なら特殊能力発動！
     */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        int used = getUseDuration(stack) - timeLeft;

        if (used >= 20 && living instanceof Player player) {
            if (!level.isClientSide) {
                executeSpecialAbility((ServerLevel) level, player, stack);
            }
        } else if (living instanceof Player player) {
            // 待機構えに戻す
            try {
                PlayerAnimationController.play(player, TwilightDaggerAnimations.DUAL_STANCE);
                AnimationNetwork.broadcast(player, TwilightDaggerAnimations.ID_STANCE);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * 特殊能力: 「黄昏月夜・十八重輪廻」
     * 前方瞬歩＋周囲の敵を捕捉し、時を切り裂く全方位18連撃（18回×18ダメージ）
     */
    private void executeSpecialAbility(ServerLevel level, Player player, ItemStack stack) {
        Vec3 look = player.getLookAngle();
        Vec3 origin = player.position();

        // 1. 前方への超高速ステップ (ダッシュ)
        player.setDeltaMovement(look.x * 1.8, 0.3, look.z * 1.8);
        player.hurtMarked = true;

        // 2. 周囲の敵を捕捉 (半径10ブロック)
        AABB area = player.getBoundingBox().inflate(10.0);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && e.isAlive() && !player.isAlliedTo(e));

        // 3. 捕捉した敵全員に超高速18連撃を叩き込む
        for (LivingEntity target : targets) {
            for (int i = 0; i < 18; i++) {
                target.invulnerableTime = 0;
                target.hurt(level.damageSources().playerAttack(player), 18.0F);

                double px = target.getX() + (level.random.nextDouble() - 0.5) * 1.5;
                double py = target.getY() + target.getBbHeight() * 0.5 + (level.random.nextDouble() - 0.5) * 1.0;
                double pz = target.getZ() + (level.random.nextDouble() - 0.5) * 1.5;

                level.sendParticles(ParticleTypes.SWEEP_ATTACK, px, py, pz, 1, 0, 0, 0, 0);
                if (i % 2 == 0) {
                    level.sendParticles(ParticleTypes.END_ROD, px, py, pz, 2, 0.1, 0.1, 0.1, 0.05);
                } else {
                    level.sendParticles(ParticleTypes.PORTAL, px, py, pz, 4, 0.2, 0.2, 0.2, 0.1);
                }
            }
        }

        // 4. 発動演出 (大回転音、雷光、ポータル)
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.9F, 1.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.7F, 1.8F);

        // 周囲に月光と黄昏の光輪パーティクル
        for (int i = 0; i < 36; i++) {
            double rad = Math.toRadians(i * 10);
            double rx = Math.cos(rad) * 4.0;
            double rz = Math.sin(rad) * 4.0;
            level.sendParticles(ParticleTypes.END_ROD,
                    origin.x + rx, origin.y + 0.5, origin.z + rz, 1, 0, 0.05, 0, 0.02);
            level.sendParticles(ParticleTypes.PORTAL,
                    origin.x + rx * 0.7, origin.y + 0.5, origin.z + rz * 0.7, 2, 0, 0.1, 0, 0.05);
        }

        // 5. アニメーション: 全身大回転双剣乱舞
        try {
            PlayerAnimationController.play(player, TwilightDaggerAnimations.BURST_ATTACK);
            AnimationNetwork.broadcast(player, TwilightDaggerAnimations.ID_BURST);
        } catch (Throwable ignored) {
        }

        // 6. クールダウン付与 (80tick = 4秒)
        player.getCooldowns().addCooldown(this, 80);

        player.displayClientMessage(Component.literal("§d§l黄昏月夜・十八重輪廻§r§7が解き放たれた！"), true);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag
    ) {
        // 万葉仮名
        tooltip.add(Component.literal("末以仁知於己留己止").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("計止以川毛天幾奈以己止").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("奈世加宇己加奈以毛乃").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("加无之太久奈以加无加久").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("之无之川奈止和加良奈以").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("毛宇和加良奈以").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("§6【双剣】§7手持ち時に双剣構えへ移行"));
        tooltip.add(Component.literal("§e【連撃】§7攻撃ヒット時に18回の超高速連撃"));
        tooltip.add(Component.literal("§d【特殊】§7右クリック1秒チャージで「黄昏月夜・十八重輪廻」"));
    }
}
