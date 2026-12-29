package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

final class ConfigButton extends GuiButton {

    private static final ResourceLocation TEXTURE = new ResourceLocation("panoramaxxing", "textures/config.png");

    ConfigButton(int id, int x, int y) {
        super(id, x, y, 20, 20, "");
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        field_146123_n = mousePressed(mc, mouseX, mouseY);
        mc.getTextureManager()
            .bindTexture(TEXTURE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        func_146110_a(xPosition + 2, yPosition + 2, field_146123_n ? 16 : 0, 0, 16, 16, 32, 16);
    }
}
