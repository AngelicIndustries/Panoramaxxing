package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.DimensionManager;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** Edit a private draft. A picker commits one row and only Save writes the Forge config. */
final class PanoramaDimensions extends PanoramaScroll {

    private static final int ROW = 40, FOOTER = 42;
    private final PanoramaGallery parent;
    private final Map<Integer, List<String>> draft = PanoramaConfig.dimensionDraft();
    private final Set<String> available = new HashSet<>(MenuPanorama.captures());
    private final List<Row> rows = new ArrayList<>();
    private ExecutorService worker;
    private Future<?> loading;
    private int top, left, rowWidth, revision;
    private boolean locked;
    private List<String> notice;
    private int focus = -1;
    private GuiButton export;

    PanoramaDimensions(PanoramaGallery parent) {
        this.parent = parent;
    }

    static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.dimensions." + key, args);
    }

    static String dimensionName(int id) {
        try {
            if (DimensionManager.isDimensionRegistered(id)) {
                String name = DimensionManager.createProviderFor(id)
                    .getDimensionName();
                if (name != null && !name.trim()
                    .isEmpty()) return name + " (" + id + ")";
            }
        } catch (RuntimeException | LinkageError unavailable) {
            // Some mod providers need a live world to supply their name.
        }
        return I18n.format("panoramaxxing.gallery.dimensionId", id);
    }

    final class Selection {

        final int id;
        final String title;
        final List<String> choices;

        Selection(Row row) {
            id = row.id;
            title = row.title;
            choices = new ArrayList<>(draft.getOrDefault(id, Collections.emptyList()));
        }

        void toggle(String name) {
            choices.retainAll(available);
            if (!choices.remove(name)) choices.add(name);
        }

        String description() {
            return describe(choices, DimensionScenes.defaults(id));
        }

        void accept() {
            if (choices.isEmpty()) draft.remove(id);
            else draft.put(id, new ArrayList<>(choices));
        }
    }

    private String describe(List<String> choices, List<DimensionScenes.Scene> scenes) {
        for (String name : choices) if (!available.contains(name)) return text("missing", name);
        if (!choices.isEmpty()) {
            String value = choices.size() == 1 ? PanoramaFiles.displayName(choices.get(0))
                : text("random", choices.size());
            return text("custom", value);
        }
        if (scenes.isEmpty()) return text("normal");
        String value = scenes.size() == 1 ? scenes.get(0).name : text("random", scenes.size());
        return text("inherited", value);
    }

    private final class Row {

        final int id;
        final String title, subtitle;
        final File local;
        final DimensionScenes.Scene scene;
        volatile BufferedImage image;
        volatile boolean ready;
        int texture;

        Row(int id, List<String> choices) {
            this.id = id;
            title = dimensionName(id);
            List<DimensionScenes.Scene> defaults = DimensionScenes.defaults(id);
            if (!defaults.isEmpty() && defaults.get(0)
                .fromPack()) choices = Collections.emptyList();
            subtitle = describe(choices, defaults);
            String first = choices.stream()
                .filter(available::contains)
                .findFirst()
                .orElse(null);
            local = first == null ? null : new File(MenuPanorama.root(), first);
            scene = local == null && !defaults.isEmpty() ? defaults.get(0) : null;
            ready = local == null && scene == null;
        }

        void read() {
            try {
                if (local == null) image = scene.thumbnail();
                else {
                    GalleryThumbnail thumb = GalleryThumbnail.read(local, null);
                    if (thumb != null) image = thumb.image;
                }
            } catch (IOException | RuntimeException ignored) {
                // A missing scene must still be selectable so the player can reset the assignment.
            } finally {
                ready = true;
            }
        }
    }

    @Override
    public void initGui() {
        if (worker == null) worker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "Panoramaxxing dimension thumbnails");
            thread.setDaemon(true);
            return thread;
        });
        releaseRows();
        revision = DimensionScenes.revision();
        locked = DimensionScenes.locked();
        notice = locked ? fontRendererObj.listFormattedStringToWidth(text("locked"), Math.min(300, width - 20))
            : Collections.emptyList();
        top = 36 + notice.size() * 11;
        Set<Integer> ids = new TreeSet<>(Arrays.asList(DimensionManager.getStaticDimensionIDs()));
        ids.addAll(draft.keySet());
        DimensionScenes.addDestinations(ids);
        for (int id : ids) rows.add(new Row(id, draft.getOrDefault(id, Collections.emptyList())));
        rowWidth = Math.min(322, width - 30);
        left = (width - rowWidth) / 2;
        layoutScroll(top, height - top - FOOTER, width - 10, rows.size() * ROW, ROW, scroll);
        int mid = width / 2;
        GuiButton save = new GuiButton(0, mid - 154, height - 28, 100, 20, text("save"));
        save.enabled = !locked;
        buttonList.add(save);
        export = new GuiButton(2, mid - 50, height - 28, 100, 20, I18n.format("panoramaxxing.preview.export"));
        export.enabled = !locked && !draft.isEmpty();
        buttonList.add(export);
        buttonList.add(new GuiButton(1, mid + 54, height - 28, 100, 20, I18n.format("gui.cancel")));
    }

    @Override
    public void updateScreen() {
        if (revision != DimensionScenes.revision()) {
            buttonList.clear();
            initGui();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id != 1 && DimensionScenes.locked()) return;
        if (button.id == 2) {
            mc.displayGuiScreen(new DimensionExport(this, new DimensionBundle(draft)));
            return;
        }
        if (button.id == 0) PanoramaConfig.saveDimensions(draft);
        mc.displayGuiScreen(parent);
    }

    @Override
    boolean allowWheel() {
        return true;
    }

    private int rowAt(int x, int y) {
        if (x < left || x >= left + rowWidth || y < top || y >= top + visibleHeight) return -1;
        int index = (int) Math.floor((y - top + displayedScroll) / ROW);
        return index >= 0 && index < rows.size() ? index : -1;
    }

    private void choose(int index) {
        if (DimensionScenes.locked() || index < 0 || index >= rows.size()) return;
        focus = index;
        PanoramaGallery.playClick(mc);
        mc.displayGuiScreen(new PanoramaGallery(this, new Selection(rows.get(index))));
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0 && y >= top && y < top + visibleHeight) {
            if (!pressScrollbar(x, y)) choose(rowAt(x, y));
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) choose(focus);
        else if (!rows.isEmpty() && (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN)) {
            if (locked) {
                jumpTo(scroll + (key == Keyboard.KEY_UP ? -ROW : ROW));
                return;
            }
            focus = Math.max(0, Math.min(rows.size() - 1, focus + (key == Keyboard.KEY_UP ? -1 : 1)));
            if (focus * ROW < scroll) jumpTo(focus * ROW);
            else if ((focus + 1) * ROW > scroll + visibleHeight) jumpTo((focus + 1) * ROW - visibleHeight);
        }
    }

    @Override
    public void drawScreen(int x, int y, float ticks) {
        advanceScroll();
        drawDefaultBackground();
        int bottom = top + visibleHeight;
        drawRect(0, top - 4, width, bottom + 4, 0x80000000);
        drawGradientRect(0, top - 4, width, top, 0xFF000000, 0);
        drawGradientRect(0, bottom, width, bottom + 4, 0, 0xFF000000);
        String title = text("title");
        drawCenteredString(fontRendererObj, title, width / 2, locked ? 8 : 12, 0xFFFFFF);
        if (locked) {
            IconButton.drawLock(mc, (width + fontRendererObj.getStringWidth(title)) / 2 + 4, 6);
            int lineY = 24;
            for (String line : notice) {
                drawCenteredString(fontRendererObj, line, width / 2, lineY, 0xFFFFFF);
                lineY += 11;
            }
        }
        int hovered = rowAt(x, y);
        int first = Math.max(0, (int) displayedScroll / ROW);
        int end = Math.min(rows.size(), (int) Math.ceil((displayedScroll + visibleHeight) / ROW));
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - bottom * scale, mc.displayWidth, visibleHeight * scale);
            GL11.glTranslated(0, -displayedScroll, 0);
            for (int i = first; i < end; i++) drawRow(rows.get(i), top + i * ROW, i == (hovered < 0 ? focus : hovered));
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        if (maxScroll > 0) drawScrollbar();
        super.drawScreen(x, y, ticks);
        if (!locked && !export.enabled && export.func_146115_a()) drawHoveringText(
            PanoramaGallery.nameTooltip(fontRendererObj, text("empty"), x, width),
            x,
            y,
            fontRendererObj);
        if (hovered >= 0) {
            Row row = rows.get(hovered);
            if (fontRendererObj.getStringWidth(row.subtitle) > rowWidth - 75) drawHoveringText(
                PanoramaGallery.nameTooltip(fontRendererObj, row.subtitle, x, width),
                x,
                y,
                fontRendererObj);
        }
    }

    private void drawRow(Row row, int y, boolean selected) {
        if (!locked && selected) {
            drawRect(left, y, left + rowWidth, y + ROW, 0xFF808080);
            drawRect(left + 1, y + 1, left + rowWidth - 1, y + ROW - 1, 0xFF000000);
        }
        int x = left + 4;
        drawRect(x - 1, y + 3, x + 57, y + 37, 0xFF808080);
        drawRect(x, y + 4, x + 56, y + 36, 0xFF101010);
        if (!row.ready) {
            if (loading == null || loading.isDone()) loading = worker.submit(row::read);
            LoadingSpinner.draw(x + 28, y + 20, Minecraft.getSystemTime());
        } else if (row.image != null) {
            row.texture = TextureUtil.uploadTextureImageAllocate(TextureUtil.glGenTextures(), row.image, true, true);
            row.image = null;
        }
        if (row.texture != 0) {
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, row.texture);
            // Pack thumbnails are square front faces. Crop them to the local thumbnail aspect ratio.
            if (row.scene != null) func_152125_a(x, y + 4, 0, 1.5f, 7, 4, 56, 32, 7, 7);
            else func_152125_a(x, y + 4, 0, 0, 1, 1, 56, 32, 1, 1);
        } else if (row.ready) {
            drawCenteredString(
                fontRendererObj,
                row.local == null && row.scene == null ? "-" : "?",
                x + 28,
                y + 16,
                0xAAAAAA);
        }
        if (locked) drawRect(x - 1, y + 3, x + 57, y + 37, 0x66000000);
        drawString(
            fontRendererObj,
            fontRendererObj.trimStringToWidth(row.title, rowWidth - 75),
            x + 63,
            y + 9,
            locked ? 0xAAAAAA : 0xFFFFFF);
        drawString(
            fontRendererObj,
            fontRendererObj.trimStringToWidth(row.subtitle, rowWidth - 75),
            x + 63,
            y + 22,
            locked ? 0x888888 : 0xAAAAAA);
    }

    private void releaseRows() {
        if (loading != null) loading.cancel(true);
        loading = null;
        for (Row row : rows) if (row.texture != 0) TextureUtil.deleteTexture(row.texture);
        rows.clear();
    }

    @Override
    public void onGuiClosed() {
        jumpTo(scroll);
        releaseRows();
        worker.shutdownNow();
        worker = null;
    }
}
