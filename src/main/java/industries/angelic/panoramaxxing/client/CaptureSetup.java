package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

final class CaptureSetup extends GuiScreen {

    private static final int TAKE = 0, CANCEL = 1, REVIEW = 2, APPLY = 3, DELETE = 4;
    private static final int[] SIZES = { 512, 1024, 2048 };
    private static final int WIDTH = 248, SETUP_HEIGHT = 178, STATUS_HEIGHT = 158;
    private final PanoramaCapture capture;
    private final CaptureToast progress;
    private GuiTextField name;
    private String requested;
    private boolean finished, deleteFailed;
    private GuiButton take, cancel, apply, delete;
    private boolean leftHeld, polledCancel;
    private int size = 1024;

    CaptureSetup(PanoramaCapture capture, CaptureToast progress) {
        this.progress = progress;
        this.capture = capture;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.setup." + key);
    }

    @Override
    public void initGui() {
        if (requested != null) {
            statusButtons();
            return;
        }
        Keyboard.enableRepeatEvents(true);
        int x = width / 2 - 112;
        int y = (height - SETUP_HEIGHT) / 2;
        boolean fresh = name == null;
        String previous = fresh ? PanoramaFiles.timestamp() : name.getText();
        int cursor = fresh ? previous.length() : name.getCursorPosition();
        int selection = fresh ? 0 : name.getSelectionEnd();
        name = new GuiTextField(fontRendererObj, x + 1, y + 56, 222, 18);
        name.setMaxStringLength(32);
        name.setText(previous);
        name.setFocused(true);
        name.setCursorPosition(cursor);
        name.setSelectionPos(selection);
        for (int i = 0; i < SIZES.length; i++) {
            GuiButton choice = new GuiButton(SIZES[i], x + 76 * i, y + 108, 72, 20, Integer.toString(SIZES[i]));
            choice.enabled = SIZES[i] != size;
            buttonList.add(choice);
        }
        take = new GuiButton(TAKE, x, y + 148, 110, 20, text("capture"));
        buttonList.add(take);
        buttonList.add(new GuiButton(CANCEL, x + 114, y + 148, 110, 20, I18n.format("gui.cancel")));
        validateName();
    }

    private void validateName() {
        String value = name.getText()
            .trim();
        take.enabled = value.isEmpty() || PanoramaFiles.validName(value);
    }

    void start(int resolution) {
        String value = name.getText()
            .trim();
        if (value.isEmpty()) value = PanoramaFiles.timestamp();
        if (!capture.request(this, resolution, value)) return;
        requested = value;
        leftHeld = Mouse.isButtonDown(0);
        size = resolution;
        Keyboard.enableRepeatEvents(false);
        statusButtons();
    }

