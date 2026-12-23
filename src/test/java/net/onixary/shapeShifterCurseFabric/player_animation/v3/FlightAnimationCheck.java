package net.onixary.shapeShifterCurseFabric.player_animation.v3;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.GameType;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimFSM.InAirFSM;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.player_form.forms.Form_SikaDeer3;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;

@SuppressWarnings("removal")
public class FlightAnimationCheck {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void leavingFlightRestoresFeralJump(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        try {
            var component = PlayerFormComponent.COMPONENT.get(player);
            var data = new AnimSystem.AnimSystemData(player);
            data.playerForm = RegPlayerForms.SIKA_DEER_3;
            data.IsOnGround = false;
            var air = new InAirFSM();

            player.setGameMode(GameType.CREATIVE);
            var request = new Abilities();
            request.flying = true;
            player.connection.handlePlayerAbilities(new ServerboundPlayerAbilitiesPacket(request));
            data.isFlying = AnimSystem.isFlyingForAnimation(player, false);
            c.assertTrue(component.isFlying && air.getStateID(player, data).equals(AnimRegistries.ANIM_STATE_FLYING),
                    "Observers see creative flight after a client toggle");

            player.setGameMode(GameType.SURVIVAL);
            c.assertTrue(!component.isFlying, "Server-side mode change clears flight without another client packet");
            player.jumpFromGround();
            data.fakeVelocity = player.getDeltaMovement();
            data.isFlying = AnimSystem.isFlyingForAnimation(player, false);
            var state = air.getStateID(player, data);
            c.assertTrue(state.equals(AnimRegistries.ANIM_STATE_JUMP)
                            && data.playerForm.getAnimStateController(player, data, state) == Form_SikaDeer3.JUMP_CONTROLLER,
                    "The next jump uses the deer jump animation");

            player.setGameMode(GameType.SPECTATOR);
            // Mirror the client's locked-flight update when spectator mode grants permission only.
            player.connection.handlePlayerAbilities(new ServerboundPlayerAbilitiesPacket(request));
            c.assertTrue(AnimSystem.isFlyingForAnimation(player, false), "Observers see spectator flight");
            player.setGameMode(GameType.SURVIVAL);
            c.assertTrue(!component.isFlying, "Leaving spectator mode clears flight");

            player.startFallFlying();
            data.isFlying = AnimSystem.isFlyingForAnimation(player, false);
            c.assertTrue(air.getStateID(player, data).equals(AnimRegistries.ANIM_STATE_FALL_FLYING),
                    "Elytra gliding remains independent of creative flight");
        } finally {
            player.discard();
        }
        c.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void localAndRemoteFlightUseDifferentSources(GameTestHelper c) {
        var player = c.makeMockServerPlayerInLevel();
        try {
            for (boolean flying : new boolean[]{false, true}) {
                player.getAbilities().flying = flying;
                PlayerFormComponent.COMPONENT.get(player).isFlying = !flying;
                c.assertTrue(AnimSystem.isFlyingForAnimation(player, true) == flying,
                        "Local animation follows vanilla abilities even with a stale sync");
                c.assertTrue(AnimSystem.isFlyingForAnimation(player, false) == !flying,
                        "Remote animation follows the synced component, not local abilities");
            }
        } finally {
            player.discard();
        }
        c.succeed();
    }
}
