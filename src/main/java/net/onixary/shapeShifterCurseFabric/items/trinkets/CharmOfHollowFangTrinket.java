package net.onixary.shapeShifterCurseFabric.items.trinkets;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.onixary.shapeShifterCurseFabric.items.accessory.AccessoryItem;

import java.util.function.Consumer;

public class CharmOfHollowFangTrinket extends AccessoryItem {
    private final String tooltipKey;

    public CharmOfHollowFangTrinket(Properties settings) {
        this(settings, "item.shape-shifter-curse.charm_of_hollow_fang.tooltip");
    }

    public CharmOfHollowFangTrinket(Properties settings, String tooltipKey) {
        super(settings.stacksTo(1));
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> consumer, TooltipFlag type) {
        consumer.accept(Component.translatable(this.tooltipKey).withStyle(ChatFormatting.YELLOW));
    }
}
