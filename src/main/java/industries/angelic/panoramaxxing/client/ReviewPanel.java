package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.texture.TextureUtil;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Fit a real full-window title frame into the review screen without changing GUI scale. */
final class ReviewPanel extends Gui {

    private int texture;
    private int sourceWidth;
    private int sourceHeight;
    private int left;
    private int top;
    private int width;
    private int height;

    void resize(Minecraft mc, int screenWidth, int screenHeight, int rail) {
        int start = rail > 0 ? 29 : 54;
        int margin = rail > 0 ? rail + 13 : 8;
        int available = Math.max(1, screenHeight - start - 32);
        double scale = Math.min((screenWidth - margin - 8.0) / mc.displayWidth, (double) available / mc.displayHeight);
        width = Math.max(1, (int) Math.round(mc.displayWidth * scale));
        height = Math.max(1, (int) Math.round(mc.displayHeight * scale));
        left = margin + (screenWidth - margin - 8 - width) / 2;
        top = start + (available - height) / 2;
    }

    int height() {
        return height;
    }

    boolean contains(int x, int y) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    void draw(Minecraft mc, int screenWidth, int screenHeight) {
        // Both native blur passes rebind the main framebuffer and reset its viewport.
        // Keep their projection intact, then copy on the GPU before drawing our controls.
        if (texture == 0) texture = TextureUtil.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        if (sourceWidth != mc.displayWidth || sourceHeight != mc.displayHeight) {
            sourceWidth = mc.displayWidth;
            sourceHeight = mc.displayHeight;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, 0, 0, sourceWidth, sourceHeight, 0);
        } else {
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, sourceWidth, sourceHeight);
        }
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        drawGradientRect(0, 0, screenWidth, screenHeight, 0xFF202020, 0xFF101010);
        drawRect(left - 1, top - 1, left + width + 1, top + height + 1, 0xFF808080);
        GL11.glColor4f(1, 1, 1, 1);
        func_152125_a(left, top, 0, 1, 1, -1, width, height, 1, 1);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    void close() {
        if (texture != 0) TextureUtil.deleteTexture(texture);
        texture = sourceWidth = sourceHeight = 0;
    }
}
