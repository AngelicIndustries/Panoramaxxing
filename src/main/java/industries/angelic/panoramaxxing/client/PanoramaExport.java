package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.Util;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;

import com.google.gson.JsonObject;

import cpw.mods.fml.client.config.GuiCheckBox;

final class PanoramaExport extends GuiScreen {

    private static final int SETTINGS = 0, EXPORT = 1, BACK = 4, OPEN = 3;
    private final PanoramaPreview review;
    private final String capture;
    private GuiTextField name;
    private GuiTextField description;
    private GuiCheckBox settings;
    private GuiButton export;
    private boolean returning;
    private boolean writing;
    private boolean failed;
    private volatile Path saved;
    private volatile boolean finished;

    PanoramaExport(PanoramaPreview review, String capture) {
        this.review = review;
        this.capture = capture;
    }

    private static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.export." + key, args);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        int x = width / 2 - 122;
        int y = height / 2 - 78;
        boolean focusName = name == null || name.isFocused();
        name = field(x, y + 34, 48, name == null ? text("nameDefault", capture) : name.getText());
        description = field(x, y + 72, 96, description == null ? text("descriptionDefault") : description.getText());
        name.setFocused(focusName);
        description.setFocused(!focusName);
        settings = new GuiCheckBox(SETTINGS, x, y + 101, text("settings"), settings == null || settings.isChecked());
        controls();
    }

    private GuiTextField field(int x, int y, int limit, String value) {
        GuiTextField field = new GuiTextField(fontRendererObj, x, y, 244, 18);
        field.setMaxStringLength(limit);
        field.setText(value);
        return field;
    }

    private void controls() {
        buttonList.clear();
        review.playButton.yPosition = height - 26;
        buttonList.add(review.playButton);
        if (writing) return;
        int x = width / 2 - 60;
        int y = height - 26;
        if (saved == null) {
            buttonList.add(settings);
            export = new GuiButton(EXPORT, x, y, 120, 20, text("export"));
            buttonList.add(export);
        } else buttonList.add(new GuiButton(OPEN, x, y, 120, 20, text("open")));
        buttonList.add(new GuiButton(BACK, width - 56, y, 50, 20, I18n.format("gui.back")));
    }

    private void write() {
        String base = PackWriter.fileName(name.getText());
        if (base.isEmpty()) return;
        File source = new File(MenuPanorama.root(), capture);
        Path folder = mc.getResourcePackRepository()
            .getDirResourcepacks()
            .toPath();
        String packDescription = description.getText();
        PanoramaFrame view = review.settings.frame;
        JsonObject extra = settings.isChecked() ? PanoramaPack.settings(review.settings) : null;
        int face = view == null ? 0 : Math.floorMod(Math.round(-view.yaw / 90), 4);
        if (view != null && Math.abs(view.pitch) > 45) face = view.pitch < 0 ? 4 : 5;
        final int icon = face;
        writing = true;
        finished = false;
        controls();
        Thread worker = new Thread(() -> {
            try {
                saved = PackWriter.write(source, folder, base, packDescription, extra, icon);
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .error("Cannot export panorama {}", capture, e);
            } finally {
                finished = true;
            }
        }, "Panoramaxxing export");
        worker.setDaemon(true);
        worker.start();
    }

    private void openFolder() {
        Util.EnumOS os = Util.getOSType();
        String command = os == Util.EnumOS.WINDOWS ? "explorer.exe" : os == Util.EnumOS.OSX ? "open" : "xdg-open";
        try {
            new ProcessBuilder(
                command,
                saved.toAbsolutePath()
                    .getParent()
                    .toString()).start();
            failed = false;
        } catch (IOException | SecurityException e) {
            failed = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot open resource pack folder", e);
        }
    }

    private void back() {
        returning = true;
        mc.displayGuiScreen(review);
    }

    @Override
    public void updateScreen() {
        if (writing && finished) {
            writing = false;
            failed = saved == null;
            controls();
        }
        name.updateCursorCounter();
        description.updateCursorCounter();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == review.playButton) {
            review.togglePlayback();
            return;
        }
        switch (button.id) {
            case EXPORT:
                write();
                break;
            case OPEN:
                openFolder();
                break;
            case BACK:
                back();
                break;
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (writing) return;
        if (key == Keyboard.KEY_ESCAPE) back();
        else if (saved == null) {
            if (key == Keyboard.KEY_TAB) {
                boolean focus = !name.isFocused();
                name.setFocused(focus);
                description.setFocused(!focus);
            } else {
                name.textboxKeyTyped(character, key);
                description.textboxKeyTyped(character, key);
            }
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (!writing && saved == null && !review.playButton.contains(x, y)) {
            name.mouseClicked(x, y, button);
            description.mouseClicked(x, y, button);
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (!returning) MenuPanorama.preview.read(MenuPanorama.DEFAULT);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        review.updateCamera();
        PanoramaRenderer.preview = review;
        try {
            PanoramaRenderer.draw(mc, MenuPanorama::bind);
            if (PanoramaRenderer.gradient()) PanoramaGradient.draw(width, height);
        } finally {
            PanoramaRenderer.preview = null;
        }
        int mid = width / 2;
        int x = mid - 122;
        int y = height / 2 - 78;
        drawRect(0, 0, width, height, 0x70000000);
        drawRect(x - 14, y - 10, mid + 136, y + 140, 0xCC101010);
        drawCenteredString(fontRendererObj, text("title"), mid, y + 1, 0xFFFFFF);
        if (writing) {
            drawCenteredString(fontRendererObj, text("writing"), mid, y + 74, 0xFFFFFF);
        } else if (saved != null) {
            drawCenteredString(fontRendererObj, text("saved"), mid, y + 42, 0x55FF55);
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(
                    saved.getFileName()
                        .toString(),
                    244),
                mid,
                y + 59,
                0xFFFFFF);
            drawCenteredString(fontRendererObj, text("enable"), mid, y + 90, 0xFFFFFF);
            drawCenteredString(fontRendererObj, text("reset"), mid, y + 104, 0xFFFFFF);
            if (failed) drawCenteredString(fontRendererObj, text("openFailed"), mid, y + 121, 0xFF5555);
        } else {
            drawString(fontRendererObj, text("name"), x, y + 22, 0xFFFFFF);
            name.drawTextBox();
            drawString(fontRendererObj, text("description"), x, y + 60, 0xFFFFFF);
            description.drawTextBox();
            export.enabled = !PackWriter.fileName(name.getText())
                .isEmpty();
            String hint = settings.isChecked() ? "included" : "plain";
            drawString(fontRendererObj, failed ? text("failed") : text(hint), x, y + 117, failed ? 0xFF5555 : 0xFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (review.playButton.contains(mouseX, mouseY))
            drawCreativeTabHoveringText(review.playbackHint(), 0, review.playButton.yPosition - 6);
    }
}
