package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.DimensionManager;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** Edit a private draft. A picker commits one row and only Save writes the Forge config. */
final class PanoramaDimensions extends PanoramaScroll {

    private static final int ROW = 40, FOOTER = 42;
    private static final int ACCEPT = 0, CANCEL = 1, START = 2;
    private final PanoramaGallery parent;
    private final boolean exporting;
    private final List<String> titles = new ArrayList<>();
    private PackExport options;
    private GuiButton next;
    private PanoramaPopup popup;
    private final Map<String, String> preferredIds = new HashMap<>();
    private String nextHint;
    private final Map<Integer, List<String>> saved = PanoramaConfig.dimensionDraft();
    private final Map<Integer, List<String>> draft;
    private final Set<String> available = new HashSet<>();
    private final List<Row> rows = new ArrayList<>();
    private ExecutorService worker;
    private Future<?> loading;
    private int top, left, rowWidth, revision;
    private boolean locked;
    private List<String> notice;
    private int focus = -1;

    PanoramaDimensions(PanoramaGallery parent) {
        this(parent, false);
    }

    PanoramaDimensions(PanoramaGallery parent, boolean exporting) {
        this.parent = parent;
        this.exporting = exporting;
        draft = exporting ? new HashMap<>() : saved;
    }

    private boolean readOnly() {
        return !exporting && DimensionScenes.locked();
    }

