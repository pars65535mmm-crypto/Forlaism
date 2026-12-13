package com.tyami.forlaism.enchantment;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.registry.ModEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 追加エンチャント32種の実効果を制御する統合イベントハンドラー。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEnchantmentHandler {

    private static final UUID SPEED_BOOST_UUID = UUID.fromString("b8c5e6d0-23a4-4a5f-9e7b-8c1d2e3f4a5b");
    private static final UUID LIGHTWEIGHT_UUID = UUID.fromString("c9d6f7e1-34b5-5b6a-af8c-9d2e3f4a5b6c");
    private static final UUID TIDE_WALKER_UUID = UUID.fromString("d0e7a8f2-45c6-6c7b-bf9d-0e3f4a5b6c7d");

    // コンボ攻撃管理 (UUID -> [コンボ数, 最終攻撃tick])
    private static final Map<UUID, int[]> COMBO_MAP = new ConcurrentHashMap<>();

    // 魔力転換クールダウン管理
    private static final Map<UUID, Long> MANA_SHIELD_COOLDOWN = new ConcurrentHashMap<>();

    // 連鎖破壊再入防止フラグ
    private static final ThreadLocal<Boolean> IS_VEIN_MINING = ThreadLocal.withInitial(() -> false);

    // ========================================================
    // 1. 攻撃・戦闘関連 (LivingHurtEvent, LivingAttackEvent)
    // ========================================================

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        Level level = target.level();

        // --- 攻撃側がプレイヤーの場合 ---
        if (source.getEntity() instanceof Player player) {
            ItemStack weapon = player.getMainHandItem();

            // 1. 崩耐 (Armor Shatter): 敵の防具耐久値を追加で削る
            int shatterLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ARMOR_SHATTER.get(), weapon);
            if (shatterLv > 0 && !level.isClientSide) {
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack armor = target.getItemBySlot(slot);
                    if (!armor.isEmpty() && armor.isDamageableItem()) {
                        armor.hurtAndBreak(shatterLv * 4, target, e -> e.broadcastBreakEvent(slot));
                    }
                }
            }

            // 9. 慣性攻撃 (Inertia Strike): 移動速度に応じて追加ダメージ
            int inertiaLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.INERTIA_STRIKE.get(), weapon);
            if (inertiaLv > 0) {
                Vec3 delta = player.getDeltaMovement();
                double horizSpeed = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
                if (player.isSprinting() && horizSpeed < 0.2) horizSpeed = 0.25;
                if (horizSpeed > 0.05) {
                    float extra = (float) (horizSpeed * 14.0 * inertiaLv);
                    event.setAmount(event.getAmount() + extra);
                }
            }

            // 10. 圧力集中 (Pressure Impact): 落下攻撃時、落下高度に応じて威力増加
            int pressureLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.PRESSURE_IMPACT.get(), weapon);
            if (pressureLv > 0 && player.fallDistance > 0.0F) {
                float extra = player.fallDistance * (pressureLv * 1.5F);
                event.setAmount(event.getAmount() + extra);
            }

            // 11. 反作用 (Recoil): クリティカル時に使用者にも反動発生 & 落下ダメージ無効化
            int recoilLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.RECOIL.get(), weapon);
            if (recoilLv > 0 && player.fallDistance > 0.0F && !player.onGround() && !player.isInWater()) {
                Vec3 pDelta = player.getDeltaMovement();
                player.setDeltaMovement(pDelta.x * 0.8, 0.35 + recoilLv * 0.08, pDelta.z * 0.8);
                player.resetFallDistance();
                player.hurtMarked = true;
            }

            // 14. 熱伝導 (Thermal Conductivity): 火属性攻撃が金属装備に対して強化
            int thermalLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.THERMAL_CONDUCTIVITY.get(), weapon);
            if (thermalLv > 0 && (target.isOnFire() || source.is(DamageTypeTags.IS_FIRE))) {
                int metalCount = 0;
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack armor = target.getItemBySlot(slot);
                    if (armor.getItem() instanceof ArmorItem ai) {
                        if (ai.getMaterial() == ArmorMaterials.IRON || ai.getMaterial() == ArmorMaterials.GOLD
                                || ai.getMaterial() == ArmorMaterials.CHAIN || ai.getMaterial() == ArmorMaterials.NETHERITE) {
                            metalCount++;
                        }
                    }
                }
                if (metalCount > 0) {
                    float multiplier = 1.0F + (metalCount * thermalLv * 0.15F);
                    event.setAmount(event.getAmount() * multiplier);
                }
            }

            // 19. 真虫特攻 (True Arthropod Bane): 虫tagとエンドラに10倍ダメージ
            int trueBaneLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.TRUE_ARTHROPOD_BANE.get(), weapon);
            if (trueBaneLv > 0) {
                if (target.getMobType() == MobType.ARTHROPOD || target instanceof EnderDragon) {
                    event.setAmount(event.getAmount() * 10.0F);
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(), 15, 0.4, 0.4, 0.4, 0.2);
                    }
                }
            }

            // 30. 連撃増幅 (Combo Surge): 連続ヒットで攻撃力一時上昇
            int comboLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.COMBO_SURGE.get(), weapon);
            if (comboLv > 0) {
                int[] data = COMBO_MAP.computeIfAbsent(player.getUUID(), k -> new int[]{0, 0});
                int currentTick = player.tickCount;
                if (currentTick - data[1] <= 50) { // 2.5秒以内に追撃
                    data[0] = Math.min(10, data[0] + 1);
                } else {
                    data[0] = 1;
                }
                data[1] = currentTick;
                event.setAmount(event.getAmount() + (data[0] * comboLv * 1.2F));
            }

            // 31. 氷結波動 (Frost Nova): 周囲の敵を凍結・減速
            int frostLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FROST_NOVA.get(), weapon);
            if (frostLv > 0 && !level.isClientSide) {
                AABB box = target.getBoundingBox().inflate(4.0 + frostLv);
                List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive());
                for (LivingEntity e : nearby) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60 + frostLv * 20, 2));
                    e.setTicksFrozen(140);
                }
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 0.5, target.getZ(), 20, 1.5, 0.5, 1.5, 0.05);
                }
            }

            // 33. 爆裂スティック (Explosive Stick): 棒で敵を殴ると爆発
            if (weapon.is(net.minecraft.world.item.Items.STICK)) {
                int expStickLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.EXPLOSIVE_STICK.get(), weapon);
                if (expStickLv > 0 && !level.isClientSide) {
                    level.explode(player, target.getX(), target.getY() + 0.5, target.getZ(),
                            3.0F, Level.ExplosionInteraction.NONE);
                }
            }

            // 34. 大爆破 (Mega Explosion): シャベルで敵を殴るとTNT30個分の爆破
            if (weapon.getItem() instanceof net.minecraft.world.item.ShovelItem) {
                int megaExpLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.MEGA_EXPLOSION.get(), weapon);
                if (megaExpLv > 0 && !level.isClientSide) {
                    level.explode(player, target.getX(), target.getY() + 0.5, target.getZ(),
                            22.0F, Level.ExplosionInteraction.MOB);
                }
            }

            // 35. 刈取 (Reaping): 敵を即死させる、ただし自身も死ぬ
            if (weapon.getItem() instanceof net.minecraft.world.item.HoeItem) {
                int reapingLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.REAPING.get(), weapon);
                if (reapingLv > 0 && !level.isClientSide) {
                    target.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                    target.kill();
                    player.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                    player.kill();
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY() + 1.0, target.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
                        sl.sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
                    }
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 1.2F, 0.5F);
                }
            }
        }

        // --- 防御側がプレイヤーの場合 ---
        if (target instanceof Player victim) {
            // 29. 残影回避 (Mirage Step): 確率で完全回避
            int mirageLv = getArmorTotalLevel(victim, ModEnchantments.MIRAGE_STEP.get());
            if (mirageLv > 0 && victim.getRandom().nextFloat() < (mirageLv * 0.12F)) {
                event.setCanceled(true);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, victim.getX(), victim.getY() + 1.0, victim.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                }
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.6F);
                return;
            }

            // 32. 魔力転換 (Mana Shield): 致死ダメージ時に経験値を消費してHP1で耐える
            if (event.getAmount() >= victim.getHealth()) {
                int manaShieldLv = EnchantmentHelper.getItemEnchantmentLevel(
                        ModEnchantments.MANA_SHIELD.get(), victim.getItemBySlot(EquipmentSlot.CHEST));
                if (manaShieldLv > 0 && victim.experienceLevel >= 5) {
                    long now = System.currentTimeMillis();
                    long lastUsed = MANA_SHIELD_COOLDOWN.getOrDefault(victim.getUUID(), 0L);
                    if (now - lastUsed > 10000L) { // 10秒クールダウン
                        MANA_SHIELD_COOLDOWN.put(victim.getUUID(), now);
                        victim.giveExperienceLevels(-5);
                        event.setCanceled(true);
                        victim.setHealth(1.0F);
                        victim.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1));
                        victim.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 2));
                        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
                        if (level instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY() + 1.0, victim.getZ(), 30, 0.5, 0.5, 0.5, 0.2);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingAttack(LivingAttackEvent event) {
        DamageSource source = event.getSource();
        LivingEntity entity = event.getEntity();
        Level level = entity.level();

        if (entity instanceof Player player) {
            // 7. 耐熱 (Heat Proof): 溶岩・火炎無効化
            int heatLv = EnchantmentHelper.getItemEnchantmentLevel(
                    ModEnchantments.HEAT_PROOF.get(), player.getItemBySlot(EquipmentSlot.CHEST));
            if (heatLv > 0 && source.is(DamageTypeTags.IS_FIRE)) {
                event.setCanceled(true);
                player.clearFire();
                return;
            }

            // 5. 反射 (Projectile Reflect): 飛び道具を低確率で跳ね返す
            int reflectLv = getArmorTotalLevel(player, ModEnchantments.PROJECTILE_REFLECT.get());
            if (reflectLv > 0 && source.is(DamageTypeTags.IS_PROJECTILE)) {
                if (player.getRandom().nextFloat() < (reflectLv * 0.12F)) {
                    event.setCanceled(true);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.2F);
                    if (source.getDirectEntity() instanceof Projectile proj) {
                        Vec3 m = proj.getDeltaMovement();
                        proj.setDeltaMovement(-m.x * 1.2, -m.y * 1.2, -m.z * 1.2);
                        proj.setOwner(player);
                    }
                    return;
                }
            }

            // 15. 抵抗 (Poison Immunity): 毒ダメージ無効化
            int poisonImmunityLv = getArmorTotalLevel(player, ModEnchantments.POISON_IMMUNITY.get());
            if (poisonImmunityLv > 0 && (source.is(DamageTypeTags.WITCH_RESISTANT_TO) || source.getMsgId().contains("poison"))) {
                event.setCanceled(true);
                player.removeEffect(MobEffects.POISON);
            }
        }
    }

    // ========================================================
    // 2. 討伐・死亡時 (LivingDeathEvent)
    // ========================================================

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        DamageSource source = event.getSource();
        LivingEntity victim = event.getEntity();
        Level level = victim.level();

        // 25. 生命収穫 (Soul Harvest): 敵討伐時に相手のHP割合を自身に吸収
        if (source.getEntity() instanceof Player killer) {
            ItemStack weapon = killer.getMainHandItem();
            int harvestLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SOUL_HARVEST.get(), weapon);
            if (harvestLv > 0 && victim != killer) {
                float heal = victim.getMaxHealth() * (harvestLv * 0.08F);
                killer.heal(Math.max(1.0F, heal));
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, killer.getX(), killer.getY() + 1.2, killer.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
                }
            }
        }

        // 12. 自爆 (Self-Destruct): 死亡時大爆発
        if (victim instanceof Player deadPlayer && !level.isClientSide) {
            int selfDestructLv = EnchantmentHelper.getItemEnchantmentLevel(
                    ModEnchantments.SELF_DESTRUCT.get(), deadPlayer.getItemBySlot(EquipmentSlot.CHEST));
            if (selfDestructLv > 0) {
                level.explode(deadPlayer, deadPlayer.getX(), deadPlayer.getY(), deadPlayer.getZ(),
                        4.5F, Level.ExplosionInteraction.NONE);
            }
        }
    }

    // ========================================================
    // 3. プレイヤーTick処理 (自動修復、経験値回収、太陽光発電等)
    // ========================================================

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        Level level = player.level();
        int tick = player.tickCount;

        // 16. 不壊 (Indestructible): 耐久値を常時全快に維持
        maintainIndestructible(player);

        // 2. 自動修復 (Auto Repair): 時間経過で耐久値を回復
        if (tick % 20 == 0) {
            repairEquippedItems(player);
        }

        // 6. 経験値回収 (XP Vacuum): 周囲の経験値オーブを自動回収
        int vacuumLv = getArmorTotalLevel(player, ModEnchantments.XP_VACUUM.get());
        if (vacuumLv > 0) {
            AABB area = player.getBoundingBox().inflate(vacuumLv * 3.5);
            List<net.minecraft.world.entity.ExperienceOrb> orbs = level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, area);
            for (net.minecraft.world.entity.ExperienceOrb orb : orbs) {
                Vec3 dir = player.position().add(0, 0.5, 0).subtract(orb.position()).normalize().scale(0.35);
                orb.setDeltaMovement(orb.getDeltaMovement().add(dir));
            }
        }

        // 13. 太陽光発電 (Solar Generation): 昼間常時FEを供給
        if (!level.isClientSide && tick % 10 == 0 && level.isDay() && level.canSeeSky(player.blockPosition())) {
            supplySolarEnergy(player);
        }

        // 15. 抵抗 (Poison Immunity): 毒を常時解除
        int poisonLv = getArmorTotalLevel(player, ModEnchantments.POISON_IMMUNITY.get());
        if (poisonLv > 0 && player.hasEffect(MobEffects.POISON)) {
            player.removeEffect(MobEffects.POISON);
        }

        // 17. 食料節約 (Food Conservation): 満腹度消費を抑える
        int foodLv = getArmorTotalLevel(player, ModEnchantments.FOOD_CONSERVATION.get());
        if (foodLv > 0 && tick % 5 == 0) {
            float exhaustion = player.getFoodData().getExhaustionLevel();
            if (exhaustion > 0.05F) {
                float reduction = Math.min(exhaustion, exhaustion * (foodLv * 0.08F));
                player.getFoodData().setExhaustion(exhaustion - reduction);
            }
        }

        // 18. 経験蓄積 (XP Accumulation): 何もしなくても常時経験値が溜まる
        int xpAccumLv = getArmorTotalLevel(player, ModEnchantments.XP_ACCUMULATION.get());
        if (!level.isClientSide && xpAccumLv > 0) {
            int interval = Math.max(10, 160 / xpAccumLv);
            if (tick % interval == 0) {
                player.giveExperiencePoints(1);
            }
        }

        // 23. 移動速度増加 (Speed Boost): ブーツ装備時に移動速度UP
        applySpeedBoost(player);

        // 3. 軽量化 (Lightweight): アイテム使用時の減速を軽減
        applyLightweight(player);

        // 24. 重力反転 (Gravity Defiance): 落下速度緩和
        int gravityLv = EnchantmentHelper.getItemEnchantmentLevel(
                ModEnchantments.GRAVITY_DEFIANCE.get(), player.getItemBySlot(EquipmentSlot.FEET));
        if (gravityLv > 0 && !player.onGround() && player.getDeltaMovement().y < 0.0) {
            Vec3 dm = player.getDeltaMovement();
            player.setDeltaMovement(dm.x, dm.y * Math.max(0.65, 0.95 - gravityLv * 0.1), dm.z);
            player.resetFallDistance();
        }

        // 28. 潮流支配 (Tide Walker): 水中移動速度超上昇
        applyTideWalker(player);
    }

    private static void maintainIndestructible(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                if (EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.INDESTRUCTIBLE.get(), stack) > 0) {
                    if (stack.isDamaged()) {
                        stack.setDamageValue(0);
                    }
                }
            }
        }
    }

    private static void repairEquippedItems(Player player) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.isDamaged()) {
                int lv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.AUTO_REPAIR.get(), stack);
                if (lv > 0) {
                    stack.setDamageValue(Math.max(0, stack.getDamageValue() - lv));
                }
            }
        }
    }

    private static void supplySolarEnergy(Player player) {
        int totalSolarLv = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = player.getItemBySlot(slot);
            totalSolarLv += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SOLAR_GENERATION.get(), s);
        }
        if (totalSolarLv <= 0) return;

        int energyToSupply = totalSolarLv * 25;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.isEmpty()) continue;
            stack.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> {
                if (e.canReceive()) {
                    e.receiveEnergy(energyToSupply, false);
                }
            });
        }
    }

    private static void applySpeedBoost(Player player) {
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) return;
        int lv = EnchantmentHelper.getItemEnchantmentLevel(
                ModEnchantments.SPEED_BOOST.get(), player.getItemBySlot(EquipmentSlot.FEET));
        attr.removeModifier(SPEED_BOOST_UUID);
        if (lv > 0) {
            attr.addTransientModifier(new AttributeModifier(
                    SPEED_BOOST_UUID, "Speed Boost Enchantment", lv * 0.015D, AttributeModifier.Operation.ADDITION));
        }
    }

    private static void applyLightweight(Player player) {
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) return;
        attr.removeModifier(LIGHTWEIGHT_UUID);

        if (player.isUsingItem()) {
            ItemStack usingItem = player.getUseItem();
            int lv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.LIGHTWEIGHT.get(), usingItem);
            if (lv == 0) {
                lv = getArmorTotalLevel(player, ModEnchantments.LIGHTWEIGHT.get());
            }
            if (lv > 0) {
                attr.addTransientModifier(new AttributeModifier(
                        LIGHTWEIGHT_UUID, "Lightweight Enchantment", lv * 0.04D, AttributeModifier.Operation.ADDITION));
            }
        }
    }

    private static void applyTideWalker(Player player) {
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) return;
        attr.removeModifier(TIDE_WALKER_UUID);

        if (player.isInWater()) {
            int lv = EnchantmentHelper.getItemEnchantmentLevel(
                    ModEnchantments.TIDE_WALKER.get(), player.getItemBySlot(EquipmentSlot.FEET));
            if (lv > 0) {
                attr.addTransientModifier(new AttributeModifier(
                        TIDE_WALKER_UUID, "Tide Walker Enchantment", lv * 0.06D, AttributeModifier.Operation.ADDITION));
            }
        }
    }

    // ========================================================
    // 4. 安息 (PlayerWakeUpEvent)
    // ========================================================

    @SubscribeEvent
    public static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        int reposeLv = getArmorTotalLevel(player, ModEnchantments.REPOSE.get());
        if (reposeLv > 0) {
            float ratio = reposeLv >= 2 ? 1.0F : 0.3F;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty() && stack.isDamageableItem() && stack.isDamaged()) {
                    int heal = Math.round(stack.getMaxDamage() * ratio);
                    stack.setDamageValue(Math.max(0, stack.getDamageValue() - heal));
                }
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
        }
    }

    // ========================================================
    // 5. 採集 & 連鎖破壊 & 磁力採掘 (BlockEvent.BreakEvent)
    // ========================================================

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        Level level = (Level) event.getLevel();
        BlockPos origin = event.getPos();
        ItemStack tool = player.getMainHandItem();

        // 4. 採集 (Harvest Gathering): 草や花を周囲まとめて回収
        int harvestLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.HARVEST_GATHERING.get(), tool);
        if (harvestLv > 0 && !IS_VEIN_MINING.get()) {
            BlockState originState = event.getState();
            if (isHarvestablePlant(originState)) {
                IS_VEIN_MINING.set(true);
                try {
                    int radius = harvestLv * 2;
                    int count = 0;
                    for (int dx = -radius; dx <= radius && count < 24; dx++) {
                        for (int dy = -1; dy <= 1 && count < 24; dy++) {
                            for (int dz = -radius; dz <= radius && count < 24; dz++) {
                                if (dx == 0 && dy == 0 && dz == 0) continue;
                                BlockPos p = origin.offset(dx, dy, dz);
                                if (level.getBlockState(p).is(originState.getBlock())) {
                                    level.destroyBlock(p, true, player);
                                    count++;
                                }
                            }
                        }
                    }
                } finally {
                    IS_VEIN_MINING.set(false);
                }
            }
        }

        // 27. 連鎖破壊 (Vein Miner): 鉱石を一括採掘
        int veinLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.VEIN_MINER.get(), tool);
        if (veinLv > 0 && !IS_VEIN_MINING.get()) {
            BlockState originState = event.getState();
            if (originState.is(BlockTags.COAL_ORES) || originState.is(BlockTags.IRON_ORES) || originState.is(BlockTags.GOLD_ORES)
                    || originState.is(BlockTags.DIAMOND_ORES) || originState.is(BlockTags.REDSTONE_ORES)
                    || originState.is(BlockTags.LAPIS_ORES) || originState.is(BlockTags.EMERALD_ORES)
                    || originState.is(BlockTags.COPPER_ORES)) {
                IS_VEIN_MINING.set(true);
                try {
                    int maxBlocks = veinLv * 6;
                    Queue<BlockPos> queue = new ArrayDeque<>();
                    Set<BlockPos> visited = new HashSet<>();
                    queue.add(origin);
                    visited.add(origin);

                    int broken = 0;
                    while (!queue.isEmpty() && broken < maxBlocks) {
                        BlockPos current = queue.poll();
                        for (int ox = -1; ox <= 1; ox++) {
                            for (int oy = -1; oy <= 1; oy++) {
                                for (int oz = -1; oz <= 1; oz++) {
                                    if (ox == 0 && oy == 0 && oz == 0) continue;
                                    BlockPos neighbor = current.offset(ox, oy, oz);
                                    if (!visited.contains(neighbor) && level.getBlockState(neighbor).is(originState.getBlock())) {
                                        visited.add(neighbor);
                                        queue.add(neighbor);
                                        level.destroyBlock(neighbor, true, player);
                                        broken++;
                                        if (broken >= maxBlocks) break;
                                    }
                                }
                                if (broken >= maxBlocks) break;
                            }
                            if (broken >= maxBlocks) break;
                        }
                    }
                } finally {
                    IS_VEIN_MINING.set(false);
                }
            }
        }

        // 26. 磁力採掘 (Magnet Mining): 採掘ドロップを即座に引き寄せる
        int magnetLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.MAGNET_MINING.get(), tool);
        if (magnetLv > 0) {
            // 次のtickにドロップ品を吸い寄せる
            if (level instanceof ServerLevel sl) {
                sl.getServer().execute(() -> {
                    AABB box = new AABB(origin).inflate(2.5);
                    List<ItemEntity> items = sl.getEntitiesOfClass(ItemEntity.class, box);
                    for (ItemEntity ie : items) {
                        ie.setPos(player.getX(), player.getY() + 0.2, player.getZ());
                    }
                });
            }
        }
    }

    private static boolean isHarvestablePlant(BlockState state) {
        return state.is(BlockTags.CROPS) || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.LEAVES) || state.is(BlockTags.SAPLINGS);
    }

    // ========================================================
    // 6. 弓・矢関連 (ArrowLooseEvent, EntityJoinLevelEvent)
    // ========================================================

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        ItemStack bow = event.getBow();
        Player player = event.getEntity();
        Level level = player.level();
        int multishotLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.MULTISHOT_BOW.get(), bow);

        // 21. 複数発射 (Multishot Bow): 追加で矢を同時発射
        if (multishotLv > 0 && !level.isClientSide && event.getCharge() >= 10) {
            float vel = (float) event.getCharge() / 20.0F;
            vel = (vel * vel + vel * 2.0F) / 3.0F;
            vel = Math.min(1.0F, vel) * 3.0F;

            for (int i = 1; i <= multishotLv; i++) {
                net.minecraft.world.entity.projectile.Arrow arrow =
                        new net.minecraft.world.entity.projectile.Arrow(level, player);
                float angle = (i % 2 == 1 ? 1 : -1) * ((i + 1) / 2) * 5.0F;
                Vec3 look = player.getLookAngle();
                Vec3 spread = look.yRot((float) Math.toRadians(angle));
                arrow.shoot(spread.x, spread.y, spread.z, vel, 1.0F);
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; // 無限矢のバランス調整
                level.addFreshEntity(arrow);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        // 20. 矢貫通 (Arrow Piercing): 矢に貫通レベルを付与
        if (event.getEntity() instanceof AbstractArrow arrow && !event.getLevel().isClientSide) {
            if (arrow.getOwner() instanceof Player player) {
                ItemStack bow = player.getMainHandItem();
                int pierceLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ARROW_PIERCING.get(), bow);
                if (pierceLv == 0) {
                    pierceLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ARROW_PIERCING.get(), player.getOffhandItem());
                }
                if (pierceLv > 0) {
                    arrow.setPierceLevel((byte) pierceLv);
                }
            }
        }
    }

    // ========================================================
    // 7. 金床上手 (AnvilUpdateEvent)
    // ========================================================

    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();

        int anvilMasterLv = Math.max(
                EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ANVIL_MASTER.get(), left),
                EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ANVIL_MASTER.get(), right)
        );

        if (anvilMasterLv > 0) {
            int currentCost = event.getCost();
            if (currentCost > 0) {
                // コスト半減
                event.setCost(Math.max(1, currentCost / 2));
            }
        }
    }

    // ========================================================
    // 8. 右クリック処理 (悪夢)
    // ========================================================

    @SubscribeEvent
    public static void onPlayerRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        Level level = event.getLevel();

        // 36. 悪夢 (Nightmare): クワを持って右クリックすると狂気が発生
        if (stack.getItem() instanceof net.minecraft.world.item.HoeItem) {
            int nightmareLv = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.NIGHTMARE.get(), stack);
            if (nightmareLv > 0) {
                // クールダウン設定 (5秒)
                player.getCooldowns().addCooldown(stack.getItem(), 100);

                // 悪夢文字列表示
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("§4§k@@@§r §c§la;kdljasmjyalrkldjofklxsiufhjk ,lnhkfsbghnuxdfisjkxgfjh.cl,j.aklkfjh,jlkfokjhdslkfjljan,ksjdhmoilamshkdjod§r §4§k@@@"),
                        false
                );
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("§0§k###§r §5§llasjhjdkas,jhbhduskdubxj,zjdklo8einku§r §0§k###"),
                        true
                );

                // プレイヤー狂気状態
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0));
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));

                // 周囲の敵モブ狂乱・吹き飛ばし
                if (!level.isClientSide) {
                    AABB area = player.getBoundingBox().inflate(16.0);
                    List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive());
                    for (LivingEntity e : enemies) {
                        Vec3 knock = e.position().subtract(player.position()).normalize().scale(1.5).add(0, 0.6, 0);
                        e.setDeltaMovement(knock);
                        e.hurtMarked = true;
                        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                        e.hurt(level.damageSources().magic(), 15.0F);
                    }

                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 50, 2.0, 1.0, 2.0, 0.2);
                        sl.sendParticles(ParticleTypes.DRAGON_BREATH, player.getX(), player.getY() + 1.0, player.getZ(), 40, 1.5, 0.5, 1.5, 0.1);
                        sl.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1.0, player.getZ(), 30, 1.0, 0.5, 1.0, 0.1);
                    }
                }

                // 恐怖の不協和音
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.2F, 0.6F);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.8F, 1.6F);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.PLAYERS, 1.5F, 0.5F);

                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    // ========================================================
    // ヘルパー
    // ========================================================

    private static int getArmorTotalLevel(Player player, net.minecraft.world.item.enchantment.Enchantment enchantment) {
        int total = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                total += EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
            }
        }
        return total;
    }
}
