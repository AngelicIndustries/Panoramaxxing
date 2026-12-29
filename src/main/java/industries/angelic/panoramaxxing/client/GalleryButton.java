package industries.angelic.panoramaxxing.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;

import org.lwjgl.opengl.GL11;

/** Keep the gallery beside Language, including in the live menu preview. */
public final class GalleryButton extends GuiButton {

    private static final int SIZE = 20, GAP = 4;

    private GalleryButton(int x, int y) {
        super(0x504D58, x, y, SIZE, SIZE, "");
    }

    public static void add(List<GuiButton> buttons, GuiButton language, GuiButton refresh) {
        if (!PanoramaConfig.showGalleryButton || language == null || !language.visible) return;
        int x = language.xPosition - SIZE - GAP;
        int y = language.yPosition;
        if (!fits(buttons, refresh, x, y, SIZE, SIZE)) return;
        if (refresh != null && refresh.visible && overlaps(refresh, x, y, SIZE, SIZE)) {
            int left = x - refresh.width - GAP;
            int above = y - refresh.height - GAP;
            if (fits(buttons, refresh, left, y, refresh.width, refresh.height)) {
                refresh.xPosition = left;
                refresh.yPosition = y;
            } else if (fits(buttons, refresh, x, above, refresh.width, refresh.height)) {
                refresh.xPosition = x;
                refresh.yPosition = above;
            } else return;
        }
        buttons.add(new GalleryButton(x, y));
    }

    private static boolean fits(List<GuiButton> buttons, GuiButton ignore, int x, int y, int w, int h) {
        if (x < 0 || y < 0) return false;
        for (GuiButton button : buttons) {
            if (button != ignore && button.visible && overlaps(button, x, y, w, h)) return false;
        }
        return true;
    }

    private static boolean overlaps(GuiButton button, int x, int y, int w, int h) {
        return x < button.xPosition + button.width && x + w > button.xPosition
            && y < button.yPosition + button.height
            && y + h > button.yPosition;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        super.drawButton(mc, mouseX, mouseY);
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(TextureMap.locationItemsTexture);
        // The vanilla frame spans columns 2-14. Leave room for the loop without pushing the frame down.
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(xPosition + 1.5f, yPosition + 1, 0);
            drawTexturedModelRectFromIcon(0, 0, Items.painting.getIconFromDamage(0), 16, 16);
        } finally {
            GL11.glPopMatrix();
        }
    }
}
