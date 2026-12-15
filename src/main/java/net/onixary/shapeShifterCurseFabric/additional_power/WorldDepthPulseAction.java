package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.factory.action.ActionFactory;
import io.github.apace100.calio.data.SerializableData;
import io.github.apace100.calio.data.SerializableDataTypes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.networking.BytePayload;
import net.onixary.shapeShifterCurseFabric.networking.ModPackets;
import net.onixary.shapeShifterCurseFabric.screen_effect.WorldDepthPulse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class WorldDepthPulseAction {
    private static final Map<ServerPlayer, Sweep> sweeps = new HashMap<>();

    public static void register() {
        AdditionalEntityActions.registerAction(createFactory());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (sweeps.isEmpty()) return;
            // An action may start a new pulse, including one for the same caster.
            for (Sweep sweep : List.copyOf(sweeps.values())) {
                if (!sweep.tick()) sweeps.remove(sweep.owner, sweep);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> sweeps.clear());
    }

    public static ActionFactory<Entity> createFactory() {
        return new ActionFactory<>(ShapeShifterCurseFabric.identifier("world_depth_pulse"),
                new SerializableData().add("shader", SerializableDataTypes.IDENTIFIER)
                        .add("duration", SerializableDataTypes.INT)
                        .add("range", SerializableDataTypes.FLOAT)
                        .add("bientity_condition", ApoliDataTypes.BIENTITY_CONDITION, null)
                        .add("bientity_action", ApoliDataTypes.BIENTITY_ACTION, null),
                WorldDepthPulseAction::start);
    }

    private static void start(SerializableData.Instance data, Entity entity) {
        int ticks = data.getInt("duration");
        float range = data.getFloat("range");
        if (ticks <= 0 || range <= 0 || !Float.isFinite(range)) return;
        ResourceLocation shader = data.getId("shader");
        Consumer<Tuple<Entity, Entity>> action = data.get("bientity_action");
        // active_self runs on both sides. Visual-only pulses keep the original local path.
        if (entity.level().isClientSide) {
            if (action == null) WorldDepthPulse.start(entity, shader, ticks, range);
            return;
        }
        if (!(entity instanceof ServerPlayer owner)) return;
        sweeps.remove(owner);
        if (action == null) return;

        // Send the ring and its subsequent hits from the same side, with one fixed origin.
        Vec3 origin = owner.position();
        var buf = PacketByteBufs.create();
        buf.writeResourceLocation(shader);
        buf.writeDouble(origin.x).writeDouble(origin.y).writeDouble(origin.z);
        buf.writeVarInt(ticks);
        buf.writeFloat(range);
        ServerPlayNetworking.send(owner, new BytePayload(BytePayload.id(ModPackets.START_WORLD_DEPTH_PULSE), buf));

        ServerLevel world = owner.serverLevel();
        long start = world.getGameTime();
        double speed = (double) range / ticks;
        Predicate<Tuple<Entity, Entity>> condition = data.get("bientity_condition");
        var arrivals = new TreeMap<Long, List<UUID>>();
        // Snapshot distances once. Movement after casting must not change the reveal order.
        AABB area = new AABB(origin, origin).inflate(range + 1.0e-6);
        for (Entity target : world.getEntities(owner, area, e -> e.isAlive() && !e.isSpectator())) {
            double distance = origin.distanceTo(target.position());
            if (distance > range || (condition != null && !condition.test(new Tuple<>(owner, target)))) continue;
            long delay = Math.min(ticks, (long) Math.ceil(distance / speed));
            arrivals.computeIfAbsent(start + delay, t -> new ArrayList<>()).add(target.getUUID());
        }
        if (!arrivals.isEmpty()) sweeps.put(owner, new Sweep(owner, world, arrivals, action));
    }

    private record Sweep(ServerPlayer owner, ServerLevel world, NavigableMap<Long, List<UUID>> arrivals,
                         Consumer<Tuple<Entity, Entity>> action) {
        boolean tick() {
            if (!active()) return false;
            while (!arrivals.isEmpty() && arrivals.firstKey() <= world.getGameTime()) {
                for (UUID id : arrivals.pollFirstEntry().getValue()) {
                    if (!active()) return false;
                    Entity target = world.getEntity(id);
                    if (target != null && target.isAlive() && !target.isSpectator()) {
                        action.accept(new Tuple<>(owner, target));
                    }
                }
            }
            return !arrivals.isEmpty();
        }

        private boolean active() {
            return sweeps.get(owner) == this && owner.level() == world && owner.isAlive() && !owner.isRemoved();
        }
    }
}
