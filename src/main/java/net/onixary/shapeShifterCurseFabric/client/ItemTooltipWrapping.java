package net.onixary.shapeShifterCurseFabric.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.data.StaticParams;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Environment(EnvType.CLIENT)
public final class ItemTooltipWrapping {
    private ItemTooltipWrapping() {}

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            boolean modItem = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace()
                    .equals(ShapeShifterCurseFabric.MOD_ID);
            formatLines(Minecraft.getInstance().font.getSplitter(), lines, modItem);
        });
    }

    static void formatLines(StringSplitter handler, List<Component> lines, boolean modItem) {
        // Keep the item name intact. Filter Apoli hints before wrapping flattens translation keys.
        for (var iterator = lines.listIterator(Math.min(1, lines.size())); iterator.hasNext();) {
            Component line = iterator.next();
            String key = line.getContents() instanceof TranslatableContents translation ? translation.getKey() : "";
            if (key.equals("tooltip.apoli.unusable.eat.single") || key.equals("tooltip.apoli.unusable.eat.multiple")) {
                iterator.remove();
                continue;
            }
            if (modItem || key.startsWith("tooltip.shape_shifter_curse.") || key.startsWith("item.shape-shifter-curse.")) {
                List<Component> wrapped = wrap(handler, line, StaticParams.ITEM_TOOLTIP_MAX_WIDTH);
                iterator.remove();
                wrapped.forEach(iterator::add);
            }
        }
    }

    static List<Component> wrap(StringSplitter handler, Component text, int maxWidth) {
        int width = Math.max(1, maxWidth);
        if (handler.stringWidth(text) <= width && !text.getString().contains("\n")) {
            return List.of(text);
        }
        List<Component> result = new ArrayList<>();
        for (var line : handler.splitLines(text, width, Style.EMPTY)) {
            MutableComponent wrapped = Component.empty();
            line.visit((style, content) -> {
                wrapped.append(Component.literal(content).setStyle(style));
                return Optional.empty();
            }, Style.EMPTY);
            result.add(wrapped);
        }
        return result;
    }
}
