package com.tyami.forlaism.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public class ChainSawItem extends Item {

    private static final int MAX_LOGS = 256;
    private static final int ACTIVATION_TICKS = 10;

    private static final String TAG_CUT_DONE = "CutDone";
    private static final String TAG_HAS_TARGET = "HasTarget";
    private static final String TAG_TARGET_X = "TargetX";
    private static final String TAG_TARGET_Y = "TargetY";
    private static final String TAG_TARGET_Z = "TargetZ";

    public ChainSawItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    // 空中で右クリック
    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        resetUseData(stack);

        player.startUsingItem(hand);

        return InteractionResultHolder.consume(stack);
    }

    // ブロックを右クリック
    @Override
    public InteractionResult useOn(UseOnContext context) {

        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();

        if (!level.getBlockState(pos).is(BlockTags.LOGS)) {
            return InteractionResult.PASS;
        }

        Player player = context.getPlayer();

        if (player == null) {
            return InteractionResult.PASS;
        }

        ItemStack stack = context.getItemInHand();

        resetUseData(stack);

        stack.getOrCreateTag().putBoolean(TAG_HAS_TARGET, true);
        stack.getOrCreateTag().putInt(TAG_TARGET_X, pos.getX());
        stack.getOrCreateTag().putInt(TAG_TARGET_Y, pos.getY());
        stack.getOrCreateTag().putInt(TAG_TARGET_Z, pos.getZ());

        player.startUsingItem(context.getHand());

        return InteractionResult.CONSUME;
    }

    private void resetUseData(ItemStack stack) {
        stack.getOrCreateTag().putBoolean(TAG_CUT_DONE, false);
        stack.getOrCreateTag().putBoolean(TAG_HAS_TARGET, false);
    }

    @Override
    public void onUseTick(
            Level level,
            LivingEntity entity,
            ItemStack stack,
            int remainingTicks
    ) {

        if (!(entity instanceof Player player)) {
            return;
        }

        if (level.isClientSide) {
            return;
        }

        // 毎tick耐久値を1消費
        stack.hurtAndBreak(
                1,
                player,
                p -> p.broadcastBreakEvent(player.getUsedItemHand())
        );

        // 右クリック中、毎tick前方攻撃
performForwardAttack(level, player);

        if (stack.isEmpty()) {
            return;
        }

        int elapsed = getUseDuration(stack) - remainingTicks;

        if (elapsed < ACTIVATION_TICKS) {
            return;
        }

        if (stack.getOrCreateTag().getBoolean(TAG_CUT_DONE)) {
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        BlockPos target = getTarget(serverLevel, player, stack);

        if (target == null) {
            return;
        }

        if (!serverLevel.getBlockState(target).is(BlockTags.LOGS)) {
            return;
        }

        // 一度だけ実行
        stack.getOrCreateTag().putBoolean(TAG_CUT_DONE, true);

        cutConnectedLogs(serverLevel, player, target);
    }

    private BlockPos getTarget(
            ServerLevel level,
            Player player,
            ItemStack stack
    ) {

        if (stack.getOrCreateTag().getBoolean(TAG_HAS_TARGET)) {

            BlockPos pos = new BlockPos(
                    stack.getOrCreateTag().getInt(TAG_TARGET_X),
                    stack.getOrCreateTag().getInt(TAG_TARGET_Y),
                    stack.getOrCreateTag().getInt(TAG_TARGET_Z)
            );

            return level.hasChunkAt(pos) ? pos : null;
        }

        HitResult hit = player.pick(5.0D, 0.0F, false);

        if (hit instanceof BlockHitResult blockHit) {
            return blockHit.getBlockPos();
        }

        return null;
    }

    private void cutConnectedLogs(
            ServerLevel level,
            Player player,
            BlockPos origin
    ) {

        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();

        queue.add(origin.immutable());
        visited.add(origin.immutable());

        // 接続された原木を探索
        while (!queue.isEmpty() && visited.size() < MAX_LOGS) {

            BlockPos current = queue.poll();

            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {

                        if (x == 0 && y == 0 && z == 0) {
                            continue;
                        }

                        BlockPos next = current.offset(x, y, z);

                        if (visited.contains(next)) {
                            continue;
                        }

                        if (!level.hasChunkAt(next)) {
                            continue;
                        }

                        BlockState state = level.getBlockState(next);

                        if (state.is(BlockTags.LOGS)) {

                            visited.add(next.immutable());
                            queue.add(next.immutable());

                            if (visited.size() >= MAX_LOGS) {
                                break;
                            }
                        }
                    }
                }
            }
        }

        // 原木を破壊
        for (BlockPos pos : visited) {
            level.destroyBlock(pos, true, player);
        }
    }

    @Override
    public void releaseUsing(
            ItemStack stack,
            Level level,
            LivingEntity entity,
            int remainingTicks
    ) {
        if (stack.hasTag()) {
            stack.getTag().remove(TAG_CUT_DONE);
            stack.getTag().remove(TAG_HAS_TARGET);
            stack.getTag().remove(TAG_TARGET_X);
            stack.getTag().remove(TAG_TARGET_Y);
            stack.getTag().remove(TAG_TARGET_Z);
        }
    }

    private void performForwardAttack(Level level, Player player) {

    if (level.isClientSide) {
        return;
    }

    // プレイヤーの視線方向
    Vec3 look = player.getLookAngle().normalize();

    // 攻撃開始位置
    Vec3 start = player.getEyePosition();

    // 攻撃範囲：前方2ブロック
    AABB area = player.getBoundingBox()
            .expandTowards(look.scale(4.0D))
            .inflate(2.0D);

    // 範囲内のLivingEntityを取得
    for (LivingEntity target :
            level.getEntitiesOfClass(
                    LivingEntity.class,
                    area,
                    entity -> entity != player
                            && entity.isAlive()
                            && !entity.isSpectator()
            )) {

        // 対象までのベクトル
        Vec3 targetCenter = target.position()
                .add(0, target.getBbHeight() * 0.5D, 0);

        Vec3 difference = targetCenter.subtract(start);

        // 視線方向への距離
        double distance = difference.dot(look);

        if (distance < 0.0D || distance > 4.0D) {
            continue;
        }

        // 視線からの横方向の距離
        Vec3 closestPoint = start.add(look.scale(distance));

        if (targetCenter.distanceToSqr(closestPoint) > 2.0D * 2.0D) {
            continue;
        }


        // 無敵時間をリセット
        target.invulnerableTime = 0;

        // 醒変エンチャント判定: 付与されている場合は月光ダメージ & 1tick/10ダメージ
        boolean isAwakened = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
                com.tyami.forlaism.registry.ModEnchantments.AWAKENING.get(), player.getUseItem()) > 0;

        if (isAwakened) {
            DamageSource source = com.tyami.forlaism.damage.MoonlightDamageSource.of(level, player);
            target.hurt(source, 10.0F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        2, 0.2, 0.2, 0.2, 0.05);
            }
        } else {
            // 通常 1ダメージ
            DamageSource source = level.damageSources().playerAttack(player);
            target.hurt(source, 1.0F);
        }


        // ==== ここから引き寄せ処理 ====
        // 💡 1. プレイヤーの前方3マスの「目標地点」を計算
        Vec3 targetDestination = start.add(look.scale(3.0D));

        // 💡 2. 目標地点へのベクトルと、そこまでの距離を計算
        Vec3 toDestination = targetDestination.subtract(targetCenter);
        double distanceToDest = toDestination.length();

        // 敵が目標地点（3マス先）よりも「さらに遠く」にいる場合だけ引き寄せる
        // （※3マスより手前にいる敵は引っ張らないことで、3マス先に固定する）
        if (distanceToDest > 0.1D && difference.dot(look) > 3.0D) {
            // 引き寄せる強さ（お好みで調整してください。1.0Dで一瞬で目標へ、0.3Dほどで滑らかに吸い込まれます）
            double pullStrength = 0.5D; 
            
            // 目標地点に向かう速度ベクトルを計算
            Vec3 pullVelocity = toDestination.normalize().scale(distanceToDest * pullStrength);
            
            // 敵の移動速度を上書き（サーバー側でパケットを同期するため、デルタ運動を変更）
            target.setDeltaMovement(pullVelocity);
            target.hurtMarked = true; // 💡これがないとクライアント側に位置同期が遅れます
        }
        // ============================

    }
}
}