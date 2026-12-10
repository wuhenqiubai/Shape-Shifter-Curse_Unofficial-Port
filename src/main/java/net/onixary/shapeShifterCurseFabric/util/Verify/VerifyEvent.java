package net.onixary.shapeShifterCurseFabric.util.Verify;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/*
public class VerifyEvent {
    @FunctionalInterface
    public static interface KeyMelt {
        void onKeyMelt(@Nullable Player invoker, KeySegment oldKeySegment, KeySegment newKeySegment);
    }

    @FunctionalInterface
    public static interface KeyLoad {
        void onKeyLoad(@Nullable Player invoker, KeySegment keySegment);
    }

    @Deprecated
    public static final Event<KeyMelt> ON_KEY_MELT = EventFactory.createArrayBacked(KeyMelt.class, callbacks -> (invoker, oldKeySegment, newKeySegment) -> {
        for (KeyMelt callback : callbacks) {
            callback.onKeyMelt(invoker, oldKeySegment, newKeySegment);
        }
    });

    @Deprecated
    public static final Event<KeyLoad> ON_KEY_LOAD = EventFactory.createArrayBacked(KeyLoad.class, callbacks -> (invoker, keySegment) -> {
        for (KeyLoad callback : callbacks) {
            callback.onKeyLoad(invoker, keySegment);
        }
    });

    // 每15s检查一次
    @Deprecated
    public static final Event<ServerTickEvents.EndTick> CHECK_AUTH = EventFactory.createArrayBacked(ServerTickEvents.EndTick.class, callbacks -> (server) -> {
        for (ServerTickEvents.EndTick callback : callbacks) {
            callback.onEndTick(server);
        }
    });
}
*/
