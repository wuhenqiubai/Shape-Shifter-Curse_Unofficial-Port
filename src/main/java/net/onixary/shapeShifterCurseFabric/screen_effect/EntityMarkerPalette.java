package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityType;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;

import java.util.HashMap;
import java.util.Map;

import static net.onixary.shapeShifterCurseFabric.additional_power.EntityMarkerAction.MAX_SLOT;

final class EntityMarkerPalette implements SimpleSynchronousResourceReloadListener {
    private static final Identifier FILE = ShapeShifterCurseFabric.identifier("entity_markers.json");
    private Map<EntityType<?>, Integer> memberships = Map.of();
    private int[] colors = new int[MAX_SLOT];
    private DynamicTexture texture;
    private boolean dirty = true;

    @Override public Identifier getFabricId() { return FILE; }

    @Override public void onResourceManagerReload(ResourceManager resources) {
        Map<EntityType<?>, Integer> next = new HashMap<>();
        int[] argb = new int[MAX_SLOT];
        int used = 0;
        try (var reader = resources.getResourceOrThrow(FILE).openAsReader()) {
            for (JsonElement entry : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("slots")) {
                var obj = entry.getAsJsonObject();
                int slot = obj.get("id").getAsBigDecimal().intValueExact();
                if (slot < 1 || slot > MAX_SLOT) throw new IllegalArgumentException("Invalid slot: " + slot);
                int bit = 1 << (slot - 1);
                if ((used & bit) != 0) throw new IllegalArgumentException("Duplicate slot: " + slot);
                used |= bit;
                String color = obj.get("color").getAsString();
                if (!color.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) throw new IllegalArgumentException("Invalid color: " + color);
                int rgb = Integer.parseInt(color.substring(1, 7), 16);
                int alpha = color.length() == 9 ? Integer.parseInt(color.substring(7), 16) : 255;
                if (obj.has("opacity")) {
                    double opacity = obj.get("opacity").getAsDouble();
                    if (!(opacity >= 0 && opacity <= 1)) throw new IllegalArgumentException("Slot " + slot + ": opacity must be 0..1");
                    alpha = (int) Math.round(opacity * 255);
                }
                argb[slot - 1] = alpha << 24 | rgb;
                for (var name : obj.getAsJsonArray("entities")) {
                    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(name.getAsString()));
                    type.ifPresent(t -> next.merge(t, bit, (a,b) -> a | b));
                }
            }
        } catch (Exception e) {
            ShapeShifterCurseFabric.LOGGER.error("Could not read {}; retaining the previous entity marker palette", FILE, e);
            return;
        }
        memberships = next;
        colors = argb;
        dirty = true;
    }

    int slots(EntityType<?> type) { return memberships.getOrDefault(type, 0); }

    private DynamicTexture texture() {
        if (texture == null) texture = new DynamicTexture("SSC entity marker palette", MAX_SLOT, 1, false);
        if (dirty) {
            for (int i = 0; i < MAX_SLOT; i++) texture.getPixels().setPixel(i, 0, colors[i]);
            texture.upload();
            dirty = false;
        }
        return texture;
    }

    GpuTextureView textureView() { return texture().getTextureView(); }

    GpuSampler sampler() { return texture().getSampler(); }
}
