package net.onixary.shapeShifterCurseFabric.recipes;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public final class StoredEnchantmentIngredient implements CustomIngredient {
    public static final CustomIngredientSerializer<StoredEnchantmentIngredient> SERIALIZER = new Serializer();
    private final Holder<Enchantment> enchantment;

    public StoredEnchantmentIngredient(Holder<Enchantment> enchantment) {
        this.enchantment = enchantment;
    }

    public Holder<Enchantment> enchantment() {
        return enchantment;
    }

    public List<ItemStack> getLevelExamples() {
        List<ItemStack> books = new ArrayList<>();
        for (int level = enchantment.value().getMinLevel(); level <= enchantment.value().getMaxLevel(); level++) {
            books.add(EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, level)));
        }
        return books;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (stack == null || !stack.is(Items.ENCHANTED_BOOK)) return false;
        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        return stored.getLevel(enchantment) > 0;
    }

    @Override
    public Stream<Holder<Item>> items() {
        return Stream.of(Items.ENCHANTED_BOOK.builtInRegistryHolder());
    }

    @Override
    public SlotDisplay display() {
        return new SlotDisplay.Composite(getLevelExamples().stream()
                .<SlotDisplay>map(stack -> new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(stack))).toList());
    }

    @Override
    public boolean requiresTesting() {
        return true;
    }

    @Override
    public CustomIngredientSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StoredEnchantmentIngredient stored && enchantment.equals(stored.enchantment);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enchantment);
    }

    private static final class Serializer implements CustomIngredientSerializer<StoredEnchantmentIngredient> {
        private static final Identifier ID = ShapeShifterCurseFabric.identifier("stored_enchantment");
        private static final MapCodec<StoredEnchantmentIngredient> CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(Enchantment.CODEC.fieldOf("enchantment").forGetter(StoredEnchantmentIngredient::enchantment))
                        .apply(instance, StoredEnchantmentIngredient::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, StoredEnchantmentIngredient> STREAM_CODEC =
                StreamCodec.composite(Enchantment.STREAM_CODEC, StoredEnchantmentIngredient::enchantment, StoredEnchantmentIngredient::new);

        @Override
        public Identifier getIdentifier() {
            return ID;
        }

        @Override
        public MapCodec<StoredEnchantmentIngredient> getCodec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StoredEnchantmentIngredient> getStreamCodec() {
            return STREAM_CODEC;
        }
    }
}
