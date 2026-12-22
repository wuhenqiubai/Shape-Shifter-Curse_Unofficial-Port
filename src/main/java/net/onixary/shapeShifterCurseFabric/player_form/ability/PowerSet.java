package net.onixary.shapeShifterCurseFabric.player_form.ability;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 能力集合 由于部分Power重新添加会炸 所以用集合来计算是否移除这个Power
public class PowerSet {
    public List<ResourceLocation> powers;

    public PowerSet(List<ResourceLocation> powers) {
        this.powers = powers;
    }

    public PowerSet() {
        this.powers = new ArrayList<>();
    }

    public void loadFormPlayer(Player player) {
        this.powers.clear();
        for (PowerType<?> power : PowerHolderComponent.KEY.get(player).getPowersFromSource(PlayerAbilityUtils.PowerSource)) {
            this.powers.add(power.getIdentifier());
        }
    }

    // 返回值 -> 应加, 应减
    public Tuple<PowerSet, PowerSet> getDiff(PowerSet powerSet) {
        Set<ResourceLocation> thisSet = new HashSet<>(this.powers);
        Set<ResourceLocation> otherSet = new HashSet<>(powerSet.powers);
        List<ResourceLocation> onlyInThis = new ArrayList<>();
        List<ResourceLocation> onlyInOther = new ArrayList<>();
        for (ResourceLocation id : thisSet) {
            if (!otherSet.contains(id)) {
                onlyInThis.add(id);
            }
        }
        for (ResourceLocation id : otherSet) {
            if (!thisSet.contains(id)) {
                onlyInOther.add(id);
            }
        }
        return new Tuple<>(new PowerSet(onlyInOther), new PowerSet(onlyInThis));
    }
}
