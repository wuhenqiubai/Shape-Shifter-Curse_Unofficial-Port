package net.onixary.shapeShifterCurseFabric.advancement;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AdvancementCheck {
    private static final List<String> ADVANCEMENTS = List.of(
            "on_transform_sika_deer_0", "on_transform_sika_deer_3", "on_get_altar", "on_get_form_attuner",
            "on_get_ripple_mirror", "on_get_catalyst_core", "on_get_morphscale_catalyst_core");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void advancementPreviews(GameTestHelper context) {
        var manager = context.getLevel().getServer().getAdvancements();
        var root = manager.tree().get(ShapeShifterCurseFabric.identifier("on_enable_mod"));
        context.assertTrue(root != null, "Missing root advancement");
        var completed = new HashSet<String>();
        var shown = new HashSet<String>();
        Runnable refresh = () -> {
            shown.clear();
            AdvancementVisibilityEvaluator.evaluateVisibility(root,
                    node -> completed.contains(node.holder().id().getPath()),
                    (node, visible) -> {
                        String path = node.holder().id().getPath();
                        if (visible && ADVANCEMENTS.contains(path)) shown.add(path);
                    });
        };
        completed.add("on_enable_mod");
        completed.add("on_first_transform_enable_form_list");
        refresh.run();
        var initial = Set.of("on_get_altar", "on_transform_sika_deer_0", "on_transform_sika_deer_3");
        context.assertTrue(shown.equals(initial), "Expected the altar and both deer previews, got " + shown);
        completed.add("on_open_book_of_shape_shifter");
        refresh.run();
        context.assertTrue(shown.equals(initial), "Reading the book must not reveal altar products");
        completed.add("on_get_altar");
        refresh.run();
        context.assertTrue(shown.size() == 6 && !shown.contains("on_get_morphscale_catalyst_core"),
                "Only the rare core should still be hidden");
        completed.add("on_get_catalyst_core");
        refresh.run();
        context.assertTrue(shown.containsAll(ADVANCEMENTS), "A catalyst core reveals the rare core");
        context.assertTrue(manager.get(ShapeShifterCurseFabric.identifier("on_transform_sika_deer_0")).value()
                .display().map(display -> display.getIcon().is(Items.SHORT_GRASS)).orElse(false), "Initial deer icon");
        context.assertTrue(manager.get(ShapeShifterCurseFabric.identifier("on_transform_sika_deer_3")).value()
                .display().map(display -> display.getIcon().is(Items.OXEYE_DAISY)).orElse(false), "Permanent deer icon");
        context.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void transformationAndInventoryCriteria(GameTestHelper context) {
        var player = context.makeMockServerPlayerInLevel();
        try {
            transform(context, player, RegPlayerForms.BAT_0);
            transform(context, player, RegPlayerForms.BAT_3);
            transform(context, player, RegPlayerForms.SIKA_DEER_0, "on_transform_sika_deer_0");
            transform(context, player, RegPlayerForms.SIKA_DEER_1);
            transform(context, player, RegPlayerForms.SIKA_DEER_2);
            transform(context, player, RegPlayerForms.SIKA_DEER_3, "on_transform_sika_deer_3");

            obtain(context, player, RegCustomBlock.ALTAR_BLOCK, "on_get_altar");
            obtain(context, player, RegCustomBlock.FORM_ATTUNER_BLOCK, "on_get_form_attuner");
            obtain(context, player, RegCustomItem.RIPPLE_MIRROR, "on_get_ripple_mirror");
            obtain(context, player, RegCustomItem.MORPHSCALE_CORE);
            for (var core : List.of(RegCustomItem.JUNGLE_CATALYST_CORE, RegCustomItem.WEB_CATALYST_CORE,
                    RegCustomItem.FROST_CATALYST_CORE, RegCustomItem.FOXFIRE_CATALYST_CORE,
                    RegCustomItem.SURGE_CATALYST_CORE, RegCustomItem.DUNE_CATALYST_CORE, RegCustomItem.NIGHT_CATALYST_CORE)) {
                obtain(context, player, core, "on_get_catalyst_core");
            }
            obtain(context, player, RegCustomItem.MORPHSCALE_CATALYST_CORE,
                    "on_get_catalyst_core", "on_get_morphscale_catalyst_core");
        } finally {
            player.discard();
        }
        context.succeed();
    }

    private static void transform(GameTestHelper context, ServerPlayer player, IForm form, String... expected) {
        ShapeShifterCurseFabric.ON_TRANSFORM_FORM.trigger(player, form.getFormID());
        checkAwards(context, player, form.getFormID().toString(), expected);
    }

    private static void obtain(GameTestHelper context, ServerPlayer player, ItemLike item, String... expected) {
        player.getInventory().setItem(0, new ItemStack(item));
        player.inventoryMenu.broadcastChanges();
        checkAwards(context, player, item.asItem().toString(), expected);
    }

    private static void checkAwards(GameTestHelper context, ServerPlayer player, String source, String... expected) {
        var loader = context.getLevel().getServer().getAdvancements();
        var tracker = player.getAdvancements();
        var awarded = new HashSet<String>();
        for (String path : ADVANCEMENTS) {
            AdvancementHolder advancement = loader.get(ShapeShifterCurseFabric.identifier(path));
            context.assertTrue(advancement != null, "Missing advancement: " + path);
            var progress = tracker.getOrStartProgress(advancement);
            if (progress.isDone()) awarded.add(path);
            // Each core must unlock its advancement on its own.
            List<String> obtained = new ArrayList<>();
            progress.getCompletedCriteria().forEach(obtained::add);
            for (String key : obtained) tracker.revoke(advancement, key);
        }
        var wanted = Set.of(expected);
        context.assertTrue(awarded.equals(wanted), source + ": expected " + wanted + ", got " + awarded);
    }
}
