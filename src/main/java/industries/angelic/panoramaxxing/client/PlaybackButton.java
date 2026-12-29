package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/** Use the current resource pack's button with a pixel glyph in Minecraft's text colours. */
final class PlaybackButton extends GuiButton {

    boolean playing;
    boolean pauseIcon;

    PlaybackButton(int id) {
        super(id, 6, 0, 20, 20, "");
    }

    boolean contains(int x, int y) {
        return x >= xPosition && x < xPosition + width && y >= yPosition && y < yPosition + height;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        super.drawButton(mc, mouseX, mouseY);
        int colour = !enabled ? 0xFFA0A0A0 : contains(mouseX, mouseY) ? 0xFFFFFFA0 : 0xFFFFFFFF;
        glyph(xPosition + 1, yPosition + 1, 0xFF373737);
        glyph(xPosition, yPosition, colour);
    }

    private void glyph(int x, int y, int colour) {
        if (playing && pauseIcon) {
            drawRect(x + 5, y + 5, x + 9, y + 15, colour);
            drawRect(x + 11, y + 5, x + 15, y + 15, colour);
        } else if (playing) {
            drawRect(x + 6, y + 6, x + 14, y + 14, colour);
        } else {
            for (int i = 0; i < 5; i++) {
                drawRect(x + 5, y + 5 + i, x + 7 + 2 * i, y + 6 + i, colour);
                drawRect(x + 5, y + 14 - i, x + 7 + 2 * i, y + 15 - i, colour);
            }
        }
    }
}
