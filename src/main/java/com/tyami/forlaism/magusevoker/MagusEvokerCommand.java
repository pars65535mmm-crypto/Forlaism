package com.tyami.forlaism.magusevoker;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.tyami.forlaism.Forlaism;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 魔術師エヴォーカー（非Entityボス）の召喚・管理コマンド。
 * /magus_evoker spawn
 * /magus_evoker clear
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID)
public final class MagusEvokerCommand {

    private MagusEvokerCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(
                Commands.literal("magus_evoker")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("spawn")
                                .executes(MagusEvokerCommand::spawn))
                        .then(Commands.literal("clear")
                                .executes(MagusEvokerCommand::clear))
        );
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        if (!(src.getEntity() instanceof ServerPlayer player)) {
            src.sendFailure(Component.literal("§cプレイヤーのみ実行できます。"));
            return 0;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }

        Vec3 look = player.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0D, look.z);
        if (horiz.lengthSqr() < 1.0E-4D) {
            horiz = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            horiz = horiz.normalize();
        }

        double x = player.getX() + horiz.x * 4.0D;
        double y = player.getY();
        double z = player.getZ() + horiz.z * 4.0D;
        float yaw = (player.getYRot() + 180.0F) % 360.0F;

        MagusEvokerState state = MagusEvokerManager.spawn(level, x, y, z, yaw);
        src.sendSuccess(
                () -> Component.literal("§d" + MagusEvokerState.BOSS_NAME_FORM1 + " §fを召喚した (HP: 256 / ID: " + state.id.toString().substring(0, 8) + ")"),
                true
        );
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        int count = MagusEvokerManager.clearAll(src.getServer());
        src.sendSuccess(
                () -> Component.literal("§7" + MagusEvokerState.BOSS_NAME_FORM1 + " を " + count + " 体消去した。"),
                true
        );
        return count;
    }
}