    private List<DimensionScenes.Scene> defaults(int id) {
        return !exporting ? DimensionScenes.defaults(id) : Collections.emptyList();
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

    private GallerySelection selection(Row row) {
        boolean mainMenu = row.id == null;
        return new GallerySelection(
            row.title,
            text(exporting ? "clear" : "default"),
            text(mainMenu ? "titleHint" : "hint"),
            mainMenu ? titles : draft.getOrDefault(row.id, Collections.emptyList())) {

            @Override
            String description() {
                if (!mainMenu) return describe(choices, defaults(row.id));
                if (choices.isEmpty()) return text("none");
                return choices.size() == 1 ? PanoramaFiles.displayName(choices.get(0)) : text("random", choices.size());
            }

            @Override
            void accept() {
                if (mainMenu) {
                    titles.clear();
                    titles.addAll(choices);
                } else if (choices.isEmpty()) draft.remove(row.id);
                else draft.put(row.id, new ArrayList<>(choices));
            }
        };
    }

    private String describe(List<String> choices, List<DimensionScenes.Scene> scenes) {
        for (String name : choices) if (!available.contains(name)) return text("missing", name);
        if (!choices.isEmpty()) {
            String value = choices.size() == 1 ? PanoramaFiles.displayName(choices.get(0))
                : text("random", choices.size());
            return text("custom", value);
        }
        if (scenes.isEmpty()) return text(!exporting ? "normal" : "excluded");
        String value = scenes.size() == 1 ? scenes.get(0).name : text("random", scenes.size());
        return text("inherited", value);
    }

    private final class Row {

        // Only the main menu lacks an ID. Every integer remains available to modded dimensions.
        final Integer id;
        final GuiButton select;
        final ItemStack icon;
        final boolean missing;
        final String title, subtitle;
        final List<String> locals;
        final List<DimensionScenes.Scene> inherited;
        final File local;
        final DimensionScenes.Scene scene;
        volatile BufferedImage image;
        volatile boolean ready;
        int texture;

        Row(Integer id, List<String> choices) {
            this.id = id;
            title = id == null ? text("mainMenu") : dimensionName(id);
            List<DimensionScenes.Scene> defaults = id == null ? Collections.emptyList() : defaults(id);
            if (!defaults.isEmpty() && defaults.get(0)
                .fromPack()) choices = Collections.emptyList();
            missing = !available.containsAll(choices);
            subtitle = exporting && !choices.isEmpty() && !missing ? choices.stream()
                .map(PanoramaFiles::displayName)
                .collect(Collectors.joining(", ")) : describe(choices, defaults);
            select = exporting
                ? new GuiButton(0, left + rowWidth - 68, 0, 64, 20, text(choices.isEmpty() ? "select" : "change"))
                : null;
            icon = exporting && choices.isEmpty() ? placeholder(id) : null;
            locals = choices.stream()
                .filter(available::contains)
                .collect(Collectors.toList());
            inherited = locals.isEmpty() ? defaults : Collections.emptyList();
            local = locals.isEmpty() ? null : new File(MenuPanorama.root(), locals.get(0));
            scene = inherited.isEmpty() ? null : inherited.get(0);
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

    private static ItemStack placeholder(Integer id) {
        if (id == null) return new ItemStack(Items.painting);
        return switch (id) {
            case 0 -> new ItemStack(Blocks.grass);
            case -1 -> new ItemStack(Blocks.netherrack);
            case 1 -> new ItemStack(Blocks.end_stone);
            default -> new ItemStack(Items.map);
        };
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
        locked = readOnly();
        notice = locked ? fontRendererObj.listFormattedStringToWidth(text("locked"), Math.min(300, width - 20))
            : Collections.emptyList();
        top = 36 + notice.size() * 11;
        Set<Integer> ids = new TreeSet<>(Arrays.asList(DimensionManager.getStaticDimensionIDs()));
        ids.addAll(saved.keySet());
        ids.addAll(draft.keySet());
        DimensionScenes.addDestinations(ids);
        available.clear();
        available.addAll(MenuPanorama.captures());
        rowWidth = Math.min(322, width - 30);
        left = (width - rowWidth) / 2;
        if (exporting) rows.add(new Row(null, titles));
        for (int id : ids) rows.add(new Row(id, draft.getOrDefault(id, Collections.emptyList())));
        layoutScroll(top, height - top - FOOTER, width - 10, rows.size() * ROW, ROW, scroll);
        int mid = width / 2;
        if (!exporting) {
            GuiButton save = new GuiButton(ACCEPT, mid - 154, height - 28, 150, 20, text("save"));
            save.enabled = !locked;
            buttonList.add(save);
            buttonList.add(new GuiButton(CANCEL, mid + 4, height - 28, 150, 20, I18n.format("gui.cancel")));
        } else {
            popup = null;
            buttonList.add(new GuiButton(START, mid - 154, height - 28, 100, 20, text("start")));
            next = new GuiButton(ACCEPT, mid - 50, height - 28, 100, 20, text("next"));
            nextHint = rows.stream()
                .anyMatch(row -> row.missing) ? text("unavailable") : null;
            next.enabled = (!titles.isEmpty() || !draft.isEmpty()) && nextHint == null;
            buttonList.add(next);
            buttonList.add(new GuiButton(CANCEL, mid + 54, height - 28, 100, 20, I18n.format("gui.cancel")));
        }
    }

    private void rebuild() {
        buttonList.clear();
        initGui();
    }

    @Override
    public void updateScreen() {
        if (revision != DimensionScenes.revision()) rebuild();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id != CANCEL && readOnly()) return;
        if (button.id == START) {
            popup = new PanoramaPopup(
                mc,
                width,
                height,
                button.xPosition,
                button.yPosition + 20,
                false,
                text("savedDimensions"),
                text("zip"),
                text("folder"));
            popup.buttons[0].enabled = !saved.isEmpty() && draft.isEmpty();
            jumpTo(scroll);
            return;
        }
        if (button.id == ACCEPT) {
            if (exporting) {
                if (options == null) options = new PackExport(this);
                options.open(new DimensionBundle(draft, titles, preferredIds));
                mc.displayGuiScreen(options);
                return;
            }
            PanoramaConfig.saveDimensions(draft);
        }
        mc.displayGuiScreen(parent);
    }

    private void chooseSource(int index) {
        if (!popup.select(mc, index)) return;
        popup = null;
        if (index == 0) {
            draft.putAll(saved);
            rebuild();
        } else {
            mc.displayGuiScreen(
                new PackLoad(this, index == 2, options != null || !draft.isEmpty() || !titles.isEmpty()));
        }
    }

    void restore(PackDraft pack) {
        pack.restore(titles, draft, preferredIds);
        options = new PackExport(this);
        options.restore(pack);
        focus = -1;
        jumpTo(0);
    }

    @Override
    boolean allowWheel() {
        return popup == null;
    }

    private int rowAt(int x, int y) {
        if (x < left || x >= left + rowWidth || y < top || y >= top + visibleHeight) return -1;
        int index = (int) Math.floor((y - top + displayedScroll) / ROW);
        return index >= 0 && index < rows.size() ? index : -1;
    }

    private boolean thumbnail(int index, int x, int y) {
        if (index < 0 || x < left + 3 || x >= left + 61) return false;
        Row row = rows.get(index);
        double offset = y - top + displayedScroll - index * ROW;
        return offset >= 3 && offset < 37 && (row.local != null || row.scene != null);
    }

    private void preview(int index) {
        Row row = rows.get(index);
        PanoramaGallery.playClick(mc);
        mc.displayGuiScreen(new AssignmentPreview(this, row.id == null, row.locals, row.inherited));
    }

    private void choose(int index) {
        if (readOnly() || index < 0 || index >= rows.size()) return;
        PanoramaGallery.playClick(mc);
        mc.displayGuiScreen(new PanoramaGallery(this, selection(rows.get(index))));
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (popup != null) {
            int index = popup.optionAt(x, y);
            if (button == 0 && index >= 0) chooseSource(index);
            else popup = null;
            return;
        }
        if (button == 0 && y >= top && y < top + visibleHeight) {
            if (!pressScrollbar(x, y)) {
                focus = -1;
                int index = rowAt(x, y);
                if (thumbnail(index, x, y)) preview(index);
                else choose(index);
            }
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (popup != null) {
            int index = popup.key(key);
            if (key == Keyboard.KEY_ESCAPE) popup = null;
            else if (index >= 0) chooseSource(index);
            return;
        }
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
        String title = text(exporting ? "export" : "title");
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
        boolean overPreview = popup == null && thumbnail(hovered, x, y);
        int first = Math.max(0, (int) displayedScroll / ROW);
        int end = Math.min(rows.size(), (int) Math.ceil((displayedScroll + visibleHeight) / ROW));
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - bottom * scale, mc.displayWidth, visibleHeight * scale);
            GL11.glTranslated(0, -displayedScroll, 0);
            for (int i = first; i < end; i++) drawRow(
                rows.get(i),
                top + i * ROW,
                popup == null && !overPreview && i == (hovered < 0 ? focus : hovered),
                overPreview && i == hovered);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        if (maxScroll > 0) drawScrollbar();
        if (popup != null) {
            super.drawScreen(-1, -1, ticks);
            popup.draw(mc, x, y);
            if (popup.focus == 0 && !popup.buttons[0].enabled) {
                String reason = text(saved.isEmpty() ? "noSaved" : "alreadyChosen");
                drawHoveringText(PanoramaGallery.nameTooltip(fontRendererObj, reason, x, width), x, y, fontRendererObj);
            }
            return;
        }
        super.drawScreen(x, y, ticks);
        String hint = null;
        if (overPreview) hint = text("preview");
        else if (hovered >= 0) {
            Row row = rows.get(hovered);
            if (fontRendererObj.getStringWidth(row.subtitle) > textWidth()) hint = row.subtitle;
            else if (fontRendererObj.getStringWidth(row.title) > textWidth()) hint = row.title;
        } else if (exporting && next.func_146115_a()) hint = nextHint;
        if (hint != null)
            drawHoveringText(PanoramaGallery.nameTooltip(fontRendererObj, hint, x, width), x, y, fontRendererObj);
    }

    private int textWidth() {
        return rowWidth - (exporting ? 143 : 75);
    }

    private String clip(String label) {
        if (fontRendererObj.getStringWidth(label) <= textWidth()) return label;
        return fontRendererObj.trimStringToWidth(label, textWidth() - fontRendererObj.getStringWidth("...")) + "...";
    }

    private void drawIcon(ItemStack icon, int x, int y) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            RenderHelper.enableGUIStandardItemLighting();
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glTranslatef(x + 16, y + 8, 0);
            GL11.glScalef(1.5f, 1.5f, 1);
            itemRender.renderItemIntoGUI(fontRendererObj, mc.getTextureManager(), icon, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawRow(Row row, int y, boolean selected, boolean preview) {
        if (!exporting && !locked && selected) {
            drawRect(left, y, left + rowWidth, y + ROW, 0xFF808080);
            drawRect(left + 1, y + 1, left + rowWidth - 1, y + ROW - 1, 0xFF000000);
        }
        int x = left + 4;
        drawRect(x - 1, y + 3, x + 57, y + 37, preview ? 0xFFFFFFFF : 0xFF808080);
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
        } else if (row.icon != null) drawIcon(row.icon, x, y);
        else if (row.ready) {
            drawCenteredString(
                fontRendererObj,
                row.local == null && row.scene == null ? "-" : "?",
                x + 28,
                y + 16,
                0xAAAAAA);
        }
        if (locked && !preview) drawRect(x - 1, y + 3, x + 57, y + 37, 0x66000000);
        drawString(fontRendererObj, clip(row.title), x + 63, y + 9, locked ? 0xAAAAAA : 0xFFFFFF);
        drawString(
            fontRendererObj,
            clip(row.subtitle),
            x + 63,
            y + 22,
            locked ? 0x888888 : row.missing ? 0xFF5555 : 0xAAAAAA);
        if (row.select != null) {
            row.select.yPosition = y + 10;
            row.select.drawButton(mc, selected ? row.select.xPosition : -1, y + 10);
        }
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
