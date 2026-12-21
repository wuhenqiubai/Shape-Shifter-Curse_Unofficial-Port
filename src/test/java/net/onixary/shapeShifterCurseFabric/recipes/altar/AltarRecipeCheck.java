package net.onixary.shapeShifterCurseFabric.recipes.altar;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.apace100.apoli.power.PowerTypeRegistry;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.TagValueInput;
import net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock;
import net.onixary.shapeShifterCurseFabric.blocks.block_entity.AltarBlockEntity;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeSerializerRegister;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeUtils;
import net.onixary.shapeShifterCurseFabric.util.TrinketUtils;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.onixary.shapeShifterCurseFabric.integration.jei.AltarIngredientExamples;
import java.util.Arrays;


public final class AltarRecipeCheck {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("test", "altar");

    private static final class Inventory extends SimpleContainer implements WorldlyContainer {
        Inventory() { super(12); }

        @Override
        public int[] getSlotsForFace(Direction side) { return new int[]{0, 1, 9}; }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return true; }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return true; }
    }

    private static AltarRecipeInput input(Inventory inventory) {
        return new AltarRecipeInput(inventory.getItems());
    }

    private static AltarRecipeInput input(AltarBlockEntity altar) {
        List<ItemStack> items = new ArrayList<>(AltarRecipeInput.SIZE);
        for (int slot = 0; slot < AltarRecipeInput.SIZE; slot++) items.add(altar.getItem(slot));
        return new AltarRecipeInput(items, altar);
    }

    private static void check(boolean value, String message) {
        if (!value) {
            System.out.println("[altar-check-failed] " + message);
            throw new AssertionError(message);
        }
    }

    private static AltarShapelessRecipe shapelessFromJson(String json, RegistryAccess registries) {
        return RecipeSerializerRegister.ALTAR_SHAPELESS_RECIPE.codec().codec()
                .parse(RegistryOps.create(JsonOps.INSTANCE, registries), JsonParser.parseString(json))
                .getOrThrow();
    }

    private static AltarShapedRecipe shapedFromJson(String json, RegistryAccess registries) {
        return RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.codec().codec()
                .parse(RegistryOps.create(JsonOps.INSTANCE, registries), JsonParser.parseString(json))
                .getOrThrow();
    }

    private static AltarShapelessRecipe recipe(int seconds, int fuelPerTick, RegistryAccess registries) {
        return shapelessFromJson("""
                {"ingredients":["minecraft:stick"],
                 "catalyst":"minecraft:diamond",
                 "result":{"id":"minecraft:emerald"},"time":%d,"fuel_cost":%d}
                """.formatted(seconds * 20, fuelPerTick), registries);
    }


    @GameTest
    public void morphscaleCatalyst(GameTestHelper context) {
        AltarBlockEntity altar = new AltarBlockEntity(BlockPos.ZERO, RegCustomBlock.ALTAR_BLOCK.defaultBlockState());
        altar.setLevel(context.getLevel());
        altar.setItem(0, new ItemStack(Items.DIAMOND_CHESTPLATE));
        var recipe = RegBuiltinAlterRecipe.MorphScaleArmorRecipe;
        check(!recipe.matches(input(altar), context.getLevel()), "Morphscale upgrade requires its catalyst");
        altar.setItem(9, new ItemStack(Items.NETHER_STAR));
        check(!recipe.matches(input(altar), context.getLevel()), "A nether star no longer substitutes for the core");
        altar.setItem(9, new ItemStack(RegCustomItem.MORPHSCALE_CATALYST_CORE));
        check(recipe.matches(input(altar), context.getLevel()), "New core enables equipment morphscale upgrades");
        ItemStack output = recipe.assemble(input(altar), context.getLevel().registryAccess());
        var outputData = output.get(DataComponents.CUSTOM_DATA);
        check(output.is(Items.DIAMOND_CHESTPLATE) && outputData != null && outputData.copyTag().getBoolean(
                net.onixary.shapeShifterCurseFabric.additional_power.IsMorphScaleItemCondition.IsMorphScaleArmorTagName).orElse(false),
                "Output retains equipment and gains the morphscale flag");
        recipe.consumeInputs(altar);
        check(altar.getItem(0).isEmpty(), "Equipment input consumed");
        check(altar.getItem(9).is(RegCustomItem.MORPHSCALE_CATALYST_CORE), "Morphscale catalyst retained");
        altar.setItem(0, output);
        check(!recipe.matches(input(altar), context.getLevel()), "Already upgraded equipment is rejected");
        context.succeed();
    }

    @GameTest
    public void recipes(GameTestHelper context) {
        RegistryAccess registries = context.getLevel().registryAccess();

        for (int[] example : new int[][]{{5, 5}, {10, 10}, {30, 16}, {60, 9}, {5, 0}}) {
            AltarShapelessRecipe recipe = recipe(example[0], example[1], registries);
            int total = 0;
            for (int tick = 0; tick < recipe.recipeTime(); tick++) {
                int cost = recipe.fuelUsage();
                check(cost >= 0, "Fuel must never be created");
                total += cost;
            }
            check(total == example[1] * recipe.recipeTime(), "Per-tick fuel totals up over the full duration");
            check(recipe.totalFuelUsage() == total, "totalFuelUsage derives from per-tick fuel");

            RegistryFriendlyByteBuf packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            RecipeSerializerRegister.ALTAR_SHAPELESS_RECIPE.streamCodec().encode(packet, recipe);
            AltarShapelessRecipe copy = RecipeSerializerRegister.ALTAR_SHAPELESS_RECIPE.streamCodec().decode(packet);
            check(copy.totalFuelUsage() == total && copy.recipeTime() == recipe.recipeTime(), "Shapeless network roundtrip");
            packet.release();
        }

        AltarShapelessRecipe recipe = recipe(30, 16, registries);
        Inventory inventory = new Inventory();
        inventory.setItem(0, new ItemStack(Items.STICK));
        check(!recipe.matches(input(inventory), null), "A catalyst is required");
        inventory.setItem(9, new ItemStack(Items.DIAMOND));
        check(recipe.matches(input(inventory), null), "Correct ingredients and catalyst match");
        inventory.setItem(0, new ItemStack(Items.DIRT));
        check(!recipe.matches(input(inventory), null), "Same occupied slot count must not match wrong ingredients");
        inventory.setItem(0, new ItemStack(Items.STICK));
        recipe.consumeInputs(inventory);
        check(inventory.getItem(0).isEmpty(), "Input is consumed");
        check(inventory.getItem(9).is(Items.DIAMOND), "Catalyst is never consumed");
        inventory.setItem(0, new ItemStack(Items.POWDER_SNOW_BUCKET));
        recipe.consumeInputs(inventory);
        check(inventory.getItem(0).is(Items.BUCKET), "Frost core returns its bucket");
        inventory.setItem(0, new ItemStack(Items.HONEY_BOTTLE, 2));
        check(recipe.getExtraOutput(inventory).get(0).is(Items.GLASS_BOTTLE), "Stacked container inputs return extra containers");

        AltarShapedRecipe shaped = shapedFromJson("""
                {"pattern":["SS"],"key":{"S":"minecraft:stick"},
                 "result":{"id":"minecraft:emerald"},"time":600,"fuel_cost":16}
                """, registries);
        RegistryFriendlyByteBuf shapedPacket = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().encode(shapedPacket, shaped);
        AltarShapedRecipe shapedCopy = RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().decode(shapedPacket);
        check(shapedCopy.totalFuelUsage() == 9600 && shapedCopy.recipeTime() == 600, "Shaped network roundtrip");
        shapedPacket.release();

        Inventory shapedInventory = new Inventory();
        shapedInventory.setItem(0, new ItemStack(Items.STICK));
        check(!shapedCopy.matches(input(shapedInventory), null), "Repeated ingredients require both slots");
        shapedInventory.setItem(1, new ItemStack(Items.STICK));
        check(shapedCopy.matches(input(shapedInventory), null), "Shaped ingredients match");

        AltarShapelessRecipe legacy = shapelessFromJson("""
                {"ingredients":["minecraft:stick"],"result":{"id":"minecraft:emerald"},
                 "time":100,"fuel_cost":3}
                """, registries);
        check(legacy.fuelUsage() == 3 && legacy.totalFuelUsage() == 300, "Legacy per-tick fuel remains compatible");

        // Check the actual loaded data, not only the vanilla-item fixtures above.
        int upgradeMappings = 0;
        for (var entry : TrinketUtils.accessoryPowerRegistry.entrySet()) {
            if (!entry.getKey().getPath().endsWith("_plus")) continue;
            upgradeMappings++;
            for (var group : entry.getValue().layerPowerAddMap.values()) {
                for (var powers : group.values()) {
                    for (Identifier id : powers) {
                        check(PowerTypeRegistry.get(id) != null, "Missing upgraded power: " + id);
                    }
                }
            }
        }
        check(upgradeMappings == 10, "All data-driven accessory mappings loaded (spindle uses its projectile hook)");
        check(PowerTypeRegistry.get(Identifier.fromNamespaceAndPath("shape-shifter-curse", "form_familiar_fox_explosive_charm_paper")) != null,
                "Explosive charm action loaded");
        check(PowerTypeRegistry.get(Identifier.fromNamespaceAndPath("shape-shifter-curse", "form_snow_fox_bottled_snowfall_plus_tool")) != null,
                "Upgraded snowfall action loaded");

        AltarBlockEntity altar = new AltarBlockEntity(BlockPos.ZERO, RegCustomBlock.ALTAR_BLOCK.defaultBlockState());
        altar.setLevel(context.getLevel());
        ItemStack oldHook = new ItemStack(RegCustomItem.ATTACH_HOOK);
        oldHook.set(DataComponents.CUSTOM_NAME, Component.literal("Must not be inherited"));
        altar.setItem(0, oldHook);
        altar.setItem(9, new ItemStack(RegCustomItem.NIGHT_CATALYST_CORE));
        altar.tick(context.getLevel(), BlockPos.ZERO, altar.getBlockState(), altar);
        check(altar.progress == 0, "No progress without fuel");

        altar.setItem(10, new ItemStack(RegCustomItem.UNTREATED_MOONDUST, 16));
        for (int tick = 0; tick < 200; tick++) altar.tick(context.getLevel(), BlockPos.ZERO, altar.getBlockState(), altar);

        var saved = altar.saveWithFullMetadata(registries);
        altar = new AltarBlockEntity(BlockPos.ZERO, RegCustomBlock.ALTAR_BLOCK.defaultBlockState());
        altar.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        altar.setLevel(context.getLevel());

        int guard = 0;
        while (altar.getItem(11).isEmpty() && guard < 2000) {
            altar.tick(context.getLevel(), BlockPos.ZERO, altar.getBlockState(), altar);
            guard++;
        }
        check(guard < 2000, "Upgrade completes within the fuel budget");
        check(altar.getItem(11).is(RegCustomItem.ATTACH_HOOK_PLUS), "Correct standalone upgrade output");
        check(altar.getItem(11).get(DataComponents.CUSTOM_NAME) == null, "No input NBT inheritance");
        check(altar.fuelTime == 0 && altar.getItem(10).isEmpty(), "Exactly 16 moondust consumed");
        check(altar.getItem(9).is(RegCustomItem.NIGHT_CATALYST_CORE), "Actual catalyst retained");

        altar.setItem(0, new ItemStack(RegCustomItem.ATTACH_HOOK));
        check(altar.nowRecipe == null, "Do not overstack an upgraded accessory in the output slot");

        System.out.println("Altar recipe checks passed.");
        context.succeed();
    }

    @GameTest
    public void enchantmentInheritance(GameTestHelper context) {
        var registries = context.getLevel().registryAccess();
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        for (boolean shaped : new boolean[]{false, true}) {
            String json = """
                    {"ingredients":["minecraft:diamond_pickaxe"],
                     "pattern":["P"],"key":{"P":"minecraft:diamond_pickaxe"},
                     "copy_enchantments_from":"minecraft:diamond_pickaxe",
                     "result":{"id":"minecraft:netherite_pickaxe"}}
                    """;
            AltarRecipe recipe = shaped ? shapedFromJson(json, registries) : shapelessFromJson(json, registries);
            RegistryFriendlyByteBuf packet = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            if (shaped) {
                RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().encode(packet, (AltarShapedRecipe) recipe);
                recipe = RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().decode(packet);
            } else {
                RecipeSerializerRegister.ALTAR_SHAPELESS_RECIPE.streamCodec().encode(packet, (AltarShapelessRecipe) recipe);
                recipe = RecipeSerializerRegister.ALTAR_SHAPELESS_RECIPE.streamCodec().decode(packet);
            }
            packet.release();
            Inventory inventory = new Inventory();
            ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
            tool.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
            tool.enchant(enchantments.getOrThrow(Enchantments.VANISHING_CURSE), 1);
            tool.setDamageValue(45);
            tool.set(DataComponents.CUSTOM_NAME, Component.literal("Old tool"));
            inventory.setItem(8, tool);
            check(recipe.matches(input(inventory), context.getLevel()), "Enchanted input matches at any grid position");
            ItemStack output = recipe.assemble(input(inventory), registries);
            check(output.getEnchantments().equals(tool.getEnchantments()), "Packet roundtrip preserves enchantments and curses");
            check(output.getDamageValue() == 0 && output.get(DataComponents.CUSTOM_NAME) == null, "Only enchantments are inherited");
            output.enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
            ItemStack template = shaped ? ((AltarShapedRecipe) recipe).output : ((AltarShapelessRecipe) recipe).output;
            check(tool.getEnchantments().size() == 2 && !template.isEnchanted(), "No shared mutable state");
            inventory.setItem(8, new ItemStack(Items.DIAMOND_PICKAXE));
            inventory.setItem(9, tool);
            check(!recipe.assemble(input(inventory), registries).isEnchanted(), "Unenchanted inputs and catalysts do not leak enchantments");
            String legacy = """
                    {"ingredients":["minecraft:diamond_pickaxe"],
                     "pattern":["P"],"key":{"P":"minecraft:diamond_pickaxe"},
                     "result":{"id":"minecraft:netherite_pickaxe"}}
                    """;
            recipe = shaped ? shapedFromJson(legacy, registries) : shapelessFromJson(legacy, registries);
            inventory.setItem(8, tool);
            check(!recipe.assemble(input(inventory), registries).isEnchanted(), "Omitted field retains old behavior");
        }
        int upgrades = 0;
        for (RecipeHolder<?> entry : context.getLevel().getServer().getRecipeManager().getRecipes()) {
            String path = entry.id().identifier().getPath();
            if (!path.endsWith("_plus") && !path.endsWith("explosive_charm_paper")) continue;
            if (!(entry.value() instanceof AltarShapelessRecipe upgrade)) continue;
            Inventory inventory = new Inventory();
            for (int i = 0; i < upgrade.input.size(); i++) inventory.setItem(i, new ItemStack(upgrade.input.get(i).items().findFirst().orElseThrow().value()));
            ItemStack original = inventory.getItem(0);
            original.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
            original.enchant(enchantments.getOrThrow(Enchantments.VANISHING_CURSE), 1);
            if (upgrade.catalyst != null) inventory.setItem(9, new ItemStack(upgrade.catalyst.items().findFirst().orElseThrow().value()));
            inventory.getItem(9).enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
            if (!inventory.getItem(1).isEmpty()) inventory.getItem(1).enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
            check(upgrade.matches(input(inventory), context.getLevel()), "Actual enchanted upgrade matches: " + path);
            check(upgrade.assemble(input(inventory), registries).getEnchantments().equals(original.getEnchantments()),
                    "Actual upgrade inherits only original equipment enchantments: " + path);
            upgrades++;
        }
        check(upgrades == 13, "All 13 current equipment upgrades are configured");
        context.succeed();
    }

    @GameTest
    public void fragrantKnotMixedFlowers(GameTestHelper context) {
        var world = context.getLevel();
        var altar = new AltarBlockEntity(BlockPos.ZERO, RegCustomBlock.ALTAR_BLOCK.defaultBlockState());
        altar.setLevel(world);
        altar.fuelTime = 4000;
        altar.setItem(1, new ItemStack(RegCustomItem.MOONDUST_CRYSTAL_SHARD));
        int[] slots = {0, 2, 3, 5, 6, 7, 8};
        for (int slot : slots) altar.setItem(slot, new ItemStack(Items.POPPY));
        var knot = altar.nowRecipe;
        check(knot instanceof AltarShapedRecipe, "Fragrant knot recipe is shaped");
        var knotRecipe = (AltarShapedRecipe) knot;
        check(knotRecipe.output.is(RegCustomItem.FRAGRANT_KNOT),
                "Seven of the same flower still work");
        long distinct = Arrays.stream(slots)
                .mapToObj(slot -> AltarIngredientExamples.forSlot(knotRecipe.pattern.ingredients().get(slot).orElseThrow(), slot).get(0).getItem())
                .distinct().count();
        check(distinct == slots.length, "Recipe examples show seven different flowers at once");
        altar.setItem(0, new ItemStack(Items.STICK));
        check(altar.nowRecipe == null, "A non-flower cannot replace a flower");

        var flowers = List.of(Items.POPPY, Items.DANDELION, Items.ALLIUM, Items.CORNFLOWER,
                Items.SUNFLOWER, Items.LILAC, Items.PEONY);
        for (int i = 0; i < slots.length; i++) altar.setItem(slots[i], new ItemStack(flowers.get(i)));
        for (int tick = 0; tick < 100; tick++) altar.tick(world, BlockPos.ZERO, altar.getBlockState(), altar);
        check(altar.getItem(11).is(RegCustomItem.FRAGRANT_KNOT), "Small and tall flowers can be mixed");
        for (int slot : slots) check(altar.getItem(slot).isEmpty(), "Each flower is consumed");
        context.succeed();
    }

    @GameTest
    public void thornAntlerRingBooks(GameTestHelper context) {
        var world = context.getLevel();
        var enchantments = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var thorns = enchantments.getOrThrow(Enchantments.THORNS);
        var altar = new AltarBlockEntity(BlockPos.ZERO, RegCustomBlock.ALTAR_BLOCK.defaultBlockState());
        altar.setLevel(world);
        altar.fuelTime = 4000;
        for (int slot : new int[]{3, 5, 7}) altar.setItem(slot, new ItemStack(Items.VINE));
        altar.setItem(4, new ItemStack(RegCustomItem.MOONDUST_CRYSTAL_SHARD));
        ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantments.getOrThrow(Enchantments.MENDING), 1));
        altar.setItem(1, new ItemStack(Items.STRING));
        check(altar.nowRecipe == null, "String no longer makes the ring");
        altar.setItem(1, book);
        check(altar.nowRecipe == null, "A book without Thorns is rejected");
        for (int level = 1; level <= 3; level++) {
            altar.setItem(1, EnchantmentHelper.createBook(new EnchantmentInstance(thorns, level)));
            check(altar.nowRecipe instanceof AltarShapedRecipe, "Thorns level " + level + " matches");
        }
        var recipe = (AltarShapedRecipe) altar.nowRecipe;
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().encode(buf, recipe);
            var synced = RecipeSerializerRegister.ALTAR_SHAPED_RECIPE.streamCodec().decode(buf);
            var levels = AltarIngredientExamples.forSlot(synced.pattern.ingredients().get(1).orElseThrow(), 1).stream()
                    .map(stack -> stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(thorns)).toList();
            check(levels.equals(List.of(1, 2, 3)), "Synced examples show all three Thorns levels, not level zero");
            altar.setItem(1, book);
            check(!synced.matches(input(altar), world), "Synced recipe still checks stored enchantments");
            book.enchant(thorns, 2);
            altar.setItem(1, book);
            check(synced.matches(input(altar), world), "Thorns need not be the only or first enchantment");
        } finally {
            buf.release();
        }
        for (int tick = 0; tick < 100; tick++) altar.tick(world, BlockPos.ZERO, altar.getBlockState(), altar);
        check(altar.getItem(11).is(RegCustomItem.THORN_ANTLER_RING) && altar.getItem(1).isEmpty(),
                "The altar consumes the enchanted book and produces the ring");
        context.succeed();
    }
}
