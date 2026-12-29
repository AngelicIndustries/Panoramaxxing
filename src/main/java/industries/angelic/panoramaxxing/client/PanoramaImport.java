package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.config.GuiCheckBox;

final class PanoramaImport extends PanoramaScroll {

    private static final int TOP = 32, FOOTER = 78;
    private final PanoramaGallery gallery;
    private final File source;

    private enum Mode {
        PACKS,
        FILE,
        DUPLICATE,
        ACTIVE_PACK
    }

    private final Mode mode;
    private PanoramaSettings duplicateSettings;
    private String activePrefix;
    private final Path root = MenuPanorama.root()
        .toPath();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Panoramaxxing pack import");
        thread.setDaemon(true);
        return thread;
    });
    private Future<List<PackImporter.Entry>> scan;
    private Future<PackImporter.Result> preview;
    private Future<String> copy;
    private final List<PackImporter.Entry> packs = new ArrayList<>();
    private final Map<PackImporter.Entry, Integer> icons = new HashMap<>();
    private static final int ROW = 40;
    private PanoramaPreview background;
    private int selected = -1, panel, half;
    private GuiTextField name;
    private GuiButton create, back, menu;
    private GuiCheckBox downsample;
    private final PlaybackButton play = new PlaybackButton(2);
    private PreviewVisibilityButton visibility;
    private String error;
    private boolean hidden, showMenu, panning, paused;
    private int lastX, lastY;

    // A null source browses the installed resource packs. Otherwise inspect just the chosen file.
    PanoramaImport(PanoramaGallery gallery, File source) {
        this(gallery, source, source == null ? Mode.PACKS : Mode.FILE);
    }

    static PanoramaImport duplicate(PanoramaGallery gallery, String name) {
        return new PanoramaImport(gallery, new File(MenuPanorama.root(), name), Mode.DUPLICATE);
    }

    static PanoramaImport duplicate(PanoramaGallery gallery, CmmScene scene) {
        PanoramaImport screen = new PanoramaImport(gallery, scene.directory.toFile(), Mode.DUPLICATE);
        screen.duplicateSettings = scene.pack.settings.copy();
        return screen;
    }

    static PanoramaImport fromActivePack(PanoramaGallery gallery, PanoramaPack pack) {
        PanoramaImport screen = new PanoramaImport(gallery, pack.source, Mode.ACTIVE_PACK);
        screen.activePrefix = pack.facePrefix;
        return screen;
    }

    private PanoramaImport(PanoramaGallery gallery, File source, Mode mode) {
        this.mode = mode;
        this.gallery = gallery;
        this.source = source;
        play.pauseIcon = true;
    }

    private static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.import." + key, args);
    }

    private boolean listVisible() {
        return mode == Mode.PACKS || packs.size() > 1;
    }

    private boolean retryFile() {
        return mode == Mode.FILE && error != null && background == null && packs.size() <= 1;
    }

    @Override
    public void initGui() {
        if (scan == null && packs.isEmpty() && error == null) {
            File folder = mc.getResourcePackRepository()
                .getDirResourcepacks();
            scan = worker.submit(() -> switch (mode) {
                case PACKS -> PackImporter.scan(folder);
                case FILE -> PackImporter.inspectAll(source);
                case ACTIVE_PACK -> PackImporter.mainScene(source, activePrefix);
                case DUPLICATE -> PackImporter.local(source, duplicateSettings);
            });
        }
        Keyboard.enableRepeatEvents(true);
        panning = false;
        panel = Math.min(224, Math.max(164, width / 2)) & ~1;
        layoutPacks();
        if (background != null) background.resizeBackground(width, height);
        int mid = width / 2;
        visibility = new PreviewVisibilityButton(3, width, height);
        // At the minimum GUI width there are exactly 60 pixels beside Quit Game.
        int stride = width < 334 ? 20 : 22;
        visibility.xPosition = Math.max(visibility.xPosition, Math.min(width - stride, mid + 112 + 50));
        menu = new IconButton(4, visibility.xPosition - stride, visibility.yPosition, IconButton.Icon.MENU);
        play.xPosition = menu.xPosition - stride;
        play.yPosition = visibility.yPosition;
        half = Math.min(112, play.xPosition - mid - 5);
        String previous = name == null ? "" : name.getText();
        boolean focused = name != null && name.isFocused();
        name = new GuiTextField(fontRendererObj, mid - half + 1, height - 56, 2 * half - 2, 18);
        name.setMaxStringLength(48);
        name.setText(previous);
        name.setFocused(focused);
        create = new GuiButton(0, mid - half, height - 28, half - 2, 20, text("action"));
        back = new GuiButton(1, mid + 2, height - 28, half - 2, 20, I18n.format("gui.cancel"));
        buttonList.add(create);
        buttonList.add(back);
        buttonList.add(play);
        buttonList.add(menu);
        buttonList.add(visibility);
        sizeOption(downsample != null && downsample.isChecked());
        validate();
    }

    private void sizeOption(boolean checked) {
        if (downsample != null) buttonList.remove(downsample);
        downsample = null;
        if (selected < 0) return;
        int size = packs.get(selected).size;
        if (size <= ImportImages.REDUCED_SIZE || size > ImportImages.MAX_SIZE) return;
        String label = text("downsample", size, ImportImages.REDUCED_SIZE);
        downsample = new GuiCheckBox(5, 0, height - 72, label, checked);
        downsample.xPosition = width / 2 + half - downsample.width;
        buttonList.add(downsample);
    }

    private void choose(int index) {
        if ((selected == index && error == null) || copy != null || hidden || panning) return;
        if (preview != null) preview.cancel(true);
        preview = null;
        releasePreview();
        selected = index;
        sizeOption(false);
        PackImporter.Entry entry = packs.get(index);
        error = entry.size > ImportImages.MAX_SIZE ? text("large") : null;
        if (error == null) preview = worker.submit(() -> PackImporter.preview(entry));
        name.setText(mode == Mode.DUPLICATE ? copyName() : PackImporter.suggest(entry, root));
        name.setFocused(true);
        name.setCursorPositionEnd();
        name.setSelectionPos(0);
        validate();
    }

    private String copyName() {
        String base = source.getName();
        for (int i = 1;; i++) {
            String suffix = " " + (i == 1 ? text("copySuffix") : text("numberedCopy", i));
            String candidate = base.substring(0, Math.min(base.length(), 48 - suffix.length()))
                .trim() + suffix;
            if (!root.resolve(candidate)
                .toFile()
                .exists()) return candidate;
        }
    }

    private void releasePreview() {
        if (background != null) MenuPanorama.preview.read(MenuPanorama.DEFAULT);
        background = null;
    }

    private String value() {
        return name.getText()
            .trim();
    }

    private void validate() {
        back.visible = create.visible = !hidden && !showMenu;
        back.enabled = copy == null;
        if (downsample != null) {
            downsample.visible = create.visible && !retryFile();
            downsample.enabled = back.enabled;
        }
        create.enabled = back.enabled && (retryFile() || (background != null && PanoramaFiles.validName(value())));
        create.displayString = retryFile() ? text("chooseAgain")
            : mode == Mode.DUPLICATE ? text("duplicateAction") : text("action");
        visibility.hidden = hidden || showMenu;
        visibility.visible = background != null && copy == null;
        play.visible = menu.visible = visibility.visible;
        play.playing = background != null && background.playButton.playing;
    }

    @Override
    public void updateScreen() {
        name.updateCursorCounter();
        try {
            if (scan != null && scan.isDone()) {
                packs.addAll(scan.get());
                scan = null;
                layoutPacks();
                if (!packs.isEmpty()) choose(0);
                else if (source != null) error = text("pickError");
                validate();
            }
            if (preview != null && preview.isDone()) {
                PackImporter.Result result = preview.get();
                preview = null;
                MenuPanorama.preview.install(".import", result.faces, result.mask, result.settings);
                background = PanoramaPreview.background(mc, width, height);
                if (paused) background.playBackground(false);
                validate();
            }
            if (copy != null && copy.isDone()) {
                gallery.imported(copy.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof PackImporter.FaceError face) error = text(face.key, face.file);
            else {
                LogManager.getLogger("Panoramaxxing")
                    .warn("Cannot import panorama", e.getCause());
                error = text(scan == null ? "invalid" : source == null ? "scanError" : "pickError");
            }
            scan = null;
            preview = null;
            copy = null;
            validate();
        }
    }

    private void toggleControls() {
        if (!visibility.visible) return;
        hidden = !(hidden || showMenu);
        showMenu = false;
        name.setFocused(false);
        panning = false;
        validate();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled || !button.visible) return;
        if (button == back) mc.displayGuiScreen(gallery);
        else if (button == visibility) toggleControls();
        else if (button == menu) {
            showMenu = !showMenu;
            name.setFocused(false);
            panning = false;
            validate();
        } else if (button == play) {
            paused = play.playing;
            background.playBackground(!paused);
            validate();
        } else if (button == create) {
            if (retryFile()) {
                mc.displayGuiScreen(gallery);
                gallery.pickFile();
                return;
            }
            String target = value();
            PackImporter.Entry entry = packs.get(selected);
            error = null;
            boolean reduce = downsample != null && downsample.isChecked();
            copy = worker.submit(() -> PackImporter.copy(entry, root, target, reduce));
            validate();
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (!back.enabled) return;
        if (key == Keyboard.KEY_F1 || ((hidden || showMenu) && key == Keyboard.KEY_ESCAPE)) toggleControls();
        else if (hidden || showMenu) return;
        else if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(gallery);
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) actionPerformed(create);
        else if (selected >= 0 && name.textboxKeyTyped(character, key)) {
            if (background != null) error = null;
            validate();
        }
    }

    private boolean overControls(int x, int y) {
        return play.mousePressed(mc, x, y) || menu.mousePressed(mc, x, y) || visibility.mousePressed(mc, x, y);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (!back.enabled) return;
        if (button == 0 && overControls(x, y)) {
            super.mouseClicked(x, y, button);
            return;
        }
        if (!hidden && !showMenu) {
            if (button == 0 && listVisible() && y >= TOP + 4 && y < height - FOOTER - 4 && x < panel) {
                if (pressScrollbar(x, y)) return;
                int index = (int) Math.floor((y - TOP - 4 + displayedScroll) / ROW);
                if (x >= 10 && x < panel - 10 && index >= 0 && index < packs.size()) choose(index);
                return;
            }
            name.mouseClicked(x, y, button);
            if (y < TOP || y >= height - FOOTER || listVisible() && x < panel) {
                super.mouseClicked(x, y, button);
                return;
            }
        }
        if (button == 0 && background != null) {
            panning = true;
            lastX = x;
            lastY = y;
        }
    }

    private void pan(int x, int y) {
        if (x == lastX && y == lastY) return;
        background.panBackground(x - lastX, y - lastY);
        paused = true;
        play.playing = false;
        lastX = x;
        lastY = y;
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (panning && button == 0) {
            pan(x, y);
            panning = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

    @Override
    public void onGuiClosed() {
        worker.shutdownNow();
        Keyboard.enableRepeatEvents(false);
        releasePreview();
        for (int id : icons.values()) TextureUtil.deleteTexture(id);
        icons.clear();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (panning) pan(mouseX, mouseY);
        if (background == null) drawDefaultBackground();
        else {
            boolean hover = showMenu && !overControls(mouseX, mouseY) && !panning;
            background.drawBackgroundPreview(showMenu, hover ? mouseX : -1, hover ? mouseY : -1, partialTicks);
        }
        if (hidden || showMenu) {
            drawControls(mouseX, mouseY, partialTicks);
            return;
        }
        int mid = width / 2;
        int bottom = height - FOOTER;
        drawRect(0, 0, width, TOP, 0xA0000000);
        drawRect(0, bottom, width, height, 0xA0000000);

        drawCenteredString(
            fontRendererObj,
            text(mode == Mode.DUPLICATE ? "duplicateTitle" : mode == Mode.FILE ? "fileTitle" : "packTitle"),
            mid,
            12,
            0xFFFFFF);
        if (listVisible() && !packs.isEmpty()) drawPacks(bottom);
        drawGradientRect(0, TOP, width, TOP + 4, 0xFF000000, 0);
        drawGradientRect(0, bottom - 4, width, bottom, 0, 0xFF000000);
        if (selected >= 0 && !retryFile()) {
            String label = text("name");
            int right = mid + half;
            if (downsample == null) {
                String dimensions = packs.get(selected).size + "px";
                right -= fontRendererObj.getStringWidth(dimensions);
                drawString(fontRendererObj, dimensions, right, height - 70, 0xAAAAAA);
            } else right = downsample.xPosition;
            if (mid - half + fontRendererObj.getStringWidth(label) + 6 > right) label = text("shortName");
            drawString(fontRendererObj, label, mid - half, height - 70, 0xFFFFFF);
            name.drawTextBox();
        }
        String busy = scan != null ? "scanning" : copy != null ? "copying" : preview != null ? "loading" : null;
        if (busy != null || error != null || packs.isEmpty()) {
            int left = listVisible() && !packs.isEmpty() ? panel : 0;
            int centre = (width + left) / 2;
            int y = (TOP + bottom) / 2;
            if (busy != null) LoadingSpinner.draw(centre, y - 12, Minecraft.getSystemTime());
            String message = busy != null ? text(busy) : error != null ? error : text("empty");
            for (String line : fontRendererObj.listFormattedStringToWidth(message, width - left - 12)) {
                drawCenteredString(fontRendererObj, line, centre, y + 4, error == null ? 0xFFFFFF : 0xFF5555);
                y += 10;
            }
        }
        drawControls(mouseX, mouseY, partialTicks);
    }

    private void drawControls(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (menu.visible && menu.func_146115_a())
            drawCreativeTabHoveringText(text(showMenu ? "hideMenu" : "showMenu"), mouseX, mouseY);
        if (play.visible && play.contains(mouseX, mouseY))
            drawCreativeTabHoveringText(PanoramaPreview.text(play.playing ? "pause" : "play"), mouseX, mouseY);
    }

    private void layoutPacks() {
        int viewport = height - TOP - FOOTER - 8;
        layoutScroll(TOP + 4, viewport, panel - 8, packs.size() * ROW, ROW, selected * ROW - (viewport - ROW) / 2);
    }

    @Override
    boolean allowWheel() {
        return !hidden && !showMenu && !panning && copy == null && listVisible();
    }

    // GuiSlot also draws its own header and footer inside the preview, especially with ClearMyBackground.
    private void drawPacks(int bottom) {
        advanceScroll();
        drawRect(0, TOP, panel - 8, bottom, 0x80000000);
        GL11.glPushMatrix();
        GL11.glRotatef(-90, 0, 0, 1);
        drawGradientRect(-bottom, panel - 8, -TOP, panel + 32, 0x80000000, 0);
        GL11.glPopMatrix();

        int first = Math.max(0, (int) displayedScroll / ROW);
        int end = Math.min(packs.size(), (int) Math.ceil((displayedScroll + visibleHeight) / ROW));
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - (bottom - 4) * scale, panel * scale, visibleHeight * scale);
            GL11.glTranslated(0, -displayedScroll, 0);
            for (int i = first; i < end; i++) {
                int y = TOP + 4 + ROW * i;
                if (i == selected) {
                    drawRect(10, y, panel - 10, y + ROW, 0xFF808080);
                    drawRect(11, y + 1, panel - 11, y + ROW - 1, 0xFF000000);
                }
                drawPack(i, 12, y + 2);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
        if (maxScroll > 0) drawScrollbar();
    }

    private void drawPack(int index, int x, int y) {
        PackImporter.Entry entry = packs.get(index);
        int texture = icons.computeIfAbsent(
            entry,
            pack -> TextureUtil.uploadTextureImageAllocate(TextureUtil.glGenTextures(), pack.icon, true, true));
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        func_146110_a(x, y + 2, 0, 0, 32, 32, 32, 32);
        String label = fontRendererObj.trimStringToWidth(entry.label(), panel - 66);
        drawString(fontRendererObj, label, x + 37, y + 8, 0xFFFFFF);
        String details;
        if (entry.loose()) {
            String pattern = entry.face(0)
                .replace("0.", "*.");
            details = pattern + "  " + entry.size + "px";
            if (fontRendererObj.getStringWidth(details) > panel - 66) {
                details = pattern.substring(0, pattern.lastIndexOf('.')) + "  " + entry.size + "px";
            }
        } else {
            String kind = entry.file.isDirectory() ? text("folder") : "ZIP";
            details = kind + "  " + entry.size + " x " + entry.size;
        }
        drawString(fontRendererObj, details, x + 37, y + 20, 0xAAAAAA);
    }
}
