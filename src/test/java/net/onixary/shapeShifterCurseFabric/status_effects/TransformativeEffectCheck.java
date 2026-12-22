package net.onixary.shapeShifterCurseFabric.status_effects;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;

public class TransformativeEffectCheck {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void milkPreservesVanillaTransformativeInstance(GameTestHelper context) {
        var player = context.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        FormUtils.setForm(player, RegPlayerForms.ORIGINAL_SHIFTER);

        // Vanilla sources such as /effect give use a plain StatusEffectInstance.
        var effect = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(RegTStatusEffect.TO_BAT_0_EFFECT);
        var curse = new MobEffectInstance(effect, 600);
        context.assertTrue(player.addEffect(curse), "Transformation effect applied");
        context.assertTrue(player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600)), "Speed applied");

        new ItemStack(Items.MILK_BUCKET).finishUsingItem(context.getLevel(), player);
        context.assertTrue(player.getEffect(effect) == curse, "Milk preserves the original transformation instance");
        context.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "Milk still clears ordinary effects");

        new ItemStack(Items.GOLDEN_APPLE).finishUsingItem(context.getLevel(), player);
        context.assertTrue(!player.hasEffect(effect), "A golden apple still cures the transformation");
        player.discard();
        context.succeed();
    }
}
