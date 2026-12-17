package net.onixary.shapeShifterCurseFabric.items;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.items.armors.MorphScaleArmor;
import net.onixary.shapeShifterCurseFabric.items.armors.NetheriteMorphScaleArmor;
import net.onixary.shapeShifterCurseFabric.items.tools.*;
import net.onixary.shapeShifterCurseFabric.items.trinkets.*;
import net.onixary.shapeShifterCurseFabric.util.PatronUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock.*;

public class RegCustomItem {
    private RegCustomItem(){}

    public static final Item GRAPHENE_BLADE = register("graphene_blade", new SwordItem(Tiers.DIAMOND,
            new Item.Properties().durability(128).attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4f))));
    public static final Item COMPOUND_KINETIC_BOW = register("compound_kinetic_bow", new BowItem(new Item.Properties().durability(768)));

    public static final Item BOOK_OF_SHAPE_SHIFTER = register("book_of_shape_shifter", new BookOfShapeShifter(new Item.Properties()));
    public static final Item UNTREATED_MOONDUST = register("untreated_moondust", new UntreatedMoonDust(new Item.Properties()));
    public static final Item INHIBITOR = register("inhibitor", new Inhibitor(new Item.Properties()));
    public static final Item POWERFUL_INHIBITOR = register("powerful_inhibitor", new PowerfulInhibitor(new Item.Properties()));
    public static final Item CREATIVE_INHIBITOR = register("creative_inhibitor", new CreativeInhibitor(new Item.Properties()));
    public static final Item CATALYST = register("catalyst", new Catalyst(new Item.Properties()));
    public static final Item POWERFUL_CATALYST = register("powerful_catalyst", new PowerfulCatalyst(new Item.Properties()));
    public static final Item MOONDUST_MATRIX = register("moondust_matrix", new MoonDustMatrix(new Item.Properties()));
    // morphscale armor
    public static final Item MORPHSCALE_CORE = register("morphscale_core", new Item(new Item.Properties()));
    public static final Item MORPHSCALE_HEADRING = register("morphscale_headring", new MorphScaleArmor(ArmorItem.Type.HELMET));
    public static final Item MORPHSCALE_VEST = register("morphscale_vest", new MorphScaleArmor(ArmorItem.Type.CHESTPLATE));
    public static final Item MORPHSCALE_CUISH = register("morphscale_cuish", new MorphScaleArmor(ArmorItem.Type.LEGGINGS));
    public static final Item MORPHSCALE_ANKLET = register("morphscale_anklet", new MorphScaleArmor(ArmorItem.Type.BOOTS));
    // netherite morphscale armor
    public static final Item NETHERITE_MORPHSCALE_HEADRING = register("netherite_morphscale_headring", new NetheriteMorphScaleArmor(ArmorItem.Type.HELMET));
    public static final Item NETHERITE_MORPHSCALE_VEST = register("netherite_morphscale_vest", new NetheriteMorphScaleArmor(ArmorItem.Type.CHESTPLATE));
    public static final Item NETHERITE_MORPHSCALE_CUISH = register("netherite_morphscale_cuish", new NetheriteMorphScaleArmor(ArmorItem.Type.LEGGINGS));
    public static final Item NETHERITE_MORPHSCALE_ANKLET = register("netherite_morphscale_anklet", new NetheriteMorphScaleArmor(ArmorItem.Type.BOOTS));
    // 模组自定义物品
    public static final Item MOONDUST_CRYSTAL_SHARD = register("moondust_crystal_shard", new MoonDustCrystalShard(new MoonDustCrystalShard.Properties()));
    public static final Item ECTOPLASM_RAG = register("ectoplasm_rag", new Item(new Item.Properties()));
    public static final TieredItem BOTTLED_SNOWFALL = register("bottled_snowfall", new BottledSnowfall(BottledSnowfallToolMaterial.INSTANCE, 1, 1, new Item.Properties()));
    public static final TieredItem DIAMOND_MINING_CLAW = register("diamond_mining_claw", new DiamondMiningClaw(DiamondMiningClawToolMaterial.INSTANCE, 1, -2.4f, new Item.Properties()));
    public static final Item FIRE_CHARM_PAPER = register("fire_charm_paper", new FireCharmPaper(new Item.Properties()));
    public static final Item AUXILIARY_SWORD = register("auxiliary_sword", new AuxiliarySword(AuxiliarySwordToolMaterial.INSTANCE, 1, -2.4f, new Item.Properties()));
    public static final TieredItem AUXILIARY_PICKAXE = register("auxiliary_pickaxe", new AuxiliaryPickaxe(AuxiliaryPickaxeToolMaterial.INSTANCE, 1, -2.8f, new Item.Properties()));
    public static final TieredItem AUXILIARY_AXE = register("auxiliary_axe", new AuxiliaryAxe(AuxiliaryAxeToolMaterial.INSTANCE, 1, -3.1f, new Item.Properties()));
    // 模组自定义Trinkets
    public static final Item AMULET_BRACELET = register("amulet_bracelet", new AmuletBraceletTrinket(new Item.Properties()));
    public static final Item ATTACH_HOOK = register("attach_hook", new AttachHookTrinket(new Item.Properties()));
    public static final Item CHARM_OF_HOLLOW_FANG = register("charm_of_hollow_fang", new CharmOfHollowFangTrinket(new Item.Properties()));
    public static final Item FRAGRANT_KNOT = register("fragrant_knot", new FormTrinket(new Item.Properties()));
    public static final Item GLOW_ANTLER_PENDANT = register("glow_antler_pendant", new FormTrinket(new Item.Properties()));
    public static final Item THORN_ANTLER_RING = register("thorn_antler_ring", new FormTrinket(new Item.Properties()));
    public static final Item CHARM_OF_NIGHT_CRYSTAL = register("charm_of_night_crystal", new CharmOfNightCrystalTrinket(new Item.Properties()));
    public static final Item CHARM_OF_REVERSE_THERMOMETER = register("charm_of_reverse_thermometer", new CharmOfReverseThermometerTrinket(new Item.Properties()));
    public static final Item COLLAR_OF_TENSION = register("collar_of_tension", new CollarOfTensionTrinket(new Item.Properties()));
    public static final Item COLLAR_OF_WHISKERS = register("collar_of_whiskers", new CollarOfWhiskersTrinket(new Item.Properties()));
    public static final Item DIGESTION_FIBER_BALL = register("digestion_fiber_ball", new DigestionFiberBallTrinket(new Item.Properties()));
    public static final Item FROST_PAWGLOVE = register("frost_pawglove", new FrostPawgloveTrinket(new Item.Properties()));
    public static final Item WITHERED_BANDAGE = register("withered_bandage", new WitheredBandageTrinket(new Item.Properties()));
    public static final Item FOUNTAIN_BELT = register("fountain_belt", new FountainBeltTrinket(new Item.Properties()));
    public static final Item RESONANT_CORE = register("resonant_core", new ResonantCoreTrinket(new Item.Properties()));
    public static final Item VENOM_SPINDLE = register("venom_spindle", new VenomSpindle(new Item.Properties()));

    public static final Item CHARM_OF_NIGHT_CRYSTAL_PLUS = register("charm_of_night_crystal_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item CHARM_OF_HOLLOW_FANG_PLUS = register("charm_of_hollow_fang_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item ATTACH_HOOK_PLUS = register("attach_hook_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item CHARM_OF_REVERSE_THERMOMETER_PLUS = register("charm_of_reverse_thermometer_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item FROST_PAWGLOVE_PLUS = register("frost_pawglove_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item VENOM_SPINDLE_PLUS = register("venom_spindle_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item COLLAR_OF_WHISKERS_PLUS = register("collar_of_whiskers_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item DIGESTION_FIBER_BALL_PLUS = register("digestion_fiber_ball_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item WITHERED_BANDAGE_PLUS = register("withered_bandage_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item FOUNTAIN_BELT_PLUS = register("fountain_belt_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final Item AMULET_BRACELET_PLUS = register("amulet_bracelet_plus", new FormTrinket(new Item.Properties().rarity(Rarity.RARE)));
    public static final TieredItem BOTTLED_SNOWFALL_PLUS = register("bottled_snowfall_plus", new BottledSnowfall(BottledSnowfallToolMaterial.INSTANCE, 1, 1, new Item.Properties().rarity(Rarity.RARE)));
    public static final Item EXPLOSIVE_CHARM_PAPER = register("explosive_charm_paper", new FireCharmPaper(new Item.Properties()));
    public static final Item GLINT_PRISM = register("glint_prism", new Item(new Item.Properties()));
    public static final Item JUNGLE_CATALYST_CORE = register("jungle_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item WEB_CATALYST_CORE = register("web_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item FROST_CATALYST_CORE = register("frost_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item FOXFIRE_CATALYST_CORE = register("foxfire_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item SURGE_CATALYST_CORE = register("surge_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item DUNE_CATALYST_CORE = register("dune_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item MORPHSCALE_CATALYST_CORE = register("morphscale_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Item NIGHT_CATALYST_CORE = register("night_catalyst_core", new CatalystCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final Item TRANSFORMATIVE_AXOLOTL_BUCKET = register("transformative_axolotl_bucket", new MobBucketItem(ShapeShifterCurseFabric.T_AXOLOTL, Fluids.WATER, SoundEvents.BUCKET_EMPTY_AXOLOTL, (new Item.Properties()).stacksTo(1)));
    // 减少非蜘蛛玩家食用的中毒量，做到实在没东西吃的时候也能硬着头皮吃的感觉
    public static final Item SPIDER_FLUID_COCOON = register("spider_fluid_cocoon", new SpiderFluidCocoon(new Item.Properties()));

    // public static final Item PATRON_FORM_ITEM = register("patron_form_item", new PatronFormItem(new Item.Properties()));
    public static final Item SELECT_FORM_ITEM = register("select_form_item", new SelectFormItem(new Item.Properties()));

    public static final Item CUSTOM_TRINKET = register("custom_trinket", new CustomTrinket(new Item.Properties()));
    // 用于成就图标的占位物品
    public static final Item ICON_CURSED_MOON = register("icon_cursed_moon", new Item(new Item.Properties()));
    // 蛛丝弹占位物品
    public static final Item WEB_PROJECTILE = register("web_projectile", new WebProjectileItem(new Item.Properties()));
    public static final Item SILK_DEW = register("silk_dew", new SilkDew(new Item.Properties()));

    public static final Item RIPPLE_MIRROR = register("ripple_mirror", new RippleMirror(new Item.Properties()));

    public static final Item HEALING_CHARM = register("healing_charm_paper", new PotionCharmItem(Potions.STRONG_HEALING));
    public static final Item HARMING_CHARM = register("harming_charm_paper", new PotionCharmItem(Potions.STRONG_HARMING));
    public static final Item POISON_CHARM = register("poison_charm_paper", new PotionCharmItem(Potions.STRONG_POISON));


    public static ItemStack buildPotion(Item PotionItem, Potion potion) {
        ItemStack potionStack = new ItemStack(PotionItem);
        potionStack.set(DataComponents.POTION_CONTENTS, new PotionContents(BuiltInRegistries.POTION.wrapAsHolder(potion)));
        return potionStack;
    }

    public static final CreativeModeTab SSC_GROUP = new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0)
            .icon(() -> new ItemStack(ICON_CURSED_MOON))
            .title(Component.translatable("itemGroup.shape_shifter_curse.sscitems"))
            .displayItems((context, entries) -> {
                entries.accept(BOOK_OF_SHAPE_SHIFTER);
                entries.accept(UNTREATED_MOONDUST);
                entries.accept(MOONDUST_MATRIX);
                entries.accept(MORPHSCALE_CORE);
                // entries.accept(SUPER_MORPHSCALE_CORE);
                entries.accept(INHIBITOR);
                entries.accept(POWERFUL_INHIBITOR);
                entries.accept(CREATIVE_INHIBITOR);
                entries.accept(CATALYST);
                entries.accept(POWERFUL_CATALYST);
                entries.accept(MORPHSCALE_HEADRING);
                entries.accept(MORPHSCALE_VEST);
                entries.accept(MORPHSCALE_CUISH);
                entries.accept(MORPHSCALE_ANKLET);
                entries.accept(NETHERITE_MORPHSCALE_HEADRING);
                entries.accept(NETHERITE_MORPHSCALE_VEST);
                entries.accept(NETHERITE_MORPHSCALE_CUISH);
                entries.accept(NETHERITE_MORPHSCALE_ANKLET);
                entries.accept(DIAMOND_MINING_CLAW);
                entries.accept(MOONDUST_CRYSTAL_SHARD);
                entries.accept(ECTOPLASM_RAG);
                entries.accept(AMULET_BRACELET);
                entries.accept(ATTACH_HOOK);
                entries.accept(BOTTLED_SNOWFALL);
                entries.accept(CHARM_OF_HOLLOW_FANG);
                entries.accept(FRAGRANT_KNOT);
                entries.accept(GLOW_ANTLER_PENDANT);
                entries.accept(THORN_ANTLER_RING);
                entries.accept(CHARM_OF_NIGHT_CRYSTAL);
                entries.accept(CHARM_OF_REVERSE_THERMOMETER);
                entries.accept(COLLAR_OF_TENSION);
                entries.accept(COLLAR_OF_WHISKERS);
                entries.accept(DIGESTION_FIBER_BALL);
                entries.accept(FROST_PAWGLOVE);
                entries.accept(WITHERED_BANDAGE);
                entries.accept(FOUNTAIN_BELT);
                entries.accept(RESONANT_CORE);
                entries.accept(VENOM_SPINDLE);
                entries.accept(CHARM_OF_NIGHT_CRYSTAL_PLUS);
                entries.accept(CHARM_OF_HOLLOW_FANG_PLUS);
                entries.accept(ATTACH_HOOK_PLUS);
                entries.accept(CHARM_OF_REVERSE_THERMOMETER_PLUS);
                entries.accept(FROST_PAWGLOVE_PLUS);
                entries.accept(VENOM_SPINDLE_PLUS);
                entries.accept(COLLAR_OF_WHISKERS_PLUS);
                entries.accept(DIGESTION_FIBER_BALL_PLUS);
                entries.accept(WITHERED_BANDAGE_PLUS);
                entries.accept(FOUNTAIN_BELT_PLUS);
                entries.accept(AMULET_BRACELET_PLUS);
                entries.accept(BOTTLED_SNOWFALL_PLUS);
                entries.accept(EXPLOSIVE_CHARM_PAPER);
                entries.accept(GLINT_PRISM);
                entries.accept(JUNGLE_CATALYST_CORE);
                entries.accept(WEB_CATALYST_CORE);
                entries.accept(FROST_CATALYST_CORE);
                entries.accept(FOXFIRE_CATALYST_CORE);
                entries.accept(SURGE_CATALYST_CORE);
                entries.accept(DUNE_CATALYST_CORE);
                entries.accept(NIGHT_CATALYST_CORE);
                entries.accept(MORPHSCALE_CATALYST_CORE);
                entries.accept(CUSTOM_TRINKET);
                entries.accept(FIRE_CHARM_PAPER);
                entries.accept(TRANSFORMATIVE_AXOLOTL_BUCKET);
                entries.accept(SPIDER_FLUID_COCOON);
                entries.accept(AUXILIARY_SWORD);
                entries.accept(GRAPHENE_BLADE);
                entries.accept(COMPOUND_KINETIC_BOW);
                entries.accept(AUXILIARY_PICKAXE);
                entries.accept(AUXILIARY_AXE);
                entries.accept(SELECT_FORM_ITEM);
                entries.accept(SILK_DEW);
                entries.accept(RIPPLE_MIRROR);
                entries.accept(HEALING_CHARM);
                entries.accept(HARMING_CHARM);
                entries.accept(POISON_CHARM);
                // 方块物品注册
                entries.accept(MOONDUST_CRYSTAL_GRIT);
                entries.accept(WEB_COMPOSTER);
                entries.accept(DEW_COVERED_COBWEB);
                entries.accept(ALTAR_BLOCK);
                entries.accept(FORM_ATTUNER_BLOCK);
                entries.acceptAll(buildAllPotions(
                        RegCustomPotions.MOONDUST_POTION,
                        RegCustomPotions.BAT_FORM_POTION,
                        RegCustomPotions.AXOLOTL_FORM_POTION,
                        RegCustomPotions.OCELOT_FORM_POTION,
                        RegCustomPotions.FAMILIAR_FOX_FORM_POTION,
                        RegCustomPotions.SNOW_FOX_FORM_POTION,
                        RegCustomPotions.ANUBIS_WOLF_FORM_POTION,
                        RegCustomPotions.SPIDER_FORM_POTION,
                        RegCustomPotions.SIKA_DEER_FORM_POTION,
                        RegCustomPotions.ALLEY_FORM_POTION,
                        RegCustomPotions.FERAL_CAT_FORM_POTION,
                        RegCustomPotions.CUSTOM_STATUE_FORM_POTION,
                        RegCustomPotions.FEED_POTION
                ));
                // if (PatronUtils.EnablePatronFeature) {
                //     entries.accept(PATRON_FORM_ITEM);
                // }
            })
            .build();

    public static Collection<ItemStack> buildAllPotions(Potion... potions) {
        List<ItemStack> potionStacks = new ArrayList<>();
        for (Potion potion : potions) {
            potionStacks.add(buildPotion(Items.POTION, potion));
        }
        for (Potion potion : potions) {
            potionStacks.add(buildPotion(Items.SPLASH_POTION, potion));
        }
        for (Potion potion : potions) {
            potionStacks.add(buildPotion(Items.LINGERING_POTION, potion));
        }
        for (Potion potion : potions) {
            potionStacks.add(buildPotion(Items.TIPPED_ARROW, potion));
        }
        return potionStacks;
    }

    public static <T extends Item> T register(String path, T item) {
        return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(BuiltInRegistries.ITEM.key(), ResourceLocation.fromNamespaceAndPath(ShapeShifterCurseFabric.MOD_ID, path)), item);
    }

    public static void initialize() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ShapeShifterCurseFabric.identifier("ssc_item"), SSC_GROUP);
        /*
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(BOOK_OF_SHAPE_SHIFTER);
            if (PatronUtils.EnablePatronFeature) {
                entries.add(PATRON_FORM_ITEM);
            }
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> {
            entries.add(UNTREATED_MOONDUST);
            entries.add(MOONDUST_MATRIX);
            entries.add(MORPHSCALE_CORE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> {
            entries.add(INHIBITOR);
            entries.add(POWERFUL_INHIBITOR);
            entries.add(CREATIVE_INHIBITOR);
            entries.add(CATALYST);
            entries.add(POWERFUL_CATALYST);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(MORPHSCALE_HEADRING);
            entries.add(MORPHSCALE_VEST);
            entries.add(MORPHSCALE_CUISH);
            entries.add(MORPHSCALE_ANKLET);
            entries.add(NETHERITE_MORPHSCALE_HEADRING);
            entries.add(NETHERITE_MORPHSCALE_VEST);
            entries.add(NETHERITE_MORPHSCALE_CUISH);
            entries.add(NETHERITE_MORPHSCALE_ANKLET);
        });
         */
    }

    @Environment(EnvType.CLIENT)
    public static void registerModelPredicates() {
        FabricModelPredicateProviderRegistry.register(
                COMPOUND_KINETIC_BOW, ResourceLocation.parse("pull"), (stack, world, entity, seed) ->
                        entity != null && entity.getUseItem() == stack ? (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / 20.0f : 0.0f);
        FabricModelPredicateProviderRegistry.register(
                COMPOUND_KINETIC_BOW, ResourceLocation.parse("pulling"), (stack, world, entity, seed) ->
                        entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
    }
}