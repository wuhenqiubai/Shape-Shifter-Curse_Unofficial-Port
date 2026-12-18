package net.onixary.shapeShifterCurseFabric.mana;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import com.mojang.datafixers.util.Pair;
import net.onixary.shapeShifterCurseFabric.util.UIPositionUtils;

import static net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric.MOD_ID;

@Environment(EnvType.CLIENT)
public class FamiliarFoxManaBar implements IManaRender{
    private static final Minecraft mc = Minecraft.getInstance();

    private static final Identifier BarTexFullID = Identifier.fromNamespaceAndPath(MOD_ID, "textures/gui/familiar_fox_mana_bar_full.png");
    private static final Identifier BarTexEmptyID = Identifier.fromNamespaceAndPath(MOD_ID, "textures/gui/familiar_fox_mana_bar_empty.png");

    @Override
    public boolean OverrideInstinctBar() {
        return false;
    }

    @Override
    public void render(GuiGraphicsExtractor context, float tickDelta) {
        if (!mc.gui.hud.isHidden()) {
            Pair<Integer, Integer> pos = UIPositionUtils.getManaBarPosition();
            this.renderBar(context, tickDelta, pos.getFirst(), pos.getSecond());
        }
    }

    private void renderBar(GuiGraphicsExtractor context, float tickDelta, int x, int y) {
        int instinctWidth = (int) Math.ceil(80 * ManaUtils.getPlayerManaPercent(mc.player, 0.0d));
        context.blit(RenderPipelines.GUI_TEXTURED, BarTexEmptyID, x, y, 0, 0, 80, 5, 80, 5, 80, 5, -1);
        context.blit(RenderPipelines.GUI_TEXTURED, BarTexFullID, x, y, 0, 0, instinctWidth, 5, instinctWidth, 5, 80, 5, -1);
    }
}