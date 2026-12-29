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
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class PanoramaGallery extends GuiScreen {

    private static final int BACK = 0, SORT = 1, CONFIG = 2, FILTER = 3, IMPORT = 4, SHUFFLE = 5;
    private static final int TOP = 36, FOOTER = 66, GAP = 6;
    private static final int SCROLLBAR_WIDTH = 6, RIGHT_MARGIN = 4;
    private static final int GREEN = 0xFF55FF55;
    private static boolean sortByName;
    private final GuiScreen parent;
    private final ScrollingExtrasCompat extras = ScrollingExtrasCompat.create();
    private final List<String> captures = new ArrayList<>();
    private Favourites favourites;
    private StarButton filter;
    private GuiButton shuffle;
    private boolean onlyFavourites;
    private String error;
    private String reveal;
    private ConfigButton configButton;
    private final Map<String, Tile> cache = new LinkedHashMap<>(32, 0.75f, true);
    private ExecutorService worker;
    private Future<?> loading;
    private int columns, left, tileWidth, rowHeight;
    private int visibleHeight, maxScroll, thumbHeight;
    private double scroll, scrollTarget, scrollVelocity;
    private double displayedScroll;
    private long lastScrollFrame;
    private int scale;
    private boolean dragging;
    private double dragOffset;

    PanoramaGallery(GuiScreen parent) {
        this.parent = parent;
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
        dragging = false;
        scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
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
        filter = new StarButton(FILTER, width - 48, 6, onlyFavourites);
        buttonList.add(filter);
        configButton = new ConfigButton(CONFIG, width - 26, 6);
        buttonList.add(configButton);
        int mid = width / 2;
        buttonList.add(new GuiButton(SORT, mid - 154, height - 52, 150, 20, sortLabel()));
        shuffle = new GuiButton(SHUFFLE, mid + 4, height - 52, 150, 20, shuffleLabel());
        buttonList.add(shuffle);
        buttonList.add(new GuiButton(IMPORT, mid - 154, height - 28, 150, 20, text("import")));
        buttonList.add(new GuiButton(BACK, mid + 4, height - 28, 150, 20, I18n.format("gui.back")));
        refresh(scroll);
        if (reveal != null) {
            int index = captures.indexOf(reveal);
            if (index >= 0) jumpTo(index / columns * rowHeight);
            reveal = null;
        }
    }

    private void refresh(double position) {
        captures.clear();
        captures.addAll(MenuPanorama.captures());
        favourites = new Favourites(captures);
        if (onlyFavourites) captures.removeIf(name -> !favourites.contains(name));
        if (sortByName) captures.sort(String.CASE_INSENSITIVE_ORDER);
        int rows = (captures.size() + columns - 1) / columns;
        int content = rows * rowHeight - GAP;
        maxScroll = Math.max(0, content - visibleHeight);
        jumpTo(position);
        displayedScroll = scroll;
        if (maxScroll > 0) {
            thumbHeight = MathHelper.clamp_int(visibleHeight * visibleHeight / content, 32, visibleHeight - 8);
        }
        dragging = false;
        error = null;
    }

    void invalidate(String name) {
        Tile tile = cache.remove(name);
        if (tile != null) tile.release();
    }

    void imported(PackImporter.Result result) {
        onlyFavourites = false;
        reveal = result.name;
        MenuPanorama.preview.install(result.name, result.faces, result.mask, result.settings);
        mc.displayGuiScreen(new PanoramaPreview(result.name, mc.renderViewEntity, this));
    }

    private String shuffleLabel() {
        return text(PanoramaConfig.shuffleEnabled() ? "shuffleOn" : "shuffleOff");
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
                mc.displayGuiScreen(ConfigGuiFactory.forGallery(this));
                break;
            case SORT:
                sortByName = !sortByName;
                button.displayString = sortLabel();
                refresh(0);
                break;
            case FILTER:
                onlyFavourites = !onlyFavourites;
                filter.filtered = onlyFavourites;
                refresh(0);
                break;
            case SHUFFLE:
                PanoramaConfig.toggleShuffle();
                shuffle.displayString = shuffleLabel();
                break;
            case IMPORT:
                mc.displayGuiScreen(new PanoramaImport(this));
                break;
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == 1) mc.displayGuiScreen(parent);
        else super.keyTyped(character, key);
    }

    private double thumbTop() {
        return TOP + MathHelper.clamp_double(scroll, 0, maxScroll) * (visibleHeight - thumbHeight) / maxScroll;
    }

    private int scrollbarX() {
        return width - RIGHT_MARGIN - SCROLLBAR_WIDTH;
    }

    // GuiSlot draws its scrollbar as part of the entire list. Use the same bevel and proportions for the grid.
    private void drawScrollbar() {
        int x = scrollbarX();
        int right = x + SCROLLBAR_WIDTH;
        drawRect(x, TOP, right, TOP + visibleHeight, 0xFF000000);
        GL11.glPushMatrix();
        GL11.glTranslated(0, Math.round(thumbTop() * scale) / (double) scale, 0);
        drawRect(x, 0, right, thumbHeight, 0xFF808080);
        drawRect(x, 0, right - 1, thumbHeight - 1, 0xFFC0C0C0);
        GL11.glPopMatrix();
    }

    private double pointerY(int rawY) {
        return (mc.displayHeight - rawY - 0.5) / scale;
    }

    private double eventY(int y) {
        int rawY = Mouse.getEventY();
        // Direct GUI calls can supply coordinates independently of the current mouse event.
        return height - rawY * height / mc.displayHeight - 1 == y ? pointerY(rawY) : y + 0.5;
    }

    private void drag(double pointer) {
        double position = (pointer - TOP - dragOffset) / (visibleHeight - thumbHeight);
        jumpTo(MathHelper.clamp_double(position, 0, 1) * maxScroll);
    }

    private void jumpTo(double position) {
        if (extras != null) extras.stop();
        scroll = scrollTarget = MathHelper.clamp_double(position, 0, maxScroll);
        scrollVelocity = 0;
    }

    public boolean isScrollingLocally() {
        return scroll != scrollTarget || dragging;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || dragging || maxScroll == 0) return;
        double step = -Integer.signum(wheel) * rowHeight * 0.5;
        if (extras != null && extras.wheel(scroll, step, maxScroll)) {
            scrollVelocity = 0;
            return;
        }
        // Keep momentum between notches, but discard any queued travel on reversal.
        if ((scrollTarget - scroll) * step < 0) jumpTo(scroll);
        if (scroll == scrollTarget) lastScrollFrame = 0;
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget + step));
    }

    private void updateScroll() {
        if (extras != null && extras.moving()) {
            double next = extras.advance(scroll);
            int margin = extras.moving() ? ScrollingExtrasCompat.OVERSCROLL : 0;
            scroll = scrollTarget = MathHelper.clamp_double(next, -margin, maxScroll + margin);
            return;
        }
        if (scroll == scrollTarget) return;
        long now = System.nanoTime();
        double dt = lastScrollFrame == 0 ? 0 : (now - lastScrollFrame) * 1.0e-9;
        lastScrollFrame = now;
        // Display.sync can carry one 30 FPS menu interval into the first moving frame.
        if (scrollVelocity == 0) dt = Math.min(dt, 1.0 / 60);
        // Exact critically damped spring. At 30/s a single notch covers 98% of its distance in 195 ms.
        double rate = 30;
        double decay = Math.exp(-rate * dt);
        double offset = scroll - scrollTarget;
        double change = (scrollVelocity + rate * offset) * dt;
        scroll = scrollTarget + (offset + change) * decay;
        scrollVelocity = (scrollVelocity - rate * change) * decay;
        if (Math.abs(scrollTarget - scroll) < 0.1) jumpTo(scrollTarget);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0 && dragging) {
            drag(eventY(y));
            dragging = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

    private int tileAt(int x, int y) {
        if (x < left || y < TOP || y >= TOP + visibleHeight) return -1;
        int col = (x - left) / (tileWidth + GAP);
        int offset = (int) Math.floor(y - TOP + displayedScroll);
        if (offset < 0) return -1;
        if (col >= columns || (x - left) % (tileWidth + GAP) >= tileWidth || offset % rowHeight >= rowHeight - GAP)
            return -1;
        int index = offset / rowHeight * columns + col;
        return index < captures.size() ? index : -1;
    }

    private boolean overCorner(int index, int x, int y, boolean right) {
        if (index < 0) return false;
        int start = left + index % columns * (tileWidth + GAP);
        double top = TOP + index / columns * rowHeight - displayedScroll;
        return y < top + 19 && (right ? x >= start + tileWidth - 19 : x < start + 19);
    }

    private void confirmDelete(String name) {
        String warning = text(name.equals(PanoramaConfig.selection()) ? "deleteActive" : "deleteWarning");
        String label = PanoramaFiles.displayName(name);
        GuiYesNo dialog = new GuiYesNo((confirmed, ignored) -> {
            boolean failed = confirmed && !MenuPanorama.delete(name);
            if (confirmed) invalidate(name);
            mc.displayGuiScreen(this);
            if (failed) error = "deleteError";
        }, text("deleteTitle"), "", text("delete"), I18n.format("gui.cancel"), 0) {

            @Override
            public void drawScreen(int x, int y, float ticks) {
                super.drawScreen(x, y, ticks);
                int lineY = 88;
                for (String line : fontRendererObj.listFormattedStringToWidth(label, width - 20)) {
                    drawCenteredString(fontRendererObj, line, width / 2, lineY, 0xFFFF55);
                    lineY += 10;
                }
                drawCenteredString(fontRendererObj, warning, width / 2, lineY + 6, 0xFFFFFF);
            }

            @Override
            protected void keyTyped(char character, int key) {
                if (key == 1) mc.displayGuiScreen(PanoramaGallery.this);
            }
        };
        mc.displayGuiScreen(dialog);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0 && y >= TOP && y < TOP + visibleHeight) {
            if (maxScroll > 0 && x >= scrollbarX() && x < scrollbarX() + SCROLLBAR_WIDTH) {
                jumpTo(scroll);
                dragging = true;
                double pointer = eventY(y);
                dragOffset = pointer - thumbTop();
                if (dragOffset < 0 || dragOffset >= thumbHeight) {
                    dragOffset = thumbHeight / 2.0;
                    drag(pointer);
                }
                return;
            }
            int index = tileAt(x, y);
            if (index < 0) return;
            mc.getSoundHandler()
                .playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1));
            String name = captures.get(index);
            error = null;
            if (overCorner(index, x, y, false)) {
                confirmDelete(name);
                return;
            }
            if (overCorner(index, x, y, true)) {
                if (!favourites.toggle(name)) error = "starError";
                else if (onlyFavourites) refresh(scroll);
                return;
            }
            if (!MenuPanorama.preview.read(name)) {
                error = "invalid";
                return;
            }
            mc.displayGuiScreen(new PanoramaPreview(name, mc.renderViewEntity, this));
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // GuiScreen delivers drag events at 20 Hz and rounds them to whole GUI pixels.
        if (dragging && Mouse.isButtonDown(0)) drag(pointerY(Mouse.getY()));
        else updateScroll();
        // Use the same display-pixel offset for the grid and its hit boxes at every GUI scale.
        displayedScroll = Math.round(scroll * scale) / (double) scale;
        drawDefaultBackground();
        int bottom = height - FOOTER + 4;
        drawRect(0, TOP - 4, width, bottom, 0x80000000);
        drawGradientRect(0, TOP - 4, width, TOP, 0xFF000000, 0);
        drawGradientRect(0, bottom - 4, width, bottom, 0, 0xFF000000);
        if (error == null) drawCenteredString(fontRendererObj, text("title"), width / 2, 12, 0xFFFFFF);
        int hovered = tileAt(mouseX, mouseY);
        boolean star = overCorner(hovered, mouseX, mouseY, true);
        boolean trash = overCorner(hovered, mouseX, mouseY, false);
        if (captures.isEmpty()) {
            drawCenteredString(
                fontRendererObj,
                text(onlyFavourites ? "noFavourites" : "empty"),
                width / 2,
                (TOP + bottom) / 2 - 12,
                0xFFFFFF);
            drawCenteredString(
                fontRendererObj,
                text(onlyFavourites ? "starHint" : "capture"),
                width / 2,
                (TOP + bottom) / 2 + 3,
                0xFFFFFF);
        } else {
            drawGrid(hovered, star, trash);
            if (maxScroll > 0) drawScrollbar();
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (error != null) drawCenteredString(fontRendererObj, text(error), width / 2, 12, 0xFF5555);
        if (hovered >= 0) {
            String name = captures.get(hovered);
            String label = PanoramaFiles.displayName(name);
            if (trash) drawCreativeTabHoveringText(text("delete"), mouseX, mouseY);
            else if (star)
                drawCreativeTabHoveringText(text(favourites.contains(name) ? "removeStar" : "addStar"), mouseX, mouseY);
            else if (fontRendererObj.getStringWidth(label) > tileWidth - 6)
                drawCreativeTabHoveringText(label, width - 4, mouseY);
        }
        if (filter.func_146115_a())
            drawCreativeTabHoveringText(text(onlyFavourites ? "showAll" : "showFavourites"), mouseX, mouseY);
        if (shuffle.func_146115_a()) drawCreativeTabHoveringText(text("shuffleHint"), mouseX, mouseY);
        if (configButton.func_146115_a()) drawCreativeTabHoveringText(text("config"), mouseX, mouseY);
    }

    private void drawGrid(int hovered, boolean star, boolean trash) {
        int first = Math.max(0, (int) displayedScroll / rowHeight) * columns;
        int end = Math.min(captures.size(), (int) Math.ceil((displayedScroll + visibleHeight) / rowHeight) * columns);
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - (TOP + visibleHeight) * scale, mc.displayWidth, visibleHeight * scale);
            GL11.glTranslated(0, -displayedScroll, 0);
            for (int i = first; i < end; i++) {
                int x = left + i % columns * (tileWidth + GAP);
                int y = TOP + i / columns * rowHeight;
                drawTile(i, x, y, i == hovered, i == hovered && star, i == hovered && trash);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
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

    private void drawTile(int index, int x, int y, boolean hovered, boolean star, boolean trash) {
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
        StarButton.drawStar(mc, right - 15, y + 6, favourites.contains(name), star);
        IconButton.drawDelete(mc, x + 10, y + 10, trash);
        int activeWidth = fontRendererObj.getStringWidth(text("active")) + 6;
        if (selected && activeWidth <= tileWidth - 38)
            badge(text("active"), x + (tileWidth - activeWidth) / 2, y + 4, GREEN);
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
        jumpTo(scroll);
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
