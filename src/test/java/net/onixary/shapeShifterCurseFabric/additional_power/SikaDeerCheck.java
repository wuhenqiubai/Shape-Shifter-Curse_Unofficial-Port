package net.onixary.shapeShifterCurseFabric.additional_power;

import com.google.gson.JsonParser;
import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.mana.ManaRegistries;
import net.onixary.shapeShifterCurseFabric.mana.ManaUtils;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistries;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistry;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimSystem;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.IPlayerAnimController;
import net.onixary.shapeShifterCurseFabric.player_form.NormalForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.forms.Form_SikaDeer3;
import virtuoel.pehkui.api.ScaleTypes;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.identifier;

@SuppressWarnings("removal")
public class SikaDeerCheck {
    private static ServerPlayer createMockSurvivalPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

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

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void independentHitboxHeight(GameTestHelper c) {
        var player = createMockSurvivalPlayer(c);
        try {
            var form = new NormalForm(identifier("deer_scale_test"));
            var eyes = ScaleTypes.EYE_HEIGHT.getScaleData(player);
            var hitbox = ScaleTypes.HITBOX_HEIGHT.getScaleData(player);
            float scale = 4f / 3f;
            NormalForm.NORMAL_SCALE_FUNC_BUILDER.apply(scale, 0.75f).accept(player);
            c.assertTrue(eyes.getBaseScale() == 0.75f && hitbox.getBaseScale() == 0.75f,
                    "The legacy builder applies the eye multiplier to both heights");

            RegPlayerForms.SIKA_DEER_2.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).height() - 2.3f) < 1e-5f,
                    "Stage 2 standing hitbox is 2.3 blocks tall");
            c.assertTrue(Math.abs(player.getEyeHeight(Pose.STANDING) - 1.62f) < 1e-5f, "Stage 2 eye height");

            RegPlayerForms.SIKA_DEER_3.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).height() - 2.0f) < 1e-5f,
                    "Stage 3 standing hitbox is 2 blocks tall");
            c.assertTrue(Math.abs(player.getEyeHeight(Pose.STANDING) - 1.62f) < 1e-5f, "Stage 3 eye height");
            c.assertTrue(ScaleTypes.WIDTH.getScaleData(player).getBaseScale() == scale
                    && ScaleTypes.HEIGHT.getScaleData(player).getBaseScale() == scale, "Keep the overall scale");

            form.applyScaleFunc(scale, 0.75f).applyScale(player);
            c.assertTrue(hitbox.getBaseScale() == 0.75f, "Two arguments restore the shared multiplier");
            NormalForm.RESET_SCALE_FUNC.accept(player);
            c.assertTrue(eyes.getBaseScale() == 1f && hitbox.getBaseScale() == 1f, "Reset both heights");
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void hoofstepsOnlyWhileSprinting(GameTestHelper c) {
        var player = createMockSurvivalPlayer(c);
        var holder = PowerHolderComponent.KEY.get(player);
        var source = identifier("deer_test");
        var steps = PowerTypeRegistry.get(identifier("form_sika_deer_sprint_step_sound"));
        var mute = PowerTypeRegistry.get(identifier("no_step_sound"));
        try {
            holder.addPower(steps, source);
            c.assertTrue(NoStepSoundPower.getActive(player) == null, "Walking keeps the ground's step sound");
            player.setSprinting(true);
            var power = NoStepSoundPower.getActive(player);
            c.assertTrue(power != null && power.replacementSound == SoundEvents.GOAT_STEP,
                    "Sprinting replaces the ground sound with a goat step");
            c.assertTrue(power.replacementVolume > 0.15f, "Deer hoofsteps use a louder mix than vanilla goat steps");
            holder.addPower(mute, source);
            c.assertTrue(NoStepSoundPower.getActive(player) == holder.getPower(mute)
                    && !NoStepSoundPower.getActive(player).playReplacement(), "A silent power still mutes steps");
            holder.removePower(mute, source);
            player.setSprinting(false);
            c.assertTrue(NoStepSoundPower.getActive(player) == null, "Stopping the sprint restores ground sounds");
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void moonlightIgnoresLeavesAndBriefChanges(GameTestHelper c) {
        var world = c.getLevel();
        var canopy = c.absolutePos(new BlockPos(2, 72, 2));
        var roof = canopy.east();
        var cave = canopy.east(2);
        var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        // The standing player's eyes are one block above the feet.
        var blocks = java.util.Map.of(canopy.above(17), leaves,
                roof.above(4), leaves, roof.above(9), Blocks.STONE.defaultBlockState(),
                cave.above(4), leaves, cave.above(20), Blocks.STONE.defaultBlockState());
        blocks.forEach(world::setBlockAndUpdate);
        c.runAfterDelay(10, () -> {
            var player = c.makeMockServerPlayerInLevel();
            long previousTime = world.getDayTime();
            try {
                world.setDayTime(18000);
                player.setPos(Vec3.atBottomCenterOf(canopy));
                var holder = PowerHolderComponent.KEY.get(player);
                var type = PowerTypeRegistry.get(identifier("form_sika_deer_night_vision"));
                holder.addPower(type, identifier("deer_test"));
                var vision = (NightVisionPower) holder.getPower(type);
                vision.tick();
                c.assertTrue(!world.canSeeSky(canopy) && vision.isActive() && vision.getStrength() == 1,
                        "A canopy 16 blocks above the head allows full moonlight vision immediately");

                player.setPos(Vec3.atBottomCenterOf(roof));
                for (int i = 0; i < 99; i++) vision.tick();
                c.assertTrue(vision.isActive(), "A brief obstruction must not interrupt night vision");
                player.setPos(Vec3.atBottomCenterOf(canopy));
                vision.tick();
                player.setPos(Vec3.atBottomCenterOf(cave));
                for (int i = 0; i < 99; i++) vision.tick();
                c.assertTrue(vision.isActive(), "Returning to a canopy resets the interruption timer");
                vision.tick();
                c.assertTrue(!vision.isActive(), "Leaves under a cave ceiling cannot grant night vision");

                player.setPos(Vec3.atBottomCenterOf(canopy.west()));
                for (int i = 0; i < 99; i++) vision.tick();
                c.assertTrue(!vision.isActive(), "Reactivation also requires 100 consecutive ticks");
                vision.tick();
                c.assertTrue(vision.isActive(), "Open sky at night restores vision");
                player.setPos(Vec3.atBottomCenterOf(roof));
                for (int i = 0; i < 100; i++) vision.tick();
                c.assertTrue(!vision.isActive(), "A solid roof among leaves blocks moonlight");
                world.setDayTime(6000);
                player.setPos(Vec3.atBottomCenterOf(canopy));
                for (int i = 0; i < 100; i++) vision.tick();
                c.assertTrue(!vision.isActive(), "Leaves do not grant daytime night vision");
            } finally {
                world.setDayTime(previousTime);
                player.discard();
                blocks.keySet().forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            }
            c.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void onlySaddleMountsAreBlocked(GameTestHelper c) {
        var restriction = PowerTypeRegistry.get(identifier("no_saddle_riding"));
        var source = identifier("deer_test");
        for (var type : new EntityType<?>[]{EntityType.HORSE, EntityType.DONKEY, EntityType.MULE,
                EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE, EntityType.CAMEL, EntityType.PIG, EntityType.STRIDER,
                EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.BOAT, EntityType.CHEST_BOAT, EntityType.MINECART}) {
            var player = createMockSurvivalPlayer(c);
            var vehicle = c.spawn(type, new BlockPos(2, 1, 2));
            try {
                if (type == EntityType.PIG || type == EntityType.STRIDER) {
                    ((Saddleable) vehicle).equipSaddle(new ItemStack(Items.SADDLE), SoundSource.PLAYERS);
                }
                var holder = PowerHolderComponent.KEY.get(player);
                holder.addPower(restriction, source);
                boolean allowed = type == EntityType.LLAMA || type == EntityType.TRADER_LLAMA
                        || type == EntityType.BOAT || type == EntityType.CHEST_BOAT || type == EntityType.MINECART;
                c.assertTrue(player.startRiding(vehicle) == allowed, "Mounting with restriction: " + type);
                if (!allowed) {
                    holder.removePower(restriction, source);
                    c.assertTrue(player.startRiding(vehicle), "Removing the power restores riding: " + type);
                    holder.addPower(restriction, source);
                }
                player.rideTick();
                c.assertTrue(player.isPassenger() == allowed, "Restriction while riding: " + type);
            } finally {
                player.discard();
                vehicle.discard();
            }
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void saddleRestrictionInMultipleFollowsCondition(GameTestHelper c) {
        var player = createMockSurvivalPlayer(c);
        var horse = c.spawn(EntityType.HORSE, new BlockPos(2, 1, 2));
        try {
            var multiple = PowerTypeRegistry.get(ResourceLocation.fromNamespaceAndPath("ssc-altar-checks", "conditional_mount"));
            PowerHolderComponent.KEY.get(player).addPower(multiple, identifier("deer_test"));
            player.getFoodData().setFoodLevel(9);
            c.assertTrue(!player.startRiding(horse), "Active subpower blocks mounting independently of its ID");
            player.getFoodData().setFoodLevel(10);
            c.assertTrue(player.startRiding(horse), "Inactive subpower allows mounting");
            player.getFoodData().setFoodLevel(9);
            player.rideTick();
            c.assertTrue(!player.isPassenger(), "Reactivating the subpower dismounts the rider");
        } finally {
            player.discard();
            horse.discard();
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
            var raise = (ActiveCooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_raise_antlers")));
            c.assertTrue(raise.getKey().key.equals("key.shape-shifter-curse.active_skill_2") && raise.getKey().continuous,
                    "Holding ability key 2 maintains the antler guard");
            var held = (CooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_held")));
            var upkeep = (ActionOverTimePower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_upkeep")));
            upkeep.tick(); // Arm the interval before the first rising edge.
            c.assertTrue(held.getRemainingTicks() == 0 && animations.shape_shifter_curse$getPowerAnimationID() == null,
                    "No antler guard before activation");
            var courage = ManaUtils.getManaComponent(player);
            courage.setMana(25);
            c.assertTrue(!raise.isActive(), "Exactly 25 courage cannot raise the antlers");
            courage.setMana(33);
            raise.onUse();
            upkeep.tick();
            c.assertTrue(courage.getMana() == 32.6, "Antler guard costs 0.4 courage per tick");
            c.assertTrue(!player.isUsingItem() && held.getRemainingTicks() > 0, "Antler guard activates without an item");
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID())
                            && AnimRegistry.getPowerDefaultAnim(antlerAnimation) != null
                            && data.playerForm.getPowerAnim(player, data, antlerAnimation).getA(),
                    "Guard starts a registered Power Animation handled by the deer form");
            for (int i = 1; i < 20; i++) upkeep.tick();
            c.assertTrue(courage.getMana() == 25 && !raise.isActive(), "A second of guarding stops at the threshold");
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
    public void courageManaLifecycle(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        try {
            var holder = PowerHolderComponent.KEY.get(player);
            var type = PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar"));
            var source = identifier("deer_test");
            holder.addPower(type, source);
            var power = (ManaTypePower)holder.getPower(type);
            var mana = ManaUtils.getManaComponent(player);
            c.assertTrue(ManaRegistries.SIKA_DEER_COURAGE.equals(mana.getManaTypeID())
                    && mana.getMaxMana() == 100 && mana.getMana() == 100, "Courage starts full");
            mana.consumeMana(5);
            power.onAdded();
            c.assertTrue(mana.getMana() == 95 && mana.getManaRegen() == 0, "No refill on reload or passive mana regen");
            holder.removePower(type, source);
            c.assertTrue(!mana.isEnabled(), "Removing the deer power releases the mana type");
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void courageRegenExtension(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var handler = ManaRegistries.getManaHandlerOrDefault(ManaRegistries.SIKA_DEER_COURAGE);
        var originalInit = handler.getOnServerInit();
        try {
            handler.setOnServerInit(originalInit.andThen((component, owner) ->
                    ManaUtils.addRegenManaModifier(owner, identifier("deer_test_regen"), new ManaUtils.Modifier(1, 1, 0), false)));
            var mana = ManaUtils.getManaComponent(player);
            mana.setManaTypeID(ManaRegistries.SIKA_DEER_COURAGE);
            mana.setMana(95);
            mana.tick();
            c.assertTrue(mana.getMana() == 96, "Extensions can add courage regen on init");
            mana.setManaTypeID(ManaRegistries.DP_MANA);
            c.assertTrue(mana.getManaRegen() == 0, "Courage regen must not leak into datapack mana");
        } finally {
            handler.setOnServerInit(originalInit);
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void courageAndSprintThresholds(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var holder = PowerHolderComponent.KEY.get(player);
        var source = identifier("deer_test");
        for (var path : new String[]{"brave_bar", "3_brave_melee_up", "3_brave_fear", "3_melee_speed_down", "3_sprint_speed_accelerate"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), source);
        }
        var courage = ManaUtils.getManaComponent(player);
        var fear = holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_brave_fear_fear")));
        courage.setMana(4.9);
        c.assertTrue(fear.isActive(), "Fear below five courage");
        courage.setMana(5);
        c.assertTrue(!fear.isActive(), "No fear at five courage");
        courage.setMana(50);
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        courage.setMana(50.1);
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
        c.assertTrue(player.getFoodData().getFoodLevel() == 11 && player.getFoodData().getSaturationLevel() == 1, "Stage 2 forage restores 1 hunger and 1 saturation");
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
        c.assertTrue(pink.isEmpty() && player.getFoodData().getFoodLevel() == 12 && player.getFoodData().getSaturationLevel() == 2, "One cherry leaf item restores the same nutrition as the block");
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
        world.getServer().setDifficulty(Difficulty.NORMAL, true);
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
        var bar = ManaUtils.getManaComponent(player);
        var scan = (ActionOverTimePower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_predator_brave_down_scan")));
        var wolf = c.spawn(EntityType.WOLF, new BlockPos(2, 1, 2));
        var bear = c.spawn(EntityType.POLAR_BEAR, new BlockPos(3, 1, 2));
        wolf.setTarget(player); bear.setTarget(player); bar.setMana(60);
        scan.tick(); // Arm the interval, then evaluate one interval at a time.
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 50, "Two predators cost 10 courage; no recovery while targeted");
        wolf.setTarget(null);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 45, "One remaining predator costs 5 courage");
        bear.setTarget(null);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 50, "Recover 5 courage without a pursuer");

        holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block")), identifier("deer_test"));
        var held = (CooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_held")));
        held.use();
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 50, "Antler guard pauses natural recovery without a pursuer");
        wolf.setTarget(player);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 45, "Predators still drain courage during antler guard");
        wolf.setTarget(null);
        held.modify(-held.getRemainingTicks());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(player.isUsingItem() && bar.getMana() == 50, "Recovery resumes with only a vanilla shield raised");
        bar.setManaTypeID(ManaRegistries.WEB_RESOURCE);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 50, "Courage recovery cannot refill a different mana type");
        wolf.setTarget(player);
        player.tickCount += 20;
        scan.tick();
        c.assertTrue(bar.getMana() == 50, "Pursuit cannot consume a different mana type");
        bear.discard();
        wolf.discard();
        player.discard();
        c.succeed();
    }
}
