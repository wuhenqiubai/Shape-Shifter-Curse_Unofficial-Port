package net.onixary.shapeShifterCurseFabric.integration.rei;

import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.onixary.shapeShifterCurseFabric.custom_ui.AltarCraftUIHandler;

import java.util.List;

final class AltarTransferHandler implements TransferHandler {
    @Override
    public ApplicabilityResult checkApplicable(Context context) {
        return context.getMenu() instanceof AltarCraftUIHandler && context.getDisplay() instanceof AltarDisplay
                ? ApplicabilityResult.createApplicable() : ApplicabilityResult.createNotApplicable();
    }

    @Override
    public Result handle(Context context) {
        if (!(context.getMenu() instanceof AltarCraftUIHandler menu)
                || !(context.getDisplay() instanceof AltarDisplay display)) {
            return Result.createNotApplicable();
        }
        var client = context.getMinecraft();
        if (client.player == null || client.gameMode == null || client.player.containerMenu != menu
                || !menu.getCarried().isEmpty()) {
            return Result.createFailed(Component.translatable("error.rei.not.supported.move.items"));
        }

        var plan = AltarTransferPlan.create(menu, display.ingredients(), context.isStackedCrafting());
        if (!plan.missing().isEmpty()) {
            return missingMaterials(display, plan.missing());
        }
        if (plan.inventoryFull()) {
            return Result.createFailed(Component.translatable("rei.rei.no.slot.in.inv"));
        }
        if (context.isActuallyCrafting()) {
            for (var click : plan.clicks()) {
                client.gameMode.handleContainerInput(menu.containerId, click.slot(), click.button(), ContainerInput.PICKUP, client.player);
            }
        }
        return Result.createSuccessful().blocksFurtherHandling();
    }

    private static Result missingMaterials(AltarDisplay display, List<Integer> missing) {
        return Result.createFailed(Component.translatable("error.rei.not.enough.materials"))
                .tooltipMissing(missing.stream().map(display.getInputEntries()::get).toList())
                .renderer((graphics, mouseX, mouseY, delta, widgets, bounds, recipe) -> {
                    int index = 0;
                    for (var widget : widgets) {
                        if (widget instanceof Slot slot && slot.getNoticeMark() == Slot.INPUT && missing.contains(index++)) {
                            var box = slot.getInnerBounds();
                            graphics.fill(box.x, box.y, box.getMaxX(), box.getMaxY(), 0x40ff0000);
                        }
                    }
                });
    }
}
