package net.onixary.shapeShifterCurseFabric.player_form.ability;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.util.util.PriorityList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class PowerCalcContext {
    public PriorityList<IModifyLayer> layers = new PriorityList<>();

    public HashMap<ResourceLocation, Integer> powerMap = new HashMap<>();  // 用于计算Power是否应该启用 >0代表启用

    public void addLayer(IModifyLayer layer, ResourceLocation layerID, int priority) {
        layers.add(layer, priority, layerID);
    }

    public void removeLayer(ResourceLocation layerID) {
        layers.removeById(layerID);
    }

    public void __addLayers(Player player) {
        PlayerAbilityUtils.MODIFY_LAYER_ADD_STAGE.invoker().modifyLayerCalc(this, player);
    }

    public void __executeLayer(Player player) {
        PlayerAbilityUtils.MODIFY_LAYER_CALC_PRE.invoker().modifyLayerCalc(this, player);
        List<IModifyLayer> layers = this.layers.calc();
        for (IModifyLayer layer : layers) {
            layer.modify(this, player);
        }
        PlayerAbilityUtils.MODIFY_LAYER_CALC_AFTER.invoker().modifyLayerCalc(this, player);
        PlayerAbilityUtils.MODIFY_LAYER_CALC_END.invoker().modifyLayerCalc(this, player);
    }

    public PowerSet __collectResult() {
        List<ResourceLocation> powers = new ArrayList<>();
        for (ResourceLocation id : powerMap.keySet()) {
            if (powerMap.get(id) > 0) {
                powers.add(id);
            }
        }
        return new PowerSet(powers);
    }

    public PowerSet __calc(Player player) {
        this.layers.clear();
        this.powerMap.clear();
        __addLayers(player);
        __executeLayer(player);
        return __collectResult();
    }

    public static PowerSet calc(Player player) {
        return new PowerCalcContext().__calc(player);
    }
}
