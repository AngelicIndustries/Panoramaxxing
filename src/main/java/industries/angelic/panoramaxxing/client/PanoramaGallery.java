package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.config.GuiCheckBox;

public final class PanoramaGallery extends PanoramaScroll {

    private static final int BACK = 0, SORT = 1, CONFIG = 2, FILTER = 3, IMPORT = 4, SHUFFLE = 5;
    private static final int DIMENSIONS = 6, USE_DEFAULT = 7, DONE = 8, EXPORT_PACK = 9;
    private final GallerySelection selection;
    private GuiButton reset;
    private GuiCheckBox checked, unchecked;
    private static final int TOP = 36, FOOTER = 66, GAP = 6;
    private static final int GREEN = 0xFF55FF55, YELLOW = 0xFFFFFF55;
    private static boolean sortByName;
    // Empty names are invalid for local captures. Keep the virtual key out of all filesystem operations.
    private static final String PACK = "";
    private PanoramaPack resource;
    private CmmScene cmm;
    private final GuiScreen parent;
    private final List<String> captures = new ArrayList<>();
    private Favourites favourites;
    private StarButton filter;
    private GuiButton shuffle, importButton;
    private GuiButton[] popup;

    private enum Option {

        FROM_PACK("gallery.fromPack"),
        FROM_FILE("gallery.fromFile"),
        APPLY("preview.apply"),
        DUPLICATE("gallery.duplicate"),
        EXPORT("preview.export"),
        DELETE("gallery.delete");

        private final String key;

        Option(String key) {
            this.key = "panoramaxxing." + key;
        }
    }

    private Option[] menuOptions;
    private String menuTarget;
    private Future<File> picker;
    private int menuFocus = -1, menuMouseX, menuMouseY;
    private boolean onlyFavourites;
    private String error;
    private String reveal;
    private ConfigButton configButton;
    private final Map<String, Tile> cache = new LinkedHashMap<>(32, 0.75f, true);
    private ExecutorService worker;
    private Future<?> loading;
    private int columns, left, tileWidth, rowHeight;

    PanoramaGallery(GuiScreen parent) {
        this(parent, null);
    }

    PanoramaGallery(GuiScreen parent, GallerySelection selection) {
        this.parent = parent;
        this.selection = selection;
    }

