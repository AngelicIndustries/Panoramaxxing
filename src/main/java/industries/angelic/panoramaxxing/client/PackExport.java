package industries.angelic.panoramaxxing.client;

import java.nio.file.Path;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.client.config.GuiCheckBox;

/** File options survive trips back to the panorama list. */
final class PackExport extends GuiScreen {

    private static final int FORMAT = 0, WRITE = 1, BACK = 2, OPEN = 3, SETTINGS = 4;
    private static final int FORM_WIDTH = 244;
    private final PanoramaDimensions parent;
    private DimensionBundle bundle;
    private String initialName = PanoramaDimensions.text("name"), initialNamespace = "modpack";
    private boolean initialSettings = true;
    private int top;
    private GuiTextField name, namespace;
    private GuiCheckBox settings;
    private GuiButton write;
    private boolean assets, failed;
    private Path saved;
    private ExportTask task;

    PackExport(PanoramaDimensions parent) {
        this.parent = parent;
    }

    void restore(PackDraft draft) {
        initialName = draft.name;
        initialNamespace = draft.namespace;
        initialSettings = draft.settings;
        assets = draft.assets;
    }

    void open(DimensionBundle bundle) {
        this.bundle = bundle;
        saved = null;
        failed = false;
    }

    private static String text(String key, Object... args) {
        return I18n.format("panoramaxxing.export." + key, args);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        top = height / 2 - 80;
        boolean first = name == null;
        boolean editingName = first || name.isFocused();
        boolean editingNamespace = namespace != null && namespace.isFocused();
        name = field(top + 42, 48, first ? initialName : name.getText());
        namespace = field(top + 81, 32, first ? initialNamespace : namespace.getText());
        name.setFocused(editingName);
        if (first) name.setSelectionPos(0);
        namespace.setFocused(editingNamespace);
        settings = new GuiCheckBox(
            SETTINGS,
            width / 2 - FORM_WIDTH / 2,
            top + 114,
            text("settings"),
            settings == null ? initialSettings : settings.isChecked());
        controls();
    }

    private GuiTextField field(int y, int limit, String value) {
        GuiTextField field = new GuiTextField(fontRendererObj, width / 2 - FORM_WIDTH / 2 + 1, y, FORM_WIDTH - 2, 18);
        field.setMaxStringLength(limit);
        field.setText(value);
        return field;
    }

    private boolean valid() {
        return ModpackAssets.valid(namespace.getText()) && !PackWriter.fileName(name.getText())
            .isEmpty();
    }

    private void controls() {
        buttonList.clear();
        if (task != null) return;
        int mid = width / 2;
        // GuiScreen continues iterating after a click. Keep Back at the same index when restoring the draft.
        buttonList.add(new GuiButton(BACK, mid + 4, height - 28, 150, 20, I18n.format("gui.back")));
        if (saved == null) {
            buttonList.add(
                new GuiButton(
                    FORMAT,
                    mid - FORM_WIDTH / 2,
                    top,
                    FORM_WIDTH,
                    20,
                    text("format", text(assets ? "assets" : "zip"))));
            buttonList.add(settings);
            write = new GuiButton(WRITE, mid - 154, height - 28, 150, 20, text(assets ? "create" : "export"));
            write.enabled = valid();
            buttonList.add(write);
        } else buttonList.add(new GuiButton(OPEN, mid - 154, height - 28, 150, 20, text("open")));
    }

    private void write() {
        if (!valid()) return;
        String base = PackWriter.fileName(name.getText());
        String domain = namespace.getText();
        boolean include = settings.isChecked();
        task = new ExportTask(assets, base, destination -> bundle.write(destination, base, domain, assets, include));
        controls();
    }

    @Override
    public void updateScreen() {
        if (task != null && task.finished) {
            saved = task.saved;
            failed = task.failed;
            task = null;
            controls();
        }
        name.updateCursorCounter();
        namespace.updateCursorCounter();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case FORMAT -> {
                assets = !assets;
                failed = false;
                controls();
            }
            case WRITE -> write();
            case BACK -> back();
            case OPEN -> failed = !PanoramaExport.openFolder(assets ? saved : saved.getParent());
        }
    }

    private void back() {
        if (saved == null) {
            mc.displayGuiScreen(parent);
            return;
        }
        // Keep the draft so the same selection can be exported in the other format.
        saved = null;
        failed = false;
        controls();
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (task != null) return;
        if (key == Keyboard.KEY_ESCAPE) back();
        else if (saved == null) {
            if (key == Keyboard.KEY_TAB) {
                namespace.setFocused(name.isFocused());
                name.setFocused(!namespace.isFocused());
            } else {
                name.textboxKeyTyped(character, key);
                namespace.textboxKeyTyped(character, key);
            }
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (task == null && saved == null) {
            name.mouseClicked(x, y, button);
            namespace.mouseClicked(x, y, button);
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float ticks) {
        drawDefaultBackground();
        drawRect(0, 0, width, height, 0x66000000);
        int mid = width / 2;
        drawCenteredString(fontRendererObj, text("options"), mid, 15, 0xFFFFFF);
        if (task != null) {
            LoadingSpinner.draw(mid, height / 2 - 14, net.minecraft.client.Minecraft.getSystemTime());
            drawCenteredString(fontRendererObj, task.status(assets), mid, height / 2 + 5, 0xFFFFFF);
        } else if (saved != null) {
            int y = height / 2 - 26;
            drawCenteredString(fontRendererObj, text(assets ? "savedAssets" : "saved"), mid, y, 0x55FF55);
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(
                    saved.getFileName()
                        .toString(),
                    width - 20),
                mid,
                y + 16,
                0xFFFFFF);
            drawCenteredString(fontRendererObj, text(assets ? "install" : "enable"), mid, y + 43, 0xFFFFFF);
            if (assets && !bundle.titles.isEmpty())
                drawCenteredString(fontRendererObj, PanoramaDimensions.text("snippet"), mid, y + 56, 0xFFFFFF);
            if (failed) drawCenteredString(fontRendererObj, text("openFailed"), mid, y + 70, 0xFF5555);
        } else {
            drawString(fontRendererObj, text("name"), mid - FORM_WIDTH / 2, top + 30, 0xFFFFFF);
            drawString(fontRendererObj, text("namespace"), mid - FORM_WIDTH / 2, top + 69, 0xFFFFFF);
            name.drawTextBox();
            namespace.drawTextBox();
            write.enabled = valid();
            if (failed || !write.enabled) drawCenteredString(
                fontRendererObj,
                failed ? text("failed") : PanoramaDimensions.text("invalid"),
                mid,
                top + 136,
                0xFF5555);
        }
        super.drawScreen(mouseX, mouseY, ticks);
    }
}
