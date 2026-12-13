package com.tyami.forlaism.item;

import com.tyami.forlaism.registry.Items;
import com.tyami.forlaism.registry.PhotonChemicals;
import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 光子飛行装置（チェストプレート装備）。
 * 光子を最大 1000 mB (1,000,000 micro) 蓄積でき、
 * 10 tick ごとに 0.1 mB (100 micro) を消費してエリトラに常時加速がついた状態で飛行できる。
 */
public class PhotonFlightDeviceItem extends ArmorItem {

    public static final long MICRO_PER_MB = 1000L;
    public static final long MAX_PHOTON_MICRO = 1000L * MICRO_PER_MB; // 1000 mB
    public static final long COST_PER_10_TICKS = 100L;                // 0.1 mB / 10 ticks
    private static final String TAG_PHOTON_MICRO = "PhotonMicro";

    public PhotonFlightDeviceItem(Properties properties) {
        super(ArmorMaterials.GOLD, Type.CHESTPLATE, properties);
    }

    public static long getPhotonMicro(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? Math.max(0L, Math.min(MAX_PHOTON_MICRO, tag.getLong(TAG_PHOTON_MICRO))) : 0L;
    }

    public static void setPhotonMicro(ItemStack stack, long micro) {
        long clamped = Math.max(0L, Math.min(MAX_PHOTON_MICRO, micro));
        stack.getOrCreateTag().putLong(TAG_PHOTON_MICRO, clamped);
    }

    public static long addPhotonMicro(ItemStack stack, long delta) {
        long cur = getPhotonMicro(stack);
        long added = Math.min(MAX_PHOTON_MICRO - cur, Math.max(0L, delta));
        if (added > 0) setPhotonMicro(stack, cur + added);
        return added;
    }

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return !entity.isShiftKeyDown() && getPhotonMicro(stack) >= COST_PER_10_TICKS;
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        if (entity.isShiftKeyDown()) {
            if (entity instanceof Player p) {
                p.stopFallFlying();
            }
            return false;
        }
        long cur = getPhotonMicro(stack);
        if (cur < COST_PER_10_TICKS) {
            return false;
        }

        // 10 tick ごとに 0.1 mB (100 micro) 消費
        if (!entity.level().isClientSide && flightTicks % 10 == 0) {
            setPhotonMicro(stack, cur - COST_PER_10_TICKS);
        }

        // 常時ロケット加速風の滑らかな推進力
        if (entity.isFallFlying()) {
            Vec3 look = entity.getLookAngle();
            Vec3 vel = entity.getDeltaMovement();
            double targetSpeed = 1.45;
            double accel = 0.085;
            entity.setDeltaMovement(vel.add(
                    look.x * 0.04 + (look.x * targetSpeed - vel.x) * accel,
                    look.y * 0.04 + (look.y * targetSpeed - vel.y) * accel,
                    look.z * 0.04 + (look.z * targetSpeed - vel.z) * accel
            ));
        }

        return true;
    }

    /** スニーク右クリックでインベントリの光子結晶から光子をチャージできる。 */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                long space = MAX_PHOTON_MICRO - getPhotonMicro(stack);
                if (space > 0) {
                    long charged = tryChargeFromInventory(player, space);
                    if (charged > 0) {
                        addPhotonMicro(stack, charged);
                        player.displayClientMessage(Component.translatable(
                                "message.forlaism.photon_charged",
                                String.format("%.1f", getPhotonMicro(stack) / (double) MICRO_PER_MB)
                        ), true);
                        return InteractionResultHolder.sidedSuccess(stack, false);
                    }
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    private long tryChargeFromInventory(Player player, long space) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            long val = 0;
            if (inv.is(Items.PHOTON_TINY_CRYSTAL.get())) val = 3_000L;
            else if (inv.is(Items.PHOTON_SMALL_CRYSTAL.get())) val = 10_000L;
            else if (inv.is(Items.PHOTON_CRYSTAL.get())) val = 100_000L;
            if (val > 0 && space >= 1_000L) {
                inv.shrink(1);
                return Math.min(space, val);
            }
        }
        return 0L;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getPhotonMicro(stack) / (float) MAX_PHOTON_MICRO);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x33EEFF;
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "minecraft:textures/models/armor/gold_layer_1.png";
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        double mb = getPhotonMicro(stack) / (double) MICRO_PER_MB;
        tooltip.add(Component.translatable("tooltip.forlaism.photon_flight_amount",
                String.format("%.1f", mb), "1000.0").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.forlaism.photon_flight_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            private final LazyOptional<IGasHandler> gasCap = LazyOptional.of(() -> new IGasHandler() {
                @Override
                public int getTanks() { return 1; }

                @Override
                public GasStack getChemicalInTank(int tank) {
                    if (tank != 0) return GasStack.EMPTY;
                    long mb = getPhotonMicro(stack) / MICRO_PER_MB;
                    return mb > 0 ? new GasStack(PhotonChemicals.PHOTON.get(), mb) : GasStack.EMPTY;
                }

                @Override
                public void setChemicalInTank(int tank, GasStack gasStack) {
                    if (tank == 0) {
                        long micro = gasStack.isEmpty() ? 0L : gasStack.getAmount() * MICRO_PER_MB;
                        setPhotonMicro(stack, micro);
                    }
                }

                @Override
                public long getTankCapacity(int tank) {
                    return tank == 0 ? MAX_PHOTON_MICRO / MICRO_PER_MB : 0L;
                }

                @Override
                public boolean isValid(int tank, GasStack gasStack) {
                    return tank == 0 && gasStack.getType() == PhotonChemicals.PHOTON.get();
                }

                @Override
                public GasStack insertChemical(int tank, GasStack gasStack, Action action) {
                    if (tank != 0 || gasStack.isEmpty() || !isValid(tank, gasStack)) return gasStack;
                    long spaceMb = (MAX_PHOTON_MICRO - getPhotonMicro(stack)) / MICRO_PER_MB;
                    long toInsert = Math.min(spaceMb, gasStack.getAmount());
                    if (toInsert <= 0) return gasStack;
                    if (action.execute()) {
                        addPhotonMicro(stack, toInsert * MICRO_PER_MB);
                    }
                    long rem = gasStack.getAmount() - toInsert;
                    return rem <= 0 ? GasStack.EMPTY : new GasStack(gasStack, rem);
                }

                @Override
                public GasStack extractChemical(int tank, long amount, Action action) {
                    if (tank != 0 || amount <= 0) return GasStack.EMPTY;
                    long availMb = getPhotonMicro(stack) / MICRO_PER_MB;
                    long toExtract = Math.min(availMb, amount);
                    if (toExtract <= 0) return GasStack.EMPTY;
                    if (action.execute()) {
                        setPhotonMicro(stack, getPhotonMicro(stack) - toExtract * MICRO_PER_MB);
                    }
                    return new GasStack(PhotonChemicals.PHOTON.get(), toExtract);
                }
            });

            @Override
            public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
                if (cap == Capabilities.GAS_HANDLER) return gasCap.cast();
                return LazyOptional.empty();
            }
        };
    }
}
