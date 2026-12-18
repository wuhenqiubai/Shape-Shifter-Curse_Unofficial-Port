package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.factory.action.ActionFactory;
import io.github.apace100.apoli.power.factory.condition.ConditionFactory;
import io.github.apace100.calio.data.SerializableData;
import io.github.apace100.calio.data.SerializableDataType;
import io.github.apace100.calio.data.SerializableDataTypes;
import net.minecraft.world.entity.Entity;
import	net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.Mob;
import 	net.minecraft.world.entity.TamableAnimal;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.identifier;

public final class SpawnHostileMobNearbyAction {
    private static final EntityTypeTest<Entity, Mob> MOBS = EntityTypeTest.forClass(Mob.class);

    // Used as TimerPower.tick_condition: a failed check resets elapsed time, not just the next roll.
    public static ConditionFactory<Entity> createConditionFactory() {
        return new ConditionFactory<>(identifier("can_spawn_hostile_nearby"), new SerializableData()
                .add("blocking_tag", SerializableDataTypes.ENTITY_TAG)
                .add("radius", SerializableDataTypes.DOUBLE), (data, actor) -> {
            if (!(actor instanceof ServerPlayer player) || !player.isAlive()
                    || player.isCreative() || player.isSpectator()) return false;
            ServerLevel world = player.level();
            if (world.getDifficulty() == Difficulty.PEACEFUL
                    || !world.getGameRules().get(GameRules.SPAWN_MOBS)) return false;

            double radius = data.getDouble("radius");
            TagKey<EntityType<?>> tag = data.get("blocking_tag");
            var found = new ArrayList<Mob>(1);
            world.getEntities(MOBS, player.getBoundingBox().inflate(radius),
                    mob -> mob.isAlive() && mob.is(tag)
                            && !(mob instanceof TamableAnimal tameable && tameable.isTame())
                            && mob.distanceToSqr(player) <= radius * radius, found, 1);
            return found.isEmpty();
        });
    }

    public static ActionFactory<Entity> createFactory() {
        return new ActionFactory<>(identifier("spawn_hostile_mob_nearby"), new SerializableData()
                .add("timer_id", SerializableDataTypes.IDENTIFIER)
                .add("step_ticks", SerializableDataTypes.INT)
                .add("chance_per_step", SerializableDataTypes.DOUBLE)
                .add("entity_types", SerializableDataType.list(SerializableDataTypes.ENTITY_TYPE))
                .add("status_effects", SerializableDataTypes.STATUS_EFFECT_INSTANCES, List.of())
                .add("min_distance", SerializableDataTypes.DOUBLE, 10.0)
                .add("max_distance", SerializableDataTypes.DOUBLE, 20.0)
                .add("min_count", SerializableDataTypes.INT, 1)
                .add("max_count", SerializableDataTypes.INT, 1)
                .add("target_actor", SerializableDataTypes.BOOLEAN, true)
                .add("success_action", ApoliDataTypes.ENTITY_ACTION, null),
                SpawnHostileMobNearbyAction::execute);
    }

    private static void execute(SerializableData.Instance data, Entity actor) {
        if (!(actor instanceof ServerPlayer player)) return;
        TimerPower timer = TimerPower.getTimerPower(player, data.getId("timer_id"));
        int step = data.getInt("step_ticks");
        if (timer == null || step <= 0 || timer.getTime() < step) return;
        // TimerPower.max_time caps the number of completed steps.
        double chance = (timer.getTime() / step) * data.getDouble("chance_per_step");
        var random = player.getRandom();
        if (random.nextDouble() >= chance) return;
        // A mob may have arrived this tick before the timer ticks (including another player's pack).
        if (timer.tickCondition != null && !timer.tickCondition.test(player)) {
            timer.resetTime();
            return;
        }

        List<EntityType<?>> types = data.get("entity_types");
        List<MobEffectInstance> effects = data.get("status_effects");
        int minCount = data.getInt("min_count"), maxCount = data.getInt("max_count");
        double min = data.getDouble("min_distance"), max = data.getDouble("max_distance");
        if (types.isEmpty() || minCount < 1 || maxCount < minCount || min < 0 || max < min) return;
        int count = random.nextIntBetweenInclusive(minCount, maxCount);
        boolean spawned = false;
        for (int i = 0; i < count; i++) {
            var type = types.get(random.nextInt(types.size()));
            if (spawn(player, type, min, max, data.getBoolean("target_actor"), effects)) spawned = true;
        }
        if (spawned) {
            timer.resetTime();
            Consumer<Entity> success = data.get("success_action");
            if (success != null) success.accept(player);
        }
    }

    private static boolean spawn(ServerPlayer player, EntityType<?> type, double min, double max,
                                 boolean targetActor, List<MobEffectInstance> effects) {
        ServerLevel world = player.level();
        if (!(type.create(world, EntitySpawnReason.EVENT) instanceof Mob mob)) return false;
        var random = player.getRandom();
        // Search near the player's elevation rather than the heightmap, including inside caves.
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = min + random.nextDouble() * (max - min);
            BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * radius,
                    player.getY(), player.getZ() + Math.sin(angle) * radius);
            if (!world.areEntitiesLoaded(ChunkPos.containing(column).pack())) continue;
            for (BlockPos pos : BlockPos.betweenClosed(column.offset(0, -6, 0), column.offset(0, 6, 0))) {
                Vec3 feet = Vec3.atBottomCenterOf(pos);
                double distance = player.distanceToSqr(feet);
                if (distance < min * min || distance > max * max || !world.isInWorldBounds(pos)) continue;
                BlockPos floor = pos.below();
                if (!world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)
                        || !SpawnPlacements.isSpawnPositionOk(type, world, pos)) continue;
                mob.snapTo(feet.x, feet.y, feet.z, random.nextFloat() * 360, 0);
                if ((targetActor && !mob.canAttack(player)) || !world.noCollision(mob, mob.getBoundingBox()) || !mob.hasLineOfSight(player)
                        || !world.getEntities(mob, mob.getBoundingBox(), Entity::isAlive).isEmpty()) continue;

                mob.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
                for (MobEffectInstance effect : effects) {
                    mob.addEffect(new MobEffectInstance(effect));
                }
                if (targetActor) {
                    mob.setTarget(player);
                    if (mob instanceof NeutralMob angry) {
                        angry.setPersistentAngerTarget(EntityReference.of(player));
                        angry.startPersistentAngerTimer();
                    }
                }
                return world.addFreshEntity(mob);
            }
        }
        return false;
    }
}
