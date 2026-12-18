package net.onixary.shapeShifterCurseFabric.mana;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.util.UIPositionUtils;

@Environment(EnvType.CLIENT)
public final class SikaDeerCourageBar implements IManaRender {
    private static final Identifier TEXTURE = ShapeShifterCurseFabric.identifier("textures/gui/deer_courage.png");

    @Override
    public void render(GuiGraphicsExtractor context, float tickDelta) {
        var client = Minecraft.getInstance();
        if (client.gui.hud.isHidden() || client.player == null) return;

        var pos = UIPositionUtils.getManaBarPosition();
        int x = pos.getFirst();
        int y = pos.getSecond();
        int fill = (int) (ManaUtils.getPlayerManaPercent(client.player, 0d) * 71);
        // 鹿角 8px + 间隔 1px + 条身 71px，与红狐魔力条同宽。
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y - 2, 73, 8, 8, 8, 8, 8, 256, 256, -1);
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 9, y, 0, 0, 71, 5, 71, 5, 256, 256, -1);
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 9, y - 2, 0, 8, fill, 8, fill, 8, 256, 256, -1);
    }
}
