package net.onixary.shapeShifterCurseFabric.additional_power;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer.TransformativeDeerEntity;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.mana.ManaRegistries;
import net.onixary.shapeShifterCurseFabric.mana.ManaUtils;
import net.onixary.shapeShifterCurseFabric.minion.MinionRegister;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistries;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimRegistry;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimSystem;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.IPlayerAnimController;
import net.onixary.shapeShifterCurseFabric.player_form.DynamicForm;
import net.onixary.shapeShifterCurseFabric.player_form.NormalForm;
import net.onixary.shapeShifterCurseFabric.player_form.NormalGroup;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.forms.Form_SikaDeer3;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import net.onixary.shapeShifterCurseFabric.status_effects.RegTStatusEffect;
import virtuoel.pehkui.api.ScaleTypes;

import java.util.List;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.T_DEER;
import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.identifier;

@SuppressWarnings("removal")
public class SikaDeerCheck {
    private static final Holder<MobEffect> SIKA_DEER_TRANSFORM = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(RegTStatusEffect.TO_SIKA_DEER_0_EFFECT);

    private static Player createMockSurvivalPlayer(GameTestHelper helper) {
        return helper.makeMockPlayer(GameType.SURVIVAL);
    }

    private static ServerPlayer createMockSurvivalServerPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(java.util.UUID.randomUUID(), "test-mock-player");
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void deerStagesShareCommissionCredit(GameTestHelper c) {
        var credit = Component.translatableWithFallback("codex.form_group.shape-shifter-curse.sika_deer_form.commission", "");
        c.assertTrue(RegPlayerForms.SIKA_DEER_FORM.isCommisionForm(), "The sika deer group is commissioned");
        for (var form : List.of(RegPlayerForms.SIKA_DEER_0, RegPlayerForms.SIKA_DEER_1,
                RegPlayerForms.SIKA_DEER_2, RegPlayerForms.SIKA_DEER_3)) {
            c.assertTrue(form.getFormGroup() == RegPlayerForms.SIKA_DEER_FORM && credit.equals(form.getCommissionText()),
                    "Expected the shared sika deer credit for " + form.getFormID());
        }
        var ordinary = new NormalForm(identifier("commission_test_form"));
        c.assertTrue(Component.empty().equals(ordinary.getCommissionText()), "Ungrouped forms have no commission credit");
        var group = new NormalGroup(identifier("commission_test_group")).registerForm(1, 1, ordinary);
        c.assertTrue(!group.isCommisionForm() && Component.empty().equals(ordinary.getCommissionText()),
                "A new group has no commission credit by default");
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void spiritIgnoresCombatButAllowsCleanup(GameTestHelper c) {
        var deer = c.spawn(T_DEER, new BlockPos(2, 1, 2));
        var wolf = c.spawn(EntityType.WOLF, new BlockPos(3, 1, 2));
        var player = c.makeMockServerPlayerInLevel();
        try {
            var sources = deer.damageSources();
            c.assertTrue(!deer.isAttackable() && !deer.hurt(sources.mobAttack(wolf), 30)
                    && !deer.hurt(sources.playerAttack(player), 30) && !deer.hurt(sources.lava(), 30)
                    && deer.getHealth() == deer.getMaxHealth(), "Combat and environmental damage must fail");
            c.assertTrue(!wolf.canAttack(deer) && !TargetingConditions.forCombat().test(wolf, deer),
                    "Combat AI skips the spirit");
            c.assertTrue(deer.isPushable(), "Physical pushes are independent of combat targeting");
            c.assertTrue(!deer.isInvulnerableTo(sources.fellOutOfWorld()), "Void cleanup remains available");
            // TestContext.spawnEntity marks mobs persistent, so create a wild spirit directly.
            player.setGameMode(GameType.SURVIVAL);
            var edge = T_DEER.create(c.getLevel());
            edge.setPos(player.position().add(0, 160, 0));
            edge.checkDespawn();
            c.assertTrue(!edge.isRemoved(), "A newly loaded spirit survives at the simulation edge");
            edge.tickCount = 120 * 20;
            edge.checkDespawn();
            c.assertTrue(edge.isRemoved(), "Normal distance cleanup resumes after two minutes");
            var wild = T_DEER.create(c.getLevel());
            wild.setPos(player.position().add(0, 500, 0));
            wild.checkDespawn();
            c.assertTrue(wild.isRemoved(), "A distant wild spirit despawns");
            deer.setPos(wild.position());
            deer.checkDespawn();
            c.assertTrue(!deer.isRemoved(), "Persistent spirits stay");
            deer.kill();
            c.assertTrue(!deer.isAlive(), "The /kill damage source still kills the spirit");
        } finally {
            deer.discard();
            wolf.discard();
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void spiritResonanceIsOncePerPlayer(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var deer = c.spawn(T_DEER, new BlockPos(2, 1, 2));
        deer.setNoAi(true);
        deer.setNoGravity(true);
        var hints = new java.util.ArrayList<ClientboundSystemChatPacket>();
        var original = player.connection;
        player.connection = new ServerGamePacketListenerImpl(c.getLevel().getServer(),
                new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet, PacketSendListener listener) {
                if (packet instanceof ClientboundSystemChatPacket msg && !msg.overlay()
                        && msg.content().getContents() instanceof TranslatableContents text
                        && text.getKey().equals("info.shape-shifter-curse.deer_resonance")) hints.add(msg);
            }
        };
        try {
            player.setPos(deer.position().add(1.5, 0, 0));
            FormUtils.setForm(player, RegPlayerForms.SIKA_DEER_2);
            deer.tick();
            player.interactOn(deer, InteractionHand.MAIN_HAND);
            c.assertTrue(hints.isEmpty() && !player.hasEffect(SIKA_DEER_TRANSFORM),
                    "Other forms neither hear the hint nor receive the effect");
            FormUtils.setForm(player, RegPlayerForms.ORIGINAL_SHIFTER);
            player.setPos(deer.position().add(4.01, 0, 0));
            deer.tick();
            c.assertTrue(hints.isEmpty(), "No hint beyond four blocks");
            player.setPos(deer.position().add(4, 0, 0));
            deer.tick();
            deer.tick();
            c.assertTrue(hints.size() == 1 && !player.hasEffect(SIKA_DEER_TRANSFORM),
                    "Entering the four-block radius sends a single chat hint, not an effect");
            var data = new CompoundTag();
            PlayerFormComponent.COMPONENT.get(player).writeToNbt(data, c.getLevel().registryAccess());
            var restored = new PlayerFormComponent(player);
            restored.readFromNbt(data, c.getLevel().registryAccess());
            c.assertTrue(restored.seenDeerResonance, "The hint survives save/load");
            player.setPos(deer.position().add(6, 0, 0));
            deer.tick();
            player.setPos(deer.position().add(2, 0, 0));
            deer.tick();
            c.assertTrue(hints.size() == 1, "Re-entering does not repeat the hint");
        } finally {
            player.connection = original;
            player.discard();
            deer.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void spiritOnlyInterceptsInteractionRays(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var deer = c.spawn(T_DEER, new Vec3(2, 1, 2));
        var cow = c.spawn(EntityType.COW, new Vec3(3.5, 1, 2));
        var arrow = new Arrow(c.getLevel(), player, new ItemStack(Items.ARROW), null);
        try {
            player.setPos(deer.position().add(-1.5, 0, 0));
            FormUtils.setForm(player, RegPlayerForms.ORIGINAL_SHIFTER);
            var start = player.position().add(0, 0.8, 0);
            var end = start.add(3, 0, 0);
            var attack = ProjectileUtil.getEntityHitResult(player, start, end, new AABB(start, end).inflate(1),
                    e -> !e.isSpectator() && e.isPickable(), 9);
            c.assertTrue(attack != null && attack.getEntity() == cow, "Crosshair selects the cow behind the spirit");
            var use = TransformativeDeerEntity.interactionTarget(player, start, attack, 3);
            c.assertTrue(use instanceof EntityHitResult hit && hit.getEntity() == deer,
                    "Right-click can still reach the spirit");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RegCustomItem.MOONDUST_MATRIX));
            player.interactOn(deer, InteractionHand.MAIN_HAND);
            player.interactOn(deer, InteractionHand.OFF_HAND);
            c.assertTrue(!player.hasEffect(SIKA_DEER_TRANSFORM),
                    "Holding the matrix does not trigger a touch through the empty off hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            c.assertTrue(player.interactOn(deer, InteractionHand.MAIN_HAND).consumesAction()
                            && player.hasEffect(SIKA_DEER_TRANSFORM),
                    "An empty-hand touch directly grants the sika deer transformation effect");
            var wall = new BlockHitResult(start.add(0.5, 0, 0), Direction.WEST, BlockPos.containing(start), false);
            c.assertTrue(TransformativeDeerEntity.interactionTarget(player, start, wall, 3) == wall,
                    "Interaction cannot pass through a nearer block");
            arrow.setPos(start);
            arrow.setDeltaMovement(3, 0, 0);
            arrow.tick();
            c.assertTrue(cow.getHealth() < cow.getMaxHealth() && deer.getHealth() == deer.getMaxHealth(),
                    "An arrow passes through the spirit and damages the cow");
        } finally {
            arrow.discard();
            deer.discard();
            cow.discard();
            player.discard();
        }
        c.succeed();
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
            float legacyScale = 4f / 3f;
            NormalForm.NORMAL_SCALE_FUNC_BUILDER.apply(legacyScale, 0.75f).accept(player);
            c.assertTrue(eyes.getBaseScale() == 0.75f && hitbox.getBaseScale() == 0.75f,
                    "The legacy builder applies the eye multiplier to both heights");

            RegPlayerForms.SIKA_DEER_0.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).height() - 1.8f) < 1e-5f,
                    "Stage 0 keeps the vanilla standing hitbox");
            RegPlayerForms.SIKA_DEER_1.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).height() - 2.0f) < 1e-5f,
                    "Stage 1 standing hitbox is 2 blocks tall");
            RegPlayerForms.SIKA_DEER_2.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).height() - 2.3f) < 1e-5f,
                    "Stage 2 standing hitbox is 2.3 blocks tall");
            c.assertTrue(Math.abs(player.getEyeHeight(Pose.STANDING) - 1.62f * 1.1f) < 1e-5f, "Stage 2 eye height");

            RegPlayerForms.SIKA_DEER_3.applyScale(player);
            var standing = player.getDimensions(Pose.STANDING);
            c.assertTrue(Math.abs(standing.height() - 1.8f) < 1e-5f && Math.abs(standing.width() - 0.8f) < 1e-5f,
                    "Stage 3 standing hitbox is 0.8 blocks wide and 1.8 blocks tall");
            var box = player.getBoundingBox();
            c.assertTrue(Math.abs(box.getXsize() - 0.8) < 1e-5 && Math.abs(box.getZsize() - 0.8) < 1e-5,
                    "The active collision box widens on both horizontal axes");
            c.assertTrue(eyes.getBaseScale() == 0.93f && RegPlayerForms.SIKA_DEER_3.getEyeScale() == 0.93f,
                    "Stage 3 uses the same Pehkui and first-person eye scale");
            c.assertTrue(Math.abs(player.getEyeHeight(Pose.STANDING) - 1.62f * 0.93f) < 1e-5f, "Stage 3 eye height");
            c.assertTrue(ScaleTypes.WIDTH.getScaleData(player).getBaseScale() == 1f
                    && ScaleTypes.HEIGHT.getScaleData(player).getBaseScale() == 1f,
                    "Hitbox width must not scale the player model");

            form.applyScaleFunc(legacyScale, 0.75f).applyScale(player);
            var width = ScaleTypes.HITBOX_WIDTH.getScaleData(player);
            c.assertTrue(hitbox.getBaseScale() == 0.75f && width.getBaseScale() == 1f,
                    "Two arguments restore the shared height multiplier and clear the extra width");
            form.applyScaleFunc(0.5f, 1f, 1f, 1.5f).applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).width() - 0.45f) < 1e-5f,
                    "Hitbox width multiplies the already scaled width");
            RegPlayerForms.SIKA_DEER_2.applyScale(player);
            c.assertTrue(Math.abs(player.getDimensions(Pose.STANDING).width() - 0.6f) < 1e-5f,
                    "Three arguments restore the default width");
            RegPlayerForms.SIKA_DEER_3.applyScale(player);
            new DynamicForm(identifier("deer_width_test"), JsonParser.parseString("""
                    {"originLayerID":"origins:origin","originID":"shape-shifter-curse:form_deer_width_test"}
                    """).getAsJsonObject()).applyScale(player);
            c.assertTrue(width.getBaseScale() == 1f, "Dynamic forms do not inherit the extra width");
            RegPlayerForms.SIKA_DEER_3.applyScale(player);
            NormalForm.RESET_SCALE_FUNC.accept(player);
            c.assertTrue(eyes.getBaseScale() == 1f && hitbox.getBaseScale() == 1f && width.getBaseScale() == 1f,
                    "Reset both heights and hitbox width");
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
                c.assertTrue(!world.canSeeSky(canopy) && vision.isActive() && vision.getStrength() == 0.4F,
                        "A canopy 16 blocks above the head allows the configured moonlight vision immediately");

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
    public void moonlightDistinguishesWadingFromSubmersion(GameTestHelper c) {
        var world = c.getLevel();
        var surface = c.absolutePos(new BlockPos(2, 80, 2));
        var pool = new java.util.ArrayList<BlockPos>();
        pool.add(surface.below(2));
        for (var side : Direction.Plane.HORIZONTAL) {
            pool.add(surface.relative(side));
            pool.add(surface.below().relative(side));
        }
        pool.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState()));
        world.setBlockAndUpdate(surface.below(), Blocks.WATER.defaultBlockState());
        world.setBlockAndUpdate(surface, Blocks.WATER.defaultBlockState());
        c.runAfterDelay(10, () -> {
            var player = c.makeMockServerPlayerInLevel();
            long previousTime = world.getDayTime();
            try {
                world.setDayTime(18000);
                player.setPos(Vec3.atBottomCenterOf(surface));
                player.baseTick();
                var holder = PowerHolderComponent.KEY.get(player);
                var type = PowerTypeRegistry.get(identifier("form_sika_deer_night_vision"));
                holder.addPower(type, identifier("deer_test"));
                var vision = (NightVisionPower) holder.getPower(type);
                for (int i = 0; i < 101; i++) vision.tick();
                c.assertTrue(player.isInWater() && !player.isEyeInFluid(FluidTags.WATER)
                        && !world.canSeeSky(surface) && vision.isActive(), "Wading leaves moonlight vision active");

                player.setPos(Vec3.atBottomCenterOf(surface.below()));
                player.baseTick();
                for (int i = 0; i < 99; i++) vision.tick();
                c.assertTrue(player.isEyeInFluid(FluidTags.WATER) && vision.isActive(), "Brief dips keep night vision");
                vision.tick();
                c.assertTrue(!vision.isActive(), "Submersion interrupts vision after 100 ticks");
                player.setPos(Vec3.atBottomCenterOf(surface));
                player.baseTick();
                for (int i = 0; i < 100; i++) vision.tick();
                c.assertTrue(vision.isActive(), "Surfacing restores vision while the feet are still in water");
            } finally {
                world.setDayTime(previousTime);
                player.discard();
                world.setBlockAndUpdate(surface, Blocks.AIR.defaultBlockState());
                world.setBlockAndUpdate(surface.below(), Blocks.AIR.defaultBlockState());
                pool.forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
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
                c.assertTrue(NoSaddleRidingPower.shouldSuppressMountSwing(player, vehicle, InteractionHand.MAIN_HAND) == !allowed,
                        "Only restricted mounts suppress the empty-hand swing: " + type);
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
            horse.setTamed(true);
            c.assertTrue(NoSaddleRidingPower.shouldSuppressMountSwing(player, horse, InteractionHand.MAIN_HAND),
                    "Blocked riding suppresses the swing even before saddling a horse");
            for (var item : new Item[]{Items.WHEAT, Items.SADDLE, Items.IRON_HORSE_ARMOR, Items.LEAD}) {
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item));
                c.assertTrue(!NoSaddleRidingPower.shouldSuppressMountSwing(player, horse, InteractionHand.OFF_HAND),
                        "Keep the offhand interaction animation for " + item);
            }
            player.setShiftKeyDown(true);
            c.assertTrue(!NoSaddleRidingPower.shouldSuppressMountSwing(player, horse, InteractionHand.MAIN_HAND),
                    "Opening the horse inventory still swings");
            player.setShiftKeyDown(false);
            c.assertTrue(!player.startRiding(horse), "Active subpower blocks mounting independently of its ID");
            player.getFoodData().setFoodLevel(10);
            c.assertTrue(!NoSaddleRidingPower.shouldSuppressMountSwing(player, horse, InteractionHand.MAIN_HAND),
                    "Inactive subpower restores the swing");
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

    // Apoli's initial lastUseTime is zero; start after the initial guard window.
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, setupTicks = 5)
    public void antlerShieldAnimationFollowsHeldTime(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var target = c.spawn(EntityType.COW, new BlockPos(2, 1, 2));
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
            var guard = (VirtualShieldPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_guard")));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RegCustomItem.THORN_ANTLER_RING));
            c.assertTrue(guard.getThornsLevel() == 0, "Holding the ring does not count as wearing it");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            upkeep.tick(); // Arm the interval before the first rising edge.
            c.assertTrue(held.getRemainingTicks() == 0 && animations.shape_shifter_curse$getPowerAnimationID() == null,
                    "No antler guard before activation");
            var courage = ManaUtils.getManaComponent(player);
            courage.setMana(25);
            c.assertTrue(!raise.isActive(), "Exactly 25 courage cannot raise the antlers");
            courage.setMana(33);
            var shield = new ItemStack(Items.SHIELD);
            player.setItemInHand(InteractionHand.OFF_HAND, shield);
            player.startUsingItem(InteractionHand.OFF_HAND);
            raise.onUse();
            c.assertTrue(player.isUsingItem() && held.getRemainingTicks() == 0, "Item use prevents raising the antlers");
            player.stopUsingItem();
            raise.onUse();
            upkeep.tick();
            c.assertTrue(courage.getMana() == 32.6, "Antler guard costs 0.4 courage per tick");
            float health = target.getHealth();
            player.attack(target);
            c.assertTrue(target.getHealth() == health, "Antler guard prevents melee attacks");
            player.gameMode.useItem(player, c.getLevel(), shield, InteractionHand.OFF_HAND);
            c.assertTrue(!player.isUsingItem() && held.getRemainingTicks() > 0, "Antler guard activates without an item");
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID())
                            && AnimRegistry.getPowerDefaultAnim(antlerAnimation) != null
                            && data.playerForm.getPowerAnim(player, data, antlerAnimation).getA(),
                    "Guard starts a registered Power Animation handled by the deer form");
            for (int i = 1; i < 20; i++) upkeep.tick();
            c.assertTrue(courage.getMana() == 25 && !raise.isActive(), "A second of guarding stops at the threshold");
            held.modify(1 - held.getRemainingTicks());
            upkeep.tick();
            c.assertTrue(VirtualShieldPower.blocksInteractions(player), "Last guard tick still locks interactions at 25 courage");
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID())
                            && data.playerForm.getAnimStateController(player, data, AnimRegistries.ANIM_STATE_WALK) == Form_SikaDeer3.WALK_CONTROLLER,
                    "Guard persists through the last tick without replacing the walking controller");
            held.modify(-1);
            upkeep.tick();
            c.assertTrue(animations.shape_shifter_curse$getPowerAnimationID() == null, "Guard stops when held expires");
            player.attack(target);
            c.assertTrue(target.getHealth() < health, "Attacks resume when the guard expires");
            player.gameMode.useItem(player, c.getLevel(), shield, InteractionHand.OFF_HAND);
            c.assertTrue(player.isUsingItem(), "Offhand use resumes when the guard expires");
            player.stopUsingItem();
            c.assertTrue(data.playerForm.getAnimStateController(player, data, AnimRegistries.ANIM_STATE_BLOCK_SHIELD)
                    == Form_SikaDeer3.SHIELDING_CONTROLLER, "Ordinary shield use still works");

            held.use();
            upkeep.tick();
            animations.shape_shifter_curse$playAnimationLoop(AnimRegistries.POWER_ANIM_ATTACH_SIDE);
            upkeep.tick();
            AdditionalPowers.releaseAntlerBlock(player);
            upkeep.tick();
            c.assertTrue(AnimRegistries.POWER_ANIM_ATTACH_SIDE.equals(animations.shape_shifter_curse$getPowerAnimationID()),
                    "Upkeep must neither restart the guard nor stop an unrelated animation");

            held.use();
            upkeep.tick();
            c.assertTrue(antlerAnimation.equals(animations.shape_shifter_curse$getPowerAnimationID()), "Guard can restart");
            holder.removePower(antlers, source);
            c.assertTrue(animations.shape_shifter_curse$getPowerAnimationID() == null, "Losing the power clears the loop");
            c.assertTrue(!VirtualShieldPower.blocksInteractions(player), "Losing the power releases the interaction lock");
        } finally {
            target.discard();
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void antlerReleaseAndRefreshTimeout(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var target = c.spawn(EntityType.COW, new BlockPos(2, 1, 2));
        target.setNoAi(true);
        var holder = PowerHolderComponent.KEY.get(player);
        var source = identifier("deer_test");
        holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar")), source);
        holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block")), source);
        var raise = (ActiveCooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block_raise_antlers")));
        var courage = ManaUtils.getManaComponent(player);
        courage.setMana(60);
        raise.onUse();
        c.runAfterDelay(2, () -> {
            player.setYRot(0);
            player.setXRot(0);
            target.setPos(player.position().add(0, 0, 2));
            var hit = player.damageSources().mobAttack(target);
            c.assertTrue(VirtualShieldPower.blocksInteractions(player) && player.isDamageSourceBlocked(hit),
                    "The guard must still block frontal damage across server ticks");
            double beforeRelease = courage.getMana();
            AdditionalPowers.releaseAntlerBlock(player);
            c.assertTrue(!VirtualShieldPower.blocksInteractions(player) && !player.isDamageSourceBlocked(hit),
                    "Release immediately ends both the lock and damage protection");
            float health = target.getHealth();
            player.attack(target);
            c.assertTrue(target.getHealth() < health, "The release tick permits a counterattack");
            c.runAfterDelay(1, () -> {
                c.assertTrue(courage.getMana() == beforeRelease
                                && ((IPlayerAnimController) player).shape_shifter_curse$getPowerAnimationID() == null,
                        "No further guard upkeep or animation after release");
                raise.onUse();
            });
        });
        c.runAfterDelay(6, () -> c.assertTrue(VirtualShieldPower.blocksInteractions(player),
                "A new guard survives a gap in refresh packets"));
        c.runAfterDelay(7, () -> {
            c.assertTrue(!VirtualShieldPower.blocksInteractions(player), "Missing release expires after four ticks");
            player.discard();
            target.discard();
            c.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void axeDisablesOnlyTheOrdinaryShield(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var attacker = c.spawn(EntityType.VINDICATOR, new BlockPos(1, 1, 3));
        var original = player.connection;
        var statuses = new java.util.ArrayList<Byte>();
        try {
            for (int i = 0; i < 61; i++) player.tick();
            player.setGameMode(GameType.SURVIVAL);
            player.setInvulnerable(false);
            player.setYRot(0);
            player.setXRot(0);
            player.setPos(attacker.position().add(0, 0, -2));
            attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            var hit = player.damageSources().mobAttack(attacker);
            var holder = PowerHolderComponent.KEY.get(player);
            var source = identifier("deer_test");
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar")), source);
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_antler_block")), source);
            var courage = ManaUtils.getManaComponent(player);
            courage.setMana(50);
            ((CooldownPower) AdditionalPowers.ANTLER_BLOCK_HELD.get(player)).use();
            player.connection = new ServerGamePacketListenerImpl(c.getLevel().getServer(),
                    new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override
                public void send(Packet<?> packet, PacketSendListener listener) {
                    if (packet instanceof ClientboundEntityEventPacket status
                            && status.getEntity(c.getLevel()) == player) statuses.add(status.getEventId());
                }
            };
            float health = player.getHealth();
            player.hurt(hit, 6);
            c.assertTrue(player.getHealth() == health && courage.getMana() == 60 && VirtualShieldPower.blocksInteractions(player),
                    "Antlers must stay raised after blocking: health=" + player.getHealth() + ", courage=" + courage.getMana());
            c.assertTrue(statuses.contains(EntityEvent.ATTACK_BLOCKED)
                            && !statuses.contains(EntityEvent.SHIELD_DISABLED)
                            && !player.getCooldowns().isOnCooldown(Items.SHIELD),
                    "Antlers send the block sound without the shield break sound or cooldown: " + statuses);

            AdditionalPowers.releaseAntlerBlock(player);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            player.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) player.doTick();
            player.invulnerableTime = 0;
            statuses.clear();
            player.hurt(hit, 6);
            c.assertTrue(statuses.contains(EntityEvent.SHIELD_DISABLED)
                            && player.getCooldowns().isOnCooldown(Items.SHIELD),
                    "An ordinary shield still breaks against the same axe: " + statuses);
        } finally {
            player.connection = original;
            attacker.discard();
            player.discard();
        }
        c.succeed();
    }

    // The test server has no accessory mod. Use sneaking as the switch for the same virtual shield hook.
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void virtualShieldThorns(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var shooter = c.spawn(EntityType.SKELETON, new BlockPos(1, 1, 3));
        var arrow = new Arrow(c.getLevel(), shooter, new ItemStack(Items.ARROW), null);
        try {
            for (int i = 0; i < 61; i++) player.tick();
            player.setGameMode(GameType.SURVIVAL);
            player.setInvulnerable(false);
            player.setYRot(0);
            player.setXRot(0);
            player.setPos(shooter.position().add(0, 0, -2));
            arrow.setPos(shooter.position());
            var hit = player.damageSources().arrow(arrow, shooter);
            var shield = PowerTypeRegistry.get(ResourceLocation.fromNamespaceAndPath("ssc-altar-checks", "conditional_shield_thorns"));
            PowerHolderComponent.KEY.get(player).addPower(shield, identifier("deer_test"));
            float before = shooter.getHealth();
            float defenderHealth = player.getHealth();
            player.getRandom().setSeed(4096);
            player.hurt(hit, 6);
            c.assertTrue(shooter.getHealth() == before && player.getHealth() == defenderHealth, "No thorns without the condition");

            player.setShiftKeyDown(true);
            player.getRandom().setSeed(4096);
            c.assertTrue(player.isDamageSourceBlocked(hit) && shooter.getHealth() == before, "A shield query cannot retaliate");
            player.getRandom().setSeed(0);
            player.hurt(hit, 6);
            c.assertTrue(shooter.getHealth() == before, "A failed Thorns III roll deals no damage");
            player.getRandom().setSeed(4096);
            player.hurt(hit, 6);
            c.assertTrue(shooter.getHealth() == before - 4 && player.getHealth() == defenderHealth,
                    "A successful Thorns III roll damages the shooter, not the arrow");
        } finally {
            arrow.discard();
            shooter.discard();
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
    public void deerMeleeModifiersExcludeWeaponsAndTools(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        try {
            var holder = PowerHolderComponent.KEY.get(player);
            var source = identifier("deer_test");
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_brave_bar")), source);
            var courage = ManaUtils.getManaComponent(player);
            var damage = Attributes.ATTACK_DAMAGE;
            var speed = Attributes.ATTACK_SPEED;
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_SWORD));
            int[] bonuses = {4, 6, 10};
            double[] speeds = {1.6, 1.2, 1.0};
            for (int stage = 1; stage <= bonuses.length; stage++) {
                var damagePower = PowerTypeRegistry.get(identifier("form_sika_deer_" + stage + "_brave_melee_up"));
                var speedPower = PowerTypeRegistry.get(identifier("form_sika_deer_" + stage + "_melee_speed_down"));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                double base = player.getAttributeValue(damage);
                holder.addPower(damagePower, source);
                holder.addPower(speedPower, source);
                courage.setMana(50);
                c.assertTrue(player.getAttributeValue(damage) == base, "No bonus at exactly 50 courage");
                c.assertTrue(Math.abs(player.getAttributeValue(speed) - speeds[stage - 1]) < 1e-5,
                        "Stage " + stage + " limits empty-hand speed even without the courage bonus");
                courage.setMana(50.1);
                double boosted = base + bonuses[stage - 1];
                c.assertTrue(player.getAttributeValue(damage) == boosted, "Stage " + stage + " unarmed damage");
                for (var item : new Item[]{Items.IRON_SWORD, Items.IRON_AXE, Items.BOW, Items.TRIDENT,
                        Items.WOODEN_PICKAXE, Items.WOODEN_HOE, Items.SHEARS}) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                    player.tick();
                    double itemSpeed = player.getAttributeValue(speed);
                    c.assertTrue(Math.abs(player.getCurrentItemAttackStrengthDelay() - 20 / itemSpeed) < 1e-5,
                            "Stage " + stage + " preserves the attack cooldown of " + item);
                    double armed = player.getAttributeValue(damage);
                    courage.setMana(50);
                    c.assertTrue(player.getAttributeValue(damage) == armed, "Stage " + stage + " excludes " + item);
                    courage.setMana(50.1);
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
                player.tick();
                c.assertTrue(player.getAttributeValue(damage) == boosted, "A normal item restores the bonus immediately");
                c.assertTrue(Math.abs(player.getAttributeValue(speed) - speeds[stage - 1]) < 1e-5,
                        "A normal item restores the stage " + stage + " speed limit");
                holder.removePower(speedPower, source);
                holder.removePower(damagePower, source);
            }
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void braveDeerDefeatsZombieInTwoUnarmedHits(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var zombie = c.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        try {
            player.setGameMode(GameType.SURVIVAL);
            var holder = PowerHolderComponent.KEY.get(player);
            for (var path : List.of("brave_bar", "3_brave_melee_up", "3_melee_speed_down")) {
                holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), identifier("deer_test"));
            }
            ManaUtils.getManaComponent(player).setMana(60);
            for (int hit = 1; hit <= 2; hit++) {
                for (int tick = 0; tick < 20; tick++) player.doTick();
                player.setOnGround(true);
                zombie.invulnerableTime = 0;
                player.attack(zombie);
                c.assertTrue(zombie.isAlive() == (hit == 1), "Zombie health after hit " + hit + ": " + zombie.getHealth());
            }
        } finally {
            zombie.discard();
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void courageAndSprintThresholds(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        var holder = PowerHolderComponent.KEY.get(player);
        var source = identifier("deer_test");
        for (var path : new String[]{"brave_bar", "3_brave_fear", "3_melee_speed_down", "3_sprint_speed_accelerate"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), source);
        }
        var courage = ManaUtils.getManaComponent(player);
        var fear = holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_3_brave_fear_fear")));
        courage.setMana(4.9);
        c.assertTrue(fear.isActive(), "Fear below five courage");
        courage.setMana(5);
        c.assertTrue(!fear.isActive(), "No fear at five courage");
        c.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - 1.0) < 1e-5, "Stage 3 unarmed attack speed");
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
    public void onlyBlockGrazingHasCooldown(GameTestHelper c) {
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
        var cooldown = (CooldownPower) holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_forage_cooldown")));
        c.assertTrue(bite.isActive(), "Grazing available in survival, cooldown=" + cooldown.getRemainingTicks() + ", world time=" + world.getGameTime() + ", game mode=" + player.gameMode.getGameModeForPlayer());
        c.assertTrue(bite.shouldExecute(pos, Direction.UP, InteractionHand.MAIN_HAND, ItemStack.EMPTY), "Lily is forage with an empty main hand");
        player.gameMode.useItemOn(player, world, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        c.assertTrue(world.isEmptyBlock(pos), "The grazed flower was removed");
        c.assertTrue(player.getFoodData().getFoodLevel() == 11 && player.getFoodData().getSaturationLevel() == 1, "Stage 2 forage restores 1 hunger and 1 saturation");
        c.assertTrue(player.hasEffect(MobEffects.POISON), "Lily of the valley poisons the grazing player");
        c.assertTrue(cooldown.getRemainingTicks() == 20 && !bite.isActive(), "Block grazing has a one-second cooldown");
        cooldown.modify(-10);
        player.removeEffect(MobEffects.POISON);
        net.onixary.shapeShifterCurseFabric.util.CustomEdibleUtils.ReloadPlayerCustomEdible(player);
        var pink = new ItemStack(Items.CHERRY_LEAVES);
        player.setItemInHand(InteractionHand.MAIN_HAND, pink);
        c.assertTrue(holder.getPowers(io.github.apace100.apoli.power.PreventItemUsePower.class).stream().noneMatch(p -> p.doesPrevent(pink)),
                "Block cooldown does not prevent eating held leaves");
        pink.finishUsingItem(world, player);
        c.assertTrue(pink.isEmpty() && player.getFoodData().getFoodLevel() == 12 && player.getFoodData().getSaturationLevel() == 2, "One cherry leaf item restores the same nutrition as the block");
        c.assertTrue(player.hasEffect(MobEffects.POISON) && cooldown.getRemainingTicks() == 10,
                "Cherry leaves poison without restarting the block cooldown");
        cooldown.modify(-10);
        var grass = new ItemStack(Items.SHORT_GRASS);
        player.setItemInHand(InteractionHand.MAIN_HAND, grass);
        grass.finishUsingItem(world, player);
        c.assertTrue(grass.isEmpty() && bite.isActive(), "Eating held grass does not trigger a grazing cooldown");
        player.discard(); c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void predatorAmbushResetsAndWaitsForClearArea(GameTestHelper c) throws Exception {
        var world = c.getLevel();
        var player = createMockSurvivalServerPlayer(c);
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
                    c.assertTrue(timer.getTime() == 1, "Time starts from zero once the last predator leaves: " + timer.getTime());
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
                        c.assertTrue(strength != null && strength.isInfiniteDuration() && strength.getAmplifier() == 0,
                                "Each ambusher must have permanent Strength I");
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
        var player = createMockSurvivalServerPlayer(c);
        player.setPos(c.absoluteVec(new Vec3(1.5, 1, 1.5)));
        var holder = PowerHolderComponent.KEY.get(player);
        for (var path : new String[]{"brave_bar", "predator_brave_down"}) {
            holder.addPower(PowerTypeRegistry.get(identifier("form_sika_deer_" + path)), identifier("deer_test"));
        }
        var bar = ManaUtils.getManaComponent(player);
        var scan = (ActionOverTimePower)holder.getPower(PowerTypeRegistry.get(identifier("form_sika_deer_predator_brave_down_scan")));
        var wolf = c.spawn(EntityType.WOLF, new BlockPos(2, 1, 2));
        var bear = c.spawn(EntityType.POLAR_BEAR, new BlockPos(3, 1, 2));
        var pet = c.spawn(EntityType.WOLF, new BlockPos(4, 1, 2));
        pet.tame(player);
        pet.setTarget(player); // Simulate a stale target even after the wild pack disengages.
        c.assertTrue(pet.isTame() && pet.getTarget() == player, "A tamed wolf still references the player");
        wolf.setTarget(player); bear.setTarget(player); bar.setMana(60);
        scan.tick(); // Arm the interval, then evaluate one interval at a time.
        player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getMana() == 50, "Only the wild wolf and bear cost courage, not the pet");
        wolf.setTarget(null); player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getMana() == 45, "One remaining predator costs 5 courage");
        bear.setTarget(null); player.tickCount += 20; scan.tick();
        c.assertTrue(bar.getMana() == 50, "Recover 5 courage once only the pet still targets the player");
        pet.discard();

        var summoner = c.makeMockServerPlayerInLevel();
        summoner.setPos(player.position());
        var ownSpirit = MinionRegister.SpawnMinion(MinionRegister.ANUBIS_WOLF_MINION, c.getLevel(), player.blockPosition(), player);
        var otherSpirit = MinionRegister.SpawnMinion(MinionRegister.ANUBIS_WOLF_MINION, c.getLevel(), wolf.blockPosition(), summoner);
        c.assertTrue(ownSpirit != null && otherSpirit != null, "Both players summoned wolf spirits");
        try {
            ownSpirit.setTarget(player);
            otherSpirit.setTarget(bear);
            player.tickCount += 20; scan.tick();
            c.assertTrue(bar.getMana() == 55, "Own spirits and spirits chasing someone else do not stop recovery");
            otherSpirit.setTarget(player);
            player.tickCount += 20; scan.tick();
            c.assertTrue(bar.getMana() == 50, "Another player's pursuing wolf spirit drains 5 courage");
        } finally {
            ownSpirit.discard();
            otherSpirit.discard();
            summoner.discard();
        }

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
