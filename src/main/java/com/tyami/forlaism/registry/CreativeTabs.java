package com.tyami.forlaism.registry;

import com.tyami.forlaism.Forlaism;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.tyami.forlaism.item.GarbageMetalItem;

public class CreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, Forlaism.MOD_ID);

    public static final RegistryObject<CreativeModeTab> FORLAISM_TAB =
            CREATIVE_MODE_TABS.register("forlaism_tab", () ->
                    CreativeModeTab.builder()
                            .title(Component.translatable("item_group.forlaism.forlaism_tab"))
                            .icon(() -> new ItemStack(Items.FORLAISM_CRYSTAL.get()))
                            .displayItems((parameters, output) -> {

                                output.accept(Items.FORLAISM_CRYSTAL.get());
                                output.accept(Items.FORLAISM_CRUDE_POWDER.get());
                                output.accept(Items.FORLAISM_POWDER.get());
                                output.accept(Items.FORLAISM_CULTURE_BOTTLE.get());
                                output.accept(Items.FORLAISM_CULTURE_BUCKET.get());

                                output.accept(Items.CRUSHED_IRON.get());
                                output.accept(Items.ROUGH_STEEL.get());
                                output.accept(Items.STEEL_QUESTION.get());
                                output.accept(Items.STEEL_INGOT.get());

                                output.accept(Items.REDSTONE_QUESTION.get());
                                output.accept(Items.SAGE_STONE.get());

                                output.accept(Items.FORLAISM_POLYCRYSTAL.get());
                                output.accept(Items.FORLAISM_POLYCRYSTAL_BUCKET.get());
                                output.accept(Items.FORLAISM_POLYCRYSTAL_SOLUTION_BUCKET.get());
                                output.accept(Items.FORLAISM_POLYCRYSTAL_BOTTLE.get());
                                output.accept(Items.FORLAISM_POLYCRYSTAL_SOLUTION_BOTTLE.get());

                                output.accept(Items.FO_BUCKET.get());
                                output.accept(Items.TOKINO_STAFF_TIER1.get());
                                output.accept(Items.FORLAISM_IRON_ALLOY.get());
                                output.accept(Items.GARBAGE_METAL.get());
                                output.accept(Items.FORLAISM_IRON_ALLOY_ROD.get());
                                output.accept(Items.FORLAISM_CONCENTRATED_IRON_ALLOY.get());
                                output.accept(Items.FORLAISM_CONCENTRATED_IRON_ALLOY_ROD.get());
                                output.accept(Items.FORLAISM_ORE_STAR.get());
                                output.accept(Items.TOKINO_STAFF_TIER2.get());

                                output.accept(Items.FORLAISM_ORE.get());
                                output.accept(Items.DEEPSLATE_FORLAISM_ORE.get());
                                output.accept(Items.FORLAISM_CRYSTAL_BLOCK.get());
                                output.accept(Items.STEEL_BLOCK.get());
                                output.accept(Items.FORLAISM_HIGH_CRYSTAL_BLOCK.get());
                                output.accept(Items.FORLAISM_FUSION_MACHINE.get());
                                output.accept(Items.FORLAISM_INSERTER.get());
                                output.accept(Items.FORLAISM_ALLOY_MACHINE.get());
                                output.accept(Items.FORLAISM_CONCENTRATOR.get());
                                output.accept(Items.FORLAISM_REACTOR.get());
                                output.accept(Items.GENERAL_CIRCUIT.get()); output.accept(Items.GENERAL_PHOTON_CIRCUIT.get()); output.accept(Items.PHOTON_CIRCUIT.get()); output.accept(Items.ADVANCED_PHOTON_CIRCUIT.get()); output.accept(Items.REFINED_PHOTON_CIRCUIT.get()); output.accept(Items.HIGH_DENSITY_PHOTON_CIRCUIT.get()); output.accept(Items.HEAVY_PHOTON_CIRCUIT.get());
                                output.accept(Items.KAIRO_SOTAI.get()); output.accept(Items.PHOTON_TINY_CRYSTAL.get()); output.accept(Items.PHOTON_SMALL_CRYSTAL.get()); output.accept(Items.PHOTON_CRYSTAL.get()); output.accept(Items.PHOTON_HIGH_CRYSTAL.get()); output.accept(Items.PHOTON_HIGH_PURITY_CRYSTAL.get()); output.accept(Items.PHOTON_MAXIMAL_HIGH_PURITY_CRYSTAL.get()); output.accept(Items.PHOTON_CRITICAL_CRYSTAL.get());
                                output.accept(Items.PRISM_ALLOY_INGOT.get()); output.accept(Items.AURORA_ALLOY_INGOT.get()); output.accept(Items.EMBER_ALLOY_INGOT.get()); output.accept(Items.VOID_ALLOY_INGOT.get()); output.accept(Items.STELLAR_ALLOY_INGOT.get());
                                output.accept(Items.PRISM_ALLOY_INGOT.get()); output.accept(Items.PRISM_ALLOY_SWORD.get()); output.accept(Items.PRISM_ALLOY_PICKAXE.get()); output.accept(Items.PRISM_ALLOY_AXE.get()); output.accept(Items.PRISM_ALLOY_SHOVEL.get()); output.accept(Items.PRISM_ALLOY_HOE.get()); output.accept(Items.PRISM_ALLOY_HELMET.get()); output.accept(Items.PRISM_ALLOY_CHESTPLATE.get()); output.accept(Items.PRISM_ALLOY_LEGGINGS.get()); output.accept(Items.PRISM_ALLOY_BOOTS.get());
                                output.accept(Items.AURORA_ALLOY_INGOT.get()); output.accept(Items.AURORA_ALLOY_SWORD.get()); output.accept(Items.AURORA_ALLOY_PICKAXE.get()); output.accept(Items.AURORA_ALLOY_AXE.get()); output.accept(Items.AURORA_ALLOY_SHOVEL.get()); output.accept(Items.AURORA_ALLOY_HOE.get()); output.accept(Items.AURORA_ALLOY_HELMET.get()); output.accept(Items.AURORA_ALLOY_CHESTPLATE.get()); output.accept(Items.AURORA_ALLOY_LEGGINGS.get()); output.accept(Items.AURORA_ALLOY_BOOTS.get());
                                output.accept(Items.EMBER_ALLOY_INGOT.get()); output.accept(Items.EMBER_ALLOY_SWORD.get()); output.accept(Items.EMBER_ALLOY_PICKAXE.get()); output.accept(Items.EMBER_ALLOY_AXE.get()); output.accept(Items.EMBER_ALLOY_SHOVEL.get()); output.accept(Items.EMBER_ALLOY_HOE.get()); output.accept(Items.EMBER_ALLOY_HELMET.get()); output.accept(Items.EMBER_ALLOY_CHESTPLATE.get()); output.accept(Items.EMBER_ALLOY_LEGGINGS.get()); output.accept(Items.EMBER_ALLOY_BOOTS.get());
                                output.accept(Items.VOID_ALLOY_INGOT.get()); output.accept(Items.VOID_ALLOY_SWORD.get()); output.accept(Items.VOID_ALLOY_PICKAXE.get()); output.accept(Items.VOID_ALLOY_AXE.get()); output.accept(Items.VOID_ALLOY_SHOVEL.get()); output.accept(Items.VOID_ALLOY_HOE.get()); output.accept(Items.VOID_ALLOY_HELMET.get()); output.accept(Items.VOID_ALLOY_CHESTPLATE.get()); output.accept(Items.VOID_ALLOY_LEGGINGS.get()); output.accept(Items.VOID_ALLOY_BOOTS.get());
                                output.accept(Items.STELLAR_ALLOY_INGOT.get()); output.accept(Items.STELLAR_ALLOY_SWORD.get()); output.accept(Items.STELLAR_ALLOY_PICKAXE.get()); output.accept(Items.STELLAR_ALLOY_AXE.get()); output.accept(Items.STELLAR_ALLOY_SHOVEL.get()); output.accept(Items.STELLAR_ALLOY_HOE.get()); output.accept(Items.STELLAR_ALLOY_HELMET.get()); output.accept(Items.STELLAR_ALLOY_CHESTPLATE.get()); output.accept(Items.STELLAR_ALLOY_LEGGINGS.get()); output.accept(Items.STELLAR_ALLOY_BOOTS.get());
                                output.accept(Items.PHOTON_COLLECTOR.get()); output.accept(Items.PHOTON_DECAY_CHAMBER.get()); output.accept(Items.PHOTON_BLASTER_INFUSER.get()); output.accept(Items.PHOTON_CONDENSER.get());
                                output.accept(Items.GARBAGE_METAL_SWORD.get());
                                output.accept(Items.GARBAGE_METAL_AXE.get());
                                output.accept(Items.GARBAGE_METAL_PICKAXE.get());
                                output.accept(Items.GARBAGE_METAL_SHOVEL.get());
                                output.accept(Items.GARBAGE_METAL_HOE.get());
                                output.accept(Items.GARBAGE_METAL_HELMET.get());
                                output.accept(Items.GARBAGE_METAL_CHESTPLATE.get());
                                output.accept(Items.GARBAGE_METAL_LEGGINGS.get());
                                output.accept(Items.GARBAGE_METAL_BOOTS.get());
                                output.accept(Items.SOVEREIGN_SCEPTER_SWORD.get());
                                output.accept(Items.INCOMPLETE_FORLAISM_STAR_CORE.get());
                                output.accept(Items.FORLAISM_STAR_CORE.get());
                                output.accept(Items.FORLAISM_WEATHER_CONTROLLER.get());
                                output.accept(Items.DREAM_FRAGMENT.get());
                                output.accept(Items.BATH_POWDER.get());
                                output.accept(Items.STAR_ORE_BOOK.get());
                                output.accept(Items.DREAM_BOOK.get());
                                output.accept(Items.RITUAL_BOOK_TRIAL.get());
                                output.accept(Items.RITUAL_BOOK_ADVENT.get());
                                output.accept(Items.RITUAL_BOOK_FIRMAMENT.get());
                                output.accept(Items.RITUAL_BOOK_MINION.get());
                                output.accept(Items.RITUAL_BOOK_GMB.get());
                                output.accept(Items.TOKINO_STAFF_TIER3.get());
                                output.accept(Items.MUGENKAKU.get());
                                output.accept(Items.KYOGENKAKU.get());
                                output.accept(Items.MADOROMU.get());
                                output.accept(Items.ROOTER_BUNDLE.get());
                                output.accept(Items.TRIAL_STAFF.get());
                                output.accept(Items.MADOROMU_BLOCK.get());
                                output.accept(Items.TRUE_SAGE_STONE.get());
                                output.accept(Items.NULL_SUGAR.get());
                                output.accept(Items.SWREQUIMET_BLADE.get());
                                output.accept(Items.QUANTUM_TRANSFER_DEVICE_IN.get());
                                output.accept(Items.QUANTUM_TRANSFER_DEVICE_OUT.get());
                                output.accept(Items.QUANTUM_WRENCH.get());
                                // ===== ナイフシリーズ =====
                                output.accept(Items.KNIFE.get());
                                output.accept(Items.FO_KNIFE.get());
                                output.accept(Items.ASSASSIN_KNIFE.get());
                                output.accept(Items.R_KNIFE.get());
                                output.accept(Items.SC_KNIFE.get());
                                output.accept(Items.NEGINAIFU.get());
                                output.accept(Items.BOOK_OF_SACRIFICE.get());
                                output.accept(Items.KNIFE_OF_SACRIFICE.get());
                                output.accept(Items.INOCHI_NO_KAKERA.get());
                                output.accept(Items.STONE_OF_FOOL.get());
                                output.accept(Items.STONE_OF_HATRED.get());
                                output.accept(Items.STONE_OF_SIN.get());
                                output.accept(Items.MINION_HALO.get());
                                output.accept(Items.PARADOX.get());
                                output.accept(Items.TOKINO_STAFF_TIER4.get());
                                output.accept(Items.META_ADAMANTINE.get());
                                output.accept(Items.META_ADAMANTINE_SWORD.get());
                                output.accept(Items.META_ADAMANTINE_AXE.get());
                                output.accept(Items.META_ADAMANTINE_PICKAXE.get());
                                output.accept(Items.META_ADAMANTINE_SHOVEL.get());
                                output.accept(Items.META_ADAMANTINE_HOE.get());
                                output.accept(Items.META_ADAMANTINE_HELMET.get());
                                output.accept(Items.META_ADAMANTINE_CHESTPLATE.get());
                                output.accept(Items.META_ADAMANTINE_LEGGINGS.get());
                                output.accept(Items.META_ADAMANTINE_BOOTS.get());
                                output.accept(Items.CACACA.get());
                                output.accept(Items.MURATSUKUMO.get());
                                output.accept(Items.WARP_SENDER.get());
                                output.accept(Items.CRITICAL_CORE.get());
                                output.accept(Items.NUCLEUS.get());
                                output.accept(Items.RINNEDIUM_INGOT.get());
                                output.accept(Items.CONS_STEEL.get());
                                output.accept(Items.CONS_STEEL.get());
                                output.accept(Items.CONS_STEEL_SWORD.get());
                                output.accept(Items.CONS_STEEL_AXE.get());
                                output.accept(Items.CONS_STEEL_PICKAXE.get());
                                output.accept(Items.CONS_STEEL_SHOVEL.get());
                                output.accept(Items.CONS_STEEL_HOE.get());
                                output.accept(Items.CONS_STEEL_HELMET.get());
                                output.accept(Items.CONS_STEEL_CHESTPLATE.get());
                                output.accept(Items.CONS_STEEL_LEGGINGS.get());
                                output.accept(Items.CONS_STEEL_BOOTS.get());
                                output.accept(Items.POTATO_PROCESS.get());
                                output.accept(Items.KONNYAKU.get());
                                output.accept(Items.KONNYAKU_DAITE.get());
                                output.accept(Items.CHERENKOV_KONNYAKU_DAITE.get());
                                output.accept(Items.CHERENKOV_META_ADAMANEDIUM_RAILGUN_BLADE.get());
                                output.accept(Items.DASH_RING.get());
                                output.accept(Items.JUMP_RING.get());
                                output.accept(Items.ROCKET_RING.get());
                                output.accept(Items.RING_OF_RINGS.get());
                                output.accept(Items.FIRE_RING.get());
                                output.accept(Items.BLAZE_RING.get());
                                output.accept(Items.HOOK_RING.get());
                                output.accept(Items.FLAME_RING.get());
                                output.accept(Items.WATER_RING.get());
                                output.accept(Items.AQUA_RING.get());
                                output.accept(Items.MARINE_RING.get());
                                output.accept(Items.GRAPPLE_RING.get());
                                output.accept(Items.LIGHT_RING.get());
                                output.accept(Items.FEATHER_RING.get());
                                output.accept(Items.ICE_RING.get());
                                output.accept(Items.VAMPIRE_RING.get());
                                output.accept(Items.TREASURE_RING.get());
                                output.accept(Items.MOON_RING.get());
                                output.accept(Items.SUN_RING.get());
                                output.accept(Items.TWILIGHT_RING.get());
                                output.accept(Items.NULL.get());
                                output.accept(Items.MAHOUTSUKAI_NO_BOUSHI.get());
                                output.accept(Items.DEATH_METAL.get());
                                output.accept(Items.DEATH_METAL_SWORD.get());
                                output.accept(Items.DEATH_METAL_AXE.get());
                                output.accept(Items.DEATH_METAL_PICKAXE.get());
                                output.accept(Items.DEATH_METAL_SHOVEL.get());
                                output.accept(Items.DEATH_METAL_HOE.get());
                                output.accept(Items.DEATH_METAL_HELMET.get());
                                output.accept(Items.DEATH_METAL_CHESTPLATE.get());
                                output.accept(Items.DEATH_METAL_LEGGINGS.get());
                                output.accept(Items.DEATH_METAL_BOOTS.get());
                                output.accept(Items.ENERGY_DAGGER.get());
                                output.accept(Items.PRISM_LIGHT.get());
                                output.accept(Items.FRASLATIA.get());
                                output.accept(Items.ICE_CRYSTAL.get());
                                output.accept(Items.NOXLUX.get());
                                output.accept(Items.SAKURANIUM.get());
                                output.accept(Items.SENPAI_FIRE_AXE.get());
                                output.accept(Items.SKR360_INF.get());
                                output.accept(Items.KORONEKO.get());
                                output.accept(Items.AETHERIC_GENERATOR.get());
                                output.accept(Items.ANBICRLEBER.get());
                                output.accept(Items.HANIWA_NO_YARI.get());
                                output.accept(Items.FORLAISM_GLASS.get());
                                output.accept(Items.INFINITE_WATER_TANK.get());
                                output.accept(Items.FIREPROOF_FORLAISM_GLASS.get());
                                output.accept(Items.INFINITE_LAVA_TANK.get());
                                output.accept(Items.INFINITE_COBBLESTONE_TANK.get());
                                output.accept(Items.INFINITE_SOIL.get());
                                output.accept(Items.CHRONOS_DAGGER.get());
                                output.accept(Items.HIHIIROKANE.get());
                                output.accept(Items.HIHIIROKANE_ORE.get());
                                output.accept(Items.DIMENSIONAL_BREAKER.get());
                                output.accept(Items.DIMENSION_SHARD.get());
                                output.accept(Items.AWAKENING_POTION.get());
                                output.accept(Items.DETERMINATION.get());
                                output.accept(Items.UTSUWA.get());
                                output.accept(Items.FREEDOM.get());
                                output.accept(Items.MASTERPIECE_CLOCK.get());
                                output.accept(Items.FREEZER_CLOCK.get());
                                output.accept(Items.RITUAL_ALTAR.get());
                                output.accept(Items.INSATHENELRTER.get());
                                output.accept(Items.OUTSATHENELRTER.get());
                                output.accept(Items.RAPRUSLSATHENELRTER.get());
                                output.accept(Items.ASTRLA_SATHENELRTER.get());
                                output.accept(Items.WOOD_ARROW.get());
                                output.accept(Items.NOXLUXUHRWERK.get());
                                output.accept(Items.GRIMOIRE.get());
                                output.accept(Items.BLOOD_MOON.get());
                                output.accept(Items.MECHANICAL_VESSEL.get());
                                output.accept(Items.CHICKEN_CANNON.get());
                                output.accept(Items.COMPRESSED_DIRT.get());
                                // =========================================================
                                // ハニワイニウムシリーズ
                                // =========================================================
                                output.accept(Items.HANIWAINIUM_INGOT.get());
                                output.accept(Items.HANIWAINIUM_SWORD.get());
                                output.accept(Items.HANIWAINIUM_PICKAXE.get());
                                output.accept(Items.HANIWAINIUM_AXE.get());
                                output.accept(Items.HANIWAINIUM_SHOVEL.get());
                                output.accept(Items.HANIWAINIUM_HOE.get());
                                output.accept(Items.HANIWAINIUM_HELMET.get());
                                output.accept(Items.HANIWAINIUM_CHESTPLATE.get());
                                output.accept(Items.HANIWAINIUM_LEGGINGS.get());
                                output.accept(Items.HANIWAINIUM_BOOTS.get());
                                output.accept(Items.SAKURAGINIUM_INGOT.get());
                                output.accept(Items.SAKURAGINIUM_SWORD.get());
                                output.accept(Items.SAKURAGINIUM_PICKAXE.get());
                                output.accept(Items.SAKURAGINIUM_AXE.get());
                                output.accept(Items.SAKURAGINIUM_SHOVEL.get());
                                output.accept(Items.SAKURAGINIUM_HOE.get());
                                output.accept(Items.SAKURAGINIUM_HELMET.get());
                                output.accept(Items.SAKURAGINIUM_CHESTPLATE.get());
                                output.accept(Items.SAKURAGINIUM_LEGGINGS.get());
                                output.accept(Items.SAKURAGINIUM_BOOTS.get());
                                output.accept(Items.ROCKET_SHOTGUN.get());
                                output.accept(Items.ROCKET_RIFLE.get());
        

                                // ===== 矢 =====
                                output.accept(Items.WOOD_ARROW.get());
                                output.accept(Items.WOOD_ARROW_BUNDLE.get());
                                output.accept(Items.FIRE_ARROW.get());
                                output.accept(Items.NOXLUX.get());
                                output.accept(Items.SILVER_FOIL_ROLL.get());
                                output.accept(Items.PURE_GOLD_THREAD.get());
                                output.accept(Items.LIGHT_ALUMINUM_PLATE.get());
                                output.accept(Items.METAL_SCRAP.get());
                                output.accept(Items.MECHANICAL_DETERMINATION.get());
                                output.accept(Items.BASIC_PARTS.get());
                                output.accept(Items.CHAIN_SAW.get());
                                output.accept(Items.TWILIGHT_PURPLE_DAGGER.get());
                                output.accept(Items.REINCARNATING_YELLOW_DAGGER.get());
                                output.accept(Items.TWILIGHT_REVOLVING_MOONLIT_DAGGER.get());
                                
                                
                                



                                output.accept(Items.ADAMETAL.get());
                                output.accept(Items.POSSIBILITY.get());
                                output.accept(Items.CHALLENGE.get());
                                output.accept(Items.GAMING_MASTER_BLADE.get());
                                output.accept(Items.THE_BLADE_OF_PLAYER.get());
                                output.accept(Items.BLADE_OF_INFINITY.get());
                                output.accept(Items.DULAM_CLOCK.get());
                                output.accept(Items.DREAM.get());
                                output.accept(Items.INFINITY.get());
                                output.accept(Items.MADOROMI.get());
                                output.accept(Items.IMAGINATION.get());
                                output.accept(Items.TRIAL_HALO.get());

                                // ---- 追加工業・装備要素 ----
                                output.accept(Items.BASIC_GENERATOR.get());
                                output.accept(Items.UPGRADE_BOARD.get());
                                output.accept(Items.SPEED_UPGRADE.get());
                                output.accept(Items.EFFICIENCY_UPGRADE.get());
                                output.accept(Items.EJECT_UPGRADE.get());
                                output.accept(Items.RANK_UPGRADE.get());
                                output.accept(Items.PHOTON_FLIGHT_DEVICE.get());
                                output.accept(Items.SLUMBER_GENERATOR.get());
                                output.accept(Items.DOOM_EGG.get());

                            })
                            .build()
            );

