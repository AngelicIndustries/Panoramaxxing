package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

final class StarButton extends GuiButton {

    private static final ResourceLocation EMPTY = texture("empty"), FULL = texture("favorite"),
        HOVER_EMPTY = texture("hovered_empty"), HOVER_FULL = texture("hovered_favorite");
    boolean filtered;

    StarButton(int id, int x, int y, boolean filtered) {
        super(id, x, y, 20, 20, "");
        this.filtered = filtered;
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation("panoramaxxing", "textures/stars/" + name + ".png");
    }

    @Override
    public void drawButton(Minecraft mc, int x, int y) {
        // Keep the 20-pixel hit area and 16-pixel artwork of the adjacent gear.
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(xPosition + 2, yPosition + 2, 0);
            GL11.glScalef(0.8f, 0.8f, 1);
            GL11.glTranslatef(-xPosition, -yPosition, 0);
            super.drawButton(mc, x, y);
        } finally {
            GL11.glPopMatrix();
        }
        // The 9px icon needs 3.5px of padding inside the 16px button.
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(xPosition + 5.5f, yPosition + 5.5f, 0);
            drawStar(mc, 0, 0, filtered, field_146123_n);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static void drawStar(Minecraft mc, int x, int y, boolean active, boolean hovered) {
        mc.getTextureManager()
            .bindTexture(active ? (hovered ? HOVER_FULL : FULL) : (hovered ? HOVER_EMPTY : EMPTY));
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        func_146110_a(x, y, 0, 0, 9, 9, 9, 9);
    }
}
