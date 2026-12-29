package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.I18n;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

final class PanoramaImport extends GuiScreen {

    private static final int TOP = 32, FOOTER = 78;
    private final PanoramaGallery gallery;
    private final Path root = MenuPanorama.root()
        .toPath();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Panoramaxxing pack import");
        thread.setDaemon(true);
        return thread;
    });
    private Future<List<PackImporter.Entry>> scan;
    private Future<PackImporter.Entry> pick;
    private Future<PackImporter.Result> preview, copy;
    private final List<PackImporter.Entry> packs = new ArrayList<>();
    private final Map<PackImporter.Entry, Integer> icons = new HashMap<>();
    private PackList list;
    private PanoramaPreview background;
    private int selected = -1, panel;
    private GuiTextField name;
    private GuiButton create, back, browse;
    private String error;

    PanoramaImport(PanoramaGallery gallery) {
        this.gallery = gallery;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.import." + key);
    }

    @Override
    public void initGui() {
        if (list == null) {
            File folder = mc.getResourcePackRepository()
                .getDirResourcepacks();
            scan = worker.submit(() -> PackImporter.scan(folder));
        }
        Keyboard.enableRepeatEvents(true);
        panel = Math.min(224, Math.max(176, width / 2)) & ~1;
        list = new PackList();
        if (selected >= 0) list.scrollBy(Math.max(0, selected * 40 - (height - TOP - FOOTER) / 2 + 20));
        if (background != null) background = PanoramaPreview.background(mc, width, height);
        String previous = name == null ? "" : name.getText();
        name = new GuiTextField(fontRendererObj, 9, height - 56, panel - 18, 18);
        name.setMaxStringLength(48);
        name.setText(previous);
        browse = new IconButton(2, panel - 28, 6, IconButton.Icon.PICK_FILE);
        create = new GuiButton(0, 8, height - 28, panel / 2 - 10, 20, text("action"));
        back = new GuiButton(1, panel / 2 + 2, height - 28, panel / 2 - 10, 20, I18n.format("gui.cancel"));
        buttonList.add(browse);
        buttonList.add(create);
        buttonList.add(back);
        validate();
    }

    private void choose(int index) {
        if (selected == index || copy != null || pick != null) return;
        if (preview != null) preview.cancel(true);
        preview = null;
        releasePreview();
        selected = index;
        PackImporter.Entry entry = packs.get(index);
        error = entry.size > 2048 ? "large" : null;
        if (error == null) preview = worker.submit(() -> PackImporter.preview(entry));
        name.setText(PackImporter.suggest(entry.file, root));
        name.setFocused(true);
        name.setCursorPositionEnd();
        name.setSelectionPos(0);
        validate();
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
        back.enabled = copy == null && pick == null;
        browse.enabled = back.enabled && scan == null && preview == null;
        create.enabled = back.enabled && background != null && PanoramaFiles.validName(value());
    }

    @Override
    public void updateScreen() {
        name.updateCursorCounter();
        try {
            if (scan != null && scan.isDone()) {
                packs.addAll(scan.get());
                scan = null;
                if (!packs.isEmpty()) choose(0);
                validate();
            }
            if (pick != null && pick.isDone()) {
                PackImporter.Entry entry = pick.get();
                pick = null;
                if (entry != null) {
                    packs.removeIf(old -> {
                        if (!old.file.equals(entry.file)) return false;
                        Integer texture = icons.remove(old);
                        if (texture != null) TextureUtil.deleteTexture(texture);
                        return true;
                    });
                    packs.add(0, entry);
                    list = new PackList();
                    selected = -1;
                    choose(0);
                }
                validate();
            }
            if (preview != null && preview.isDone()) {
                PackImporter.Result result = preview.get();
                preview = null;
                MenuPanorama.preview.install(".import", result.faces, result.mask, result.settings);
                background = PanoramaPreview.background(mc, width, height);
                validate();
            }
            if (copy != null && copy.isDone()) {
                PackImporter.Result result = copy.get();
                // The editor takes ownership of the full-size textures when this screen closes.
                background = null;
                gallery.imported(result);
            }
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
        } catch (ExecutionException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot import panorama", e.getCause());
            if (pick != null) error = e.getCause() instanceof IllegalStateException ? "unavailable" : "pickError";
            else error = scan != null ? "scanError" : "invalid";
            scan = null;
            pick = null;
            preview = copy = null;
            validate();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (button == back) mc.displayGuiScreen(gallery);
        else if (button == browse) {
            String title = text("pickTitle");
            error = null;
            pick = worker.submit(() -> {
                File file;
                try {
                    file = PackFilePicker.choose(title);
                } catch (Exception e) {
                    throw new IllegalStateException("Could not open the file picker", e);
                }
                if (file == null) return null;
                PackImporter.Entry entry = PackImporter.inspect(file);
                if (entry == null) throw new IOException("No panorama in " + file);
                return entry;
            });
            validate();
        } else if (button == create) {
            String target = value();
            File file = packs.get(selected).file;
            error = null;
            copy = worker.submit(() -> PackImporter.copy(file, root, target));
            validate();
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (!back.enabled) return;
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(gallery);
        else if (selected >= 0) {
            if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) actionPerformed(create);
            else if (name.textboxKeyTyped(character, key)) {
                if (background != null) error = null;
                validate();
            }
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (!back.enabled) return;
        if (button == 0 && y >= TOP && y < height - FOOTER && x < panel - 8) {
            int index = list.func_148124_c(x, y);
            if (index >= 0) choose(index);
        } else name.mouseClicked(x, y, button);
        super.mouseClicked(x, y, button);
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
        if (background == null) drawDefaultBackground();
        else background.drawBackgroundPreview();
        drawRect(0, 0, panel, height, 0xA0000000);
        drawString(fontRendererObj, text("title"), 9, 12, 0xFFFFFF);
        if (!packs.isEmpty()) {
            list.drawClipped(mouseX, mouseY, partialTicks);
            drawString(fontRendererObj, text("name"), 8, height - 70, 0xFFFFFF);
            name.drawTextBox();
        } else if (scan == null) {
            drawCenteredString(fontRendererObj, text("empty"), panel / 2, height / 2 - 22, 0xAAAAAA);
        }
        String busy = scan != null ? "scanning"
            : pick != null ? "picking" : copy != null ? "copying" : preview != null ? "loading" : null;
        if (busy != null || error != null) {
            int mid = panel + (width - panel) / 2;
            if (busy != null) LoadingSpinner.draw(mid, height / 2 - 12, Minecraft.getSystemTime());
            String status = text(busy != null ? busy : error);
            int y = height / 2 + 4;
            for (String line : fontRendererObj.listFormattedStringToWidth(status, width - panel - 8)) {
                drawCenteredString(fontRendererObj, line, mid, y, busy != null ? 0xFFFFFF : 0xFF5555);
                y += 10;
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (browse.func_146115_a())
            drawHoveringText(Collections.singletonList(text("pick")), mouseX, mouseY, fontRendererObj);
    }

    private final class PackList extends GuiSlot {

        PackList() {
            super(
                PanoramaImport.this.mc,
                PanoramaImport.this.panel,
                PanoramaImport.this.height,
                TOP,
                PanoramaImport.this.height - FOOTER,
                40);
        }

        void drawClipped(int x, int y, float partialTicks) {
            int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
            GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
            try {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(
                    0,
                    mc.displayHeight - (height - FOOTER) * scale,
                    panel * scale,
                    (height - FOOTER - TOP) * scale);
                drawScreen(x, y, partialTicks);
            } finally {
                GL11.glPopAttrib();
            }
        }

        @Override
        public int getListWidth() {
            return panel - 22;
        }

        @Override
        protected int getScrollBarX() {
            return panel - 8;
        }

        @Override
        protected int getSize() {
            return packs.size();
        }

        @Override
        protected void elementClicked(int index, boolean twice, int x, int y) {
            choose(index);
        }

        @Override
        protected boolean isSelected(int index) {
            return index == selected;
        }

        @Override
        protected void drawBackground() {}

        @Override
        protected void drawContainerBackground(Tessellator tessellator) {}

        @Override
        protected void drawSlot(int index, int x, int y, int h, Tessellator tessellator, int mx, int my) {
            PackImporter.Entry entry = packs.get(index);
            int texture = icons.computeIfAbsent(
                entry,
                pack -> TextureUtil.uploadTextureImageAllocate(TextureUtil.glGenTextures(), pack.icon, true, true));
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            func_146110_a(x, y + 2, 0, 0, 32, 32, 32, 32);
            String label = fontRendererObj.trimStringToWidth(entry.file.getName(), getListWidth() - 44);
            drawString(fontRendererObj, label, x + 37, y + 8, 0xFFFFFF);
            String kind = entry.file.isDirectory() ? text("folder") : "ZIP";
            drawString(fontRendererObj, kind + "  " + entry.size + " x " + entry.size, x + 37, y + 20, 0xAAAAAA);
        }
    }
}
