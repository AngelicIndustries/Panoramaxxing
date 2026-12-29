package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;

final class CaptureSetup extends GuiScreen {

    private static final int TAKE = 0, CANCEL = 1, REVIEW = 2, APPLY = 3;
    private static final int[] SIZES = { 512, 1024, 2048 };
    private final PanoramaCapture capture;
    private final CaptureToast progress = new CaptureToast();
    private GuiTextField name;
    private String requested;
    private boolean finished;
    private GuiButton take;
    private int size = 1024;

    CaptureSetup(PanoramaCapture capture) {
        this.capture = capture;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.setup." + key);
    }

    @Override
    public void initGui() {
        if (requested != null) {
            if (finished) resultButtons();
            return;
        }
        Keyboard.enableRepeatEvents(true);
        int x = width / 2 - 112;
        int y = height / 2 - 78;
        boolean fresh = name == null;
        String previous = fresh ? PanoramaFiles.timestamp() : name.getText();
        int cursor = fresh ? previous.length() : name.getCursorPosition();
        int selection = fresh ? 0 : name.getSelectionEnd();
        name = new GuiTextField(fontRendererObj, x + 1, y + 36, 222, 18);
        name.setMaxStringLength(32);
        name.setText(previous);
        name.setFocused(true);
        name.setCursorPosition(cursor);
        name.setSelectionPos(selection);
        for (int i = 0; i < SIZES.length; i++) {
            GuiButton choice = new GuiButton(SIZES[i], x + 76 * i, y + 92, 72, 20, Integer.toString(SIZES[i]));
            choice.enabled = SIZES[i] != size;
            buttonList.add(choice);
        }
        take = new GuiButton(TAKE, x, y + 134, 110, 20, text("capture"));
        buttonList.add(take);
        buttonList.add(new GuiButton(CANCEL, x + 114, y + 134, 110, 20, I18n.format("gui.cancel")));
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
        if (!capture.request(this, progress, resolution, value)) return;
        requested = value;
        size = resolution;
        Keyboard.enableRepeatEvents(false);
        buttonList.clear();
    }

    private void resultButtons() {
        int x = width / 2 - 112, y = height / 2 + 38;
        if (progress.saved() != null) {
            buttonList.add(new GuiButton(REVIEW, x, y, 92, 20, text("review")));
            buttonList.add(new GuiButton(APPLY, x + 96, y, 128, 20, I18n.format("panoramaxxing.preview.apply")));
            y += 24;
        }
        buttonList.add(new GuiButton(CANCEL, x, y, 224, 20, I18n.format("gui.done")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == TAKE) start(size);
        else if (button.id == CANCEL) mc.displayGuiScreen(null);
        else if (button.id == REVIEW) {
            String saved = progress.saved();
            if (MenuPanorama.preview.read(saved)) {
                mc.displayGuiScreen(new PanoramaPreview(saved, mc.renderViewEntity, this));
            } else {
                progress.finish("invalid", null);
                buttonList.clear();
                resultButtons();
            }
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

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (requested == null) name.mouseClicked(x, y, button);
        else if (button == 0 && progress.click(capture, x, y)) {
            if (!progress.visible()) mc.displayGuiScreen(null);
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    public void updateScreen() {
        progress.endInputTick();
        if (requested == null) name.updateCursorCounter();
        else if (!finished && !progress.busy()) {
            finished = true;
            resultButtons();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return !progress.busy();
    }

    @Override
    public void onGuiClosed() {
        if (progress.busy()) capture.cancel();
        progress.releaseIcon();
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int x = width / 2 - 112;
        int y = height / 2 - 78;
        drawCenteredString(fontRendererObj, text("title"), width / 2, y, 0xFFFFFF);
        if (requested == null) {
            drawString(fontRendererObj, text("name"), x, y + 23, 0xFFFFFF);
            name.drawTextBox();
            if (!take.enabled) drawString(fontRendererObj, text("invalid"), x, y + 59, 0xFF5555);
            drawString(fontRendererObj, text("resolution"), x, y + 80, 0xFFFFFF);
        } else {
            String title = progress.saved() == null ? requested : progress.saved();
            drawCenteredString(
                fontRendererObj,
                fontRendererObj.trimStringToWidth(title, width - 16),
                width / 2,
                y + 26,
                0xFFFFFF);
            drawCenteredString(
                fontRendererObj,
                I18n.format("panoramaxxing.preview.details", size),
                width / 2,
                y + 40,
                0xAAAAAA);
            progress.drawEmbedded(width, height, mouseX, mouseY);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
