package com.tyami.forlaism.registry;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.item.TrialHaloItem;
import com.tyami.forlaism.item.BathPowderItem;
import com.tyami.forlaism.item.BloodMoonItem;
import com.tyami.forlaism.item.ChickenCannonItem;
import com.tyami.forlaism.item.DemiseEldMetalBowItem;
import com.tyami.forlaism.item.DreamBookItem;
import com.tyami.forlaism.item.GarbageMetalArmorMaterial;
import com.tyami.forlaism.item.GarbageMetalItem;
import com.tyami.forlaism.item.GarbageMetalItem;
import com.tyami.forlaism.item.QuantumWrenchItem;
import com.tyami.forlaism.item.GarbageMetalTier;
import com.tyami.forlaism.item.RocketRifleItem;
import com.tyami.forlaism.item.HaloOfTheAdventItem;
import com.tyami.forlaism.item.HaloOfTheFirmamentItem;
import com.tyami.forlaism.item.RitualRecipeBookItem;
import com.tyami.forlaism.item.HaniwainiumArmorMaterial;
import com.tyami.forlaism.item.HaniwainiumTier;
import com.tyami.forlaism.item.KyogenkakuItem;
import com.tyami.forlaism.item.MadoromuItem;
import com.tyami.forlaism.item.MugenkakuItem;
import com.tyami.forlaism.item.ForlaismWeatherControllerItem;
import com.tyami.forlaism.item.RegaliaOfTheFactotumItem;
import com.tyami.forlaism.item.RocketRifleItem;
import com.tyami.forlaism.item.SovereignScepterSwordItem;
import com.tyami.forlaism.item.StarOreBookItem;
import com.tyami.forlaism.item.TokinoStaffTier3Item;
import com.tyami.forlaism.item.RocketShotgunItem;
import com.tyami.forlaism.item.IndustrialAlloyProfile;
import com.tyami.forlaism.item.IndustrialAlloySwordItem;
import com.tyami.forlaism.item.IndustrialAlloyArmorItem;
import com.tyami.forlaism.item.IndustrialAlloyPickaxeItem;
import com.tyami.forlaism.item.IndustrialAlloyAxeItem;
import com.tyami.forlaism.item.IndustrialAlloyShovelItem;
import com.tyami.forlaism.item.IndustrialAlloyHoeItem;
import net.minecraft.world.effect.MobEffects;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;

import com.tyami.forlaism.ForalisItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;


