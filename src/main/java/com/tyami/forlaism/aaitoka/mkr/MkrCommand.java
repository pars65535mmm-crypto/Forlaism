package com.tyami.forlaism.aaitoka.mkr;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tyami.forlaism.Forlaism;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * MKR（適応即死エンジン）を操作・実行するためのコマンド群。
 * /mkr adapt
 * /mkr adapt <targets>
 * /mkr inspect
 * /mkr list [radius]
 * /mkr lock <className>
 * /mkr unlock <className>
 * /mkr listlocked
 * /mkr trap <className>
 * /mkr purge <keyword>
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
                        // /mkr list [radius] (周囲の敵クラス一覧をスキャン表示)
                        .then(Commands.literal("list")
                                .executes(ctx -> executeList(ctx, 32.0D))
                                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(1.0, 512.0))
                                        .executes(ctx -> executeList(ctx, DoubleArgumentType.getDouble(ctx, "radius")))))
                        // /mkr trace (視線の先のアンカーからNon-Entity本体を逆探知)
                        .then(Commands.literal("trace")
                                .executes(MkrCommand::executeTrace))
                        // /mkr break (視線の先のアンカーからNon-Entity本体を特定して概念解体)
                        .then(Commands.literal("break")
                                .executes(MkrCommand::executeBreak))
                        // /mkr purify (乗っ取られたEventBusの奪還・復元)
                        .then(Commands.literal("purify")
                                .executes(MkrCommand::executePurify))
                        // /mkr lock <className> (標的クラスのロック)
                        .then(Commands.literal("lock")
                                .then(Commands.argument("className", StringArgumentType.greedyString())
                                        .executes(MkrCommand::executeLock)))
                        // /mkr unlock <className> (標的ロックの解除)
                        .then(Commands.literal("unlock")
                                .then(Commands.argument("className", StringArgumentType.greedyString())
                                        .executes(MkrCommand::executeUnlock)))
                        // /mkr listlocked (ロック中クラス一覧)
                        .then(Commands.literal("listlocked")
                                .executes(MkrCommand::executeListLocked))
                        // /mkr trap <className> (スポーン窒息トラップ設定)
                        .then(Commands.literal("trap")
                                .then(Commands.argument("className", StringArgumentType.greedyString())
                                        .executes(MkrCommand::executeTrap)))
                        // /mkr purge <keyword> (EventBusリスナー切断・スレッド停止・深層消去を一斉執行)
                        .then(Commands.literal("purge")
                                .then(Commands.argument("keyword", StringArgumentType.greedyString())
                                        .executes(MkrCommand::executePurge)))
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
     * 周囲のEntityをスキャンし、クラス名・HP・状態をリストアップ。
     */
    private static int executeList(CommandContext<CommandSourceStack> ctx, double radius) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(radius);
        List<Entity> entities = level.getEntities(player, box, e -> e != player);

        if (entities.isEmpty()) {
            source.sendSuccess(() -> Component.literal("§7[MKR] 半径 " + radius + "m 以内にエンティティは見つかりませんでした。"), false);
            return 0;
        }

        // クラスごとにグループ化
        Map<Class<?>, List<Entity>> grouped = new LinkedHashMap<>();
        for (Entity e : entities) {
            grouped.computeIfAbsent(e.getClass(), k -> new ArrayList<>()).add(e);
        }

        source.sendSuccess(() -> Component.literal("§6§l=== [MKR SCAN] 検出された敵クラス一覧 (半径 " + (int) radius + "m) ==="), false);

        int index = 1;
        for (Map.Entry<Class<?>, List<Entity>> entry : grouped.entrySet()) {
            Class<?> clazz = entry.getKey();
            List<Entity> list = entry.getValue();
            Entity first = list.get(0);

            String className = clazz.getName();
            String hpInfo = "";
            if (first instanceof LivingEntity living) {
                hpInfo = " | HP: " + living.getHealth() + "/" + living.getMaxHealth();
            }

            boolean isLocked = MkrTargetRegistry.isLocked(clazz);
            String lockBadge = isLocked ? "§c[LOCKED] " : "§a[LOCK] ";

            MutableComponent line = Component.literal("§e" + index + ". §f" + clazz.getSimpleName()
                            + " §7(Count: " + list.size() + hpInfo + ")\n   §7FQCN: §b" + className + " ")
                    .append(Component.literal(lockBadge)
                            .withStyle(style -> style
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/mkr lock " + className))
                                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("クリックしてこのクラスを標的ロック")))));

            source.sendSuccess(() -> line, false);
            index++;
        }

        source.sendSuccess(() -> Component.literal("§7※ [LOCK] をクリックして標的に登録すると、他即死や窒息トラップと連動できます。"), false);
        return grouped.size();
    }

    /**
     * クラスを標的にロック。
     */
    private static int executeLock(CommandContext<CommandSourceStack> ctx) {
        String className = StringArgumentType.getString(ctx, "className");
        MkrTargetRegistry.lockTarget(className);
        ctx.getSource().sendSuccess(() -> Component.literal("§6§l[MKR] §f標的クラスをロックしました: §b" + className + "\n§7自作即死やTrialHalo、窒息トラップがこのクラスを標的として優先感知します。"), true);
        return 1;
    }

    /**
     * ロック解除。
     */
    private static int executeUnlock(CommandContext<CommandSourceStack> ctx) {
        String className = StringArgumentType.getString(ctx, "className");
        MkrTargetRegistry.unlockTarget(className);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[MKR] 標的ロックを解除しました: §b" + className), true);
        return 1;
    }

    /**
     * ロック中クラス一覧。
     */
    private static int executeListLocked(CommandContext<CommandSourceStack> ctx) {
        Set<String> locked = MkrTargetRegistry.getLockedClassNames();
        if (locked.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("§7[MKR] 現在ロックされている標的クラスはありません。"), false);
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal("§6§l=== [MKR] 現在ロック中の標的クラス一覧 ==="), false);
        for (String name : locked) {
            ctx.getSource().sendSuccess(() -> Component.literal("  - §b" + name), false);
        }
        return locked.size();
    }

    /**
     * スポーン窒息トラップの設定。
     */
    private static int executeTrap(CommandContext<CommandSourceStack> ctx) {
        String className = StringArgumentType.getString(ctx, "className");
        MkrSystemPurge.setTrap(className, true);
        ctx.getSource().sendSuccess(() -> Component.literal("§c§l[MKR TRAP] §fスポーン窒息トラップを設定しました: §b" + className + "\n§7今後このクラスのEntityが生成された瞬間に0tickで消滅します。"), true);
        return 1;
    }

    /**
     * 対bossA/bossB：スレッドキラー＆EventBusリスナー切断＆深層パージを一斉執行。
     */
    private static int executePurge(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String keyword = StringArgumentType.getString(ctx, "keyword");
        ServerLevel level = source.getLevel();

        source.sendSuccess(() -> Component.literal("§c§l[MKR PURGE] §eシステム根幹パージを開始: キーワード「" + keyword + "」"), true);

        // 1. スレッドキラー
        int killedThreads = MkrSystemPurge.killThreads(keyword);

        // 2. EventBusリスナー切断
        int unregListeners = MkrSystemPurge.unregisterListeners(keyword);

        // 3. 深層エンティティパージ
        int purgedEntities = MkrSystemPurge.deepPurgeEntities(level, keyword);

        // 4. 窒息トラップにも自動追加
        MkrSystemPurge.setTrap(keyword, true);
        MkrTargetRegistry.lockTarget(keyword);

        source.sendSuccess(() -> Component.literal("§6§l[MKR PURGE 完了]\n"
                + "§f・強制停止スレッド数: §e" + killedThreads + "\n"
                + "§f・切断EventBusリスナー数: §e" + unregListeners + "\n"
                + "§f・深層抹消エンティティ数: §e" + purgedEntities + "\n"
                + "§f・スポーン窒息トラップに自動登録済み"), true);

        return 1;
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
     * 視線の先のアンカー（Connector Entity）からNon-Entity本体を逆探知して表示。
     */
    private static int executeTrace(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        Entity target = getLookTarget(player, 64.0D);
        if (target == null) {
            source.sendFailure(Component.literal("視線の先にアンカーEntityが見つかりません。"));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("§6[MKR TRACE] アンカー「" + target.getName().getString() + "」のヒープ参照を逆探知中..."), false);
        List<MkrConnectorTracer.NonEntityCore> cores = MkrConnectorTracer.trace(target);

        if (cores.isEmpty()) {
            source.sendSuccess(() -> Component.literal("§7[MKR TRACE] Non-Entityコア（本体）への不審な参照は検出されませんでした（通常のEntityの可能性があります）。"), false);
            return 0;
        }

        source.sendSuccess(() -> Component.literal("§c§l=== [MKR TRACE] 検出された Non-Entity 本体候補 ==="), false);
        for (int i = 0; i < cores.size(); i++) {
            MkrConnectorTracer.NonEntityCore core = cores.get(i);
            String className = core.coreClass().getName();
            int index = i + 1;
            MutableComponent line = Component.literal("§e" + index + ". §c" + core.coreClass().getSimpleName()
                            + "\n   §7Path: §f" + core.sourceFieldPath()
                            + "\n   §7FQCN: §b" + className + " ")
                    .append(Component.literal("§4[BREAK]")
                            .withStyle(style -> style
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/mkr purge " + core.coreClass().getSimpleName()))
                                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("クリックしてこのNon-Entityコアを概念解体")))));
            source.sendSuccess(() -> line, false);
        }

        return cores.size();
    }

    /**
     * 視線の先のアンカーからNon-Entity本体を逆探知し、一括で概念解体。
     */
    private static int executeBreak(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("プレイヤーのみ実行可能です。"));
            return 0;
        }

        Entity target = getLookTarget(player, 64.0D);
        if (target == null) {
            source.sendFailure(Component.literal("視線の先にアンカーEntityが見つかりません。"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        source.sendSuccess(() -> Component.literal("§4§l[MKR BREAK] §cアンカーおよびNon-Entity本体の概念解体を開始..."), true);

        int broken = MkrConceptBreaker.breakFromAnchor(level, target);
        source.sendSuccess(() -> Component.literal("§6§l[MKR BREAK 完了] §f解体したNon-Entity本体数: §e" + broken + " §f(アンカー消滅完了)"), true);
        return broken;
    }

    /**
     * EventBus の健全性検査と奪還。
     */
    private static int executePurify(CommandContext<CommandSourceStack> ctx) {
        boolean restored = MkrConceptBreaker.purifyEventBus();
        if (restored) {
            ctx.getSource().sendSuccess(() -> Component.literal("§6§l[MKR] §a乗っ取られた EVENT_BUS を純正状態に奪還・復元しました！"), true);
        } else {
            ctx.getSource().sendSuccess(() -> Component.literal("§a[MKR] EVENT_BUS は正常（または純正状態）です。"), false);
        }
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
