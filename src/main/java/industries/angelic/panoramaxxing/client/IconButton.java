package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

final class IconButton extends GuiButton {

    private static final ResourceLocation CARBON = new ResourceLocation("panoramaxxing", "textures/carbon_icons.png");
    private static final ResourceLocation GREY_DELETE = new ResourceLocation("panoramaxxing", "grey_delete");
    private static final ResourceLocation LOCK = new ResourceLocation("panoramaxxing", "textures/lock.png");
    private static final ResourceLocation HAMBURGER = new ResourceLocation("panoramaxxing", "textures/hamburger.png");
    private static final ResourceLocation TITLE = new ResourceLocation("panoramaxxing", "textures/menu_m.png");
    private static final ResourceLocation FILE = new ResourceLocation("panoramaxxing", "textures/pick_file.png");

    enum Icon {
        PICK_FILE,
        MENU,
        DELETE,
        SAVE,
        UNDO,
        REDO
    }

    private final Icon icon;

    IconButton(int id, int x, int y, Icon icon) {
        super(id, x, y, 20, 20, "");
        this.icon = icon;
    }

    private static void bind(Minecraft mc, ResourceLocation resource, float tint) {
        mc.getTextureManager()
            .bindTexture(resource);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(tint, tint, tint, 1);
    }

    private static void drawDelete(Minecraft mc, int x, int y, boolean hover) {
        TextureManager textures = mc.getTextureManager();
        if (!hover && textures.getTexture(GREY_DELETE) == null) textures.loadTexture(GREY_DELETE, new GreyDelete());
        bind(mc, hover ? CARBON : GREY_DELETE, 1);
        func_152125_a(x - 6, y - 6, 0, 16, 16, 16, 12, 12, 80, 96);
    }

    // Rebuild on resource reload. Carbon's red channel holds the three shades of the bin.
    private static final class GreyDelete extends AbstractTexture {

        @Override
        public void loadTexture(IResourceManager resources) throws IOException {
            try (InputStream stream = resources.getResource(CARBON)
                .getInputStream()) {
                BufferedImage atlas = ImageIO.read(stream);
                if (atlas == null) throw new IOException("Cannot read Carbon icons");
                int width = atlas.getWidth(), height = atlas.getHeight();
                int[] pixels = atlas.getRGB(0, 0, width, height, null, 0, width);
                for (int i = 0; i < pixels.length; i++) {
                    int shade = (pixels[i] >>> 16) & 255;
                    pixels[i] = (pixels[i] & 0xFF000000) | (shade * 0x010101);
                }
                TextureUtil.allocateTexture(getGlTextureId(), width, height);
                TextureUtil.uploadTexture(getGlTextureId(), pixels, width, height);
            }
        }
    }

    static void drawLock(Minecraft mc, int x, int y) {
        bind(mc, LOCK, 1);
        func_152125_a(x, y, 0, 0, 16, 16, 12, 12, 16, 16);
    }

    static void drawActions(Minecraft mc, int x, int y, boolean hover) {
        bind(mc, HAMBURGER, hover ? 1 : 0.86f);
        func_146110_a(x, y, 0, 0, 16, 16, 16, 16);
        GL11.glColor4f(1, 1, 1, 1);
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        if (icon == Icon.PICK_FILE) {
            // Match the 16px star and gear artwork, retaining the 20px hit area.
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(xPosition + 2, yPosition + 2, 0);
                GL11.glScalef(0.8f, 0.8f, 1);
                GL11.glTranslatef(-xPosition, -yPosition, 0);
                drawIcon(mc, mouseX, mouseY);
            } finally {
                GL11.glPopMatrix();
            }
        } else drawIcon(mc, mouseX, mouseY);
    }

    private void drawIcon(Minecraft mc, int mouseX, int mouseY) {
        super.drawButton(mc, mouseX, mouseY);
        if (icon == Icon.DELETE) {
            drawDelete(mc, xPosition + 10, yPosition + 10, enabled && func_146115_a());
            return;
        }
        bind(mc, icon == Icon.MENU ? TITLE : icon == Icon.PICK_FILE ? FILE : CARBON, enabled ? 1 : 0.45f);
        int x = xPosition + 2, y = yPosition + 2;
        switch (icon) {
            case MENU -> func_152125_a(x + 1, y, 0, 0, 116, 128, 14, 16, 116, 128);
            case PICK_FILE -> func_146110_a(x, y, 0, 0, 16, 16, 16, 16);
            case SAVE -> func_146110_a(x, y, 64, 64, 16, 16, 80, 96);
            case UNDO -> func_146110_a(x, y, 0, 0, 16, 16, 80, 96);
            case REDO -> func_152125_a(x, y, 16, 0, -16, 16, 16, 16, 80, 96);
        }
        GL11.glColor4f(1, 1, 1, 1);
    }
}