public static final RegistryObject<CreativeModeTab> FORLAISM_DIARY_TAB =
        CREATIVE_MODE_TABS.register("forlaism_diary_tab", () ->
                CreativeModeTab.builder()
                        .title(Component.translatable("item_group.forlaism.forlaism_diary_tab"))
                        .icon(() -> new ItemStack(Items.DIARY.get()))
                        .displayItems((parameters, output) -> {



                            output.accept(Items.HIDDEN_DIARY.get());
                            output.accept(Items.DIARY.get());
                            output.accept(Items.MINERAL_RESEARCHER_DIARY.get());
                            output.accept(Items.MINERAL_RESEARCHER_DIARY_2.get());
                            output.accept(Items.SAKURA_DIARY.get());
                            output.accept(Items.SAKURA_DIARY_RESTORED.get());
                            output.accept(Items.EXPLORER_DIARY_1.get());
                            output.accept(Items.EXPLORER_DIARY_2.get());
                            output.accept(Items.EXPLORER_DIARY_3.get());
                            output.accept(Items.EXPLORER_DIARY_4.get());
                            output.accept(Items.EXPLORER_DIARY_5.get());
                            output.accept(Items.EXPLORER_DIARY_7.get());
                            output.accept(Items.TWILIGHT_DIARY.get());

                        })
                        .build()
        );
}
