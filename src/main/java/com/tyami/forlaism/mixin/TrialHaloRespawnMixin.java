package com.tyami.forlaism.mixin;

import com.tyami.forlaism.item.HaloOfTheAdventAbility;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 界臨の光輪装備者のリスポーン要求を、HP破損による早期returnへ通さない。
 * 通常プレイヤーのリスポーン条件は一切変更しない。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class TrialHaloRespawnMixin {

    @Shadow
    public ServerPlayer player;

    @Shadow
    @Final
    private MinecraftServer server;

    @Inject(method = "handleClientCommand", at = @At("HEAD"), cancellable = true)
    private void forlaism$haloRespawnRecovery(
            ServerboundClientCommandPacket packet,
            CallbackInfo ci
    ) {
        if (packet.getAction() != ServerboundClientCommandPacket.Action.PERFORM_RESPAWN) return;
        if (!HaloOfTheAdventAbility.isProtected(player)) return;
        if (player.wonGame) return; // vanilla側のwonGame分岐に任せる

        player.resetLastActionTime();

        // 破損HP・死亡フラグでリスポーン要求が早期returnされないよう、安全値へ戻してから再生成する。
        player.revive();
        player.deathTime = 0;
        player.setHealth(HaloOfTheAdventAbility.SAFE_HEALTH);

        player = server.getPlayerList().respawn(player, false);
        if (server.isHardcore()) {
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            player.level().getGameRules().getRule(GameRules.RULE_SPECTATORSGENERATECHUNKS).set(false, server);
        }

        ci.cancel();
    }
}
