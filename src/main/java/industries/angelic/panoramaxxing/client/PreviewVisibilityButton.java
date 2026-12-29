package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

/** The Iris shader preview toggle from Angelica, usable without its renderer. */
final class PreviewVisibilityButton extends GuiButton {

    private static final ResourceLocation WIDGETS = new ResourceLocation("panoramaxxing", "textures/iris_widgets.png");
    boolean hidden;

    PreviewVisibilityButton(int id, int screenWidth, int screenHeight) {
        super(id, buttonX(screenWidth), screenHeight - 39, 20, 20, "");
    }

    private static int buttonX(int screenWidth) {
        // Angelica centres the icon in the space to the right of a 308-pixel action row.
        float rowEnd = screenWidth / 2.0f + 154;
        float margin = screenWidth - rowEnd;
        if (margin > 100) return screenWidth - 50;
        if (margin < 20) return screenWidth - 20;
        return (int) (rowEnd + margin / 2) - 10;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        field_146123_n = mousePressed(mc, mouseX, mouseY);
        int v = getHoverState(field_146123_n) == 2 ? 166 : 146;
        mc.getTextureManager()
            .bindTexture(WIDGETS);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        drawTexturedModalRect(xPosition, yPosition, hidden ? 20 : 0, v, width, height);
    }
}
