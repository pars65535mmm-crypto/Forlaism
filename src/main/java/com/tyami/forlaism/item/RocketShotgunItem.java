package com.tyami.forlaism.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class RocketShotgunItem extends CrossbowItem {

    // ==============================
    // Settings
    // ==============================

    private static final int CHARGE_TIME = 20;

    private static final int ROCKET_COUNT = 7;

    private static final int ROCKET_INTERVAL = 1;

    private static final int EXPLOSION_COUNT = 7;

    private static final double ROCKET_SPEED = 1.6D;

    // 散らばり具合
    private static final double SPREAD = 0.06D;

    private static final List<PendingShot> PENDING_SHOTS =
            new ArrayList<>();

    public RocketShotgunItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    // ==============================
    // Use
    // ==============================

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level,
            Player player,
            InteractionHand hand
    ) {

        ItemStack stack = player.getItemInHand(hand);

        // 装填済みなら発射
        if (CrossbowItem.isCharged(stack)) {

            if (!level.isClientSide) {
                shootShotgun(
                        (ServerLevel) level,
                        player
                );
            }

            CrossbowItem.setCharged(stack, false);

            return InteractionResultHolder.consume(stack);
        }

        // 未装填ならチャージ開始
        player.startUsingItem(hand);

        return InteractionResultHolder.consume(stack);
    }

    // ==============================
    // Charge
    // ==============================

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.CROSSBOW;
    }

    @Override
    public boolean useOnRelease(ItemStack stack) {
        return true;
    }

    @Override
    public void releaseUsing(
            ItemStack stack,
            Level level,
            LivingEntity entity,
            int timeLeft
    ) {

        if (!(entity instanceof Player)) {
            return;
        }

        if (level.isClientSide) {
            return;
        }

        int chargedTicks = getUseDuration(stack) - timeLeft;

        if (chargedTicks < CHARGE_TIME) {
            return;
        }

        // チャージ完了
        CrossbowItem.setCharged(stack, true);
    }

    // ==============================
    // Shoot
    // ==============================

    private void shootShotgun(
            ServerLevel level,
            Player player
    ) {

        Vec3 look = player.getLookAngle().normalize();

        Vec3 right = look.cross(new Vec3(0, 1, 0));

        if (right.lengthSqr() < 0.0001D) {
            right = look.cross(new Vec3(1, 0, 0));
        }

        right = right.normalize();

        Vec3 up = right.cross(look).normalize();

        Vec3 origin = player.getEyePosition()
                .add(look.scale(0.6D));

        for (int i = 0; i < ROCKET_COUNT; i++) {

            double horizontal =
                    (level.random.nextDouble() * 2.0D - 1.0D)
                            * SPREAD;

            double vertical =
                    (level.random.nextDouble() * 2.0D - 1.0D)
                            * SPREAD;

            Vec3 direction = look
                    .add(right.scale(horizontal))
                    .add(up.scale(vertical))
                    .normalize();

            PENDING_SHOTS.add(
                    new PendingShot(
                            level,
                            player,
                            origin,
                            direction,
                            i * ROCKET_INTERVAL
                    )
            );
        }

        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.CROSSBOW_SHOOT,
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
    }

    // ==============================
    // Random Firework Generator
    // ==============================

    private static ItemStack createRandomRocket(
            ServerLevel level
    ) {

        ItemStack rocket = new ItemStack(
                net.minecraft.world.item.Items.FIREWORK_ROCKET
        );

        CompoundTag fireworks = new CompoundTag();

        fireworks.putByte("Flight", (byte) 1);

        ListTag explosions = new ListTag();

        // 花火の星7個をランダム生成
        for (int i = 0; i < EXPLOSION_COUNT; i++) {

            CompoundTag explosion = new CompoundTag();

            // 形状 0～4
            explosion.putByte(
                    "Type",
                    (byte) level.random.nextInt(5)
            );

            // 色をランダム生成
            explosion.putIntArray(
                    "Colors",
                    randomColors(level)
            );

            // フェード色
            explosion.putIntArray(
                    "FadeColors",
                    randomFadeColors(level)
            );

            // 軌跡
            explosion.putBoolean(
                    "Trail",
                    level.random.nextBoolean()
            );

            // 点滅
            explosion.putBoolean(
                    "Flicker",
                    level.random.nextBoolean()
            );

            explosions.add(explosion);
        }

        fireworks.put("Explosions", explosions);

        rocket.getOrCreateTag().put(
                "Fireworks",
                fireworks
        );

        return rocket;
    }

    // ==============================
    // Random Colors
    // ==============================

    private static int[] randomColors(ServerLevel level) {

        int count = 1 + level.random.nextInt(3);

        int[] colors = new int[count];

        for (int i = 0; i < count; i++) {

            colors[i] = level.random.nextInt(0x1000000);
        }

        return colors;
    }

    private static int[] randomFadeColors(ServerLevel level) {

        int count = level.random.nextInt(3);

        int[] colors = new int[count];

        for (int i = 0; i < count; i++) {

            colors[i] = level.random.nextInt(0x1000000);
        }

        return colors;
    }

    // ==============================
    // Launch Rocket
    // ==============================

    private static void launchRocket(
            ServerLevel level,
            LivingEntity shooter,
            Vec3 origin,
            Vec3 direction
    ) {

        ItemStack rocketStack = createRandomRocket(level);

        FireworkRocketEntity rocket =
                new FireworkRocketEntity(
                        level,
                        rocketStack,
                        origin.x,
                        origin.y,
                        origin.z,
                        true
                );

        rocket.setOwner(shooter);

        rocket.setDeltaMovement(
                direction.scale(ROCKET_SPEED)
        );

        level.addFreshEntity(rocket);
    }

    // ==============================
    // Pending Shot
    // ==============================

    private static class PendingShot {

        private final ServerLevel level;

        private final LivingEntity shooter;

        private final Vec3 origin;

        private final Vec3 direction;

        private int delay;

        private PendingShot(
                ServerLevel level,
                LivingEntity shooter,
                Vec3 origin,
                Vec3 direction,
                int delay
        ) {

            this.level = level;
            this.shooter = shooter;
            this.origin = origin;
            this.direction = direction;
            this.delay = delay;
        }

        private void launch() {

            if (shooter.isRemoved()) {
                return;
            }

            launchRocket(
                    level,
                    shooter,
                    origin,
                    direction
            );
        }
    }

    // ==============================
    // Tick Events
    // ==============================

    @Mod.EventBusSubscriber(
            modid = "forlaism",
            bus = Mod.EventBusSubscriber.Bus.FORGE
    )
    public static class Events {

        @SubscribeEvent
        public static void onServerTick(
                TickEvent.ServerTickEvent event
        ) {

            if (event.phase != TickEvent.Phase.END) {
                return;
            }

            Iterator<PendingShot> iterator =
                    PENDING_SHOTS.iterator();

            while (iterator.hasNext()) {

                PendingShot shot = iterator.next();

                if (shot.delay > 0) {
                    shot.delay--;
                    continue;
                }

                shot.launch();

                iterator.remove();
            }
        }

        @SubscribeEvent
        public static void onServerStopping(
                ServerStoppingEvent event
        ) {

            PENDING_SHOTS.clear();
        }
    }
}