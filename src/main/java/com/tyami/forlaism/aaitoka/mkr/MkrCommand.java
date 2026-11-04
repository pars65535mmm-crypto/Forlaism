package com.tyami.forlaism.aaitoka.mkr;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tyami.forlaism.Forlaism;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;
import java.util.List;

/**
 * MKR（適応即死エンジン）を操作・実行するためのコマンド群。
 * /mkr adapt
 * /mkr adapt <targets>
 * /mkr inspect
 * /mkr setmodel <model>
 * /mkr seturl <url>
 * /mkr clearcache
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID)
public final class MkrCommand {

    private MkrCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(
                Commands.literal("mkr")
                        .requires(source -> source.hasPermission(2))
                        // /mkr adapt (視線の先の対象)
                        .then(Commands.literal("adapt")
                                .executes(MkrCommand::executeAdaptRaycast)
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(MkrCommand::executeAdaptTargets)))
                        // /mkr inspect (視線の先の対象の解剖カルテを表示)
                        .then(Commands.literal("inspect")
                                .executes(MkrCommand::executeInspect))
                        // /mkr setmodel <model>
                        .then(Commands.literal("setmodel")
                                .then(Commands.argument("model", StringArgumentType.string())
                                        .executes(MkrCommand::executeSetModel)))
                        // /mkr seturl <url>
                        .then(Commands.literal("seturl")
                                .then(Commands.argument("url", StringArgumentType.greedyString())
                                        .executes(MkrCommand::executeSetUrl)))
                        // /mkr clearcache
                        .then(Commands.literal("clearcache")
                                .executes(MkrCommand::executeClearCache))
        );
    }

    /**
     * 視線の先のエンティティに適応即死を実行。
     */
    private static int executeAdaptRaycast(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        Entity target = getLookTarget(player, 64.0D);
        if (target == null) {
            source.sendFailure(Component.literal("視線の先に対象エンティティが見つかりません（最大64ブロック）。"));
            return 0;
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            MkrEngine.adaptAndAnnihilate(serverLevel, target, player);
            return 1;
        }
        return 0;
    }

    /**
     * セレクタで指定されたエンティティ群に適応即死を実行。
     */
    private static int executeAdaptTargets(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        try {
            Collection<? extends Entity> targets = EntityArgument.getEntities(ctx, "targets");
            int count = 0;
            for (Entity target : targets) {
                if (target == player) continue;
                MkrEngine.adaptAndAnnihilate(serverLevel, target, player);
                count++;
            }
            final int adaptedCount = count;
            source.sendSuccess(() -> Component.literal("§6[MKR] " + adaptedCount + " 体の対象への適応・即死プロセスを開始しました。"), true);
            return count;
        } catch (Exception e) {
            source.sendFailure(Component.literal("対象の取得に失敗しました: " + e.getMessage()));
            return 0;
        }
    }

    /**
     * 視線の先のエンティティの診断カルテを表示。
     */
    private static int executeInspect(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        Entity target = getLookTarget(player, 64.0D);
        if (target == null) {
            source.sendFailure(Component.literal("視線の先に対象エンティティが見つかりません。"));
            return 0;
        }

        String report = MkrTargetInspector.inspect(target);
        source.sendSuccess(() -> Component.literal("§e=== [MKR] ターゲット解剖カルテ ===\n§f" + report), false);
        return 1;
    }

    /**
     * Ollama モデルの変更。
     */
    private static int executeSetModel(CommandContext<CommandSourceStack> ctx) {
        String model = StringArgumentType.getString(ctx, "model");
        MkrOllamaClient.setModelName(model);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[MKR] Ollamaモデルを §e" + model + " §aに設定しました。"), true);
        return 1;
    }

    /**
     * Ollama URLの変更。
     */
    private static int executeSetUrl(CommandContext<CommandSourceStack> ctx) {
        String url = StringArgumentType.getString(ctx, "url");
        MkrOllamaClient.setEndpointUrl(url);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[MKR] OllamaエンドポイントURLを §e" + url + " §aに設定しました。"), true);
        return 1;
    }

    /**
     * キャッシュのクリア。
     */
    private static int executeClearCache(CommandContext<CommandSourceStack> ctx) {
        MkrEngine.clearCache();
        ctx.getSource().sendSuccess(() -> Component.literal("§a[MKR] 適応キャッシュを全消去しました。次回から再度AIによる即興生成が行われます。"), true);
        return 1;
    }

    /**
     * プレイヤーの視線上のエンティティをレイキャストで検出。
     */
    private static Entity getLookTarget(ServerPlayer player, double distance) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 viewVec = player.getViewVector(1.0F);
        Vec3 reachVec = eyePos.add(viewVec.scale(distance));
        AABB searchBox = player.getBoundingBox().expandTowards(viewVec.scale(distance)).inflate(1.0D);

        EntityHitResult hitResult = ProjectileUtil.getEntityHitResult(
                player.level(),
                player,
                eyePos,
                reachVec,
                searchBox,
                e -> !e.isSpectator() && e.isPickable()
        );

        return hitResult != null ? hitResult.getEntity() : null;
    }
}
