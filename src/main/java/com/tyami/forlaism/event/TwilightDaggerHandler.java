package com.tyami.forlaism.event;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.animation.TwilightDaggerAnimations;
import com.tyami.forlaism.registry.Items;
import com.tyami.watelib.animation.AnimationNetwork;
import com.tyami.watelib.animation.PlayerAnimationController;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 黄昏短剣シリーズのイベントハンドラー。
 * - Y <= -60 での覚醒・融合ギミック
 * - 双剣待機姿勢アニメーションの管理
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TwilightDaggerHandler {

    // 姿勢アニメーション中のプレイヤーUUID
    private static final Set<UUID> STANCE_PLAYERS = new HashSet<>();

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Player player = event.player;
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        // 1. サーバー側: 覚醒・融合ギミックチェック (Y <= -60)
        if (!player.level().isClientSide && player instanceof ServerPlayer serverPlayer) {
            checkAwakening(serverPlayer, mainHand, offHand);
        }

        // 2. 双剣待機姿勢の管理
        boolean holdingMoonlit = mainHand.is(Items.TWILIGHT_REVOLVING_MOONLIT_DAGGER.get());
        UUID uuid = player.getUUID();

        if (holdingMoonlit) {
            // チャージ中でない場合かつ、アニメーションが再生されていない場合に待機姿勢を開始
            if (!player.isUsingItem()) {
                if (!STANCE_PLAYERS.contains(uuid)) {
                    STANCE_PLAYERS.add(uuid);
                    try {
                        PlayerAnimationController.play(player, TwilightDaggerAnimations.DUAL_STANCE);
                        if (!player.level().isClientSide) {
                            AnimationNetwork.broadcast(player, TwilightDaggerAnimations.ID_STANCE);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } else {
            // 手放した場合は待機姿勢を解除
            if (STANCE_PLAYERS.remove(uuid)) {
                try {
                    PlayerAnimationController.stop(player);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * Y <= -60 での融合・覚醒チェック
     */
    private static void checkAwakening(ServerPlayer player, ItemStack mainHand, ItemStack offHand) {
        if (player.getY() > -60.0) return;

        boolean purpleInMain = mainHand.is(Items.TWILIGHT_PURPLE_DAGGER.get());
        boolean yellowInOff = offHand.is(Items.REINCARNATING_YELLOW_DAGGER.get());

        boolean yellowInMain = mainHand.is(Items.REINCARNATING_YELLOW_DAGGER.get());
        boolean purpleInOff = offHand.is(Items.TWILIGHT_PURPLE_DAGGER.get());

        // ユーザー指示の「紫を右手に月夜を左手に」パターンも念のため許容
        boolean purpleAndMoonlit = (purpleInMain && offHand.is(Items.TWILIGHT_REVOLVING_MOONLIT_DAGGER.get()))
                || (mainHand.is(Items.TWILIGHT_REVOLVING_MOONLIT_DAGGER.get()) && purpleInOff);

        boolean canAwaken = (purpleInMain && yellowInOff) || (yellowInMain && purpleInOff) || purpleAndMoonlit;

        if (!canAwaken) return;

        ServerLevel level = player.serverLevel();

        // 両手のアイテムを1つずつ消費
        mainHand.shrink(1);
        offHand.shrink(1);

        // メインハンドに「黄昏れ廻る月夜の短剣」を授与
        ItemStack result = new ItemStack(Items.TWILIGHT_REVOLVING_MOONLIT_DAGGER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, result);

        // 覚醒の豪華な演出
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.1F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.0F, 1.4F);

        // 黄昏の紫粒子と月光の黄粒子が全方位に爆発
        for (int i = 0; i < 50; i++) {
            double vx = (level.random.nextDouble() - 0.5) * 0.8;
            double vy = level.random.nextDouble() * 0.8;
            double vz = (level.random.nextDouble() - 0.5) * 0.8;
            level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(),
                    1, vx, vy, vz, 0.2);
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(),
                    1, vx * 0.5, vy * 0.5, vz * 0.5, 0.1);
        }

        player.displayClientMessage(
                Component.literal("§d§l黄昏§r§7と§e§l輪廻§r§7が奈落の底で交わり、§b§l黄昏れ廻る月夜の短剣§r§7が覚醒した…！"),
                false
        );
    }
}
