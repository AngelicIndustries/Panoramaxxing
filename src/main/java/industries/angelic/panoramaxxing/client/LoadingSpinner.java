package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.Gui;

final class LoadingSpinner extends Gui {

    // Wawel Auth's LoadingSpinner, with the same clockwise arc and fading tail.
    private static final int[][] RING = { { 3, 0 }, { 4, 0 }, { 5, 1 }, { 6, 2 }, { 6, 3 }, { 6, 4 }, { 5, 5 },
        { 4, 6 }, { 3, 6 }, { 2, 6 }, { 1, 5 }, { 0, 4 }, { 0, 3 }, { 0, 2 }, { 1, 1 }, { 2, 0 } };

    private LoadingSpinner() {}

    static void draw(int centerX, int centerY, long now) {
        for (int i = 0; i < 11; i++) {
            int[] p = RING[(int) ((now / 60 + 16 - i) % 16)];
            int x = centerX - 3 + p[0], y = centerY - 3 + p[1];
            drawRect(x, y, x + 1, y + 1, (255 * (11 - i) / 11 << 24) | 0xFFFFFF);
        }
    }
}
