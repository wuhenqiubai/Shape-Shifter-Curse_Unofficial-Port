package net.onixary.shapeShifterCurseFabric.additional_power;

import com.google.gson.JsonParser;
import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.Active;
import io.github.apace100.apoli.power.CooldownPower;
import io.github.apace100.apoli.power.PowerTypeRegistry;
import io.github.apace100.apoli.power.VariableIntPower;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import io.github.apace100.apoli.power.ActionOverTimePower;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistries;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistry;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimSystem;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.IPlayerAnimController;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.forms.Form_SikaDeer3;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules.BooleanValue;
import net.minecraft.world.entity.animal.PolarBear;

public class SikaDeerCheck {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void powersLoadForEveryStage(GameTestHelper c) throws Exception {
        var resources = c.getLevel().getServer().getResourceManager();
        for (int stage = 0; stage <= 3; stage++) {
            try (var reader = resources.getResourceOrThrow(identifier("origins/form_sika_deer_" + stage + ".json")).openAsReader()) {
                for (var entry : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("powers")) {
                    var id = ResourceLocation.parse(entry.getAsString());
                    c.assertTrue(PowerTypeRegistry.contains(id), "Missing power: " + id);
                    try (var power = resources.getResourceOrThrow(identifier("powers/" + id.getPath() + ".json")).openAsReader()) {
                        var definition = JsonParser.parseReader(power).getAsJsonObject();
                        if ("apoli:multiple".equals(definition.get("type").getAsString())) {
                            for (var key : definition.keySet()) {
                                if (definition.get(key).isJsonObject() && definition.getAsJsonObject(key).has("type")) {
                                    c.assertTrue(PowerTypeRegistry.contains(identifier(id.getPath() + "_" + key)), "Missing subpower: " + id + "_" + key);
                                }
                            }
                        }
                    }
                }
            }
        }
        c.succeed();
    }

