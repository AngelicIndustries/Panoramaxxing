package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.MathHelper;

import org.lwjgl.input.Keyboard;

/** Shared gallery and export menus. Mouse movement takes focus back from the keyboard. */
final class PanoramaPopup extends Gui {

    final GuiButton[] buttons;
    int focus = -1;
    private int mouseX = -1, mouseY;

    PanoramaPopup(Minecraft mc, int width, int height, int anchorX, int anchorY, boolean alignRight, String... labels) {
        int w = 0;
        for (String label : labels) w = Math.max(w, mc.fontRenderer.getStringWidth(label) + 24);
        int x = MathHelper.clamp_int(alignRight ? anchorX - w : anchorX, 2, width - w - 2);
        int y = anchorY + 20 * labels.length + 2 <= height ? anchorY : anchorY - 20 * (labels.length + 1);
        buttons = new GuiButton[labels.length];
        for (int i = 0; i < labels.length; i++) buttons[i] = new GuiButton(i, x, y + i * 20, w, 20, labels[i]);
    }

    int optionAt(int x, int y) {
        GuiButton first = buttons[0];
        if (x < first.xPosition || x >= first.xPosition + first.width || y < first.yPosition) return -1;
        int index = (y - first.yPosition) / 20;
        return index < buttons.length ? index : -1;
    }

    boolean select(Minecraft mc, int index) {
        if (!buttons[index].enabled) return false;
        buttons[index].func_146113_a(mc.getSoundHandler());
        return true;
    }

    int key(int key) {
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) return Math.max(0, focus);
        if (key == Keyboard.KEY_DOWN || key == Keyboard.KEY_TAB || key == Keyboard.KEY_UP) {
            for (int i = 0; i < buttons.length; i++) {
                if (key == Keyboard.KEY_UP) focus = focus <= 0 ? buttons.length - 1 : focus - 1;
                else focus = (focus + 1) % buttons.length;
                if (buttons[focus].enabled) break;
            }
        }
        return -1;
    }

    void draw(Minecraft mc, int x, int y) {
        GuiButton first = buttons[0];
        drawRect(
            first.xPosition - 1,
            first.yPosition - 1,
            first.xPosition + first.width + 1,
            first.yPosition + 20 * buttons.length + 1,
            0xFF000000);
        if (x != mouseX || y != mouseY) {
            mouseX = x;
            mouseY = y;
            focus = optionAt(x, y);
        }
        for (GuiButton option : buttons) {
            boolean focused = option.id == focus;
            option.drawButton(mc, focused ? option.xPosition : -1, focused ? option.yPosition : -1);
        }
    }
}
