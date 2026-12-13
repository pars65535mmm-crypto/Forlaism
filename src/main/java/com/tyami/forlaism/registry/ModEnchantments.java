package com.tyami.forlaism.registry;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.enchantment.AwakeningEnchantment;
import com.tyami.forlaism.enchantment.ModEnchantment;
import com.tyami.forlaism.enchantment.MugenEnchantment;
import com.tyami.forlaism.enchantment.PercentageReturnEnchantment;
import com.tyami.forlaism.enchantment.RevengeEnchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, Forlaism.MOD_ID);

    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final EquipmentSlot[] MAINHAND_ONLY = new EquipmentSlot[]{
            EquipmentSlot.MAINHAND
    };
    private static final EquipmentSlot[] BOTH_HANDS = new EquipmentSlot[]{
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final EquipmentSlot[] FEET_ONLY = new EquipmentSlot[]{
            EquipmentSlot.FEET
    };
    private static final EquipmentSlot[] ALL_SLOTS = EquipmentSlot.values();

    // 既存エンチャント
    public static final RegistryObject<Enchantment> PERCENTAGE_RETURN =
            ENCHANTMENTS.register("percentage_return", PercentageReturnEnchantment::new);

    public static final RegistryObject<Enchantment> REVENGE =
            ENCHANTMENTS.register("revenge", RevengeEnchantment::new);

    public static final RegistryObject<Enchantment> MUGEN =
            ENCHANTMENTS.register("mugen", MugenEnchantment::new);

    public static final RegistryObject<Enchantment> AWAKENING =
            ENCHANTMENTS.register("awakening", AwakeningEnchantment::new);

    // ========================================================
    // ユーザー指定エンチャント (23種)
    // ========================================================

    // 1. 崩耐: 敵の防具耐久値を追加で削る (最大 V, 斧)
    public static final RegistryObject<Enchantment> ARMOR_SHATTER =
            ENCHANTMENTS.register("armor_shatter", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(5)
                            .cost(10, 8, 20)
                            .canEnchant(s -> s.getItem() instanceof AxeItem)
                            .build()
            );

    // 2. 自動修復: 時間経過で耐久値を回復する (最大 3, ツール・防具全般)
    public static final RegistryObject<Enchantment> AUTO_REPAIR =
            ENCHANTMENTS.register("auto_repair", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.BREAKABLE, ALL_SLOTS)
                            .maxLevel(3)
                            .cost(15, 10, 30)
                            .build()
            );

    // 3. 軽量化: アイテム使用時の移動速度低下を軽減 (最大 3, 全アイテム/防具/弓)
    public static final RegistryObject<Enchantment> LIGHTWEIGHT =
            ENCHANTMENTS.register("lightweight", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.BREAKABLE, ALL_SLOTS)
                            .maxLevel(3)
                            .cost(10, 10, 20)
                            .build()
            );

    // 4. 採集: 草や花を壊すと周囲の同種アイテムも回収 (最大 3, ツール)
    public static final RegistryObject<Enchantment> HARVEST_GATHERING =
            ENCHANTMENTS.register("harvest_gathering", () ->
                    ModEnchantment.builder(Rarity.COMMON, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(3)
                            .cost(5, 8, 15)
                            .build()
            );

    // 5. 反射: 飛び道具を低確率で跳ね返す (最大 5, 防具/盾)
    public static final RegistryObject<Enchantment> PROJECTILE_REFLECT =
            ENCHANTMENTS.register("projectile_reflect", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(5)
                            .cost(12, 10, 25)
                            .build()
            );

    // 6. 経験値回収: 周囲の経験値オーブを自動回収 (最大 5, 防具)
    public static final RegistryObject<Enchantment> XP_VACUUM =
            ENCHANTMENTS.register("xp_vacuum", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(5)
                            .cost(8, 7, 20)
                            .build()
            );

    // 7. 耐熱: 溶岩で燃えなくなる (最大 1, 防具)
    public static final RegistryObject<Enchantment> HEAT_PROOF =
            ENCHANTMENTS.register("heat_proof", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.ARMOR_CHEST, new EquipmentSlot[]{EquipmentSlot.CHEST})
                            .maxLevel(1)
                            .cost(20, 0, 30)
                            .build()
            );

    // 8. 安息: ベッドで寝た際、装備の耐久値が回復する (最大 2, 防具)
    public static final RegistryObject<Enchantment> REPOSE =
            ENCHANTMENTS.register("repose", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(2)
                            .cost(10, 15, 20)
                            .build()
            );

    // 9. 慣性攻撃: 移動中に攻撃すると、移動速度に応じて追加ダメージ (最大 5, 武器)
    public static final RegistryObject<Enchantment> INERTIA_STRIKE =
            ENCHANTMENTS.register("inertia_strike", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(5)
                            .cost(10, 8, 20)
                            .build()
            );

    // 10. 圧力集中: 落下攻撃時、落下高度に応じて威力が増加する (最大 4, 武器)
    public static final RegistryObject<Enchantment> PRESSURE_IMPACT =
            ENCHANTMENTS.register("pressure_impact", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(4)
                            .cost(12, 9, 25)
                            .build()
            );

    // 11. 反作用: 強い攻撃(クリティカル)で使用者にも反動発生、落下ダメージ無効化 (最大 5, 武器)
    public static final RegistryObject<Enchantment> RECOIL =
            ENCHANTMENTS.register("recoil", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(5)
                            .cost(8, 7, 20)
                            .build()
            );

    // 12. 自爆: 死亡時大爆発する (最大 1, 防具)
    public static final RegistryObject<Enchantment> SELF_DESTRUCT =
            ENCHANTMENTS.register("self_destruct", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.ARMOR_CHEST, new EquipmentSlot[]{EquipmentSlot.CHEST})
                            .maxLevel(1)
                            .cost(20, 0, 30)
                            .build()
            );

    // 13. 太陽光発電: 昼間常時所持するアイテムにFEを供給する (最大 20, 防具/ツール)
    public static final RegistryObject<Enchantment> SOLAR_GENERATION =
            ENCHANTMENTS.register("solar_generation", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.BREAKABLE, ALL_SLOTS)
                            .maxLevel(20)
                            .cost(5, 3, 10)
                            .build()
            );

    // 14. 熱伝導: 火属性の攻撃が金属装備に対して強化 (最大 2, 武器)
    public static final RegistryObject<Enchantment> THERMAL_CONDUCTIVITY =
            ENCHANTMENTS.register("thermal_conductivity", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(2)
                            .cost(15, 12, 25)
                            .build()
            );

    // 15. 抵抗: 毒を無効化する (最大 1, 防具)
    public static final RegistryObject<Enchantment> POISON_IMMUNITY =
            ENCHANTMENTS.register("poison_immunity", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(1)
                            .cost(15, 0, 25)
                            .build()
            );

    // 16. 不壊: 壊れなくなるがコストが超高い (最大 1, 耐久値を持つ全アイテム)
    public static final RegistryObject<Enchantment> INDESTRUCTIBLE =
            ENCHANTMENTS.register("indestructible", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.BREAKABLE, ALL_SLOTS)
                            .maxLevel(1)
                            .cost(45, 0, 50)
                            .treasure(true)
                            .build()
            );

    // 17. 食料節約: 満腹度の減少を抑える (最大 10, 防具)
    public static final RegistryObject<Enchantment> FOOD_CONSERVATION =
            ENCHANTMENTS.register("food_conservation", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(10)
                            .cost(5, 4, 15)
                            .build()
            );

    // 18. 経験蓄積: 何もしていなくても常時expが溜まっていく (最大 10, 防具)
    public static final RegistryObject<Enchantment> XP_ACCUMULATION =
            ENCHANTMENTS.register("xp_accumulation", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(10)
                            .cost(10, 6, 20)
                            .build()
            );

    // 19. 真虫特攻: エンドラと虫tagの敵に10倍ダメージ (最大 1, 武器)
    public static final RegistryObject<Enchantment> TRUE_ARTHROPOD_BANE =
            ENCHANTMENTS.register("true_arthropod_bane", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(25, 0, 35)
                            .build()
            );

    // 20. 矢貫通: 矢が複数の敵を貫通する (最大 5, 弓のみ)
    public static final RegistryObject<Enchantment> ARROW_PIERCING =
            ENCHANTMENTS.register("arrow_piercing", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.BOW, BOTH_HANDS)
                            .maxLevel(5)
                            .cost(12, 10, 25)
                            .canEnchant(s -> s.getItem() instanceof BowItem)
                            .build()
            );

    // 21. 複数発射: 矢を一度にLv本追加発射できる (最大 9, 弓のみ)
    public static final RegistryObject<Enchantment> MULTISHOT_BOW =
            ENCHANTMENTS.register("multishot_bow", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.BOW, BOTH_HANDS)
                            .maxLevel(9)
                            .cost(15, 6, 25)
                            .canEnchant(s -> s.getItem() instanceof BowItem)
                            .build()
            );

    // 22. 金床上手: 金床のコストを半減し上限を削除する (最大 1, 防具/本)
    public static final RegistryObject<Enchantment> ANVIL_MASTER =
            ENCHANTMENTS.register("anvil_master", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.VANISHABLE, ALL_SLOTS)
                            .maxLevel(1)
                            .cost(20, 0, 30)
                            .build()
            );

    // 23. 移動速度増加: 移動速度を上昇させる (最大 10, ブーツのみ)
    public static final RegistryObject<Enchantment> SPEED_BOOST =
            ENCHANTMENTS.register("speed_boost", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR_FEET, FEET_ONLY)
                            .maxLevel(10)
                            .cost(5, 5, 15)
                            .build()
            );

    // ========================================================
    // オリジナル提案エンチャント (9種)
    // ========================================================

    // 24. 重力反転: 落下速度低下 & 高跳び (最大 3, ブーツ)
    public static final RegistryObject<Enchantment> GRAVITY_DEFIANCE =
            ENCHANTMENTS.register("gravity_defiance", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.ARMOR_FEET, FEET_ONLY)
                            .maxLevel(3)
                            .cost(10, 8, 20)
                            .build()
            );

    // 25. 生命収穫: 敵討伐時に相手のHP割合を自身に吸収 (最大 3, 武器)
    public static final RegistryObject<Enchantment> SOUL_HARVEST =
            ENCHANTMENTS.register("soul_harvest", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(3)
                            .cost(15, 10, 25)
                            .build()
            );

    // 26. 磁力採掘: 採掘ドロップ品が瞬時にプレイヤーへ引き寄せられる (最大 1, ツール)
    public static final RegistryObject<Enchantment> MAGNET_MINING =
            ENCHANTMENTS.register("magnet_mining", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(10, 0, 20)
                            .build()
            );

    // 27. 連鎖破壊: 鉱石ブロックをまとめて一括採掘 (最大 3, ツルハシ)
    public static final RegistryObject<Enchantment> VEIN_MINER =
            ENCHANTMENTS.register("vein_miner", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(3)
                            .cost(15, 10, 30)
                            .canEnchant(s -> s.getItem() instanceof PickaxeItem)
                            .build()
            );

    // 28. 潮流支配: 水中移動速度超上昇 & 水中採掘速度ペナルティ無効 (最大 3, ブーツ)
    public static final RegistryObject<Enchantment> TIDE_WALKER =
            ENCHANTMENTS.register("tide_walker", () ->
                    ModEnchantment.builder(Rarity.UNCOMMON, EnchantmentCategory.ARMOR_FEET, FEET_ONLY)
                            .maxLevel(3)
                            .cost(10, 8, 20)
                            .build()
            );

    // 29. 残影回避: 攻撃を確率で完全無効化し身代わりの残影を残す (最大 3, 防具)
    public static final RegistryObject<Enchantment> MIRAGE_STEP =
            ENCHANTMENTS.register("mirage_step", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.ARMOR, ARMOR_SLOTS)
                            .maxLevel(3)
                            .cost(15, 10, 30)
                            .build()
            );

    // 30. 連撃増幅: 連続攻撃で一時的に攻撃力が急上昇 (最大 5, 武器)
    public static final RegistryObject<Enchantment> COMBO_SURGE =
            ENCHANTMENTS.register("combo_surge", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(5)
                            .cost(10, 8, 20)
                            .build()
            );

    // 31. 氷結波動: 攻撃時に冷気の波を放ち周囲の敵を凍結・減速 (最大 3, 武器)
    public static final RegistryObject<Enchantment> FROST_NOVA =
            ENCHANTMENTS.register("frost_nova", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.WEAPON, MAINHAND_ONLY)
                            .maxLevel(3)
                            .cost(12, 10, 25)
                            .build()
            );

    // 32. 魔力転換: 致死ダメージ時、経験値を消費して生き残る (最大 1, 防具)
    public static final RegistryObject<Enchantment> MANA_SHIELD =
            ENCHANTMENTS.register("mana_shield", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.ARMOR_CHEST, new EquipmentSlot[]{EquipmentSlot.CHEST})
                            .maxLevel(1)
                            .cost(30, 0, 40)
                            .build()
            );

    // ========================================================
    // 追加リクエスト (4種)
    // ========================================================

    // 33. 爆裂スティック: 敵を攻撃した時に爆破する (最大 1, 棒のみ)
    public static final RegistryObject<Enchantment> EXPLOSIVE_STICK =
            ENCHANTMENTS.register("explosive_stick", () ->
                    ModEnchantment.builder(Rarity.RARE, EnchantmentCategory.VANISHABLE, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(10, 0, 20)
                            .canEnchant(s -> s.is(Items.STICK))
                            .build()
            );

    // 34. 大爆破: 敵を殴るとTNT30個分の爆破が発生する (最大 1, シャベル)
    public static final RegistryObject<Enchantment> MEGA_EXPLOSION =
            ENCHANTMENTS.register("mega_explosion", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(20, 0, 30)
                            .canEnchant(s -> s.getItem() instanceof ShovelItem)
                            .build()
            );

    // 35. 刈取: 敵を即死させる、ただし自身も死ぬ (最大 1, クワ)
    public static final RegistryObject<Enchantment> REAPING =
            ENCHANTMENTS.register("reaping", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(25, 0, 35)
                            .canEnchant(s -> s.getItem() instanceof HoeItem)
                            .build()
            );

    // 36. 悪夢: 右クリックすると悪夢・狂気が発生する (最大 1, クワ)
    public static final RegistryObject<Enchantment> NIGHTMARE =
            ENCHANTMENTS.register("nightmare", () ->
                    ModEnchantment.builder(Rarity.VERY_RARE, EnchantmentCategory.DIGGER, MAINHAND_ONLY)
                            .maxLevel(1)
                            .cost(25, 0, 35)
                            .canEnchant(s -> s.getItem() instanceof HoeItem)
                            .build()
            );
}