    // Apoli's initial lastUseTime is zero; start after the four-tick guard window.
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, setupTicks = 5)
    public void antlerShieldAnimationFollowsHeldTime(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var holder = PowerHolderComponent.KEY.get(player);
        var animations = (IPlayerAnimController) player;
        var antlerAnimation = AnimRegistries.POWER_ANIM_ANTLER_BLOCK;
        var source = identifier("deer_test");
        var antlers = PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block"));
        var data = new AnimSystem.AnimSystemData(player);
        data.playerForm = RegPlayerForms.SIKA_DEER_3;
        try {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar")), source);
            holder.addPower(antlers, source);
            var raise = (Active) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_raise_antlers")));
            var held = (CooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_held")));
            var upkeep = (ActionOverTimePower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_upkeep")));
            upkeep.tick(); // Arm the interval before the first rising edge.
            c.assertTrue(held.getRemainingTicks() == 0 && animations.shape_shifter_curse$getPowerAnimationID() == null,
                    "No antler guard before activation");
            raise.onUse();
            upkeep.tick();
            c.assertTrue(!player.isUsingItem() && held.getRemainingTicks() > 0, "Antler guard activates without an item");
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID())
                    && AnimRegistry.getPowerDefaultAnim(antlerAnimation) != null
                    && data.playerForm.getPowerAnim(player, data, antlerAnimation).getA(),
                    "Guard starts a registered Power Animation handled by the deer form");
            held.modify(1 - held.getRemainingTicks());
            upkeep.tick();
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID())
                    && data.playerForm.getAnimStateController(player, data, AnimRegistries.ANIM_STATE_WALK) == Form_SikaDeer3.WALK_CONTROLLER,
                    "Guard persists through the last tick without replacing the walking controller");
            held.modify(-1);
            upkeep.tick();
            c.assertTrue(animations.shape_shifter_curse$getPowerAnimationID() == null, "Guard stops when held expires");
            c.assertTrue(data.playerForm.getAnimStateController(player, data, AnimRegistries.ANIM_STATE_BLOCK_SHIELD)
                    == Form_SikaDeer3.SHIELDING_CONTROLLER, "Ordinary shield use still works");

            held.use();
            upkeep.tick();
            animations.shape_shifter_curse$playAnimationLoop(AnimRegistries.POWER_ANIM_ATTACH_SIDE);
            upkeep.tick();
            held.modify(-held.getRemainingTicks());
            upkeep.tick();
            c.assertTrue(AnimRegistries.POWER_ANIM_ATTACH_SIDE.equals(animations.shape_shifter_curse$getPowerAnimationID()),
                    "Upkeep must neither restart the guard nor stop an unrelated animation");

            held.use();
            upkeep.tick();
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID()), "Guard can restart");
            holder.removePower(antlers, source);
            c.assertTrue(animations.shape_shifter_curse$getPowerAnimationID() == null, "Losing the power clears the loop");
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void courageAndSprintThresholds(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var holder = PowerHolderComponent.KEY.get(player);
        var bar = PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar"));
        var source = identifier("deer_test");
        for (var path : new String[]{"brave_bar", "3_brave_melee_up", "3_melee_speed_down", "3_sprint_speed_accelerate"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), source);
        }
        var courage = (VariableIntPower)holder.getPower(bar);
        courage.setValue(500);
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        courage.setValue(501);
        c.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == base + 10, "Kick requires more than half courage");
        c.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - 1.2) < 1e-5, "Final attack speed");
        player.setSprinting(true);
        var timer = (VariableIntPower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_sprint_speed_accelerate_ticks")));
        double sprint = player.getAttributes().getValue(Attributes.MOVEMENT_SPEED);
        for (int t : new int[]{0, 20, 40}) {
            timer.setValue(t);
            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            c.assertTrue(Math.abs(speed / sprint - (1.2 + t * 0.02)) < 1e-5, "Sprint ramp at tick " + t + ": " + speed / sprint);
        }
        player.discard();
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, setupTicks = 21)
    public void forageAndSharedCooldown(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var holder = PowerHolderComponent.KEY.get(player);
        for (var path : new String[]{"forage_cooldown", "2_eat_flora", "2_eat_flora_item"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), identifier("deer_test"));
        }
        var pos = c.absolutePos(new BlockPos(2, 1, 2));
        var world = c.getLevel();
        world.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        world.setBlockAndUpdate(pos, Blocks.LILY_OF_THE_VALLEY.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0);
        var bite = (io.github.apace100.apoli.power.ActionOnBlockUsePower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_2_eat_flora_poison")));
        var cooldown = (io.github.apace100.apoli.power.CooldownPower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_forage_cooldown")));
        c.assertTrue(bite.isActive(), "Grazing available in survival, cooldown=" + cooldown.getRemainingTicks() + ", world time=" + world.getGameTime() + ", game mode=" + player.gameMode.getGameModeForPlayer());
        c.assertTrue(bite.shouldExecute(pos, Direction.UP, InteractionHand.MAIN_HAND, ItemStack.EMPTY), "Lily is forage with an empty main hand");
        player.gameMode.useItemOn(player, world, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        c.assertTrue(world.isEmptyBlock(pos), "The grazed flower was removed");
        c.assertTrue(player.getFoodData().getFoodLevel() == 12 && player.getFoodData().getSaturationLevel() == 2, "Stage 2 forage restores 2 hunger and 2 saturation");
        c.assertTrue(player.hasEffect(MobEffects.POISON), "Lily of the valley poisons the grazing player");
        var pink = new ItemStack(Items.CHERRY_LEAVES);
        var refuse = holder.getPowers(io.github.apace100.apoli.power.PreventItemUsePower.class);
        c.assertTrue(refuse.stream().anyMatch(p -> p.doesPrevent(pink)), "Block grazing also locks item forage");
        cooldown.modify(-20);
        player.removeEffect(MobEffects.POISON);
        net.onixary.shapeShifterCurseFabric.util.CustomEdibleUtils.ReloadPlayerCustomEdible(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, pink);
        c.assertTrue(holder.getPowers(io.github.apace100.apoli.power.PreventItemUsePower.class).stream().noneMatch(p -> p.doesPrevent(pink)), "Forage unlocks after the cooldown");
        pink.finishUsingItem(world, player);
        c.assertTrue(pink.isEmpty() && player.getFoodData().getFoodLevel() == 14 && player.getFoodData().getSaturationLevel() == 4, "One cherry leaf item restores the same nutrition as the block");
        c.assertTrue(player.hasEffect(MobEffects.POISON) && cooldown.getRemainingTicks() == 20, "Cherry leaves apply poison and restart the shared cooldown");
        player.discard(); c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void predatorAmbushResetsAndWaitsForClearArea(GameTestHelper c) throws Exception {
        var world = c.getLevel();
        var player = c.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        // Keep the 32-block scan clear of the other tests' animals.
        var center = c.absolutePos(new BlockPos(4, 48, 4));
        player.setPos(Vec3.atBottomCenterOf(center));
        var area = player.getBoundingBox().inflate(4);
        var floor = BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, -1, 3));
        var walls = BlockPos.betweenClosedStream(center.offset(-1, 0, -1), center.offset(1, 3, 1))
                .filter(p -> p.getX() != center.getX() || p.getZ() != center.getZ())
                .map(BlockPos::immutable).toList();
        var spawning = world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        var previousDifficulty = world.getDifficulty();
        boolean previous = spawning.get();
        spawning.set(true, world.getServer());
        world.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        try {
            for (int stage : new int[]{2, 3}) {
                var id = "form_sika_deer_" + stage + "_predator_spawn";
                var holder = PowerHolderComponent.KEY.get(player);
                holder.addPower(PowerTypeRegistry.get(identifier(id)), identifier("deer_test"));
                var timer = TimerPower.getTimerPower(player, identifier("sika_deer_" + stage + "_ambush"));
                c.assertTrue(timer != null, "Missing ambush timer for stage " + stage);
                var bear = c.spawn(EntityType.POLAR_BEAR, new BlockPos(5, 48, 4));
                try {
                    bear.setPos(player.position().add(0, 32, 0));
                    timer.setTime(timer.maxTime);
                    timer.tick();
                    c.assertTrue(timer.getTime() == 0, "A passive predator at 32 blocks must clear even a full timer");
                    timer.tick();
                    c.assertTrue(timer.getTime() == 0, "No accumulation while a predator is present");
                    bear.setPos(player.position().add(0, 33, 0));
                    timer.tick();
                    c.assertTrue(timer.getTime() == 1, "Time starts from zero once the last predator leaves");
                } finally {
                    bear.discard();
                }

                // Force a full pack on a small platform; keep the real action and its timer binding.
                try (var reader = world.getServer().getResourceManager().getResourceOrThrow(
                        identifier("powers/" + id + ".json")).openAsReader()) {
                    var action = JsonParser.parseReader(reader).getAsJsonObject()
                            .getAsJsonObject("ambush").getAsJsonObject("entity_action");
                    action.addProperty("chance_per_step", 1.0);
                    action.addProperty("min_distance", 1.5);
                    action.addProperty("max_distance", 3.5);
                    action.addProperty("min_count", 2);
                    var types = action.getAsJsonArray("entity_types");
                    types.remove(stage == 2 ? 1 : 0);
                    var spawn = ApoliDataTypes.ENTITY_ACTION.read(action, c.getLevel().registryAccess());
                    timer.setTime(100);
                    player.getRandom().setSeed(42);
                    spawn.accept(player);
                    c.assertTrue(timer.getTime() == 100, "No ground: retain the accumulated chance");
                    floor.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
                    walls.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
                    spawn.accept(player);
                    c.assertTrue(timer.getTime() == 100, "No line of sight: retain the accumulated chance");
                    walls.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                    spawn.accept(player);
                    var wolves = world.getEntitiesOfClass(Wolf.class, area, wolf -> true);
                    c.assertTrue(wolves.size() == 2 && timer.getTime() == 0, "One pack must spawn and reset the timer");
                    for (var wolf : wolves) {
                        c.assertTrue(wolf.getTarget() == player && wolf.hasLineOfSight(player), "Ambushers must see and target the player");
                        var absorption = wolf.getEffect(MobEffects.ABSORPTION);
                        var strength = wolf.getEffect(MobEffects.DAMAGE_BOOST);
                        c.assertTrue(absorption != null && absorption.isInfiniteDuration() && absorption.getAmplifier() == 2
                                && wolf.getAbsorptionAmount() == 12, "Absorption III must grant 12 absorption points at spawn");
                        c.assertTrue(strength != null && strength.isInfiniteDuration() && strength.getAmplifier() == 1,
                                "Each ambusher must have permanent Strength II");
                    }
                    c.assertTrue(wolves.get(0).getEffect(MobEffects.DAMAGE_BOOST) != wolves.get(1).getEffect(MobEffects.DAMAGE_BOOST),
                            "Pack members must have independent effect instances");
                    c.assertTrue(!player.hasEffect(MobEffects.ABSORPTION) && !player.hasEffect(MobEffects.DAMAGE_BOOST),
                            "Spawn effects belong to the predators, not the player");
                    timer.setTime(100);
                    spawn.accept(player);
                    c.assertTrue(timer.getTime() == 0 && world.getEntitiesOfClass(Wolf.class, area, wolf -> true).size() == 2,
                            "An existing pack must block another roll even before the next timer tick");

                    wolves.forEach(Wolf::discard);
                    action.remove("status_effects");
                    timer.setTime(100);
                    ApoliDataTypes.ENTITY_ACTION.read(action, c.getLevel().registryAccess()).accept(player);
                    var unbuffed = world.getEntitiesOfClass(Wolf.class, area, wolf -> true);
                    c.assertTrue(unbuffed.size() == 2 && unbuffed.stream().noneMatch(wolf ->
                                    wolf.hasEffect(MobEffects.ABSORPTION) || wolf.hasEffect(MobEffects.DAMAGE_BOOST)),
                            "Omitting status_effects must still spawn normal mobs");
                } finally {
                    world.getEntitiesOfClass(Wolf.class, area, wolf -> true).forEach(Wolf::discard);
                    walls.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                    floor.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                }
            }
        } finally {
            spawning.set(previous, world.getServer());
            world.getServer().setDifficulty(previousDifficulty, true);
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void courageCountsPursuers(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(c.absoluteVec(new Vec3(1.5, 1, 1.5)));
        var holder = PowerHolderComponent.KEY.get(player);
        for (var path : new String[]{"brave_bar", "predator_brave_down"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), identifier("deer_test"));
        }
        var bar = (VariableIntPower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar")));
        var scan = (ActionOverTimePower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_predator_brave_down_scan")));
        var wolf = c.spawn(EntityType.WOLF, new BlockPos(2, 1, 2));
        var bear = c.spawn(EntityType.POLAR_BEAR, new BlockPos(3, 1, 2));
        wolf.setTarget(player); bear.setTarget(player); bar.setValue(600);
        scan.tick(); // Arm the interval, then evaluate one interval at a time.
        player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getValue() == 500, "Two predators cost 10 courage; no recovery while targeted (actual=" + bar.getValue() + ")");
        wolf.setTarget(null); player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getValue() == 450, "One remaining predator costs 5 courage");
        bear.setTarget(null); player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getValue() == 550, "Recover 10 courage without a pursuer");
        bear.discard(); wolf.discard(); player.discard(); c.succeed();
    }
}
