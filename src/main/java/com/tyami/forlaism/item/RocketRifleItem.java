package com.tyami.forlaism.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import com.tyami.forlaism.registry.ModEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public class RocketRifleItem extends CrossbowItem {

    public static final int CHARGE_TIME = 20;
    private static final int EXPLOSION_COUNT = 7;

    public RocketRifleItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        // チャージ済みなら発射
        if (CrossbowItem.isCharged(stack)) {
            if (!level.isClientSide) {
                shoot(level, player);
            }

            CrossbowItem.setCharged(stack, false);

            return InteractionResultHolder.consume(stack);
        }

        // 覚醒が付いている場合、即座にチャージ完了

    int awakeningLevel = EnchantmentHelper.getItemEnchantmentLevel(

            ModEnchantments.AWAKENING.get(),

            stack

    );

    if (awakeningLevel > 0) {

        CrossbowItem.setCharged(stack, true);

        if (!level.isClientSide) {

            level.playSound(

                    null,

                    player.blockPosition(),

                    SoundEvents.CROSSBOW_LOADING_END,

                    SoundSource.PLAYERS,

                    1.0F,

                    0.8F

            );

        }

        return InteractionResultHolder.consume(stack);

    }

        // チャージ開始
        player.startUsingItem(hand);

        if (!level.isClientSide) {
            level.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.CROSSBOW_LOADING_START,
                    SoundSource.PLAYERS,
                    1.0F,
                    1.0F
            );
        }

        return InteractionResultHolder.consume(stack);
    }

    /**
     * クロスボウの構えを維持するため長時間使用可能にする。
     */
    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    /**
     * 20tick経過したらチャージ完了。
     */
    @Override
    public void onUseTick(
            Level level,
            LivingEntity entity,
            ItemStack stack,
            int remainingUseTicks
    ) {
        if (level.isClientSide) {
            return;
        }

        int elapsed = getUseDuration(stack) - remainingUseTicks;

        if (elapsed >= CHARGE_TIME) {
            CrossbowItem.setCharged(stack, true);

            level.playSound(
                    null,
                    entity.blockPosition(),
                    SoundEvents.CROSSBOW_LOADING_END,
                    SoundSource.PLAYERS,
                    1.0F,
                    0.8F
            );

            // チャージ完了後、構えを終了
            entity.stopUsingItem();
        }
    }

    /**
     * 途中で右クリックを離してもチャージしない。
     */
    @Override
    public void releaseUsing(
            ItemStack stack,
            Level level,
            LivingEntity entity,
            int timeLeft
    ) {
    }

    /**
     * 右クリックを離した瞬間に発射するバニラ仕様を無効化。
     */
    @Override
    public boolean useOnRelease(ItemStack stack) {
        return false;
    }

    private void shoot(Level level, Player player) {
        ItemStack rocketStack = createRocket(level.random);

        Vec3 direction = player.getLookAngle().normalize();

        Vec3 position = player.getEyePosition()
                .add(direction.scale(0.8));

        PowerfulFireworkRocketEntity rocket =
                new PowerfulFireworkRocketEntity(
                        level,
                        rocketStack,
                        player,
                        position.x,
                        position.y,
                        position.z
                );

        rocket.setDeltaMovement(direction.scale(1.8));

        level.addFreshEntity(rocket);

        level.playSound(
                null,
                player.blockPosition(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH,
                SoundSource.PLAYERS,
                2.0F,
                0.75F + level.random.nextFloat() * 0.3F
        );
    }

    private ItemStack createRocket(RandomSource random) {
        ItemStack rocket = new ItemStack(
                net.minecraft.world.item.Items.FIREWORK_ROCKET
        );

        CompoundTag fireworks = new CompoundTag();
        fireworks.putByte("Flight", (byte) 2);

        ListTag explosions = new ListTag();

        for (int i = 0; i < EXPLOSION_COUNT; i++) {
            CompoundTag explosion = new CompoundTag();

            int type = switch (i) {
                case 0 -> 1;
                case 1 -> 2;
                case 2 -> 4;
                default -> random.nextInt(5);
            };

            explosion.putByte("Type", (byte) type);

            explosion.putIntArray(
                    "Colors",
                    new int[]{
                            randomColor(random),
                            randomColor(random),
                            randomColor(random)
                    }
            );

            explosion.putIntArray(
                    "FadeColors",
                    new int[]{
                            0xFFFFFF,
                            randomColor(random),
                            randomColor(random)
                    }
            );

            explosion.putBoolean("Trail", random.nextBoolean());
            explosion.putBoolean("Flicker", random.nextBoolean());

            explosions.add(explosion);
        }

        fireworks.put("Explosions", explosions);
        rocket.getOrCreateTag().put("Fireworks", fireworks);

        return rocket;
    }

    private int randomColor(RandomSource random) {
        int r = 80 + random.nextInt(176);
        int g = 80 + random.nextInt(176);
        int b = 80 + random.nextInt(176);

        return (r << 16) | (g << 8) | b;
    }
}