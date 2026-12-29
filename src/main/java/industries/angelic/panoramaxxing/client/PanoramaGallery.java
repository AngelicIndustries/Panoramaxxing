package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

final class PanoramaGallery extends GuiScreen {

    private static final int BACK = 0, SORT = 1, CONFIG = 2;
    private static final int TOP = 28, FOOTER = 32, GAP = 6;
    private static final int SCROLLBAR_WIDTH = 6, RIGHT_MARGIN = 4;
    private static final int GREEN = 0xFF55FF55;
    private static boolean sortByName;
    private final GuiScreen parent;
    private final List<String> newest = MenuPanorama.captures();
    private final List<String> captures = new ArrayList<>(newest);
    private ConfigButton configButton;
    private final Map<String, Tile> cache = new LinkedHashMap<>(32, 0.75f, true);
    private ExecutorService worker;
    private Future<?> loading;
    private int columns, left, tileWidth, rowHeight;
    private int visibleHeight, maxScroll, scroll, thumbHeight;
    private int dragOffset = -1;
    private int failed = -1;

    PanoramaGallery(GuiScreen parent) {
        this.parent = parent;
        if (sortByName) captures.sort(String.CASE_INSENSITIVE_ORDER);
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.gallery." + key);
    }

    @Override
    public void initGui() {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Panoramaxxing thumbnails");
                thread.setDaemon(true);
                return thread;
            });
        }
        dragOffset = -1;
        visibleHeight = height - FOOTER - TOP;
        int available = width - 22;
        columns = Math.max(1, (available + GAP) / 120);
        int fitTwoRows = ((visibleHeight - GAP) / 2 - 18) * 16 / 9;
        tileWidth = Math.min((available + GAP) / columns - GAP, Math.min(164, fitTwoRows));
        rowHeight = tileWidth * 9 / 16 + 18 + GAP;
        left = (width - columns * (tileWidth + GAP) + GAP) / 2;
        // Avoid showing a thin strip of the next row on compact screens.
        int leftover = (visibleHeight + GAP) % rowHeight;
        if (leftover < 16) visibleHeight -= leftover;
        int rows = (captures.size() + columns - 1) / columns;
        int content = rows * rowHeight - GAP;
        maxScroll = Math.max(0, content - visibleHeight);
        scroll = Math.min(scroll, maxScroll);
        if (maxScroll > 0) {
            thumbHeight = MathHelper.clamp_int(visibleHeight * visibleHeight / content, 32, visibleHeight - 8);
        }
        buttonList.add(new GuiButton(SORT, 6, 4, 86, 20, sortLabel()));
        configButton = new ConfigButton(CONFIG, width - 26, 4);
        buttonList.add(configButton);
        buttonList.add(new GuiButton(BACK, width - 82, height - 26, 76, 20, I18n.format("gui.back")));
    }

    private String sortLabel() {
        return text(sortByName ? "byName" : "byDate");
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case BACK:
                mc.displayGuiScreen(parent);
                break;
            case CONFIG:
                mc.displayGuiScreen(new ConfigGuiFactory.Screen(this));
                break;
            case SORT:
                sortByName = !sortByName;
                button.displayString = sortLabel();
                if (sortByName) captures.sort(String.CASE_INSENSITIVE_ORDER);
                else {
                    captures.clear();
                    captures.addAll(newest);
                }
                scroll = 0;
                failed = dragOffset = -1;
                break;
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == 1) mc.displayGuiScreen(parent);
        else super.keyTyped(character, key);
    }

    private int thumbTop() {
        return TOP + scroll * (visibleHeight - thumbHeight) / maxScroll;
    }

    private int scrollbarX() {
        return width - RIGHT_MARGIN - SCROLLBAR_WIDTH;
    }

    // GuiSlot draws its scrollbar as part of the entire list. Use the same bevel and proportions for the grid.
    private void drawScrollbar() {
        int x = scrollbarX();
        int right = x + SCROLLBAR_WIDTH;
        int y = thumbTop();
        drawRect(x, TOP, right, TOP + visibleHeight, 0xFF000000);
        drawRect(x, y, right, y + thumbHeight, 0xFF808080);
        drawRect(x, y, right - 1, y + thumbHeight - 1, 0xFFC0C0C0);
    }

    private void drag(int y) {
        int track = visibleHeight - thumbHeight;
        int pos = MathHelper.clamp_int(y - TOP - dragOffset, 0, track);
        scroll = (int) Math.round((double) pos * maxScroll / track);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) scroll = MathHelper.clamp_int(scroll - Integer.signum(wheel) * rowHeight / 2, 0, maxScroll);
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long duration) {
        if (dragOffset >= 0) drag(y);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0) dragOffset = -1;
        super.mouseMovedOrUp(x, y, button);
    }

    private int tileAt(int x, int y) {
        if (x < left || y < TOP || y >= TOP + visibleHeight) return -1;
        int col = (x - left) / (tileWidth + GAP);
        int offset = y - TOP + scroll;
        if (col >= columns || (x - left) % (tileWidth + GAP) >= tileWidth || offset % rowHeight >= rowHeight - GAP)
            return -1;
        int index = offset / rowHeight * columns + col;
        return index < captures.size() ? index : -1;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0 && y >= TOP && y < TOP + visibleHeight) {
            if (maxScroll > 0 && x >= scrollbarX() && x < scrollbarX() + SCROLLBAR_WIDTH) {
                int offset = y - thumbTop();
                if (offset >= 0 && offset < thumbHeight) {
                    dragOffset = offset;
                } else {
                    dragOffset = thumbHeight / 2;
                    drag(y);
                }
                return;
            }
            int index = tileAt(x, y);
            if (index < 0) return;
            mc.getSoundHandler()
                .playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1));
            String name = captures.get(index);
            if (!MenuPanorama.preview.read(name)) {
                failed = index;
                return;
            }
            failed = -1;
            mc.displayGuiScreen(new PanoramaPreview(name, mc.renderViewEntity, this));
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawGradientRect(0, 0, width, height, 0xFF202020, 0xFF101010);
        drawCenteredString(fontRendererObj, text("title"), width / 2, 9, 0xFFFFFF);
        if (captures.isEmpty()) {
            drawCenteredString(fontRendererObj, text("empty"), width / 2, height / 2 - 12, 0xFFFFFF);
            drawCenteredString(fontRendererObj, text("capture"), width / 2, height / 2 + 3, 0xFFFFFF);
        } else {
            int hovered = tileAt(mouseX, mouseY);
            drawGrid(hovered);
            if (maxScroll > 0) drawScrollbar();
            boolean error = failed >= 0 && (hovered == failed || hovered == -1);
            drawString(fontRendererObj, text(error ? "invalid" : "hint"), 8, height - 20, error ? 0xFF5555 : 0xFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        int hovered = tileAt(mouseX, mouseY);
        if (hovered >= 0) {
            String label = PanoramaFiles.displayName(captures.get(hovered));
            if (fontRendererObj.getStringWidth(label) > tileWidth - 6)
                drawCreativeTabHoveringText(label, width - 4, mouseY);
        }
        if (configButton.func_146115_a()) drawCreativeTabHoveringText(text("config"), mouseX, mouseY);
    }

    private void drawGrid(int hovered) {
        int first = scroll / rowHeight * columns;
        int end = Math.min(captures.size(), (scroll + visibleHeight + rowHeight - 1) / rowHeight * columns);
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - (TOP + visibleHeight) * scale, mc.displayWidth, visibleHeight * scale);
            for (int i = first; i < end; i++) {
                int x = left + i % columns * (tileWidth + GAP);
                int y = TOP + i / columns * rowHeight - scroll;
                drawTile(i, x, y, i == hovered);
            }
        } finally {
            GL11.glPopAttrib();
        }
        // Keep recently viewed rows for Back, but bound memory even for a large library.
        Iterator<Tile> oldest = cache.values()
            .iterator();
        while (cache.size() > Math.max(32, end - first)) {
            oldest.next()
                .release();
            oldest.remove();
        }
    }

    private void drawTile(int index, int x, int y, boolean hovered) {
        String name = captures.get(index);
        Tile tile = cache.computeIfAbsent(name, unused -> new Tile());
        GalleryThumbnail thumbnail = tile.thumbnail;
        // Never queue offscreen work when scrolling quickly.
        if (thumbnail == null && (loading == null || loading.isDone())) {
            File capture = new File(MenuPanorama.root(), name);
            loading = worker.submit(() -> { tile.thumbnail = GalleryThumbnail.read(capture); });
        }
        int right = x + tileWidth;
        int bottom = y + rowHeight - GAP;
        boolean selected = PanoramaConfig.selection()
            .equals(name);
        int border = hovered ? 0xFFFFFFFF : selected ? GREEN : 0xFF505050;
        drawRect(x, y, right, bottom, border);
        drawRect(x + 1, y + 1, right - 1, bottom - 1, hovered ? 0xFF404040 : 0xFF202020);
        if (thumbnail != null && thumbnail.image != null) {
            if (tile.texture == 0) {
                tile.texture = TextureUtil.glGenTextures();
                TextureUtil.uploadTextureImageAllocate(tile.texture, thumbnail.image, true, true);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, tile.texture);
            GL11.glColor4f(1, 1, 1, 1);
            func_152125_a(x + 1, y + 1, 0, 0, 1, 1, tileWidth - 2, bottom - y - 18, 1, 1);
            String size = thumbnail.resolution();
            badge(size, right - fontRendererObj.getStringWidth(size) - 9, bottom - 32, 0xFFFFFF);
        } else if (thumbnail == null) {
            LoadingSpinner.draw(x + tileWidth / 2, (y + bottom - 18) / 2, Minecraft.getSystemTime());
        } else {
            drawCenteredString(
                fontRendererObj,
                text("unavailable"),
                x + tileWidth / 2,
                (y + bottom) / 2 - 12,
                0xFFFFFF);
        }
        if (selected) badge(text("active"), x + 3, y + 3, GREEN);
        String label = PanoramaFiles.displayName(name);
        if (fontRendererObj.getStringWidth(label) > tileWidth - 6)
            label = fontRendererObj.trimStringToWidth(label, tileWidth - 6 - fontRendererObj.getStringWidth("..."))
                + "...";
        drawCenteredString(fontRendererObj, label, x + tileWidth / 2, bottom - 13, selected ? GREEN : 0xFFFFFF);
    }

    private void badge(String label, int x, int y, int color) {
        drawRect(x, y, x + fontRendererObj.getStringWidth(label) + 6, y + 13, 0xC0101010);
        drawString(fontRendererObj, label, x + 3, y + 3, color);
    }

    @Override
    public void onGuiClosed() {
        worker.shutdownNow();
        worker = null;
        loading = null;
        for (Tile tile : cache.values()) tile.release();
    }

    private static final class Tile {

        private volatile GalleryThumbnail thumbnail;
        private int texture;

        private void release() {
            if (texture != 0) TextureUtil.deleteTexture(texture);
            texture = 0;
        }
    }
}
