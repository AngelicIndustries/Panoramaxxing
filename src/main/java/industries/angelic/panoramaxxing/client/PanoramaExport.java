package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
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

    private static final int SETTINGS = 0, EXPORT = 1, BACK = 4, OPEN = 3, ZIP = 5, ASSETS = 6, COPY = 7;
    private final PanoramaPreview review;
    private final String capture;
    private final PanoramaGallery gallery;
    private final CmmScene cmm;
    private GuiTextField name;
    private GuiTextField description;
    private GuiTextField namespace;
    private GuiTextField scene;
    private boolean assets;
    private String snippet;
    private GuiButton copy;
    private long copiedUntil;
    private GuiCheckBox settings;
    private GuiButton export;
    private boolean returning;
    private boolean writing;
    private boolean failed;
    private volatile Path saved;
    private volatile boolean finished;

    PanoramaExport(PanoramaPreview review, String capture) {
        this(review, capture, null);
    }

    PanoramaExport(PanoramaPreview review, String capture, PanoramaGallery gallery) {
        this.gallery = gallery;
        this.review = review;
        cmm = MenuPanorama.preview.scene;
        this.capture = cmm == null ? capture : cmm.id;
    }

    private static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.export." + key, args);
    }

    private int top() {
        return height / 2 - 100;
    }

    private GuiTextField first() {
        return assets ? namespace : name;
    }

    private GuiTextField second() {
        return assets ? scene : description;
    }

    private boolean valid() {
        return assets ? ModpackAssets.valid(namespace.getText()) && ModpackAssets.valid(scene.getText())
            : !PackWriter.fileName(name.getText())
                .isEmpty();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        if (gallery != null) review.resizeBackground(width, height);
        int x = width / 2 - 122;
        int y = top();
        boolean focusFirst = first() == null || first().isFocused();
        name = field(x, y + 59, 48, name == null ? text("nameDefault", capture) : name.getText());
        description = field(x, y + 97, 96, description == null ? text("descriptionDefault") : description.getText());
        namespace = field(
            x,
            y + 59,
            32,
            namespace == null ? (cmm == null ? "modpack" : cmm.namespace) : namespace.getText());
        scene = field(
            x,
            y + 97,
            48,
            scene == null ? (cmm == null ? ModpackAssets.suggest(capture) : cmm.id) : scene.getText());
        first().setFocused(focusFirst);
        second().setFocused(!focusFirst);
        settings = new GuiCheckBox(SETTINGS, x, y + 125, text("settings"), settings == null || settings.isChecked());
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
            GuiButton zip = new GuiButton(ZIP, width / 2 - 122, top() + 17, 120, 20, text("zip"));
            GuiButton folder = new GuiButton(ASSETS, width / 2 + 2, top() + 17, 120, 20, text("assets"));
            zip.enabled = assets;
            folder.enabled = !assets;
            buttonList.add(zip);
            buttonList.add(folder);
            buttonList.add(settings);
            export = new GuiButton(EXPORT, x, y, 120, 20, text(assets ? "create" : "export"));
            export.enabled = valid();
            buttonList.add(export);
        } else {
            buttonList.add(new GuiButton(OPEN, x, y, 120, 20, text("open")));
            if (assets) {
                copy = new GuiButton(COPY, x, top() + 123, 120, 20, text("copy"));
                buttonList.add(copy);
            }
        }
        buttonList.add(new GuiButton(BACK, width - 56, y, 50, 20, I18n.format("gui.back")));
    }

    private void write() {
        if (!valid()) return;
        String domain = namespace.getText();
        String id = scene.getText();
        String base = PackWriter.fileName(name.getText());
        File source = cmm == null ? new File(MenuPanorama.root(), capture) : cmm.directory.toFile();
        Path folder = assets ? mc.mcDataDir.toPath()
            .resolve(ModpackAssets.ROOT)
            : mc.getResourcePackRepository()
                .getDirResourcepacks()
                .toPath();
        String packDescription = description.getText();
        PanoramaFrame view = review.settings.frame;
        JsonObject extra = settings.isChecked() ? PanoramaPack.settings(review.settings) : null;
        int face = view == null ? 0 : Math.floorMod(Math.round(-view.yaw / 90), 4);
        if (view != null && Math.abs(view.pitch) > 45) face = view.pitch < 0 ? 4 : 5;
        final int icon = face;
        snippet = assets ? ModpackAssets.snippet(domain, id) : null;
        writing = true;
        finished = false;
        controls();
        Thread worker = new Thread(() -> {
            try {
                saved = snippet != null ? ModpackAssets.write(source, folder, domain, id, extra)
                    : PackWriter.write(source, folder, base, packDescription, extra, icon);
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
                (assets ? saved : saved.getParent()).toAbsolutePath()
                    .toString()).start();
            failed = false;
        } catch (IOException | SecurityException e) {
            failed = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot open export folder", e);
        }
    }

    private void back() {
        returning = gallery == null;
        mc.displayGuiScreen(returning ? review : gallery);
    }

    @Override
    public void updateScreen() {
        if (writing && finished) {
            writing = false;
            failed = saved == null;
            controls();
        }
        first().updateCursorCounter();
        second().updateCursorCounter();
        if (copy != null && copiedUntil != 0 && Minecraft.getSystemTime() >= copiedUntil) {
            copiedUntil = 0;
            copy.displayString = text("copy");
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == review.playButton) {
            review.togglePlayback();
            return;
        }
        switch (button.id) {
            case ZIP:
            case ASSETS:
                assets = button.id == ASSETS;
                failed = false;
                first().setFocused(true);
                second().setFocused(false);
                first().setCursorPositionEnd();
                first().setSelectionPos(0);
                controls();
                break;
            case COPY:
                setClipboardString(snippet);
                copy.displayString = text(snippet.equals(getClipboardString()) ? "copied" : "copyFailed");
                copiedUntil = Minecraft.getSystemTime() + 1800;
                break;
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
                boolean focus = !first().isFocused();
                first().setFocused(focus);
                second().setFocused(!focus);
            } else {
                first().textboxKeyTyped(character, key);
                second().textboxKeyTyped(character, key);
            }
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (!writing && saved == null && !review.playButton.contains(x, y)) {
            first().mouseClicked(x, y, button);
            second().mouseClicked(x, y, button);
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
        int y = top();
        drawRect(0, 0, width, height, 0x70000000);
        drawRect(x - 14, y - 10, mid + 136, y + 171, 0xCC101010);
        drawCenteredString(fontRendererObj, text("title"), mid, y + 1, 0xFFFFFF);
        if (writing) {
            drawCenteredString(fontRendererObj, text(assets ? "writingAssets" : "writing"), mid, y + 74, 0xFFFFFF);
        } else if (saved != null) {
            drawCenteredString(fontRendererObj, text(assets ? "savedAssets" : "saved"), mid, y + 42, 0x55FF55);
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(
                    saved.getFileName()
                        .toString(),
                    244),
                mid,
                y + 59,
                0xFFFFFF);
            if (assets) {
                drawCenteredString(fontRendererObj, text("install"), mid, y + 76, 0xFFFFFF);
                drawCenteredString(fontRendererObj, text("replace"), mid, y + 94, 0xFFFFFF);
                drawCenteredString(fontRendererObj, "config/CustomMainMenu/mainmenu.json", mid, y + 106, 0xFFFFFF);
            } else {
                drawCenteredString(fontRendererObj, text("enable"), mid, y + 90, 0xFFFFFF);
                drawCenteredString(fontRendererObj, text("reset"), mid, y + 104, 0xFFFFFF);
            }
            if (failed) drawCenteredString(fontRendererObj, text("openFailed"), mid, y + 152, 0xFF5555);
        } else {
            drawString(fontRendererObj, text(assets ? "namespace" : "name"), x, y + 46, 0xFFFFFF);
            first().drawTextBox();
            drawString(fontRendererObj, text(assets ? "scene" : "description"), x, y + 84, 0xFFFFFF);
            second().drawTextBox();
            export.enabled = valid();
            String hint = settings.isChecked() ? "included" : assets ? "imagesOnly" : "plain";
            if (assets && !export.enabled) hint = "invalidId";
            drawString(
                fontRendererObj,
                failed ? text("failed") : text(hint),
                x,
                y + 142,
                failed || !export.enabled ? 0xFF5555 : 0xFFFFFF);
            if (assets) drawString(fontRendererObj, text("needs"), x, y + 154, 0xAAAAAA);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (review.playButton.contains(mouseX, mouseY))
            drawCreativeTabHoveringText(review.playbackHint(), 0, review.playButton.yPosition - 6);
    }
}