public class Items {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Forlaism.MOD_ID);

    // フォラリス関連
    public static final RegistryObject<Item> FORLAISM_CRYSTAL =
            ITEMS.register("forlaism_crystal",
                    () -> new com.tyami.forlaism.item.ForlaismCrystalItem(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_CRUDE_POWDER =
            ITEMS.register("forlaism_crude_powder",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_POWDER =
            ITEMS.register("forlaism_powder",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_CULTURE_BOTTLE =
            ITEMS.register("forlaism_culture_bottle",
                    () -> new com.tyami.forlaism.item.CultureBottleItem(new Item.Properties()));

    // 鉄・鋼鉄関連
    public static final RegistryObject<Item> CRUSHED_IRON =
            ITEMS.register("crushed_iron",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ROUGH_STEEL =
            ITEMS.register("rough_steel",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> STEEL_QUESTION =
            ITEMS.register("steel_question",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> STEEL_INGOT =
            ITEMS.register("steel_ingot",
                    () -> new Item(new Item.Properties()));

    // 代替素材・中間素材
    public static final RegistryObject<Item> REDSTONE_QUESTION =
            ITEMS.register("redstone_question",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SAGE_STONE =
            ITEMS.register("sage_stone",
                    () -> new Item(new Item.Properties()));

    // フォラリス多結晶体関連
    public static final RegistryObject<Item> FORLAISM_POLYCRYSTAL =
            ITEMS.register("forlaism_polycrystal",
                    () -> new com.tyami.forlaism.item.PolycrystalItem(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_POLYCRYSTAL_BUCKET =
            ITEMS.register("forlaism_polycrystal_bucket",
                    () -> new com.tyami.forlaism.item.PolycrystalBucketItem(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_POLYCRYSTAL_SOLUTION_BUCKET =
            ITEMS.register("forlaism_polycrystal_solution_bucket",
                    () -> new com.tyami.forlaism.item.PolycrystalSolutionBucketItem(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_POLYCRYSTAL_BOTTLE =
            ITEMS.register("forlaism_polycrystal_bottle",
                    () -> new ForalisItem(new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_POLYCRYSTAL_SOLUTION_BOTTLE =
            ITEMS.register("forlaism_polycrystal_solution_bottle",
                    () -> new ForalisItem(new Item.Properties()));

    // 刻乃杖
    public static final RegistryObject<Item> TOKINO_STAFF_TIER1 =
            ITEMS.register("tokino_staff_tier1",
                    () -> new com.tyami.forlaism.item.TokinoStaffItem(new Item.Properties().stacksTo(1)));

    // バケツ
    public static final RegistryObject<Item> FORLAISM_CULTURE_BUCKET =
            ITEMS.register("forlaism_culture_bucket",
                    () -> new BucketItem(
                            Fluids.FORLAISM_CULTURE,
                            new Item.Properties().stacksTo(1).craftRemainder(net.minecraft.world.item.Items.BUCKET)
                    ));

    public static final RegistryObject<Item> FO_BUCKET =
            ITEMS.register("fo_bucket",
                    () -> new BucketItem(
                            Fluids.FO,
                            new Item.Properties().stacksTo(1).craftRemainder(net.minecraft.world.item.Items.BUCKET)
                    ));

    // ブロックアイテム
    public static final RegistryObject<Item> FORLAISM_ORE =
            ITEMS.register("forlaism_ore",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_ORE.get(), new Item.Properties()));

    public static final RegistryObject<Item> DEEPSLATE_FORLAISM_ORE =
            ITEMS.register("deepslate_forlaism_ore",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.DEEPSLATE_FORLAISM_ORE.get(), new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_CRYSTAL_BLOCK =
            ITEMS.register("forlaism_crystal_block",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_CRYSTAL_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> STEEL_BLOCK =
            ITEMS.register("steel_block",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.STEEL_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_HIGH_CRYSTAL_BLOCK =
            ITEMS.register("forlaism_high_crystal_block",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_HIGH_CRYSTAL_BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_FUSION_MACHINE =
            ITEMS.register("forlaism_fusion_machine",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_FUSION_MACHINE.get(), new Item.Properties()));

    public static final RegistryObject<Item> FORLAISM_INSERTER =
            ITEMS.register("forlaism_inserter",
                    () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_INSERTER.get(), new Item.Properties()));
    // Tier 2 items
    public static final RegistryObject<Item> FORLAISM_IRON_ALLOY =
            ITEMS.register("forlaism_iron_alloy",
                    () -> new Item(new Item.Properties()));
public static final RegistryObject<Item> FORLAISM_IRON_ALLOY_ROD =
            ITEMS.register("forlaism_iron_alloy_rod",
                    () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FORLAISM_CONCENTRATED_IRON_ALLOY =
            ITEMS.register("forlaism_concentrated_iron_alloy",
                    () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FORLAISM_CONCENTRATED_IRON_ALLOY_ROD =
            ITEMS.register("forlaism_concentrated_iron_alloy_rod",
                    () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FORLAISM_ORE_STAR =
            ITEMS.register("forlaism_ore_star", () -> new Item(new Item.Properties()));

// Tier 3 素材
public static final RegistryObject<Item> INCOMPLETE_FORLAISM_STAR_CORE =
        ITEMS.register(
                "incomplete_forlaism_star_core",
                () -> new Item(new Item.Properties())
        );

public static final RegistryObject<Item> FORLAISM_STAR_CORE =
        ITEMS.register(
                "forlaism_star_core",
                () -> new Item(new Item.Properties())
        );

    // Tier 2 staff
    public static final RegistryObject<Item> TOKINO_STAFF_TIER2 =
            ITEMS.register("tokino_staff_tier2",
                    () -> new com.tyami.forlaism.item.TokinoStaffTier2Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> BASIC_GENERATOR =
        ITEMS.register("basic_generator", () -> new net.minecraft.world.item.BlockItem(Blocks.BASIC_GENERATOR.get(), new Item.Properties()));

public static final RegistryObject<Item> FORLAISM_ALLOY_MACHINE = ITEMS.register("forlaism_alloy_machine", () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_ALLOY_MACHINE.get(), new Item.Properties()));
    public static final RegistryObject<Item> FORLAISM_CONCENTRATOR = ITEMS.register("forlaism_concentrator", () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_CONCENTRATOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> FORLAISM_REACTOR = ITEMS.register("forlaism_reactor", () -> new net.minecraft.world.item.BlockItem(Blocks.FORLAISM_REACTOR.get(), new Item.Properties()));

    public static final RegistryObject<Item> GENERAL_CIRCUIT = ITEMS.register("general_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GENERAL_PHOTON_CIRCUIT = ITEMS.register("general_photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_CIRCUIT = ITEMS.register("photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ADVANCED_PHOTON_CIRCUIT = ITEMS.register("advanced_photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REFINED_PHOTON_CIRCUIT = ITEMS.register("refined_photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> HIGH_DENSITY_PHOTON_CIRCUIT = ITEMS.register("high_density_photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> HEAVY_PHOTON_CIRCUIT = ITEMS.register("heavy_photon_circuit", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> KAIRO_SOTAI = ITEMS.register("kairo_sotai", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_TINY_CRYSTAL = ITEMS.register("photon_tiny_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_SMALL_CRYSTAL = ITEMS.register("photon_small_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_CRYSTAL = ITEMS.register("photon_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_HIGH_CRYSTAL = ITEMS.register("photon_high_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_HIGH_PURITY_CRYSTAL = ITEMS.register("photon_high_purity_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_MAXIMAL_HIGH_PURITY_CRYSTAL = ITEMS.register("photon_maximal_high_purity_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_CRITICAL_CRYSTAL = ITEMS.register("photon_critical_crystal", () -> new Item(new Item.Properties()));
    // 5系統の工業合金。各系統は専用テクスチャの装備・ツールを持つ。
    public static final RegistryObject<Item> PRISM_ALLOY_INGOT = ITEMS.register("prism_alloy_ingot", () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> AURORA_ALLOY_INGOT = ITEMS.register("aurora_alloy_ingot", () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> EMBER_ALLOY_INGOT = ITEMS.register("ember_alloy_ingot", () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> VOID_ALLOY_INGOT = ITEMS.register("void_alloy_ingot", () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> STELLAR_ALLOY_INGOT = ITEMS.register("stellar_alloy_ingot", () -> new Item(new Item.Properties().fireResistant()));

    private static final IndustrialAlloyProfile PRISM = new IndustrialAlloyProfile("prism_alloy", () -> PRISM_ALLOY_INGOT.get(), 1800, 7.0F, 3, 15, MobEffects.GLOWING, 0, MobEffects.NIGHT_VISION, 0, IndustrialAlloyProfile.Ability.PRISM_BREAK, 4, 7.0F, 2.0F, new int[]{4, 7, 6, 3}, 1.0F, 0.0F);
    private static final IndustrialAlloyProfile AURORA = new IndustrialAlloyProfile("aurora_alloy", () -> AURORA_ALLOY_INGOT.get(), 3000, 12.0F, 4, 28, MobEffects.MOVEMENT_SLOWDOWN, 0, MobEffects.MOVEMENT_SPEED, 0, IndustrialAlloyProfile.Ability.AURORA_DASH, 5, 6.0F, 2.5F, new int[]{4, 8, 7, 3}, 2.0F, 0.05F);
    private static final IndustrialAlloyProfile EMBER = new IndustrialAlloyProfile("ember_alloy", () -> EMBER_ALLOY_INGOT.get(), 2400, 6.5F, 3, 12, MobEffects.WEAKNESS, 0, MobEffects.FIRE_RESISTANCE, 0, IndustrialAlloyProfile.Ability.EMBER_FELL, 7, 10.0F, 2.0F, new int[]{5, 9, 8, 4}, 2.0F, 0.1F);
    private static final IndustrialAlloyProfile VOID = new IndustrialAlloyProfile("void_alloy", () -> VOID_ALLOY_INGOT.get(), 9000, 5.0F, 4, 35, MobEffects.DARKNESS, 0, MobEffects.DAMAGE_RESISTANCE, 0, IndustrialAlloyProfile.Ability.VOID_TILL, 4, 5.0F, 3.0F, new int[]{5, 10, 9, 5}, 3.5F, 0.2F);
    private static final IndustrialAlloyProfile STELLAR = new IndustrialAlloyProfile("stellar_alloy", () -> STELLAR_ALLOY_INGOT.get(), 1400, 16.0F, 4, 40, MobEffects.LEVITATION, 0, MobEffects.REGENERATION, 0, IndustrialAlloyProfile.Ability.STELLAR_PHASE, 9, 8.0F, 4.0F, new int[]{3, 6, 5, 3}, 1.5F, 0.0F);

    private static Item.Properties alloyProperties() { return new Item.Properties().fireResistant(); }
    private static RegistryObject<Item> alloySword(String id, IndustrialAlloyProfile p) { return ITEMS.register(id, () -> new IndustrialAlloySwordItem(p, alloyProperties())); }
    private static RegistryObject<Item> alloyPickaxe(String id, IndustrialAlloyProfile p) { return ITEMS.register(id, () -> new IndustrialAlloyPickaxeItem(p, alloyProperties())); }
    private static RegistryObject<Item> alloyAxe(String id, IndustrialAlloyProfile p) { return ITEMS.register(id, () -> new IndustrialAlloyAxeItem(p, alloyProperties())); }
    private static RegistryObject<Item> alloyShovel(String id, IndustrialAlloyProfile p) { return ITEMS.register(id, () -> new IndustrialAlloyShovelItem(p, alloyProperties())); }
    private static RegistryObject<Item> alloyHoe(String id, IndustrialAlloyProfile p) { return ITEMS.register(id, () -> new IndustrialAlloyHoeItem(p, alloyProperties())); }
    private static RegistryObject<Item> alloyArmor(String id, IndustrialAlloyProfile p, ArmorItem.Type type) { return ITEMS.register(id, () -> new IndustrialAlloyArmorItem(p, type, alloyProperties())); }

    public static final RegistryObject<Item> PRISM_ALLOY_SWORD = alloySword("prism_alloy_sword", PRISM);
    public static final RegistryObject<Item> PRISM_ALLOY_PICKAXE = alloyPickaxe("prism_alloy_pickaxe", PRISM);
    public static final RegistryObject<Item> PRISM_ALLOY_AXE = alloyAxe("prism_alloy_axe", PRISM);
    public static final RegistryObject<Item> PRISM_ALLOY_SHOVEL = alloyShovel("prism_alloy_shovel", PRISM);
    public static final RegistryObject<Item> PRISM_ALLOY_HOE = alloyHoe("prism_alloy_hoe", PRISM);
    public static final RegistryObject<Item> PRISM_ALLOY_HELMET = alloyArmor("prism_alloy_helmet", PRISM, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> PRISM_ALLOY_CHESTPLATE = alloyArmor("prism_alloy_chestplate", PRISM, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> PRISM_ALLOY_LEGGINGS = alloyArmor("prism_alloy_leggings", PRISM, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> PRISM_ALLOY_BOOTS = alloyArmor("prism_alloy_boots", PRISM, ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> AURORA_ALLOY_SWORD = alloySword("aurora_alloy_sword", AURORA);
    public static final RegistryObject<Item> AURORA_ALLOY_PICKAXE = alloyPickaxe("aurora_alloy_pickaxe", AURORA);
    public static final RegistryObject<Item> AURORA_ALLOY_AXE = alloyAxe("aurora_alloy_axe", AURORA);
    public static final RegistryObject<Item> AURORA_ALLOY_SHOVEL = alloyShovel("aurora_alloy_shovel", AURORA);
    public static final RegistryObject<Item> AURORA_ALLOY_HOE = alloyHoe("aurora_alloy_hoe", AURORA);
    public static final RegistryObject<Item> AURORA_ALLOY_HELMET = alloyArmor("aurora_alloy_helmet", AURORA, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> AURORA_ALLOY_CHESTPLATE = alloyArmor("aurora_alloy_chestplate", AURORA, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> AURORA_ALLOY_LEGGINGS = alloyArmor("aurora_alloy_leggings", AURORA, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> AURORA_ALLOY_BOOTS = alloyArmor("aurora_alloy_boots", AURORA, ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> EMBER_ALLOY_SWORD = alloySword("ember_alloy_sword", EMBER);
    public static final RegistryObject<Item> EMBER_ALLOY_PICKAXE = alloyPickaxe("ember_alloy_pickaxe", EMBER);
    public static final RegistryObject<Item> EMBER_ALLOY_AXE = alloyAxe("ember_alloy_axe", EMBER);
    public static final RegistryObject<Item> EMBER_ALLOY_SHOVEL = alloyShovel("ember_alloy_shovel", EMBER);
    public static final RegistryObject<Item> EMBER_ALLOY_HOE = alloyHoe("ember_alloy_hoe", EMBER);
    public static final RegistryObject<Item> EMBER_ALLOY_HELMET = alloyArmor("ember_alloy_helmet", EMBER, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> EMBER_ALLOY_CHESTPLATE = alloyArmor("ember_alloy_chestplate", EMBER, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> EMBER_ALLOY_LEGGINGS = alloyArmor("ember_alloy_leggings", EMBER, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> EMBER_ALLOY_BOOTS = alloyArmor("ember_alloy_boots", EMBER, ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> VOID_ALLOY_SWORD = alloySword("void_alloy_sword", VOID);
    public static final RegistryObject<Item> VOID_ALLOY_PICKAXE = alloyPickaxe("void_alloy_pickaxe", VOID);
    public static final RegistryObject<Item> VOID_ALLOY_AXE = alloyAxe("void_alloy_axe", VOID);
    public static final RegistryObject<Item> VOID_ALLOY_SHOVEL = alloyShovel("void_alloy_shovel", VOID);
    public static final RegistryObject<Item> VOID_ALLOY_HOE = alloyHoe("void_alloy_hoe", VOID);
    public static final RegistryObject<Item> VOID_ALLOY_HELMET = alloyArmor("void_alloy_helmet", VOID, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> VOID_ALLOY_CHESTPLATE = alloyArmor("void_alloy_chestplate", VOID, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> VOID_ALLOY_LEGGINGS = alloyArmor("void_alloy_leggings", VOID, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> VOID_ALLOY_BOOTS = alloyArmor("void_alloy_boots", VOID, ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> STELLAR_ALLOY_SWORD = alloySword("stellar_alloy_sword", STELLAR);
    public static final RegistryObject<Item> STELLAR_ALLOY_PICKAXE = alloyPickaxe("stellar_alloy_pickaxe", STELLAR);
    public static final RegistryObject<Item> STELLAR_ALLOY_AXE = alloyAxe("stellar_alloy_axe", STELLAR);
    public static final RegistryObject<Item> STELLAR_ALLOY_SHOVEL = alloyShovel("stellar_alloy_shovel", STELLAR);
    public static final RegistryObject<Item> STELLAR_ALLOY_HOE = alloyHoe("stellar_alloy_hoe", STELLAR);
    public static final RegistryObject<Item> STELLAR_ALLOY_HELMET = alloyArmor("stellar_alloy_helmet", STELLAR, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> STELLAR_ALLOY_CHESTPLATE = alloyArmor("stellar_alloy_chestplate", STELLAR, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> STELLAR_ALLOY_LEGGINGS = alloyArmor("stellar_alloy_leggings", STELLAR, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> STELLAR_ALLOY_BOOTS = alloyArmor("stellar_alloy_boots", STELLAR, ArmorItem.Type.BOOTS);
    public static final RegistryObject<Item> PHOTON_COLLECTOR = ITEMS.register("photon_collector", () -> new net.minecraft.world.item.BlockItem(Blocks.PHOTON_COLLECTOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_DECAY_CHAMBER = ITEMS.register("photon_decay_chamber", () -> new net.minecraft.world.item.BlockItem(Blocks.PHOTON_DECAY_CHAMBER.get(), new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_BLASTER_INFUSER = ITEMS.register("photon_blaster_infuser", () -> new net.minecraft.world.item.BlockItem(Blocks.PHOTON_BLASTER_INFUSER.get(), new Item.Properties()));
    public static final RegistryObject<Item> PHOTON_CONDENSER = ITEMS.register("photon_condenser", () -> new net.minecraft.world.item.BlockItem(Blocks.PHOTON_CONDENSER.get(), new Item.Properties()));



public static final RegistryObject<Item> TRIAL_HALO = ITEMS.register(
        "trial_halo",
        TrialHaloItem::new
);
public static final RegistryObject<Item> HALO_OF_THE_ADVENT = ITEMS.register(
        "halo_of_the_advent",
        () -> new HaloOfTheAdventItem(new Item.Properties().stacksTo(1))
);

public static final RegistryObject<Item> HALO_OF_THE_FIRMAMENT =
        ITEMS.register(
                "halo_of_the_firmament",
                () -> new HaloOfTheFirmamentItem(new Item.Properties().stacksTo(1))
        );

public static final RegistryObject<Item> RITUAL_BOOK_TRIAL = ITEMS.register(
        "ritual_book_trial", () -> new RitualRecipeBookItem(new Item.Properties(), RitualRecipeBookItem.Kind.TRIAL));
public static final RegistryObject<Item> RITUAL_BOOK_ADVENT = ITEMS.register(
        "ritual_book_advent", () -> new RitualRecipeBookItem(new Item.Properties(), RitualRecipeBookItem.Kind.ADVENT));
public static final RegistryObject<Item> RITUAL_BOOK_FIRMAMENT = ITEMS.register(
        "ritual_book_firmament", () -> new RitualRecipeBookItem(new Item.Properties(), RitualRecipeBookItem.Kind.FIRMAMENT));
public static final RegistryObject<Item> RITUAL_BOOK_MINION = ITEMS.register(
        "ritual_book_minion", () -> new RitualRecipeBookItem(new Item.Properties(), RitualRecipeBookItem.Kind.MINION));
public static final RegistryObject<Item> RITUAL_BOOK_GMB = ITEMS.register(
        "ritual_book_gmb", () -> new RitualRecipeBookItem(new Item.Properties(), RitualRecipeBookItem.Kind.GMB));



        public static final RegistryObject<Item> SYNTHETIC_SMITHING_TEMPLATE =
        ITEMS.register("synthetic_smithing_template",
                () -> new Item(new Item.Properties().stacksTo(64)));

public static final RegistryObject<Item> GARBAGE_METAL =
        ITEMS.register("garbage_metal",
                () -> new GarbageMetalItem(new Item.Properties()));


public static final RegistryObject<Item> GARBAGE_METAL_SWORD =
        ITEMS.register("garbage_metal_sword",
                () -> new net.minecraft.world.item.SwordItem(
                        GarbageMetalTier.INSTANCE,
                        4,
                        -1.0F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_AXE =
        ITEMS.register("garbage_metal_axe",
                () -> new net.minecraft.world.item.AxeItem(
                        GarbageMetalTier.INSTANCE,
                        35.0F,
                        -3.9F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_PICKAXE =
        ITEMS.register("garbage_metal_pickaxe",
                () -> new net.minecraft.world.item.PickaxeItem(
                        GarbageMetalTier.INSTANCE,
                        1,
                        -2.8F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_SHOVEL =
        ITEMS.register("garbage_metal_shovel",
                () -> new net.minecraft.world.item.ShovelItem(
                        GarbageMetalTier.INSTANCE,
                        1.5F,
                        -3.0F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_HOE =
        ITEMS.register("garbage_metal_hoe",
                () -> new net.minecraft.world.item.HoeItem(
                        GarbageMetalTier.INSTANCE,
                        -3,
                        0.0F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_HELMET =
        ITEMS.register("garbage_metal_helmet",
                () -> new net.minecraft.world.item.ArmorItem(
                        GarbageMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.HELMET,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_CHESTPLATE =
        ITEMS.register("garbage_metal_chestplate",
                () -> new net.minecraft.world.item.ArmorItem(
                        GarbageMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_LEGGINGS =
        ITEMS.register("garbage_metal_leggings",
                () -> new net.minecraft.world.item.ArmorItem(
                        GarbageMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> GARBAGE_METAL_BOOTS =
        ITEMS.register("garbage_metal_boots",
                () -> new net.minecraft.world.item.ArmorItem(
                        GarbageMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.BOOTS,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> ADAMETAL =
        ITEMS.register("adametal",
                () -> new Item(new Item.Properties()));



public static final RegistryObject<Item> DEMISE_ELD_METAL_BOW = ITEMS.register(
        "demise_eld_metal_bow",
        () -> new DemiseEldMetalBowItem(
                new Item.Properties()
                        .durability(2048)
        )
);

public static final RegistryObject<Item> REGALIA_OF_THE_FACTOTUM = ITEMS.register(
        "regalia_of_the_factotum",
        () -> new RegaliaOfTheFactotumItem(new Item.Properties())
);




public static final RegistryObject<Item> SOVEREIGN_SCEPTER_SWORD =
        ITEMS.register(
                "sovereign_scepter_sword",
                () -> new SovereignScepterSwordItem(
                        new Item.Properties()
                                .stacksTo(1)
                                .durability(4096)
                )
        );

public static final RegistryObject<Item> AETHERIC_GENERATOR =
        ITEMS.register("aetheric_generator",
                () -> new com.tyami.forlaism.item.AethericGeneratorItem(
                        Blocks.AETHERIC_GENERATOR.get(),
                        new Item.Properties()));



public static final RegistryObject<Item> FORLAISM_WEATHER_CONTROLLER =
        ITEMS.register(
                "forlaism_weather_controller",
                () -> new ForlaismWeatherControllerItem(
                        new Item.Properties().stacksTo(1)
                )
        );

public static final RegistryObject<Item> DREAM_FRAGMENT =
        ITEMS.register("dream_fragment",
                () -> new Item(
                        new Item.Properties()
                ));


public static final RegistryObject<Item> BATH_POWDER =
        ITEMS.register(
                "bath_powder",
                () -> new BathPowderItem(
                        new Item.Properties()
                )
        );

public static final RegistryObject<Item> STAR_ORE_BOOK =
        ITEMS.register("star_ore_book",
                () -> new StarOreBookItem(new Item.Properties().stacksTo(16)));


                public static final RegistryObject<Item> DREAM_BOOK =
        ITEMS.register("dream_book",
                () -> new DreamBookItem(new Item.Properties().stacksTo(16)));

                public static final RegistryObject<Item> TOKINO_STAFF_TIER3 =
        ITEMS.register("tokino_staff_tier3",
                () -> new TokinoStaffTier3Item(new Item.Properties().stacksTo(1)));


public static final RegistryObject<Item> MUGENKAKU =
        ITEMS.register("mugenkaku",
                () -> new MugenkakuItem(new Item.Properties()));

public static final RegistryObject<Item> KYOGENKAKU =
        ITEMS.register("kyogenkaku",
                () -> new KyogenkakuItem(new Item.Properties()));

public static final RegistryObject<Item> MADOROMU =
        ITEMS.register("madoromu",
                () -> new MadoromuItem(new Item.Properties()));

public static final RegistryObject<Item> ROOTER_BUNDLE =
        ITEMS.register("rooter_bundle",
                () -> new com.tyami.forlaism.item.RooterBundleItem(new Item.Properties()));
        

public static final RegistryObject<Item> TRIAL_STAFF =
        ITEMS.register("trial_staff",
                () -> new com.tyami.forlaism.item.TrialStaffItem(new Item.Properties().stacksTo(1)));
        
public static final RegistryObject<Item> NSAGE_STONE =
        ITEMS.register("nsage_stone",
                () -> new com.tyami.forlaism.item.NSageStoneItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> MADOROMU_BLOCK =
        ITEMS.register("madoromu_block",
                () -> new net.minecraft.world.item.BlockItem(
                        Blocks.MADOROMU_BLOCK.get(),
                        new Item.Properties()
                ));

public static final RegistryObject<Item> TRUE_SAGE_STONE =
        ITEMS.register("true_sage_stone",
                () -> new com.tyami.forlaism.item.TrueSageStoneItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> SWREQUIMET_BLADE =
        ITEMS.register("swrequimet_blade",
                () -> new com.tyami.forlaism.item.SwrequimetBladeItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

public static final RegistryObject<Item> NULL_SUGAR =
        ITEMS.register("null_sugar",
                () -> new com.tyami.forlaism.item.NullSugarItem(
                        new Item.Properties()
                ));
        

// クラス内に追記
public static final RegistryObject<Item> QUANTUM_TRANSFER_DEVICE_IN =
        ITEMS.register("quantum_transfer_device_in",
                () -> new net.minecraft.world.item.BlockItem(
                        Blocks.QUANTUM_TRANSFER_DEVICE_IN.get(),
                        new Item.Properties()));

public static final RegistryObject<Item> QUANTUM_TRANSFER_DEVICE_OUT =
        ITEMS.register("quantum_transfer_device_out",
                () -> new net.minecraft.world.item.BlockItem(
                        Blocks.QUANTUM_TRANSFER_DEVICE_OUT.get(),
                        new Item.Properties()));

public static final RegistryObject<Item> QUANTUM_WRENCH =
        ITEMS.register("quantum_wrench",
                () -> new QuantumWrenchItem(new Item.Properties().stacksTo(1)));

                

// ===== ナイフシリーズ =====

public static final RegistryObject<Item> KNIFE =
        ITEMS.register("knife",
                () -> new com.tyami.forlaism.item.KnifeItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> FO_KNIFE =
        ITEMS.register("fo_knife",
                () -> new com.tyami.forlaism.item.FoKnifeItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> ASSASSIN_KNIFE =
        ITEMS.register("a_knife",
                () -> new com.tyami.forlaism.item.AssassinKnifeItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> R_KNIFE =
        ITEMS.register("r_knife",
                () -> new com.tyami.forlaism.item.RKnifeItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> SC_KNIFE =
        ITEMS.register("sc_knife",
                () -> new com.tyami.forlaism.item.ScKnifeItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

public static final RegistryObject<Item> NEGINAIFU =
        ITEMS.register("neginaifu",
                () -> new com.tyami.forlaism.item.NeginaifuItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

    public static final RegistryObject<Item> DREAM_FLOOR =
            ITEMS.register("dream_floor",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.DREAM_FLOOR.get(),
                            new Item.Properties()
                    ));

    public static final RegistryObject<Item> BOOK_OF_SACRIFICE =
            ITEMS.register("book_of_sacrifice",
                    () -> new com.tyami.forlaism.item.BookOfSacrificeItem(
                            new Item.Properties().stacksTo(1)
                    ));

    public static final RegistryObject<Item> KNIFE_OF_SACRIFICE =
            ITEMS.register("knife_of_sacrifice",
                    () -> new com.tyami.forlaism.item.KnifeOfSacrificeItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));

    public static final RegistryObject<Item> INOCHI_NO_KAKERA =
            ITEMS.register("inochi_no_kakera",
                    () -> new com.tyami.forlaism.item.InochiNoKakeraItem(
                            new Item.Properties()
                    ));


// ===== 愚者・憎悪・大罪の石シリーズ =====

public static final RegistryObject<Item> STONE_OF_FOOL =
        ITEMS.register("stone_of_fool",
                () -> new Item(new Item.Properties()));

public static final RegistryObject<Item> STONE_OF_HATRED =
        ITEMS.register("stone_of_hatred",
                () -> new Item(new Item.Properties()));

public static final RegistryObject<Item> STONE_OF_SIN =
        ITEMS.register("stone_of_sin",
                () -> new Item(new Item.Properties().fireResistant()));


public static final RegistryObject<Item> MINION_HALO =
        ITEMS.register("minion_halo",
                () -> new com.tyami.forlaism.item.MinionHaloItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> PARADOX =
        ITEMS.register("paradox",
                () -> new com.tyami.forlaism.item.ParadoxItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> TOKINO_STAFF_TIER4 =
        ITEMS.register("tokino_staff_tier4",
                () -> new com.tyami.forlaism.item.TokinoStaffTier4Item(
                        new Item.Properties().stacksTo(1)
                ));

// ===== メタアダマンタイン =====

public static final RegistryObject<Item> META_ADAMANTINE =
        ITEMS.register("meta_adamantine",
                () -> new com.tyami.forlaism.item.MetaAdamantineItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_SWORD =
        ITEMS.register("meta_adamantine_sword",
                () -> new net.minecraft.world.item.SwordItem(
                        com.tyami.forlaism.item.MetaAdamantineTier.INSTANCE,
                        254,   // 攻撃力 255 (ベース1 + 254)
                        254F, // 攻撃速度 3.0
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_AXE =
        ITEMS.register("meta_adamantine_axe",
                () -> new net.minecraft.world.item.AxeItem(
                        com.tyami.forlaism.item.MetaAdamantineTier.INSTANCE,
                        253.0F,
                        254F,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_PICKAXE =
        ITEMS.register("meta_adamantine_pickaxe",
                () -> new net.minecraft.world.item.PickaxeItem(
                        com.tyami.forlaism.item.MetaAdamantineTier.INSTANCE,
                        254,
                        254F,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_SHOVEL =
        ITEMS.register("meta_adamantine_shovel",
                () -> new net.minecraft.world.item.ShovelItem(
                        com.tyami.forlaism.item.MetaAdamantineTier.INSTANCE,
                        254.5F,
                        254F,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_HOE =
        ITEMS.register("meta_adamantine_hoe",
                () -> new net.minecraft.world.item.HoeItem(
                        com.tyami.forlaism.item.MetaAdamantineTier.INSTANCE,
                        254,
                        254F,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_HELMET =
        ITEMS.register("meta_adamantine_helmet",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.MetaAdamantineArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.HELMET,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_CHESTPLATE =
        ITEMS.register("meta_adamantine_chestplate",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.MetaAdamantineArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_LEGGINGS =
        ITEMS.register("meta_adamantine_leggings",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.MetaAdamantineArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> META_ADAMANTINE_BOOTS =
        ITEMS.register("meta_adamantine_boots",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.MetaAdamantineArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.BOOTS,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> CACACA =
        ITEMS.register(
                "cacacaccacacacacacaccacacacacaaoooooooooooo",
                () -> new com.tyami.forlaism.item.CacacaItem(
                        new Item.Properties()
                )
        );
public static final RegistryObject<Item> DIARY =
        ITEMS.register("diary",
                () -> new com.tyami.forlaism.item.DiaryItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> MINERAL_RESEARCHER_DIARY =
        ITEMS.register("mineral_researcher_diary",
                () -> new com.tyami.forlaism.item.MineralResearcherDiaryItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> MINERAL_RESEARCHER_DIARY_2 =
        ITEMS.register("mineral_researcher_diary_2",
                () -> new com.tyami.forlaism.item.MineralResearcherDiary2Item(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> SAKURA_DIARY =
        ITEMS.register("sakura_diary",
                () -> new com.tyami.forlaism.item.SakuraDiaryItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> SAKURA_DIARY_RESTORED =
        ITEMS.register("sakura_diary_restored",
                () -> new com.tyami.forlaism.item.SakuraDiaryRestoredItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== 双刀 ムラツクモ =====
public static final RegistryObject<Item> MURATSUKUMO =
        ITEMS.register("muratsukumo",
                () -> new com.tyami.forlaism.item.MuratsukumoItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
    public static final RegistryObject<Item> WARP_SENDER =
            ITEMS.register("warp_sender",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.WARP_SENDER.get(),
                            new Item.Properties()
                    ));
    // ===== 核シリーズ =====

    public static final RegistryObject<Item> CRITICAL_CORE =
            ITEMS.register("critical_core",
                    () -> new com.tyami.forlaism.item.CriticalCoreItem(
                            new Item.Properties()
                    ));

    public static final RegistryObject<Item> NUCLEUS =
            ITEMS.register("nucleus",
                    () -> new com.tyami.forlaism.item.NucleusItem(
                            new Item.Properties()
                    ));

    public static final RegistryObject<Item> RINNEDIUM_INGOT =
            ITEMS.register("rinnedium_ingot",
                    () -> new com.tyami.forlaism.item.RinnediumIngotItem(
                            new Item.Properties()
                    ));
public static final RegistryObject<Item> PLANAZITE_AXE =
        ITEMS.register("planaite_axe",
                () -> new com.tyami.forlaism.entity.PlanaiteAxeItem(
                        new net.minecraft.world.item.Item.Properties()
                ));
public static final RegistryObject<Item> SILK_BOW =
        ITEMS.register("silk_bow",
                () -> new com.tyami.forlaism.entity.SilkBowItem(
                        new net.minecraft.world.item.Item.Properties()
                ));
public static final RegistryObject<Item> CONS_STEEL =
        ITEMS.register("cons_steel",
                () -> new com.tyami.forlaism.item.ConsSteelItem(
                        new Item.Properties()
                ));
// ===== コンスチール装備 =====

public static final RegistryObject<Item> CONS_STEEL_SWORD =
        ITEMS.register("cons_steel_sword",
                () -> new net.minecraft.world.item.SwordItem(
                        com.tyami.forlaism.item.ConsSteelTier.INSTANCE,
                        3,      // 攻撃力（ダイヤ剣と同じ）
                        -2.4F,  // 攻撃速度
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_AXE =
        ITEMS.register("cons_steel_axe",
                () -> new net.minecraft.world.item.AxeItem(
                        com.tyami.forlaism.item.ConsSteelTier.INSTANCE,
                        6.0F,
                        -3.1F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_PICKAXE =
        ITEMS.register("cons_steel_pickaxe",
                () -> new net.minecraft.world.item.PickaxeItem(
                        com.tyami.forlaism.item.ConsSteelTier.INSTANCE,
                        1,
                        -2.8F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_SHOVEL =
        ITEMS.register("cons_steel_shovel",
                () -> new net.minecraft.world.item.ShovelItem(
                        com.tyami.forlaism.item.ConsSteelTier.INSTANCE,
                        1.5F,
                        -3.0F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_HOE =
        ITEMS.register("cons_steel_hoe",
                () -> new net.minecraft.world.item.HoeItem(
                        com.tyami.forlaism.item.ConsSteelTier.INSTANCE,
                        -3,
                        0.0F,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_HELMET =
        ITEMS.register("cons_steel_helmet",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.ConsSteelArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.HELMET,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_CHESTPLATE =
        ITEMS.register("cons_steel_chestplate",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.ConsSteelArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_LEGGINGS =
        ITEMS.register("cons_steel_leggings",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.ConsSteelArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
                        new Item.Properties()
                ));

public static final RegistryObject<Item> CONS_STEEL_BOOTS =
        ITEMS.register("cons_steel_boots",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.ConsSteelArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.BOOTS,
                        new Item.Properties()
                ));
// ===== ジャガイモ加工シリーズ =====

public static final RegistryObject<Item> POTATO_PROCESS =
        ITEMS.register("potato_process",
                () -> new com.tyami.forlaism.item.PotatoProcessItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> KONNYAKU =
        ITEMS.register("konnyaku",
                () -> new com.tyami.forlaism.item.KonnyakuItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> KONNYAKU_DAITE =
        ITEMS.register("konnyaku_daite",
                () -> new com.tyami.forlaism.item.KonnyakuDaiteItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> CHERENKOV_KONNYAKU_DAITE =
        ITEMS.register("cherenkov_konnyaku_daite",
                () -> new com.tyami.forlaism.item.CherenkovKonnyakuDaiteItem(
                        new Item.Properties().fireResistant()
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_1 =
        ITEMS.register("explorer_diary_1",
                () -> new com.tyami.forlaism.item.ExplorerDiary1Item(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_2 =
        ITEMS.register("explorer_diary_2",
                () -> new com.tyami.forlaism.item.ExplorerDiary2Item(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_3 =
        ITEMS.register("explorer_diary_3",
                () -> new com.tyami.forlaism.item.ExplorerDiary3Item(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_4 =
        ITEMS.register("explorer_diary_4",
                () -> new com.tyami.forlaism.item.ExplorerDiary4Item(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_5 =
        ITEMS.register("explorer_diary_5",
                () -> new com.tyami.forlaism.item.ExplorerDiary5Item(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> EXPLORER_DIARY_7 =
        ITEMS.register("explorer_diary_7",
                () -> new com.tyami.forlaism.item.ExplorerDiary7Item(
                        new Item.Properties().stacksTo(1)
                ));
// ===== チェレンコフ・メタアダマンエディウム・レールガン・ブレード =====
public static final RegistryObject<Item> CHERENKOV_META_ADAMANEDIUM_RAILGUN_BLADE =
        ITEMS.register("cherenkov_meta_adamanedium_railgun_blade",
                () -> new com.tyami.forlaism.item.CherenkovMetaAdamanediumRailgunBladeItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
public static final RegistryObject<Item> DASH_RING =
        ITEMS.register("dash_ring",
                () -> new com.tyami.forlaism.item.DashRingItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> JUMP_RING =
        ITEMS.register("jump_ring",
                () -> new com.tyami.forlaism.item.JumpRingItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> ROCKET_RING =
        ITEMS.register("rocket_ring",
                () -> new com.tyami.forlaism.item.RocketRingItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> RING_OF_RINGS =
        ITEMS.register("ring_of_rings",
                () -> new com.tyami.forlaism.item.RingOfRingsItem(
                        new Item.Properties().stacksTo(16)
                ));
public static final RegistryObject<Item> FIRE_RING =
        ITEMS.register("fire_ring",
                () -> new com.tyami.forlaism.item.FireRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> BLAZE_RING =
        ITEMS.register("blaze_ring",
                () -> new com.tyami.forlaism.item.BlazeRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> HOOK_RING =
        ITEMS.register("hook_ring",
                () -> new com.tyami.forlaism.item.HookRingItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> FLAME_RING =
        ITEMS.register("flame_ring",
                () -> new com.tyami.forlaism.item.FlameRingItem(
                        new Item.Properties().stacksTo(1)
                ));
public static final RegistryObject<Item> WATER_RING =
        ITEMS.register("water_ring",
                () -> new com.tyami.forlaism.item.WaterRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> AQUA_RING =
        ITEMS.register("aqua_ring",
                () -> new com.tyami.forlaism.item.AquaRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> MARINE_RING =
        ITEMS.register("marine_ring",
                () -> new com.tyami.forlaism.item.MarineRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== null =====
public static final RegistryObject<Item> NULL =
        ITEMS.register("null",
                () -> new com.tyami.forlaism.item.NullItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== 魔法使いの帽子 =====
public static final RegistryObject<Item> MAHOUTSUKAI_NO_BOUSHI =
        ITEMS.register("mahoutukainobousi",
                () -> new com.tyami.forlaism.item.MahouTsukaiNoBoushiItem(
                        new Item.Properties()
                ));
// ===== Tier 7 隠しアイテム =====
public static final RegistryObject<Item> POSSIBILITY =
        ITEMS.register("possibility",
                () -> new com.tyami.forlaism.item.PossibilityItem(
                        new Item.Properties()
                ));
// ===== Tier 7 隠しアイテム =====
public static final RegistryObject<Item> CHALLENGE =
        ITEMS.register("challenge",
                () -> new com.tyami.forlaism.item.ChallengeItem(
                        new Item.Properties()
                ));

// ===== グラップルリング =====
public static final RegistryObject<Item> GRAPPLE_RING =
        ITEMS.register("grapple_ring",
                () -> new com.tyami.forlaism.item.GrappleRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== ライトリング =====
public static final RegistryObject<Item> LIGHT_RING =
        ITEMS.register("light_ring",
                () -> new com.tyami.forlaism.item.LightRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== フェザーリング =====
public static final RegistryObject<Item> FEATHER_RING =
        ITEMS.register("feather_ring",
                () -> new com.tyami.forlaism.item.FeatherRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== アイスリング =====
public static final RegistryObject<Item> ICE_RING =
        ITEMS.register("ice_ring",
                () -> new com.tyami.forlaism.item.IceRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== バンパイアリング =====
public static final RegistryObject<Item> VAMPIRE_RING =
        ITEMS.register("vampire_ring",
                () -> new com.tyami.forlaism.item.VampireRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== トレジャーリング =====
public static final RegistryObject<Item> TREASURE_RING =
        ITEMS.register("treasure_ring",
                () -> new com.tyami.forlaism.item.TreasureRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== 天体リング（ムーン・サン・トワイライト） =====
public static final RegistryObject<Item> MOON_RING =
        ITEMS.register("moon_ring",
                () -> new com.tyami.forlaism.item.MoonRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> SUN_RING =
        ITEMS.register("sun_ring",
                () -> new com.tyami.forlaism.item.SunRingItem(
                        new Item.Properties().stacksTo(1)
                ));

public static final RegistryObject<Item> TWILIGHT_RING =
        ITEMS.register("twilight_ring",
                () -> new com.tyami.forlaism.item.TwilightRingItem(
                        new Item.Properties().stacksTo(1)
                ));
// ===== Tier 7: 極書聖典 GMB =====
public static final RegistryObject<Item> GAMING_MASTER_BLADE =
        ITEMS.register("gaming_master_blade",
                () -> new com.tyami.forlaism.item.GamingMasterBladeItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> THE_BLADE_OF_PLAYER =
        ITEMS.register("the_blade_of_player",
                () -> new com.tyami.forlaism.item.TheBladeOfPlayerItem(
                        new Item.Properties()
                ));
// ===== infinity of blade =====
public static final RegistryObject<Item> BLADE_OF_INFINITY =
        ITEMS.register("blade_of_infinity",
                () -> new com.tyami.forlaism.item.BladeOfInfinityItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> END_WARDEN_SUMMONER =
        ITEMS.register("end_warden_summoner",
                () -> new com.tyami.forlaism.item.EndWardenSummonerItem(
                        new Item.Properties()
                ));
    public static final RegistryObject<Item> END_WARDEN_SUMMONER_REVERSE =
            ITEMS.register("end_warden_summoner_reverse",
                    () -> new com.tyami.forlaism.item.EndWardenSummonerReverseItem(
                            new Item.Properties()
                    ));
    public static final RegistryObject<Item> DEATH_METAL =
            ITEMS.register("death_metal",
                    () -> new com.tyami.forlaism.item.DeathMetalItem(
                            new Item.Properties()
                    ));
// ===== デスメタル装備群 =====

public static final RegistryObject<Item> DEATH_METAL_SWORD =
        ITEMS.register("death_metal_sword",
                () -> new com.tyami.forlaism.item.DeathMetalSwordItem());

public static final RegistryObject<Item> DEATH_METAL_AXE =
        ITEMS.register("death_metal_axe",
                () -> new com.tyami.forlaism.item.DeathMetalTools.Axe());

public static final RegistryObject<Item> DEATH_METAL_PICKAXE =
        ITEMS.register("death_metal_pickaxe",
                () -> new com.tyami.forlaism.item.DeathMetalTools.Pickaxe());

public static final RegistryObject<Item> DEATH_METAL_SHOVEL =
        ITEMS.register("death_metal_shovel",
                () -> new com.tyami.forlaism.item.DeathMetalTools.Shovel());

public static final RegistryObject<Item> DEATH_METAL_HOE =
        ITEMS.register("death_metal_hoe",
                () -> new com.tyami.forlaism.item.DeathMetalTools.Hoe());

public static final RegistryObject<Item> DEATH_METAL_HELMET =
        ITEMS.register("death_metal_helmet",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.DeathMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.HELMET,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> DEATH_METAL_CHESTPLATE =
        ITEMS.register("death_metal_chestplate",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.DeathMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> DEATH_METAL_LEGGINGS =
        ITEMS.register("death_metal_leggings",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.DeathMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> DEATH_METAL_BOOTS =
        ITEMS.register("death_metal_boots",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.DeathMetalArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.BOOTS,
                        new Item.Properties().fireResistant()
                ));
// ===== ディザスター =====
public static final RegistryObject<Item> DISASTER =
        ITEMS.register("disaster",
                () -> new com.tyami.forlaism.item.DisasterItem(
                        new Item.Properties()
                ));
// ===== エネルギーダガー =====
public static final RegistryObject<Item> ENERGY_DAGGER =
        ITEMS.register("energy_dagger",
                () -> new com.tyami.forlaism.item.EnergyDaggerItem(
                        new Item.Properties()
                ));
public static final RegistryObject<Item> PRISM_LIGHT =
        ITEMS.register("prism_light",
                () -> new com.tyami.forlaism.item.PrismLightItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
public static final RegistryObject<Item> FRASLATIA =
        ITEMS.register("fraslatia",
                () -> new com.tyami.forlaism.item.FraslatiaItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
public static final RegistryObject<Item> ICE_CRYSTAL =
        ITEMS.register("ice_crystal",
                () -> new com.tyami.forlaism.item.IceCrystalItem(
                        new Item.Properties().fireResistant()
                ));
    // ===== 拳 =====
    public static final RegistryObject<Item> FIST =
            ITEMS.register("fist",
                    () -> new com.tyami.forlaism.item.FistItem(
                            new Item.Properties()
                    ));
    // ===== ノクスルクス =====
    public static final RegistryObject<Item> NOXLUX =
            ITEMS.register("noxlux",
                    () -> new com.tyami.forlaism.item.NoxLuxItem(
                            new Item.Properties()
                    ));
    public static final RegistryObject<Item> HIDDEN_DIARY =
            ITEMS.register("hidden_diary",
                    () -> new com.tyami.forlaism.item.HiddenDiaryItem(
                            new Item.Properties().stacksTo(1)
                    ));
    public static final RegistryObject<Item> SAKURANIUM =
            ITEMS.register("sakuranium",
                    () -> new com.tyami.forlaism.item.SakuraniumItem(
                            new Item.Properties()
                    ));
    public static final RegistryObject<Item> SENPAI_FIRE_AXE =
            ITEMS.register("senpai_fire_axe",
                    () -> new com.tyami.forlaism.item.SenpaiFireAxeItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
    public static final RegistryObject<Item> SKR360_INF =
            ITEMS.register("skr360_inf",
                    () -> new com.tyami.forlaism.item.SKR360InfItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
    // ===== ころねこ =====
    public static final RegistryObject<Item> KORONEKO =
            ITEMS.register("koroneko",
                    () -> new Item(new Item.Properties()
                            .food(new net.minecraft.world.food.FoodProperties.Builder()
                                    .nutrition(8)
                                    .saturationMod(4.0F)
                                    .alwaysEat()
                                    .build()
                            )
                    ));;

    // ===== 時を忘れた剣（アンビシレーバー） =====
    public static final RegistryObject<Item> ANBICRLEBER =
            ITEMS.register("anbicrleber",
                    () -> new com.tyami.forlaism.item.AnbicrleberItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
    // ===== ハニワノヤリ =====
    public static final RegistryObject<Item> HANIWA_NO_YARI =
            ITEMS.register("haniwa_no_yari",
                    () -> new com.tyami.forlaism.item.HaniwaNoYariItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
    // ===== 投げナイフ =====
    public static final RegistryObject<Item> IINEKORE_KNIFE =
            ITEMS.register("iinekore_knife",
                    () -> new com.tyami.forlaism.item.IinekoreKnifeItem(
                            new Item.Properties()
                    ));
// ===== SAKURAぁぁぁぁぁ =====
public static final RegistryObject<Item> SAKURALALALALALALA =
        ITEMS.register("sakuralalalalalala",
                () -> new com.tyami.forlaism.item.SakuralalalalalalaItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== ドゥラムクロック =====
public static final RegistryObject<Item> DULAM_CLOCK =
        ITEMS.register("dulam_clock",
                () -> new com.tyami.forlaism.item.DulamClockItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== 夢幻 =====
public static final RegistryObject<Item> DREAM =
        ITEMS.register("dream",
                () -> new com.tyami.forlaism.item.DreamItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== 無限 =====
public static final RegistryObject<Item> INFINITY =
        ITEMS.register("infinity",
                () -> new com.tyami.forlaism.item.InfinityItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== 微睡 =====
public static final RegistryObject<Item> MADOROMI =
        ITEMS.register("madoromi",
                () -> new com.tyami.forlaism.item.MadoromiItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
// ===== 想像 =====
public static final RegistryObject<Item> IMAGINATION =
        ITEMS.register("imagination",
                () -> new com.tyami.forlaism.item.ImaginationItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));
    public static final RegistryObject<Item> FORLAISM_GLASS =
            ITEMS.register("forlaism_glass",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.FORLAISM_GLASS.get(),
                            new Item.Properties()));

    public static final RegistryObject<Item> INFINITE_WATER_TANK =
            ITEMS.register("infinite_water_tank",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.INFINITE_WATER_TANK.get(),
                            new Item.Properties()));
    public static final RegistryObject<Item> FIREPROOF_FORLAISM_GLASS =
            ITEMS.register("fireproof_forlaism_glass",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.FIREPROOF_FORLAISM_GLASS.get(),
                            new Item.Properties()));

    public static final RegistryObject<Item> INFINITE_LAVA_TANK =
            ITEMS.register("infinite_lava_tank",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.INFINITE_LAVA_TANK.get(),
                            new Item.Properties()));

    public static final RegistryObject<Item> INFINITE_COBBLESTONE_TANK =
            ITEMS.register("infinite_cobblestone_tank",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.INFINITE_COBBLESTONE_TANK.get(),
                            new Item.Properties()));

    public static final RegistryObject<Item> INFINITE_SOIL =
            ITEMS.register("infinite_soil",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.INFINITE_SOIL.get(),
                            new Item.Properties()));

    public static final RegistryObject<Item> CHRONOS_DAGGER =
            ITEMS.register("chronos_dagger",
                    () -> new com.tyami.forlaism.item.ChronosDaggerItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));

    // =========================================================
    // Fakedream: Fstone (BlockItem)
    // =========================================================
    public static final RegistryObject<Item> FSTONE =
            ITEMS.register("fstone",
                    () -> new net.minecraft.world.item.BlockItem(
                            Blocks.FSTONE.get(),
                            new Item.Properties()
                    ));

    // =========================================================
    // ヤツハニサク
    // =========================================================
    public static final RegistryObject<Item> YATSUHANISAKU =
            ITEMS.register("yatsuhanisaku",
                    () -> new com.tyami.forlaism.item.YatsuhanisakuItem(
                            new Item.Properties().durability(1)  // ← stacksTo(1) を削除
                    ));

    // =========================================================
    // ヒヒイロカネ
    public static final RegistryObject<Item> HIHIIROKANE =
            ITEMS.register("hihiirokane",
                    () -> new com.tyami.forlaism.item.HihiirokaneItem(
                            new Item.Properties().fireResistant()
                    ));
                    
    public static final RegistryObject<Item> HIHIIROKANE_ORE =
            ITEMS.register("hihiirokane_ore",
                    () -> new net.minecraft.world.item.BlockItem(
                            com.tyami.forlaism.registry.Blocks.HIHIIROKANE_ORE.get(),
                            new Item.Properties()
                    ));

// ===== 壁シリーズ =====
public static final RegistryObject<Item> DIMENSIONAL_BREAKER =
        ITEMS.register("dimensional_breaker",
                () -> new com.tyami.forlaism.item.DimensionalBreakerItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

public static final RegistryObject<Item> DIMENSION_SHARD =
        ITEMS.register("dimension_shard",
                () -> new com.tyami.forlaism.item.DimensionShardItem(
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> AWAKENING_POTION =
        ITEMS.register("awakening_potion",
                () -> new com.tyami.forlaism.item.AwakeningPotionItem(
                        new Item.Properties().stacksTo(1)
                ));

// ===== 決意 =====
public static final RegistryObject<Item> DETERMINATION =
        ITEMS.register("determination",
                () -> new com.tyami.forlaism.item.DeterminationItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

// ===== 自由 =====
public static final RegistryObject<Item> FREEDOM =
        ITEMS.register("freedom",
                () -> new com.tyami.forlaism.item.FreedomItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

// ===== マスターピースクロック =====
public static final RegistryObject<Item> MASTERPIECE_CLOCK =
        ITEMS.register("masterpiece_clock",
                () -> new com.tyami.forlaism.item.MasterpieceClockItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

// ===== ウツワ =====
public static final RegistryObject<Item> UTSUWA =
        ITEMS.register("utsuwa",
                () -> new Item(new Item.Properties().stacksTo(1)));

    // =========================================================
    // 儀式祭壇
    // =========================================================
    public static final RegistryObject<Item> RITUAL_ALTAR =
            ITEMS.register("ritual_altar",
                    () -> new com.tyami.forlaism.item.AltarBlockItem(
                            com.tyami.forlaism.registry.Blocks.RITUAL_ALTAR.get(),
                            new Item.Properties()
                    ));

    // =========================================================
    // 回る冷凍時計
    // =========================================================
    public static final RegistryObject<Item> FREEZER_CLOCK =
            ITEMS.register("freezer_clock",
                    () -> new com.tyami.forlaism.item.FreezerClockItem(
                            new Item.Properties()
                    ));

    // =========================================================
    // ジルスレイト
    // =========================================================
    public static final RegistryObject<Item> JILLSTLAIRLEAT =
            ITEMS.register("jillstlairleat",
                    () -> new com.tyami.forlaism.item.JillstlairleatItem(
                            new Item.Properties()
                    ));

    public static final RegistryObject<Item> BROKEN_JILLSTLAIRLEAT =
            ITEMS.register("broken_jillstlairleat",
                    () -> new com.tyami.forlaism.item.BrokenJillstlairleatItem(
                            new Item.Properties()
                    ));

    // =========================================================
    // インサジネーター
    // =========================================================
    public static final RegistryObject<Item> INSATHENELRTER =
            ITEMS.register("insathenelrter",
                    () -> new com.tyami.forlaism.item.InsathenelrterItem(
                            new Item.Properties()
                    ));

    // =========================================================
    // アウトサジネーター
    // =========================================================
    public static final RegistryObject<Item> OUTSATHENELRTER =
            ITEMS.register("outsathenelrter",
                    () -> new com.tyami.forlaism.item.OutsathenelrterItem(
                            new Item.Properties()
                    ));
    // =========================================================
    // ラプラスサジネーター
    // =========================================================
    public static final RegistryObject<Item> RAPRUSLSATHENELRTER =
            ITEMS.register("rapruslsathenelrter",
                    () -> new com.tyami.forlaism.item.RapruslsathenelrterItem(
                            new Item.Properties()
                    ));
    // =========================================================
    // アストラサジネーター
    // =========================================================
    public static final RegistryObject<Item> ASTRLA_SATHENELRTER =
            ITEMS.register("astrlasathenelrter",
                    () -> new com.tyami.forlaism.item.AstrlaSathenelrterItem(
                            new Item.Properties()
                    ));
    // =========================================================
    // 木の矢
    // =========================================================
    public static final RegistryObject<Item> WOOD_ARROW =
            ITEMS.register("wood_arrow",
                    () -> new com.tyami.forlaism.item.WoodArrowItem(
                            new Item.Properties()
                    ));
    // =========================================================
    // 木の矢の束
    // =========================================================
    public static final RegistryObject<Item> WOOD_ARROW_BUNDLE =
            ITEMS.register("wood_arrow_bundle",
                    () -> new com.tyami.forlaism.item.WoodArrowBundleItem(
                            new Item.Properties()
                    ));

    // =========================================================
    // 火の矢
    // =========================================================
    public static final RegistryObject<Item> FIRE_ARROW =
            ITEMS.register("fire_arrow",
                    () -> new com.tyami.forlaism.item.FireArrowItem(
                            new Item.Properties()
                    ));


    public static final RegistryObject<Item> SILVER_FOIL_ROLL =
            ITEMS.register("silver_foil_roll",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> PURE_GOLD_THREAD =
            ITEMS.register("pure_gold_thread",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> LIGHT_ALUMINUM_PLATE =
            ITEMS.register("light_aluminum_plate",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> METAL_SCRAP =
            ITEMS.register("metal_scrap",
                    () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> MECHANICAL_DETERMINATION =
            ITEMS.register("mechanical_determination",
                    () -> new Item(new Item.Properties().fireResistant()));


    // =========================================================
    // 機械仕掛けのウツワ
    // =========================================================
    public static final RegistryObject<Item> MECHANICAL_VESSEL =
            ITEMS.register("mechanical_vessel",
                    () -> new com.tyami.forlaism.item.MechanicalVesselItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
    // =========================================================
    // ノクスルクスヴェルク
    // =========================================================
    public static final RegistryObject<Item> NOXLUXUHRWERK =
            ITEMS.register("noxluxuhrwerk",
                    () -> new com.tyami.forlaism.item.NoxLuxUhrwerkItem(
                            new Item.Properties().stacksTo(1).fireResistant()
                    ));
                    
public static final RegistryObject<Item> GRIMOIRE =
            ITEMS.register("grimoire",
                    () -> new com.tyami.forlaism.item.GrimoireItem(
                            new Item.Properties().stacksTo(1)
                    ));

public static final RegistryObject<Item> BLOOD_MOON =
        ITEMS.register("blood_moon",
                () -> new BloodMoonItem(new Item.Properties()));

public static final RegistryObject<Item> CHICKEN_CANNON =
        ITEMS.register("chicken_cannon",
                () -> new ChickenCannonItem(new Item.Properties()));

    // =========================================================
    // 500倍圧縮土（アイテム）
    // =========================================================

    public static final RegistryObject<Item> COMPRESSED_DIRT =
            ITEMS.register(
                    "compressed_dirt",
                    () -> new com.tyami.forlaism.item.CompressedDirtItem(
                            com.tyami.forlaism.registry.Blocks.COMPRESSED_DIRT.get(),
                            new Item.Properties()
                    )
            );

    // =========================================================
    // ハニワイニウムシリーズ
    // =========================================================

    public static final RegistryObject<Item> HANIWAINIUM_INGOT =
            ITEMS.register("haniwainium_ingot",
                    () -> new Item(new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_SWORD =
            ITEMS.register("haniwainium_sword",
                    () -> new com.tyami.forlaism.item.HaniwainiumSwordItem(
                            new Item.Properties()));

    public static final RegistryObject<Item> HANIWAINIUM_PICKAXE =
            ITEMS.register("haniwainium_pickaxe",
                    () -> new PickaxeItem(HaniwainiumTier.INSTANCE, 1, -2.8F,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_AXE =
            ITEMS.register("haniwainium_axe",
                    () -> new AxeItem(HaniwainiumTier.INSTANCE, 5.0F, -3.0F,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_SHOVEL =
            ITEMS.register("haniwainium_shovel",
                    () -> new ShovelItem(HaniwainiumTier.INSTANCE, 1.5F, -3.0F,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_HOE =
            ITEMS.register("haniwainium_hoe",
                    () -> new HoeItem(HaniwainiumTier.INSTANCE, -4, 0.0F,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_HELMET =
            ITEMS.register("haniwainium_helmet",
                    () -> new ArmorItem(HaniwainiumArmorMaterial.INSTANCE,
                            ArmorItem.Type.HELMET,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_CHESTPLATE =
            ITEMS.register("haniwainium_chestplate",
                    () -> new ArmorItem(HaniwainiumArmorMaterial.INSTANCE,
                            ArmorItem.Type.CHESTPLATE,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_LEGGINGS =
            ITEMS.register("haniwainium_leggings",
                    () -> new ArmorItem(HaniwainiumArmorMaterial.INSTANCE,
                            ArmorItem.Type.LEGGINGS,
                            new Item.Properties().fireResistant()));

    public static final RegistryObject<Item> HANIWAINIUM_BOOTS =
            ITEMS.register("haniwainium_boots",
                    () -> new ArmorItem(HaniwainiumArmorMaterial.INSTANCE,
                            ArmorItem.Type.BOOTS,
                            new Item.Properties().fireResistant()));

// =========================================================
// サクラギニウムシリーズ
// =========================================================

public static final RegistryObject<Item> SAKURAGINIUM_INGOT =
        ITEMS.register("sakuraginium_ingot",
                () -> new com.tyami.forlaism.item.SakuraginiumIngotItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> SAKURAGINIUM_SWORD =
        ITEMS.register("sakuraginium_sword",
                () -> new com.tyami.forlaism.item.SakuraginiumSwordItem(
                        new Item.Properties()
                ));

public static final RegistryObject<Item> SAKURAGINIUM_PICKAXE =
        ITEMS.register("sakuraginium_pickaxe",
                () -> new com.tyami.forlaism.item.SakuraginiumTools.Pickaxe());

public static final RegistryObject<Item> SAKURAGINIUM_AXE =
        ITEMS.register("sakuraginium_axe",
                () -> new com.tyami.forlaism.item.SakuraginiumTools.Axe());

public static final RegistryObject<Item> SAKURAGINIUM_SHOVEL =
        ITEMS.register("sakuraginium_shovel",
                () -> new com.tyami.forlaism.item.SakuraginiumTools.Shovel());

public static final RegistryObject<Item> SAKURAGINIUM_HOE =
        ITEMS.register("sakuraginium_hoe",
                () -> new com.tyami.forlaism.item.SakuraginiumTools.Hoe());

public static final RegistryObject<Item> SAKURAGINIUM_HELMET =
        ITEMS.register("sakuraginium_helmet",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.SakuraginiumArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.HELMET,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> SAKURAGINIUM_CHESTPLATE =
        ITEMS.register("sakuraginium_chestplate",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.SakuraginiumArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> SAKURAGINIUM_LEGGINGS =
        ITEMS.register("sakuraginium_leggings",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.SakuraginiumArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> SAKURAGINIUM_BOOTS =
        ITEMS.register("sakuraginium_boots",
                () -> new net.minecraft.world.item.ArmorItem(
                        com.tyami.forlaism.item.SakuraginiumArmorMaterial.INSTANCE,
                        net.minecraft.world.item.ArmorItem.Type.BOOTS,
                        new Item.Properties().fireResistant()
                ));

public static final RegistryObject<Item> BASIC_PARTS =
        ITEMS.register("basic_parts",
                () -> new Item(new Item.Properties()));

public static final RegistryObject<Item> ROCKET_SHOTGUN =
        ITEMS.register("rocket_shotgun",
                () -> new RocketShotgunItem(new Item.Properties()));

public static final RegistryObject<Item> ROCKET_RIFLE =
        ITEMS.register("rocket_rifle",
                () -> new RocketRifleItem(new Item.Properties()));


public static final RegistryObject<Item> CHAIN_SAW =
        ITEMS.register("chain_saw",
                () -> new com.tyami.forlaism.item.ChainSawItem(
                        new Item.Properties()
                                .durability(1024)));

public static final RegistryObject<Item> TWILIGHT_PURPLE_DAGGER =
        ITEMS.register("twilight_purple_dagger",
                () -> new com.tyami.forlaism.item.TwilightPurpleDaggerItem(new Item.Properties()));

public static final RegistryObject<Item> REINCARNATING_YELLOW_DAGGER =
        ITEMS.register("reincarnating_yellow_dagger",
                () -> new com.tyami.forlaism.item.ReincarnatingYellowDaggerItem(new Item.Properties()));

public static final RegistryObject<Item> TWILIGHT_REVOLVING_MOONLIT_DAGGER =
        ITEMS.register("twilight_revolving_moonlit_dagger",
                () -> new com.tyami.forlaism.item.TwilightRevolvingMoonlitDaggerItem(new Item.Properties()));

                public static final RegistryObject<Item> TWILIGHT_DIARY =
        ITEMS.register("twilight_diary",
                () -> new com.tyami.forlaism.item.TwilightDiaryItem(
                        new Item.Properties().stacksTo(1)
                ));

// 工業機械 共通アップグレードモジュール（全工業機械のアップグレードスロット共通、最大3枠）
/** アップグレード基板: 各アップグレードモジュールのベース素材。 */
public static final RegistryObject<Item> UPGRADE_BOARD =
        ITEMS.register("upgrade_board", () -> new Item(new Item.Properties()));

/** 速度強化モジュール: 処理時間短縮（消費FE増）。 */
public static final RegistryObject<Item> SPEED_UPGRADE =
        ITEMS.register("speed_upgrade", () -> new com.tyami.forlaism.item.UpgradeModuleItem(
                new Item.Properties().stacksTo(8), "tooltip.forlaism.speed_upgrade"));

/** 効率強化モジュール: 消費FE減。 */
public static final RegistryObject<Item> EFFICIENCY_UPGRADE =
        ITEMS.register("efficiency_upgrade", () -> new com.tyami.forlaism.item.UpgradeModuleItem(
                new Item.Properties().stacksTo(8), "tooltip.forlaism.efficiency_upgrade"));

/** 搬出自動化モジュール: 隣接チェスト/機械へ自動プッシュ。 */
public static final RegistryObject<Item> EJECT_UPGRADE =
        ITEMS.register("eject_upgrade", () -> new com.tyami.forlaism.item.UpgradeModuleItem(
                new Item.Properties().stacksTo(1), "tooltip.forlaism.eject_upgrade"));

/** ランク強化モジュール: 処理速度と消費効率を同時に底上げする上位モジュール。 */
public static final RegistryObject<Item> RANK_UPGRADE =
        ITEMS.register("rank_upgrade", () -> new com.tyami.forlaism.item.UpgradeModuleItem(
                new Item.Properties().stacksTo(8), "tooltip.forlaism.rank_upgrade"));

/** 光子飛行装置: 光子を蓄積しエリトラ常時加速飛行できるチェストプレート。 */
public static final RegistryObject<Item> PHOTON_FLIGHT_DEVICE =
        ITEMS.register("photon_flight_device", () -> new com.tyami.forlaism.item.PhotonFlightDeviceItem(new Item.Properties().stacksTo(1)));

/** 微睡生成機ブロックアイテム。 */
public static final RegistryObject<Item> SLUMBER_GENERATOR =
        ITEMS.register("slumber_generator", () -> new net.minecraft.world.item.BlockItem(Blocks.SLUMBER_GENERATOR.get(), new Item.Properties()));

// ===== 呪いのゾンビの卵（ゾンビのスポーンエッグそっくり） =====
public static final RegistryObject<Item> DOOM_EGG =
        ITEMS.register("doom_egg",
                () -> new com.tyami.forlaism.item.DoomEggItem(
                        new Item.Properties().stacksTo(1).fireResistant()
                ));

}