    static void playClick(Minecraft mc) {
        mc.getSoundHandler()
            .playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1));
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
        popup = null;
        int mid = width / 2;
        if (selection != null) {
            checked = new GuiCheckBox(-1, 0, 0, "", true);
            unchecked = new GuiCheckBox(-1, 0, 0, "", false);
            reset = new GuiButton(USE_DEFAULT, mid - 154, height - 28, 100, 20, selection.reset);
            buttonList.add(reset);
            buttonList.add(new GuiButton(DONE, mid - 50, height - 28, 100, 20, I18n.format("gui.done")));
            buttonList.add(new GuiButton(BACK, mid + 54, height - 28, 100, 20, I18n.format("gui.cancel")));
        } else {
            filter = new StarButton(FILTER, width - 70, 6, onlyFavourites);
            buttonList.add(filter);
            importButton = new IconButton(IMPORT, width - 48, 6, IconButton.Icon.PICK_FILE);
            buttonList.add(importButton);
            configButton = new ConfigButton(CONFIG, width - 26, 6);
            buttonList.add(configButton);
            buttonList.add(new GuiButton(SORT, mid - 154, height - 52, 150, 20, sortLabel()));
            shuffle = new GuiButton(SHUFFLE, mid + 4, height - 52, 150, 20, shuffleLabel());
            buttonList.add(shuffle);
            buttonList.add(new GuiButton(DIMENSIONS, mid - 154, height - 28, 100, 20, text("dimensions")));
            buttonList.add(
                new GuiButton(
                    EXPORT_PACK,
                    mid - 50,
                    height - 28,
                    100,
                    20,
                    I18n.format("panoramaxxing.preview.export")));
            buttonList.add(new GuiButton(BACK, mid + 54, height - 28, 100, 20, I18n.format("gui.back")));
        }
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
        if (sortByName) captures.sort(String.CASE_INSENSITIVE_ORDER);
        if (selection == null) {
            favourites = new Favourites(captures);
            if (onlyFavourites) captures.removeIf(name -> !favourites.contains(name));
            if (resource != PanoramaPack.loaded) {
                invalidate(PACK);
                resource = PanoramaPack.loaded;
            }
            if (!onlyFavourites && resource.source != null) captures.add(0, PACK);
            CmmScene scene = CmmScene.current();
            if (scene != cmm) invalidate(CmmScene.KEY);
            cmm = scene;
            if (!onlyFavourites && cmm != null) captures.add(0, CmmScene.KEY);
        }
        int rows = (captures.size() + columns - 1) / columns;
        int content = rows * rowHeight - GAP;
        layoutScroll(TOP, visibleHeight, width - 10, content, rowHeight, position);
        error = null;
    }

    void invalidate(String name) {
        Tile tile = cache.remove(name);
        if (tile != null) tile.release();
    }

    void imported(String name) {
        onlyFavourites = false;
        reveal = name;
        mc.displayGuiScreen(this);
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
            case DIMENSIONS:
                mc.displayGuiScreen(new PanoramaDimensions(this));
                break;
            case EXPORT_PACK:
                mc.displayGuiScreen(new PanoramaDimensions(this, true));
                break;
            case USE_DEFAULT:
                selection.choices.clear();
                break;
            case DONE:
                selection.accept();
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
                showPopup(
                    null,
                    importButton.xPosition + importButton.width,
                    importButton.yPosition + importButton.height,
                    Option.FROM_PACK,
                    Option.FROM_FILE);
                break;
        }
    }

    private void showPopup(String target, int anchorX, int anchorY, Option... options) {
        menuOptions = options;
        int w = 0;
        String[] labels = new String[options.length];
        for (int i = 0; i < options.length; i++) {
            labels[i] = I18n.format(options[i].key);
            w = Math.max(w, fontRendererObj.getStringWidth(labels[i]) + 24);
        }
        int x = MathHelper.clamp_int(target == null ? anchorX - w : anchorX, 2, width - w - 2);
        int y = anchorY + 20 * options.length + 2 <= height ? anchorY : anchorY - 20 * (options.length + 1);
        menuTarget = target;
        popup = new GuiButton[options.length];
        for (int i = 0; i < options.length; i++) {
            popup[i] = new GuiButton(i, x, y + i * 20, w, 20, labels[i]);
            popup[i].enabled = switch (options[i]) {
                case APPLY -> !PanoramaPack.locked();
                case DELETE -> CmmScene.KEY.equals(target) ? !cmm.pack.titleGroup : !favourites.contains(target);
                default -> true;
            };
        }
        menuMouseX = menuFocus = -1;
        jumpTo(scroll);
    }

    private int optionAt(int x, int y) {
        // Include disabled rows so clicking or pressing Enter on them does nothing.
        GuiButton first = popup[0];
        if (x < first.xPosition || x >= first.xPosition + first.width || y < first.yPosition) return -1;
        int index = (y - first.yPosition) / 20;
        return index < popup.length ? index : -1;
    }

    private void chooseOption(int index) {
        if (!popup[index].enabled) return;
        popup[index].func_146113_a(mc.getSoundHandler());
        popup = null;
        switch (menuOptions[index]) {
            case FROM_PACK -> mc.displayGuiScreen(new PanoramaImport(this, null));
            case FROM_FILE -> pickFile();
            case APPLY -> {
                if (!MenuPanorama.applySaved(menuTarget)) error = "invalid";
            }
            case DUPLICATE -> {
                if (PACK.equals(menuTarget)) mc.displayGuiScreen(PanoramaImport.fromActivePack(this, resource));
                else if (CmmScene.KEY.equals(menuTarget)) mc.displayGuiScreen(PanoramaImport.duplicate(this, cmm));
                else mc.displayGuiScreen(PanoramaImport.duplicate(this, menuTarget));
            }
            case EXPORT -> {
                if (loadPreview(menuTarget)) mc.displayGuiScreen(
                    new PanoramaExport(PanoramaPreview.background(mc, width, height), menuTarget, this));
            }
            case DELETE -> confirmDelete(menuTarget);
        }
    }

    private boolean loadPreview(String name) {
        boolean loaded = CmmScene.KEY.equals(name) ? MenuPanorama.preview.readScene(cmm)
            : MenuPanorama.preview.read(name);
        if (!loaded) error = "invalid";
        return loaded;
    }

    void pickFile() {
        error = null;
        String title = I18n.format("panoramaxxing.import.pickTitle");
        picker = worker.submit(() -> PackFilePicker.choose(title));
    }

    @Override
    public void updateScreen() {
        if (selection == null && resource != PanoramaPack.loaded) {
            popup = null;
            refresh(0);
        }
        if (picker == null || !picker.isDone()) return;
        Future<File> done = picker;
        picker = null;
        try {
            File source = done.get();
            if (source != null) mc.displayGuiScreen(new PanoramaImport(this, source));
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
        } catch (ExecutionException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Could not open the file picker", e.getCause());
            error = "unavailablePicker";
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (picker != null) return;
        if (popup != null) {
            switch (key) {
                case Keyboard.KEY_ESCAPE -> popup = null;
                case Keyboard.KEY_DOWN, Keyboard.KEY_TAB -> {
                    do {
                        menuFocus = (menuFocus + 1) % popup.length;
                    } while (!popup[menuFocus].enabled);
                }
                case Keyboard.KEY_UP -> {
                    do {
                        menuFocus = menuFocus <= 0 ? popup.length - 1 : menuFocus - 1;
                    } while (!popup[menuFocus].enabled);
                }
                case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> chooseOption(Math.max(0, menuFocus));
            }
            return;
        }
        if (key == 1) mc.displayGuiScreen(parent);
        else super.keyTyped(character, key);
    }

    @Override
    boolean allowWheel() {
        return popup == null && picker == null;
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
        if (right && (PACK.equals(captures.get(index)) || CmmScene.KEY.equals(captures.get(index)))) return false;
        int start = left + index % columns * (tileWidth + GAP);
        double top = TOP + index / columns * rowHeight - displayedScroll;
        return y < top + 19 && (right ? x >= start + tileWidth - 19 : x < start + 19);
    }

    private void confirmDelete(String name) {
        boolean menu = CmmScene.KEY.equals(name);
        String warning = text(
            menu ? "deleteCmm"
                : !PanoramaPack.locked() && name.equals(PanoramaConfig.selection()) ? "deleteActive" : "deleteWarning");
        List<Integer> ids = menu ? DimensionScenes.using(cmm) : PanoramaConfig.dimensionsUsing(name);
        mc.displayGuiScreen(new PanoramaDelete(label(name), warning, ids, menu && !ids.isEmpty(), confirmed -> {
            boolean failed = confirmed && !(menu ? cmm.delete() : MenuPanorama.delete(name));
            if (confirmed) invalidate(name);
            mc.displayGuiScreen(this);
            if (failed) error = "deleteError";
        }));
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (picker != null) return;
        if (popup != null) {
            int index = optionAt(x, y);
            if (button == 0 && index >= 0) chooseOption(index);
            else popup = null;
            return;
        }
        if (button == 0 && y >= TOP && y < TOP + visibleHeight) {
            if (pressScrollbar(x, y)) return;
            int index = tileAt(x, y);
            if (index < 0) return;
            playClick(mc);
            String name = captures.get(index);
            if (selection != null) {
                selection.toggle(name, captures);
                return;
            }
            error = null;
            if (overCorner(index, x, y, false)) {
                int leftEdge = left + index % columns * (tileWidth + GAP);
                int topEdge = TOP + index / columns * rowHeight - (int) displayedScroll;
                if (PACK.equals(name)) {
                    showPopup(name, leftEdge + 2, topEdge + 19, Option.DUPLICATE);
                } else {
                    showPopup(
                        name,
                        leftEdge + 2,
                        topEdge + 19,
                        Option.APPLY,
                        Option.DUPLICATE,
                        Option.EXPORT,
                        Option.DELETE);
                }
                return;
            }
            if (PACK.equals(name)) {
                mc.displayGuiScreen(new PackPanoramaInfo(this, resource.source.getName()));
                return;
            }
            if (overCorner(index, x, y, true)) {
                if (!favourites.toggle(name)) error = "starError";
                else if (onlyFavourites) refresh(scroll);
                return;
            }
            if (!loadPreview(name)) return;
            mc.displayGuiScreen(new PanoramaPreview(name, mc.renderViewEntity, this));
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        advanceScroll();
        drawDefaultBackground();
        int bottom = height - FOOTER + 4;
        drawRect(0, TOP - 4, width, bottom, 0x80000000);
        drawGradientRect(0, TOP - 4, width, TOP, 0xFF000000, 0);
        drawGradientRect(0, bottom - 4, width, bottom, 0, 0xFF000000);
        if (selection != null) {
            reset.enabled = !selection.choices.isEmpty();
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(selection.title, width - 16),
                width / 2,
                5,
                0xFFFFFF);
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(selection.description(), width - 16),
                width / 2,
                18,
                0xAAAAAA);
            drawCenteredString(fontRendererObj, selection.hint, width / 2, height - 49, 0xFFFFFF);
        } else if (error == null) drawCenteredString(fontRendererObj, text("title"), width / 2, 12, 0xFFFFFF);
        boolean modal = popup != null || picker != null;
        int hovered = modal ? -1 : tileAt(mouseX, mouseY);
        boolean star = overCorner(hovered, mouseX, mouseY, true);
        boolean actions = overCorner(hovered, mouseX, mouseY, false);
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
            drawGrid(hovered, star, actions);
            if (maxScroll > 0) drawScrollbar();
        }
        super.drawScreen(modal ? -1 : mouseX, modal ? -1 : mouseY, partialTicks);
        if (picker != null) {
            drawRect(0, 0, width, height, 0x80000000);
            LoadingSpinner.draw(width / 2, height / 2, Minecraft.getSystemTime());
            return;
        }
        if (popup != null) {
            GuiButton first = popup[0];
            drawRect(
                first.xPosition - 1,
                first.yPosition - 1,
                first.xPosition + first.width + 1,
                first.yPosition + 20 * popup.length + 1,
                0xFF000000);
            if (mouseX != menuMouseX || mouseY != menuMouseY) {
                menuMouseX = mouseX;
                menuMouseY = mouseY;
                menuFocus = optionAt(mouseX, mouseY);
            }
            for (GuiButton option : popup) {
                boolean focused = option.id == menuFocus;
                option.drawButton(mc, focused ? option.xPosition : -1, focused ? option.yPosition : -1);
            }
            if (menuFocus >= 0 && !popup[menuFocus].enabled) {
                String hint = menuOptions[menuFocus] != Option.DELETE ? "locked"
                    : CmmScene.KEY.equals(menuTarget) ? "sharedTitles" : "unstarFirst";
                drawHoveringText(
                    nameTooltip(fontRendererObj, text(hint), mouseX, width),
                    mouseX,
                    mouseY,
                    fontRendererObj);
            }
            return;
        }
        if (selection != null) {
            if (hovered >= 0) {
                String name = label(captures.get(hovered));
                if (fontRendererObj.getStringWidth(name) > tileWidth - 6) drawHoveringText(
                    nameTooltip(fontRendererObj, name, mouseX, width),
                    mouseX,
                    mouseY,
                    fontRendererObj);
            }
            return;
        }
        if (importButton.func_146115_a()) drawCreativeTabHoveringText(text("import"), mouseX, mouseY);
        if (error != null) drawCenteredString(fontRendererObj, text(error), width / 2, 12, 0xFF5555);
        if (hovered >= 0) {
            String name = captures.get(hovered);
            String label = label(name);
            if (actions) drawCreativeTabHoveringText(text("actions"), mouseX, mouseY);
            else if (star)
                drawCreativeTabHoveringText(text(favourites.contains(name) ? "removeStar" : "addStar"), mouseX, mouseY);
            else if (CmmScene.KEY.equals(name)) {
                List<String> lines = new ArrayList<>(nameTooltip(fontRendererObj, text("cmmHint"), mouseX, width));
                lines.addAll(nameTooltip(fontRendererObj, cmm.namespace + ":" + cmm.id, mouseX, width));
                drawHoveringText(lines, mouseX, mouseY, fontRendererObj);
            } else if (fontRendererObj.getStringWidth(label) > tileWidth - 6)
                drawHoveringText(nameTooltip(fontRendererObj, label, mouseX, width), mouseX, mouseY, fontRendererObj);
        }
        if (filter.func_146115_a())
            drawCreativeTabHoveringText(text(onlyFavourites ? "showAll" : "showFavourites"), mouseX, mouseY);
        if (shuffle.func_146115_a()) drawCreativeTabHoveringText(text("shuffleHint"), mouseX, mouseY);
        if (configButton.func_146115_a()) drawCreativeTabHoveringText(text("config"), mouseX, mouseY);
    }

    private String label(String name) {
        if (CmmScene.KEY.equals(name)) return cmm.id;
        return PACK.equals(name) ? resource.source.getName() : PanoramaFiles.displayName(name);
    }

    static List<String> nameTooltip(FontRenderer font, String label, int mouseX, int width) {
        // Vanilla flips the tooltip to the left if it overflows, but never wraps long names.
        int available = Math.max(mouseX - 20, width - mouseX - 16);
        return font.listFormattedStringToWidth(label, available);
    }

    private void drawGrid(int hovered, boolean star, boolean actions) {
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
                drawTile(i, x, y, i == hovered, i == hovered && star, i == hovered && actions);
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

    private void drawTile(int index, int x, int y, boolean hovered, boolean star, boolean actions) {
        String name = captures.get(index);
        boolean locked = PACK.equals(name);
        boolean menu = CmmScene.KEY.equals(name);
        Tile tile = cache.computeIfAbsent(name, unused -> new Tile());
        GalleryThumbnail thumbnail = tile.thumbnail;
        // Never queue offscreen work when scrolling quickly.
        if (thumbnail == null && (loading == null || loading.isDone())) {
            PanoramaPack pack = locked ? resource : menu ? cmm.pack : null;
            File capture = locked ? pack.source : menu ? cmm.directory.toFile() : new File(MenuPanorama.root(), name);
            loading = worker.submit(() -> { tile.thumbnail = GalleryThumbnail.read(capture, pack); });
        }
        int right = x + tileWidth;
        int bottom = y + rowHeight - GAP;
        String selectionKey = menu ? MenuPanorama.DEFAULT : name;
        boolean selected = selection != null ? selection.choices.contains(name)
            : locked || (resource.source == null && selectionKey.equals(PanoramaConfig.selection()));
        int accent = menu ? YELLOW : GREEN;
        int border = hovered ? 0xFFFFFFFF : selected ? accent : 0xFF505050;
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
        if (selection != null) {
            GuiCheckBox box = selected ? checked : unchecked;
            box.xPosition = x + 4;
            box.yPosition = y + 4;
            box.drawButton(mc, hovered ? x + 5 : -1, hovered ? y + 5 : -1);
        } else {
            if (!locked && !menu) StarButton.drawStar(mc, right - 15, y + 6, favourites.contains(name), star);
            IconButton.drawActions(mc, x + 2, y + 2, actions);
            int activeWidth = fontRendererObj.getStringWidth(text("active")) + 6;
            if (locked) {
                int start = x + Math.max(19, (tileWidth - activeWidth - 13) / 2);
                drawRect(start, y + 4, start + activeWidth + 13, y + 17, 0xC0101010);
                drawString(fontRendererObj, text("active"), start + 3, y + 7, GREEN);
                IconButton.drawLock(mc, start + activeWidth, y + 4);
            } else if (menu) {
                String mark = text("cmm");
                badge(mark, x + (tileWidth - fontRendererObj.getStringWidth(mark) - 6) / 2, y + 4, YELLOW);
            } else if (selected && activeWidth <= tileWidth - 38)
                badge(text("active"), x + (tileWidth - activeWidth) / 2, y + 4, GREEN);
        }
        String label = label(name);
        if (fontRendererObj.getStringWidth(label) > tileWidth - 6)
            label = fontRendererObj.trimStringToWidth(label, tileWidth - 6 - fontRendererObj.getStringWidth("..."))
                + "...";
        drawCenteredString(
            fontRendererObj,
            label,
            x + tileWidth / 2,
            bottom - 13,
            menu || selected ? accent : 0xFFFFFF);
    }

    private void badge(String label, int x, int y, int color) {
        drawRect(x, y, x + fontRendererObj.getStringWidth(label) + 6, y + 13, 0xC0101010);
        drawString(fontRendererObj, label, x + 3, y + 3, color);
    }

    @Override
    public void onGuiClosed() {
        jumpTo(scroll);
        picker = null;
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
