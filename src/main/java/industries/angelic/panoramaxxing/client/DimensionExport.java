package industries.angelic.panoramaxxing.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.config.GuiCheckBox;

final class DimensionExport extends PanoramaScroll {

    private static final int ZIP = 0, ASSETS = 1, WRITE = 2, BACK = 3, OPEN = 4;
    private static final int TOP = 88, FOOTER = 72, LINE = 12;
    private final PanoramaDimensions parent;
    private final DimensionBundle bundle;
    private final List<String> lines = new ArrayList<>();
    private final List<Integer> colours = new ArrayList<>();
    private GuiTextField name, namespace;
    private GuiCheckBox settings;
    private GuiButton write;
    private boolean assets, missing, failed;
    private Path saved;
    private ExportTask task;

    DimensionExport(PanoramaDimensions parent, DimensionBundle bundle) {
        this.parent = parent;
        this.bundle = bundle;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.export." + key);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        int x = width / 2 - 150;
        boolean first = namespace == null || !namespace.isFocused();
        name = field(x, 61, 172, 48, name == null ? PanoramaDimensions.text("name") : name.getText());
        namespace = field(x + 182, 61, 118, 32, namespace == null ? "modpack" : namespace.getText());
        name.setFocused(first);
        namespace.setFocused(!first);
        settings = new GuiCheckBox(5, 0, height - 48, text("settings"), settings == null || settings.isChecked());
        settings.xPosition = (width - settings.width) / 2;
        buildList();
        controls();
    }

    private GuiTextField field(int x, int y, int w, int limit, String value) {
        GuiTextField field = new GuiTextField(fontRendererObj, x, y, w, 16);
        field.setMaxStringLength(limit);
        field.setText(value);
        return field;
    }

    private void buildList() {
        Set<String> available = new HashSet<>(MenuPanorama.captures());
        lines.clear();
        colours.clear();
        missing = false;
        bundle.assignments.forEach((id, names) -> {
            if (!lines.isEmpty()) line("", 0);
            line(PanoramaDimensions.dimensionName(id), 0xFFFFFF);
            for (String capture : names) {
                if (available.contains(capture)) line(PanoramaFiles.displayName(capture), 0xAAAAAA);
                else {
                    line(PanoramaDimensions.text("missing", capture), 0xFF5555);
                    missing = true;
                }
            }
        });
        layoutScroll(TOP, height - TOP - FOOTER, width - 10, lines.size() * LINE, LINE * 4, scroll);
    }

    private void line(String value, int colour) {
        if (value.isEmpty()) {
            lines.add(value);
            colours.add(colour);
            return;
        }
        for (String part : fontRendererObj.listFormattedStringToWidth(value, 284)) {
            lines.add(part);
            colours.add(colour);
        }
    }

    private boolean valid() {
        return !missing && ModpackAssets.valid(namespace.getText())
            && !PackWriter.fileName(name.getText())
                .isEmpty();
    }

    private void controls() {
        buttonList.clear();
        if (task != null) return;
        int mid = width / 2;
        if (saved == null) {
            GuiButton zip = new GuiButton(ZIP, mid - 154, 22, 150, 20, text("zip"));
            GuiButton folder = new GuiButton(ASSETS, mid + 4, 22, 150, 20, text("assets"));
            zip.enabled = assets;
            folder.enabled = !assets;
            buttonList.add(zip);
            buttonList.add(folder);
            buttonList.add(settings);
            write = new GuiButton(WRITE, mid - 154, height - 28, 150, 20, text(assets ? "create" : "export"));
            write.enabled = valid();
            buttonList.add(write);
        } else buttonList.add(new GuiButton(OPEN, mid - 154, height - 28, 150, 20, text("open")));
        buttonList.add(new GuiButton(BACK, mid + 4, height - 28, 150, 20, I18n.format("gui.back")));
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
            case ZIP, ASSETS -> {
                assets = button.id == ASSETS;
                failed = false;
                controls();
            }
            case WRITE -> write();
            case BACK -> mc.displayGuiScreen(parent);
            case OPEN -> failed = !PanoramaExport.openFolder(assets ? saved : saved.getParent());
        }
    }

    @Override
    boolean allowWheel() {
        return task == null && saved == null;
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (task != null) return;
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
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
        if (allowWheel()) {
            if (button == 0 && y >= TOP && y < TOP + visibleHeight && pressScrollbar(x, y)) return;
            name.mouseClicked(x, y, button);
            namespace.mouseClicked(x, y, button);
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        jumpTo(scroll);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float ticks) {
        drawDefaultBackground();
        int mid = width / 2;
        drawCenteredString(fontRendererObj, PanoramaDimensions.text("export"), mid, 8, 0xFFFFFF);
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
            if (failed) drawCenteredString(fontRendererObj, text("openFailed"), mid, y + 59, 0xFF5555);
        } else {
            drawString(fontRendererObj, text("name"), mid - 150, 48, 0xFFFFFF);
            drawString(fontRendererObj, text("namespace"), mid + 32, 48, 0xFFFFFF);
            name.drawTextBox();
            namespace.drawTextBox();
            drawList(mid);
            write.enabled = valid();
            String status = failed ? text("failed")
                : missing ? PanoramaDimensions.text("unavailable")
                    : !write.enabled ? PanoramaDimensions.text("invalid")
                        : PanoramaDimensions.text("count", bundle.assignments.size(), bundle.scenes.size());
            drawCenteredString(
                fontRendererObj,
                status,
                mid,
                height - 61,
                failed || !write.enabled ? 0xFF5555 : 0xFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, ticks);
    }

    private void drawList(int mid) {
        advanceScroll();
        int bottom = TOP + visibleHeight;
        drawRect(0, TOP - 4, width, bottom + 4, 0x80000000);
        drawGradientRect(0, TOP - 4, width, TOP, 0xFF000000, 0);
        drawGradientRect(0, bottom, width, bottom + 4, 0, 0xFF000000);
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, mc.displayHeight - bottom * scale, mc.displayWidth, visibleHeight * scale);
            GL11.glTranslated(0, -displayedScroll, 0);
            int first = Math.max(0, (int) displayedScroll / LINE);
            int end = Math.min(lines.size(), (int) Math.ceil((displayedScroll + visibleHeight) / LINE));
            for (int i = first; i < end; i++) {
                int indent = colours.get(i) == 0xFFFFFF ? 0 : 12;
                drawString(fontRendererObj, lines.get(i), mid - 148 + indent, TOP + i * LINE + 2, colours.get(i));
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        if (maxScroll > 0) drawScrollbar();
    }
}
