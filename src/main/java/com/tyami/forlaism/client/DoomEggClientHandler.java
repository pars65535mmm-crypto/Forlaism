package com.tyami.forlaism.client;

import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 卵パケットを受け取って段階ごとの演出を行うクライアント側の入口。
 */
@OnlyIn(Dist.CLIENT)
public final class DoomEggClientHandler {

    private DoomEggClientHandler() {
    }

    public static void handleStage(int stage) {
        Minecraft mc = Minecraft.getInstance();
        switch (stage) {
            case 1, 2, 3 -> {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
                mc.setScreen(new DoomFakeErrorScreen(stage));
            }
            case 4 -> saveAndExitToTitle();
            case 5 -> ClientDoomHandler.start();
            default -> {
            }
        }
    }

    /** PauseScreenの「タイトルへ戻る」と同じ手順で、保存しながら切断する。 */
    private static void saveAndExitToTitle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        boolean localServer = mc.isLocalServer();
        boolean realms = mc.isConnectedToRealms();

        mc.level.disconnect();
        if (localServer) {
            mc.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            mc.clearLevel();
        }

        TitleScreen title = new TitleScreen();
        if (localServer) {
            mc.setScreen(title);
        } else if (realms) {
            mc.setScreen(new RealmsMainScreen(title));
        } else {
            mc.setScreen(new JoinMultiplayerScreen(title));
        }
    }
}
