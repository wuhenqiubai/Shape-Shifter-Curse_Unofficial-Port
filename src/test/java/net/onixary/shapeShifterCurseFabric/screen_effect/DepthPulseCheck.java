package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.google.gson.JsonParser;
import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.ActionOverTimePower;
import io.github.apace100.apoli.power.CooldownPower;
import io.github.apace100.apoli.power.PowerTypeRegistry;
import io.github.apace100.apoli.power.TogglePower;
import io.netty.channel.ChannelFutureListener;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.networking.BytePayload;
import net.onixary.shapeShifterCurseFabric.networking.ModPackets;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.identifier;

@SuppressWarnings("removal")
public class DepthPulseCheck {
    private static net.minecraft.server.level.ServerPlayer joinPlayer(GameTestHelper c) {
        var player = net.onixary.shapeShifterCurseFabric.additional_power.TestPlayers.spawn(c);
        for (int i = 0; i < 61; i++) player.tick();
        player.getAbilities().invulnerable = false;
        player.getAbilities().flying = false;
        player.setPermanentlyInvulnerable(false);
        return player;
    }

    private record Reveal(UUID target, long delay, int slots, int ticks) {}

    @GameTest(maxTicks = 100)
    public void deerScanDelaysEachTarget(GameTestHelper c) {
        var world = c.getLevel();
        var player = joinPlayer(c);
        var origin = c.absoluteVec(new Vec3(4.5, 96, 4.5));
        player.setPos(origin);
        var near = c.spawn(EntityTypes.COW, 4, 96, 4);
        var wolf = c.spawn(EntityTypes.WOLF, 4, 96, 4);
        var far = c.spawn(EntityTypes.COW, 4, 96, 4);
        var edge = c.spawn(EntityTypes.PIG, 4, 96, 4);
        var outside = c.spawn(EntityTypes.PIG, 4, 96, 4);
        var removed = c.spawn(EntityTypes.SHEEP, 4, 96, 4);
        near.setPos(origin.add(6, 0, 0));
        wolf.setPos(origin.add(9, 0, 0));
        wolf.setNoGravity(true);
        wolf.setNoAi(true);
        far.setPos(origin.add(0, 12, 0));
        edge.setPos(origin.add(0, 0, 24));
        outside.setPos(origin.add(18, 0, 18));
        removed.setPos(origin.add(3, 0, 0));
        long start = world.getGameTime();
        var hits = new ArrayList<Reveal>();
        var pulses = new ArrayList<Vec3>();
        var originalHandler = player.connection;
        Connection spyConnection = new Connection(PacketFlow.SERVERBOUND);
        ((net.fabricmc.fabric.impl.networking.ChannelInfoHolder) spyConnection)
                .fabric_getPendingChannelsNames(net.minecraft.network.ConnectionProtocol.PLAY)
                .add(net.minecraft.resources.Identifier.fromNamespaceAndPath("cardinal-components", "entity_sync"));
        new io.netty.channel.embedded.EmbeddedChannel(spyConnection);
        player.connection = new ServerGamePacketListenerImpl(world.getServer(),
                spyConnection, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet, ChannelFutureListener channelFutureListener) {
                if (!(packet instanceof ClientboundCustomPayloadPacket custom) || !(custom.payload() instanceof BytePayload payload)) return;
                if (payload.id().id().equals(ModPackets.START_WORLD_DEPTH_PULSE)) {
                    var buf = payload.data();
                    if (!buf.readIdentifier().equals(identifier("depth_scan"))) return;
                    var pos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                    if (buf.readVarInt() == 32 && buf.readFloat() == 24) pulses.add(pos);
                } else if (payload.id().id().equals(ModPackets.SHOW_TARGET_ENTITY_MARKER)) {
                    var buf = payload.data();
                    hits.add(new Reveal(buf.readUUID(), world.getGameTime() - start, buf.readUnsignedShort(), buf.readVarInt()));
                } else if (payload.id().id().equals(ModPackets.SHOW_ENTITY_MARKER)) {
                    var buf = payload.data();
                    hits.add(new Reveal(null, world.getGameTime() - start, buf.readVarInt(), buf.readVarInt()));
                }
            }
        };
        ApoliDataTypes.ENTITY_ACTION.read(JsonParser.parseString("""
                {"type":"shape-shifter-curse:show_entity_marker","slot":1,"ticks":17}
                """), c.getLevel().registryAccess()).accept(player);
        c.assertTrue(hits.equals(List.of(new Reveal(null, 0, 1, 17))), "Standalone markers send their configured ticks");
        hits.clear();
        String power = "form_sika_deer_3_depth_scan";
        var holder = PowerHolderComponent.KEY.get(player);
        holder.addPower(PowerTypeRegistry.get(identifier(power)), identifier("deer_test"));
        var toggle = (TogglePower) holder.getPower(PowerTypeRegistry.get(identifier(power + "_toggle")));
        var timer = (CooldownPower) holder.getPower(PowerTypeRegistry.get(identifier(power + "_timer")));
        var scan = (ActionOverTimePower) holder.getPower(PowerTypeRegistry.get(identifier(power + "_scan")));
        c.assertTrue(toggle.getKey().key.equals("key.shape-shifter-curse.active_skill_1") && !toggle.getKey().continuous,
                "Ability key 1 toggles the scan once per press");
        scan.tick(); // Initialise the interval while the toggle is off.
        scan.tick();
        c.assertTrue(!toggle.isActive() && pulses.isEmpty(), "Scan starts off");
        toggle.onUse();
        scan.tick();
        c.assertTrue(pulses.equals(List.of(origin)) && hits.isEmpty() && timer.getRemainingTicks() == 60,
                "Enabling sends one ring, starts the 60-tick timer and reveals no targets immediately");
        removed.discard();
        near.setPos(origin.add(20, 0, 0));
        far.setPos(origin.add(1, 0, 0));
        outside.setPos(origin.add(2, 0, 0));
        player.setPos(origin.add(0, 0, 6));
        c.runAfterDelay(35, () -> {
            try {
                var expected = List.of(new Reveal(near.getUUID(), 8, 3, 60),
                        new Reveal(wolf.getUUID(), 12, 3, 60),
                        new Reveal(far.getUUID(), 16, 3, 60), new Reveal(edge.getUUID(), 32, 3, 60));
                c.assertTrue(hits.equals(expected), "Expected one reveal per initial distance, got " + hits);
                c.assertTrue(!wolf.hasEffect(MobEffects.GLOWING), "Scanning a wolf must not apply the glowing effect");

                timer.modify(1 - timer.getRemainingTicks());
                scan.tick();
                c.assertTrue(pulses.size() == 1, "No second ring before tick 60");
                timer.modify(-1);
                scan.tick();
                c.assertTrue(pulses.equals(List.of(origin, player.position())) && timer.getRemainingTicks() == 60,
                        "Scan repeats from the new position and restarts its timer");
                toggle.onUse();
                scan.tick();
                toggle.onUse();
                scan.tick();
                c.assertTrue(pulses.size() == 3, "Re-enabling scans immediately even during the previous timer");
                toggle.onUse();
                scan.tick();
                timer.modify(-60);
                scan.tick();
                c.assertTrue(pulses.size() == 3, "Disabling stops further scans even when the timer expires");
            } finally {
                player.connection = originalHandler;
                player.discard();
                near.discard();
                wolf.discard();
                far.discard();
                edge.discard();
                outside.discard();
            }
            c.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void recastReplacesPendingActions(GameTestHelper c) {
        var world = c.getLevel();
        var player = joinPlayer(c);
        var originalHandler = player.connection;
        player.connection = new ServerGamePacketListenerImpl(world.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {}
        };
        var origin = c.absoluteVec(new Vec3(4.5, 144, 4.5));
        player.setPos(origin);
        var pig = c.spawn(EntityTypes.PIG, 4, 144, 4);
        pig.setNoGravity(true);
        pig.setNoAi(true);
        var pulse = ApoliDataTypes.ENTITY_ACTION.read(JsonParser.parseString("""
                {
                  "type":"shape-shifter-curse:world_depth_pulse",
                  "shader":"shape-shifter-curse:depth_scan", "duration":32, "range":24,
                  "bientity_action":{"type":"apoli:and","actions":[
                    {"type":"shape-shifter-curse:show_entity_marker","slot":2,"ticks":60},
                    {"type":"apoli:target_action","action":{"type":"apoli:apply_effect",
                      "effect":{"effect":"minecraft:slowness","duration":40,"amplifier":0}}}
                  ]}
                }
                """), c.getLevel().registryAccess());
        pig.setPos(origin.add(1, 0, 0));
        pulse.accept(player);
        pig.setPos(origin.add(2.5, 0, 0));
        pulse.accept(player);
        c.runAfterDelay(3, () -> c.assertTrue(!pig.hasEffect(MobEffects.SLOWNESS),
                "Recasting cancels the old 2-tick arrival; 2.5 blocks must round up to 4 ticks"));
        c.runAfterDelay(5, () -> {
            c.assertTrue(pig.hasEffect(MobEffects.SLOWNESS) && !player.hasEffect(MobEffects.SLOWNESS),
                    "A custom target action runs on the scanned entity, not the caster");
            pig.discard();
            player.connection = originalHandler;
            player.discard();
            c.succeed();
        });
    }

    @GameTest
    public void markerTicksArePerEntity(GameTestHelper c) {
        var markers = new EntityMarkerState();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        markers.showTarget(a, 3, 60);
        c.assertTrue(markers.matches(a, 2) == 2 && markers.matches(b, 2) == 0 && markers.matches(a, 4) == 0,
                "Only the selected entity and matching palette slots can light up");
        for (int i = 0; i < 59; i++) markers.tick();
        markers.showTarget(b, 2, 60);
        markers.show(1, 2);
        for (int frame = 0; frame < 120; frame++) {
            c.assertTrue(markers.matches(a, 3) == 3, "Rendering repeatedly cannot consume the last tick");
        }
        markers.tick();
        c.assertTrue(markers.matches(a, 3) == 1 && markers.matches(b, 3) == 3, "Global and per-target times are independent");
        markers.tick();
        c.assertTrue(markers.matches(a, 3) == 0 && markers.matches(b, 3) == 2, "Late reveal keeps its own time");
        for (int i = 0; i < 58; i++) markers.tick();
        c.assertTrue(!markers.active(), "Timers expire even with no renders between ticks");
        markers.show(1, 20);
        markers.showTarget(a, 2, 20);
        markers.clear();
        c.assertTrue(!markers.active(), "World change clears all reveals");
        c.succeed();
    }
}