    private void statusButtons() {
        buttonList.clear();
        apply = delete = null;
        int x = width / 2 - 112, y = (height - STATUS_HEIGHT) / 2;
        if (progress.saved() != null) {
            buttonList.add(new GuiButton(REVIEW, x, y + 104, 92, 20, text("review")));
            apply = new GuiButton(APPLY, x + 96, y + 104, 128, 20, I18n.format("panoramaxxing.preview.apply"));
            apply.enabled = !PanoramaPack.locked();
            buttonList.add(apply);
            delete = new IconButton(DELETE, x + 204, y + 128, IconButton.Icon.DELETE);
            delete.enabled = !Favourites.isStarred(progress.saved());
            buttonList.add(delete);
            cancel = new GuiButton(CANCEL, x, y + 128, 200, 20, I18n.format("gui.done"));
        } else {
            String label = I18n.format(progress.busy() ? "gui.cancel" : "gui.done");
            cancel = new GuiButton(CANCEL, width / 2 - 75, y + 128, 150, 20, label);
        }
        buttonList.add(cancel);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == TAKE) start(size);
        else if (button.id == CANCEL) {
            if (progress.busy()) capture.cancel();
            else mc.displayGuiScreen(null);
        } else if (button.id == REVIEW) {
            String saved = progress.saved();
            if (MenuPanorama.preview.read(saved)) {
                mc.displayGuiScreen(new PanoramaPreview(saved, mc.renderViewEntity, this));
            } else {
                progress.finish("invalid", null);
                statusButtons();
            }
        } else if (button.id == DELETE) {
            String saved = progress.saved();
            String warning = I18n.format("panoramaxxing.gallery.deleteWarning");
            mc.displayGuiScreen(
                new PanoramaDelete(saved, warning, PanoramaConfig.dimensionsUsing(saved), false, confirmed -> {
                    deleteFailed = confirmed && !MenuPanorama.delete(saved);
                    if (confirmed && !deleteFailed) {
                        progress.clear();
                        mc.displayGuiScreen(null);
                    } else mc.displayGuiScreen(this);
                }));
        } else if (button.id == APPLY) {
            mc.displayGuiScreen(null);
            capture.use(progress.saved());
        } else {
            size = button.id;
            for (Object item : buttonList) {
                GuiButton choice = (GuiButton) item;
                if (choice.id > CANCEL) choice.enabled = choice.id != size;
            }
        }
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (requested != null) {
            if (key == Keyboard.KEY_ESCAPE && progress.busy()) capture.cancel();
            else super.keyTyped(c, key);
            return;
        }
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            if (take.enabled) {
                take.func_146113_a(mc.getSoundHandler());
                actionPerformed(take);
            }
        } else if (name.textboxKeyTyped(c, key)) validateName();
        else super.keyTyped(c, key);
    }

    // During the synchronous cube render the client cannot dispatch ordinary GUI input.
    boolean pollCancel(int mouseX, int mouseY) {
        boolean pressed = Mouse.isButtonDown(0);
        boolean fresh = pressed && !leftHeld;
        leftHeld = pressed;
        if (!fresh || !cancel.mousePressed(mc, mouseX, mouseY)) return false;
        polledCancel = true;
        cancel.func_146113_a(mc.getSoundHandler());
        return true;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (requested == null) name.mouseClicked(x, y, button);
        // Do not replay a Cancel click on the Done button after the cube render returns.
        else if (polledCancel && button == 0) {
            polledCancel = false;
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0) leftHeld = false;
        super.mouseMovedOrUp(x, y, button);
    }

    @Override
    public void updateScreen() {
        polledCancel = false;
        if (requested == null) name.updateCursorCounter();
        else if (!finished && !progress.busy()) {
            finished = true;
            statusButtons();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return !progress.busy();
    }

    @Override
    public void onGuiClosed() {
        if (progress.busy()) capture.cancel();
        Keyboard.enableRepeatEvents(false);
    }

    private void frame(int y, int h, String title) {
        int left = (width - WIDTH) / 2, right = left + WIDTH;
        drawRect(left, y, right, y + h, 0x90000000);
        drawRect(left, y, right, y + 1, 0x99AAAAAA);
        drawRect(left, y + h - 1, right, y + h, 0x99AAAAAA);
        drawRect(left, y + 1, left + 1, y + h - 1, 0x99AAAAAA);
        drawRect(right - 1, y + 1, right, y + h - 1, 0x99AAAAAA);
        drawCenteredString(fontRendererObj, title, width / 2, y + 11, 0xFFFFFF);
    }

    // Also used between faces over the last complete world frame. Redraw just the dialog.
    void drawStatus(int mouseX, int mouseY) {
        int x = width / 2 - 112, y = (height - STATUS_HEIGHT) / 2;
        String saved = progress.saved();
        frame(y, STATUS_HEIGHT, deleteFailed ? I18n.format("panoramaxxing.gallery.deleteError") : progress.label());
        int rowY = y + (progress.busy() || saved != null ? 46 : 58);
        drawRect(x - 1, rowY - 1, x + 33, rowY + 33, 0xFFA0A0A0);
        drawRect(x, rowY, x + 32, rowY + 32, 0xFF000000);
        progress.drawThumbnail(x, rowY);
        String title = saved == null ? requested : saved;
        drawString(fontRendererObj, fontRendererObj.trimStringToWidth(title, 182), x + 42, rowY + 5, 0xFFFFFF);
        drawString(fontRendererObj, I18n.format("panoramaxxing.preview.details", size), x + 42, rowY + 19, 0xAAAAAA);
        if (progress.busy()) {
            int percent = progress.percent();
            drawRect(x, y + 92, x + 192, y + 98, 0xFF000000);
            drawRect(x + 1, y + 93, x + 191, y + 97, 0xFF111611);
            drawRect(x + 1, y + 93, x + 1 + 190 * percent / 100, y + 97, 0xFF459EFF);
            String value = percent + "%";
            drawString(fontRendererObj, value, x + 224 - fontRendererObj.getStringWidth(value), y + 91, 0xFFFFFF);
        }
        if (apply != null) apply.enabled = !PanoramaPack.locked();
        super.drawScreen(mouseX, mouseY, 0);
        if (delete != null && delete.func_146115_a()) {
            String hint = I18n
                .format(delete.enabled ? "panoramaxxing.gallery.delete" : "panoramaxxing.gallery.unstarFirst");
            drawHoveringText(
                PanoramaGallery.nameTooltip(fontRendererObj, hint, mouseX, width),
                mouseX,
                mouseY,
                fontRendererObj);
        } else if (apply != null && !apply.enabled && apply.func_146115_a()) {
            String locked = I18n.format("panoramaxxing.gallery.locked");
            drawHoveringText(
                PanoramaGallery.nameTooltip(fontRendererObj, locked, mouseX, width),
                mouseX,
                mouseY,
                fontRendererObj);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (requested != null) {
            drawStatus(mouseX, mouseY);
            return;
        }
        int x = width / 2 - 112, y = (height - SETUP_HEIGHT) / 2;
        frame(y, SETUP_HEIGHT, text("title"));
        drawString(fontRendererObj, text("name"), x, y + 42, 0xFFFFFF);
        name.drawTextBox();
        if (!take.enabled) drawString(fontRendererObj, text("invalid"), x, y + 79, 0xFF5555);
        drawString(fontRendererObj, text("resolution"), x, y + 95, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
