package industries.angelic.panoramaxxing.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;

final class PanoramaDelete extends PanoramaScroll {

    private static final int LINE = 12;
    private final String label, warning;
    private final List<Integer> destinations;
    private final boolean shared;
    private final Consumer<Boolean> result;
    private final List<String> lines = new ArrayList<>();
    private int top, labelEnd, destinationsStart;

    PanoramaDelete(String label, String warning, List<Integer> destinations, boolean shared, Consumer<Boolean> result) {
        this.label = label;
        this.warning = warning;
        this.destinations = destinations;
        this.shared = shared;
        this.result = result;
    }

    @Override
    public void initGui() {
        lines.clear();
        int wrap = Math.min(400, width - 32);
        lines.addAll(fontRendererObj.listFormattedStringToWidth(label, wrap));
        labelEnd = lines.size();
        if (!shared) lines.addAll(fontRendererObj.listFormattedStringToWidth(warning, wrap));
        if (!destinations.isEmpty()) {
            lines.add("");
            String hint = shared ? "sharedDimensions" : "clearDimensions";
            lines
                .addAll(fontRendererObj.listFormattedStringToWidth(I18n.format("panoramaxxing.gallery." + hint), wrap));
        }
        destinationsStart = lines.size();
        for (int id : destinations)
            lines.addAll(fontRendererObj.listFormattedStringToWidth(PanoramaDimensions.dimensionName(id), wrap));

        int content = lines.size() * LINE;
        int viewport = Math.min(content, (height - 88) / LINE * LINE);
        top = (height - viewport) / 2 - 4;
        layoutScroll(top, viewport, width - 10, content, 4 * LINE, scroll);
        int y = top + viewport + 16;
        if (shared) {
            buttonList.add(new GuiButton(0, width / 2 - 100, y, I18n.format("gui.done")));
        } else {
            buttonList.add(new GuiButton(1, width / 2 - 155, y, 150, 20, I18n.format("panoramaxxing.gallery.delete")));
            buttonList.add(new GuiButton(0, width / 2 + 5, y, 150, 20, I18n.format("gui.cancel")));
        }
    }

    @Override
    public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        String title = shared ? "inUse" : "deleteTitle";
        drawCenteredString(
            fontRendererObj,
            I18n.format("panoramaxxing.gallery." + title),
            width / 2,
            top - 22,
            0xFFFFFF);
        advanceScroll();
        int offset = (int) Math.round(displayedScroll);
        for (int i = Math.max(0, offset / LINE); i < lines.size(); i++) {
            int lineY = top + i * LINE - offset;
            if (lineY >= top + visibleHeight) break;
            int color = i < labelEnd ? 0xFFFF55 : i >= destinationsStart ? 0xC0C0C0 : 0xFFFFFF;
            drawCenteredString(fontRendererObj, lines.get(i), width / 2, lineY, color);
        }
        if (maxScroll > 0) drawScrollbar();
        super.drawScreen(x, y, ticks);
    }

    @Override
    boolean allowWheel() {
        return true;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0 && y >= top && y < top + visibleHeight && pressScrollbar(x, y)) return;
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) result.accept(false);
        if (key == Keyboard.KEY_UP) jumpTo(scroll - LINE);
        if (key == Keyboard.KEY_DOWN) jumpTo(scroll + LINE);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        result.accept(button.id == 1 && !shared);
    }
}
