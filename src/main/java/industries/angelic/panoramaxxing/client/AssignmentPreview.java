package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;

import cpw.mods.fml.common.Loader;

/** Read-only playback in assignment order. Never advance the random destination picker. */
final class AssignmentPreview extends GuiScreen {

    private final PanoramaDimensions parent;
    private final boolean title;
    private final List<String> locals;
    private final List<DimensionScenes.Scene> inherited;
    private final int count;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Panoramaxxing assignment preview");
        thread.setDaemon(true);
        return thread;
    });
    private Future<PackImporter.Result> loading;
    private PanoramaPreview background;
    private FluxPreview overlay;
    private boolean noOverlay;
    private final PlaybackButton play = new PlaybackButton(0);
    private PreviewVisibilityButton visibility;
    private GuiButton previous, next, back;
    private boolean hidden, paused, panning, failed;
    private int index, lastX, lastY, half;

    AssignmentPreview(PanoramaDimensions parent, boolean title, List<String> locals,
        List<DimensionScenes.Scene> inherited) {
        this.parent = parent;
        this.title = title;
        this.locals = locals;
        this.inherited = inherited;
        count = locals.isEmpty() ? inherited.size() : locals.size();
    }

    @Override
    public void initGui() {
        int mid = width / 2;
        half = Math.min(92, mid - 84);
        back = new GuiButton(1, 6, 6, 50, 20, I18n.format("gui.back"));
        previous = new GuiButton(2, mid - half - 22, 6, 20, 20, "<");
        next = new GuiButton(3, mid + half + 2, 6, 20, 20, ">");
        visibility = new PreviewVisibilityButton(4, width, height);
        play.pauseIcon = true;
        play.xPosition = visibility.xPosition - 22;
        play.yPosition = visibility.yPosition;
        buttonList.add(back);
        buttonList.add(previous);
        buttonList.add(next);
        buttonList.add(play);
        buttonList.add(visibility);
        panning = false;
        if (background != null) background.resizeBackground(width, height);
        else if (loading == null && !failed) select(0);
        controls();
    }

    private void controls() {
        back.visible = !hidden;
        previous.visible = next.visible = !hidden && count > 1;
        play.enabled = background != null && loading == null && !failed;
        play.playing = play.enabled && background.playButton.playing;
        visibility.hidden = hidden;
    }

    private void select(int step) {
        if (step != 0 && count < 2) return;
        panning = false;
        failed = false;
        if (loading != null) loading.cancel(true);
        index = Math.floorMod(index + step, count);
        int selected = index;
        loading = worker.submit(() -> {
            if (locals.isEmpty()) return inherited.get(selected)
                .preview();
            File dir = new File(MenuPanorama.root(), locals.get(selected));
            return PackImporter.preview(dir, "panorama_", null);
        });
        controls();
    }

    @Override
    public void updateScreen() {
        if (loading == null || !loading.isDone()) return;
        try {
            PackImporter.Result result = loading.get();
            if (overlay != null && !hidden) overlay.fade();
            MenuPanorama.preview.install(".assignment", result.faces, result.mask, result.settings);
            background = PanoramaPreview.background(mc, width, height, !title);
            if (paused) background.playBackground(false);
        } catch (InterruptedException | ExecutionException | RuntimeException error) {
            if (error instanceof InterruptedException) Thread.currentThread()
                .interrupt();
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot preview {}", name(), error);
            failed = true;
            background = null;
        }
        loading = null;
        controls();
    }

    private String name() {
        return locals.isEmpty() ? inherited.get(index).name : PanoramaFiles.displayName(locals.get(index));
    }

    private void toggle() {
        hidden = !hidden;
        panning = false;
        if (overlay != null) {
            if (hidden) overlay.fade();
            else overlay.reset();
        }
        controls();
    }

    private void playback() {
        if (!play.enabled) return;
        paused = play.playing;
        background.playBackground(!paused);
        controls();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == back) mc.displayGuiScreen(parent);
        else if (button == previous) select(-1);
        else if (button == next) select(1);
        else if (button == play) playback();
        else if (button == visibility) toggle();
    }

    @Override
    protected void keyTyped(char character, int key) {
        switch (key) {
            case Keyboard.KEY_ESCAPE -> {
                if (hidden) toggle();
                else mc.displayGuiScreen(parent);
            }
            case Keyboard.KEY_LEFT -> select(-1);
            case Keyboard.KEY_RIGHT -> select(1);
            case Keyboard.KEY_SPACE -> playback();
            case Keyboard.KEY_F1 -> toggle();
        }
    }

    private boolean controlsAt(int x, int y) {
        return back.mousePressed(mc, x, y) || previous.mousePressed(mc, x, y)
            || next.mousePressed(mc, x, y)
            || play.contains(x, y)
            || visibility.mousePressed(mc, x, y);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button != 0) return;
        if (controlsAt(x, y)) {
            super.mouseClicked(x, y, button);
        } else if (play.enabled) {
            lastX = x;
            lastY = y;
            panning = true;
        }
    }

    private void pan(int x, int y) {
        if (lastX == x && lastY == y) return;
        background.panBackground(x - lastX, y - lastY);
        lastX = x;
        lastY = y;
        paused = true;
        play.playing = false;
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0 && panning) {
            pan(x, y);
            panning = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

    private void drawTransition() {
        if (noOverlay || !LoadingPanorama.supported(mc)) return;
        if (overlay == null && !Loader.isModLoaded("fluxloading")) {
            noOverlay = true;
            return;
        }
        try {
            if (overlay == null) overlay = new FluxPreview();
            overlay.draw(mc, width, height, hidden);
        } catch (RuntimeException | LinkageError unavailable) {
            noOverlay = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("FluxLoading preview unavailable", unavailable);
        }
    }

    @Override
    public void drawScreen(int x, int y, float ticks) {
        if (panning) pan(x, y);
        if (background != null) {
            boolean hover = !panning && !controlsAt(x, y);
            background.drawBackgroundPreview(title && !hidden, hover ? x : -1, hover ? y : -1, ticks);
            if (!title) drawTransition();
        } else drawRect(0, 0, width, height, 0xFF101010);
        int mid = width / 2;
        if (loading != null) LoadingSpinner.draw(mid, height / 2, Minecraft.getSystemTime());
        if (failed) drawCenteredString(
            fontRendererObj,
            I18n.format("panoramaxxing.gallery.invalid"),
            mid,
            height / 2 - 4,
            0xFF5555);
        String label = name();
        String suffix = count > 1 ? " (" + (index + 1) + "/" + count + ")" : "";
        int room = half * 2 - 10 - fontRendererObj.getStringWidth(suffix);
        boolean clipped = fontRendererObj.getStringWidth(label) > room;
        if (!hidden) {
            String shown = clipped
                ? fontRendererObj.trimStringToWidth(label, room - fontRendererObj.getStringWidth("...")) + "..."
                : label;
            drawRect(mid - half, 6, mid + half, 26, 0xA0000000);
            drawCenteredString(fontRendererObj, shown + suffix, mid, 12, 0xFFFFFF);
        }
        super.drawScreen(x, y, ticks);
        if (play.enabled && play.contains(x, y))
            drawCreativeTabHoveringText(PanoramaPreview.text(play.playing ? "pause" : "play"), x, y);
        else if (visibility.func_146115_a())
            drawCreativeTabHoveringText(PanoramaDimensions.text(hidden ? "show" : "hide"), x, y);
        else if (!hidden && clipped && Math.abs(x - mid) < half && y >= 6 && y < 26)
            drawHoveringText(PanoramaGallery.nameTooltip(fontRendererObj, label, x, width), x, y, fontRendererObj);
    }

    @Override
    public void onGuiClosed() {
        if (loading != null) loading.cancel(true);
        worker.shutdownNow();
        if (overlay != null) overlay.close();
        MenuPanorama.preview.read(MenuPanorama.DEFAULT);
    }
}
