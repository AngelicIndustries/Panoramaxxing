package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;

/** The native chooser and all image reads run outside the render thread. */
final class PackLoad extends GuiScreen {

    private final PanoramaDimensions parent;
    private final boolean assets, replacing;
    private FutureTask<PackDraft> worker;
    private PackDraft pack;
    private volatile boolean scanning;
    private String error, detail;

    PackLoad(PanoramaDimensions parent, boolean assets, boolean replacing) {
        this.parent = parent;
        this.assets = assets;
        this.replacing = replacing;
    }

    private static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.load." + key, args);
    }

    @Override
    public void initGui() {
        if (worker == null && error == null && pack == null) {
            String title = text(assets ? "pickFolder" : "pickZip");
            start(new FutureTask<>(() -> {
                File file = assets ? PackFilePicker.folder(title) : PackFilePicker.openZip(title);
                if (file == null) return null;
                scanning = true;
                return PackDraft.inspect(file, assets);
            }));
        }
        controls();
    }

    private void start(FutureTask<PackDraft> task) {
        worker = task;
        Thread thread = new Thread(task, "Panoramaxxing load pack");
        thread.setDaemon(true);
        thread.start();
    }

    private void controls() {
        buttonList.clear();
        if (error != null) {
            buttonList.add(new GuiButton(1, width / 2 - 100, height - 28, I18n.format("gui.back")));
        } else if (worker == null) {
            buttonList.add(new GuiButton(0, width / 2 - 154, height - 28, 150, 20, text("confirm")));
            buttonList.add(new GuiButton(1, width / 2 + 4, height - 28, 150, 20, I18n.format("gui.cancel")));
        } else if (pack == null && scanning) {
            buttonList.add(new GuiButton(1, width / 2 - 100, height - 28, I18n.format("gui.cancel")));
        }
    }

    @Override
    public void updateScreen() {
        if (worker == null) return;
        if (!worker.isDone()) {
            if (scanning && pack == null && buttonList.isEmpty()) controls();
            return;
        }
        FutureTask<PackDraft> completed = worker;
        worker = null;
        try {
            PackDraft result = completed.get();
            if (result == null || pack != null) {
                if (result != null) parent.restore(result);
                mc.displayGuiScreen(parent);
                return;
            }
            pack = result;
        } catch (ExecutionException | InterruptedException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof PackDraft.Problem problem) {
                error = text(problem.key);
                detail = problem.detail;
            } else {
                error = text(pack != null ? "failed" : scanning ? "invalid" : "pickerFailed");
                LogManager.getLogger("Panoramaxxing")
                    .warn("Cannot load panorama pack", failure);
            }
        }
        controls();
    }

    @Override
    public void onGuiClosed() {
        if (worker != null && pack == null) worker.cancel(true);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) mc.displayGuiScreen(parent);
        else if (worker == null && pack != null && error == null) {
            start(new FutureTask<>(() -> {
                pack.publish();
                return pack;
            }));
            controls();
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE && (worker == null || pack == null && scanning)) mc.displayGuiScreen(parent);
    }

    private void line(String value, int y, int colour) {
        drawCenteredString(fontRendererObj, fontRendererObj.trimStringToWidth(value, width - 20), width / 2, y, colour);
    }

    private void stat(String label, int value, int y) {
        int x = width / 2 - 90;
        drawString(fontRendererObj, text(label), x, y, 0xFFFFFF);
        String number = Integer.toString(value);
        drawString(fontRendererObj, number, x + 180 - fontRendererObj.getStringWidth(number), y, 0xFFFFFF);
    }

    @Override
    public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        drawRect(0, 0, width, height, 0x88000000);
        int mid = height / 2;
        line(text("title"), 15, 0xFFFFFF);
        if (worker != null) {
            LoadingSpinner.draw(width / 2, mid - 14, Minecraft.getSystemTime());
            line(text(pack != null ? "loading" : scanning ? "checking" : "choosing"), mid + 6, 0xFFFFFF);
        } else if (error != null) {
            int pos = mid - 20;
            for (String part : fontRendererObj.listFormattedStringToWidth(error, Math.min(width - 24, 300))) {
                line(part, pos, 0xFFFFFF);
                pos += 12;
            }
            if (detail != null) line(detail, pos + 6, 0xFF5555);
        } else {
            line(pack.name, mid - 77, 0xFFFF55);
            stat("titles", pack.titles(), mid - 52);
            stat("dimensions", pack.dimensions(), mid - 38);
            stat("scenes", pack.total(), mid - 24);
            drawRect(width / 2 - 90, mid - 8, width / 2 + 90, mid - 7, 0xFF808080);
            stat("reuse", pack.total() - pack.imports, mid + 1);
            stat("imports", pack.imports, mid + 15);
            if (replacing) line(text("replace"), mid + 45, 0xFFFF55);
            line(text("safe"), mid + 59, 0xFFFFFF);
        }
        super.drawScreen(x, y, ticks);
    }
}
