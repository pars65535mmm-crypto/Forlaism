package com.tyami.forlaism.item;

import com.tyami.forlaism.network.DoomEggPacket;
import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.world.DoomEggData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

/**
 * ゾンビのスポーンエッグそっくりの見た目の呪われた卵。
 * 右クリックするたびにワールドの段階が進む（ {@link DoomEggData} ）。
 */
public class DoomEggItem extends Item {

    public DoomEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide()) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }

        MinecraftServer server = level.getServer();
        if (server == null) {
            return InteractionResultHolder.fail(stack);
        }

        int stage = DoomEggData.get(server).advance();

        // 連打で段階が飛ばないように少しだけクールダウン
        serverPlayer.getCooldowns().addCooldown(this, 20);

        // 4回目は先にワールドを全部保存してからクライアントをタイトルへ戻す
        if (stage == 4) {
            server.saveEverything(false, false, true);
        }

        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> serverPlayer),
                new DoomEggPacket(stage)
        );

        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.forlaism.doom_egg.1"));
        tooltip.add(Component.translatable("tooltip.forlaism.doom_egg.2"));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
