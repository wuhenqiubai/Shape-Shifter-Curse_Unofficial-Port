package net.onixary.shapeShifterCurseFabric.player_form.ability;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.world.entity.player.Player;

public class NormalModifyLayer implements IModifyLayer {
    @Override
    public void modify(PowerCalcContext context, Player player) {

    }

    public void loadFormJson(JsonObject json) throws JsonParseException {
        // TODO
    }
}
