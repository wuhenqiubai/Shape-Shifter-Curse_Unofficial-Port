package net.onixary.shapeShifterCurseFabric.mana;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.util.UIPositionUtils;

@Environment(EnvType.CLIENT)
public final class SikaDeerCourageBar implements IManaRender {
    private static final ResourceLocation TEXTURE = ShapeShifterCurseFabric.identifier("textures/gui/deer_courage.png");

    @Override
    public void render(GuiGraphics context, float tickDelta) {
        var client = Minecraft.getInstance();
        if (client.options.hideGui || client.player == null) return;

        var pos = UIPositionUtils.getManaBarPosition();
        int x = pos.getA();
        int y = pos.getB();
        int fill = (int) (ManaUtils.getPlayerManaPercent(client.player, 0d) * 71);
        // 鹿角 8px + 间隔 1px + 条身 71px，与红狐魔力条同宽。
        context.blit(TEXTURE, x, y - 2, 73, 8, 8, 8);
        context.blit(TEXTURE, x + 9, y, 0, 0, 71, 5);
        context.blit(TEXTURE, x + 9, y - 2, 0, 8, fill, 8);
    }
}
