package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.factory.condition.ConditionFactory;
import io.github.apace100.apoli.registry.ApoliRegistries;
import io.github.apace100.apoli.util.Comparison;
import io.github.apace100.calio.data.SerializableData;
import io.github.apace100.calio.data.SerializableDataTypes;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.player_form.skin.PlayerSkinComponent;
import net.onixary.shapeShifterCurseFabric.player_form.skin.RegPlayerSkinComponent;
import net.onixary.shapeShifterCurseFabric.util.AttackEntityDataTracker;
import net.onixary.shapeShifterCurseFabric.util.ClientUtils;

public class AdditionalEntityConditions {
    public static void register() {
        PerkActions.registerConditions();
        register(DiggingBareHandCondition.getFactory());
        register(InstinctValueCondition.getFactory());
        register(ChanceCondition.getFactory());
        register(SpawnHostileMobNearbyAction.createConditionFactory());
        register(new ConditionFactory<Entity>(
                ShapeShifterCurseFabric.identifier("sky_visible_through_leaves"),
                new SerializableData().add("max_height", SerializableDataTypes.INT, 16),
                (data, entity) -> skyVisibleThroughLeaves(entity, data.getInt("max_height"))
        ));
        register(JumpEventCondition.getFactory());
        register(MustCrawlingCondition.getFactory());
        register(IdleStayCondition.getFactory());
        IdleStayCondition.init();
        TrinketsConditionAction.registerCondition(AdditionalEntityConditions::register);
        ManaUtilsApoli.registerCondition(AdditionalEntityConditions::register);
        register(new ConditionFactory<>(
                ShapeShifterCurseFabric.identifier("can_render_gui"),
                new SerializableData(),
                (data, e) -> {
                    if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
                        return ClientUtils.CanDisplayGUI();
                    }
                    return true;
                }
        ));
        register(new ConditionFactory<>(
                ShapeShifterCurseFabric.identifier("enable_random_sound"),
                new SerializableData(),
                (data, e) -> {
                    if (e instanceof Player player) {
                        PlayerSkinComponent skinComponent = RegPlayerSkinComponent.SKIN_SETTINGS.get(e);
                        return skinComponent.isEnableFormRandomSound();
                    }
                    return true;
                }
        ));
        register(new ConditionFactory<>(
                ShapeShifterCurseFabric.identifier("last_attack_witch_time"),
                new SerializableData()
                        .add("comparison", ApoliDataTypes.COMPARISON)
                        .add("compare_to", SerializableDataTypes.INT, 0),
                (data, e) -> {
                    if (e instanceof Player player) {
                        long lastAttackTime = AttackEntityDataTracker.lastAttackWitchTimeMap.getOrDefault(player.getUUID(), Long.MIN_VALUE / 16);
                        long trueLastAttackTime = player.level().getGameTime() - lastAttackTime;
                        Comparison comparison = (Comparison) data.get("comparison");
                        if (comparison == null) {
                            return false;
                        }
                        return comparison.compare(trueLastAttackTime, (int) data.get("compare_to"));
                    }
                    return false;
                }
        ));
        register(new ConditionFactory<>(
                ShapeShifterCurseFabric.identifier("last_attack_pillager_time"),
                new SerializableData()
                        .add("comparison", ApoliDataTypes.COMPARISON)
                        .add("compare_to", SerializableDataTypes.INT, 0),
                (data, e) -> {
                    if (e instanceof Player player) {
                        long lastAttackTime = AttackEntityDataTracker.lastAttackPillagerTimeMap.getOrDefault(player.getUUID(), Long.MIN_VALUE / 16);
                        long trueLastAttackTime = player.level().getGameTime() - lastAttackTime;
                        Comparison comparison = (Comparison) data.get("comparison");
                        if (comparison == null) {
                            return false;
                        }
                        return comparison.compare(trueLastAttackTime, (int) data.get("compare_to"));
                    }
                    return false;
                }
        ));
        register(new ConditionFactory<>(
                ShapeShifterCurseFabric.identifier("is_sleep"),
                new SerializableData(),
                (data, e) -> {
                    if (e instanceof Player player) {
                        return player.isSleeping();
                    }
                    return false;
                }
        ));
        register(new ConditionFactory<Entity>(
                ShapeShifterCurseFabric.identifier("is_spectator"),
                new SerializableData(),
                (data, e) -> {
                    if (e instanceof Player player) {
                        return player.isSpectator();
                    }
                    return false;
                }
        ));
        ItemStorePower.registerCondition(AdditionalEntityConditions::register);
        ItemCooldownCA.registerCondition(AdditionalEntityConditions::register);
        TimerPower.registerConditions(AdditionalEntityConditions::register);
    }

    private static boolean skyVisibleThroughLeaves(Entity entity, int maxHeight) {
        var world = entity.level();
        var pos = BlockPos.containing(entity.getEyePosition()).mutable();
        // 浸没由 Power 单独判断。眼睛露出水面时，可能仍在水方块的顶部空隙内。
        if (world.canSeeSkyFromBelowWater(pos) || (world.getBlockState(pos).is(Blocks.WATER) && world.canSeeSkyFromBelowWater(pos.above()))) {
            return true;
        }
        // A leaf below a roof or inside a cave must not count as open sky.
        if (!world.canSeeSkyFromBelowWater(pos.above(maxHeight + 1))) return false;
        boolean foundLeaves = false;
        for (int i = 0; i < maxHeight; i++) {
            var state = world.getBlockState(pos.move(Direction.UP));
            if (state.isAir()) continue;
            if (!state.is(BlockTags.LEAVES)) return false;
            foundLeaves = true;
        }
        return foundLeaves;
    }

    private static void register(ConditionFactory<Entity> conditionFactory) {
        Registry.register(ApoliRegistries.ENTITY_CONDITION, conditionFactory.getSerializerId(), conditionFactory);

    }
}
