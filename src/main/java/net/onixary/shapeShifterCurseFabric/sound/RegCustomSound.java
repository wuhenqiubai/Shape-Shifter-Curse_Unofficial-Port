package net.onixary.shapeShifterCurseFabric.sound;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;

public class RegCustomSound {
    public static final ResourceLocation AVALI_CHATTER_ID = ShapeShifterCurseFabric.identifier("avali_chatter");
    public static final SoundEvent AVALI_CHATTER = Registry.register(
            BuiltInRegistries.SOUND_EVENT, AVALI_CHATTER_ID, SoundEvent.createVariableRangeEvent(AVALI_CHATTER_ID));
    public static final Identifier SIKA_DEER_SOUND_ID = ShapeShifterCurseFabric.identifier("sika_deer_sound");
    public static final SoundEvent SIKA_DEER_SOUND = Registry.register(
            Registries.SOUND_EVENT, SIKA_DEER_SOUND_ID, SoundEvent.of(SIKA_DEER_SOUND_ID));

    public static void init() {
    }
}
