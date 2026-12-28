package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

final class PanoramaPreview extends GuiScreen {

    private static final String PREFIX = "panoramaxxing.preview.";
    private static final int APPLY = 0, MENU = 1, PLAY = 2, DEFAULTS = 3, BACK = 4, INSPECT = 5, USE_VIEW = 6,
        EXPORT = 7;
    private final String name;
    private final PanoramaFrame playerView;
    private final ReviewPanel panel = new ReviewPanel();
    private MenuLayout layout;
    private GuiButton playButton;
    private boolean menuUi = true;
    private boolean playback;
    private boolean inspecting;
    private boolean exporting;
    private boolean dirty;
    private boolean failed;
    private boolean dragging;
    private int lastX;
    private int lastY;
    private long lastFrame;
    private float targetYaw;
    private float targetPitch;
    private float ticks;
    // Null means the menu's normal camera. Only edits change the opening view, never playback.
    private PanoramaFrame opening;
    float yaw;
    float pitch;
    float fov;

    PanoramaPreview(String name, EntityLivingBase camera) {
        this.name = name;
        playerView = new PanoramaFrame(-camera.rotationYaw, camera.rotationPitch, PanoramaConfig.verticalFov);
        opening = MenuPanorama.preview.frame;
    }

    private static String text(String key, Object... args) {
        return I18n.format(PREFIX + key, args);
    }

    private void lookAt(PanoramaFrame frame) {
        yaw = targetYaw = frame.yaw;
        pitch = targetPitch = frame.pitch;
        fov = frame.fov;
    }

    private void rewind() {
        ticks = layout == null ? 0 : layout.position;
        if (opening != null) lookAt(opening);
        else if (layout == null) lookAt(playerView);
        else {
            lookAt(new PanoramaFrame(-ticks * 0.1f, PanoramaConfig.pitch, PanoramaConfig.verticalFov));
            if (!PanoramaConfig.customCamera()) vanillaTilt();
        }
    }

    @Override
    public void initGui() {
        exporting = false;
        layout = MenuLayout.current();
        if (layout != null) layout.resize(mc, width, height);
        panel.resize(mc, width, height);
        if (lastFrame == 0) {
            rewind();
            playback = canPlay();
        }
        if (!canPlay()) playback = false;
        lastFrame = System.nanoTime();
        controls();
    }

    private boolean canPlay() {
        return layout != null && layout.speed != 0 && PanoramaConfig.rotationSpeed != 0;
    }

    private String menuLabel() {
        return text(layout != null && menuUi ? "menuOn" : "menuOff");
    }

    private String playLabel() {
        return text(playback ? "stop" : "play");
    }

    private void controls() {
        dragging = false;
        buttonList.clear();
        int y = height - 26;
        if (inspecting) {
            buttonList.add(new GuiButton(BACK, width / 2 - 137, y, 76, 20, I18n.format("gui.back")));
            buttonList.add(new GuiButton(DEFAULTS, width / 2 - 57, y, 90, 20, text("reset")));
            buttonList.add(new GuiButton(USE_VIEW, width / 2 + 37, y, 100, 20, text("useView")));
            return;
        }

        int extra = Math.min(24, Math.max(0, (width - 320) / 5));
        int x = (width - 308 - extra * 5) / 2;
        buttonList.add(new GuiButton(APPLY, x, y, 102 + extra, 20, text("apply")));
        x += 106 + extra;
        GuiButton menu = new GuiButton(MENU, x, y, 68 + extra, 20, menuLabel());
        menu.enabled = layout != null;
        buttonList.add(menu);
        x += 72 + extra;
        playButton = new GuiButton(PLAY, x, y, 36 + extra, 20, playLabel());
        playButton.enabled = canPlay();
        buttonList.add(playButton);
        x += 40 + extra;
        buttonList.add(new GuiButton(DEFAULTS, x, y, 52 + extra, 20, text("defaults")));
        buttonList.add(new GuiButton(BACK, x + 56 + extra, y, 34 + extra, 20, I18n.format("gui.back")));
        buttonList.add(new GuiButton(INSPECT, width - 68, 2, 62, 20, text("inspect")));
        buttonList.add(new GuiButton(EXPORT, 6, 2, 62, 20, text("export")));
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE && inspecting) {
            returnToReview();
            controls();
        } else super.keyTyped(character, key);
    }

    private void returnToReview() {
        inspecting = false;
        rewind();
    }

    private void edit(PanoramaFrame frame) {
        opening = frame;
        dirty = true;
        failed = false;
        if (playback) {
            playback = false;
            playButton.displayString = playLabel();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case EXPORT:
                exporting = true;
                mc.displayGuiScreen(new PanoramaExport(this, name, opening));
                break;
            case APPLY:
                if (dirty && !MenuPanorama.preview.saveFrame(opening)) {
                    failed = true;
                    return;
                }
                MenuPanorama.applyPreview();
                mc.displayGuiScreen(null);
                PanoramaCapture.applied();
                break;
            case MENU:
                menuUi = !menuUi;
                button.displayString = menuLabel();
                break;
            case PLAY:
                playback = !playback;
                if (!playback) rewind();
                button.displayString = playLabel();
                break;
            case DEFAULTS:
                if (inspecting) lookAt(playerView);
                else {
                    edit(null);
                    rewind();
                }
                break;
            case BACK:
                if (inspecting) returnToReview();
                else mc.displayGuiScreen(null);
                break;
            case INSPECT:
                inspecting = true;
                lookAt(opening == null ? playerView : opening);
                break;
            case USE_VIEW:
                edit(new PanoramaFrame(targetYaw, targetPitch, fov));
                returnToReview();
                break;
        }
    }

    @Override
    public void onGuiClosed() {
        panel.close();
        if (!exporting) MenuPanorama.preview.read(MenuPanorama.DEFAULT);
    }

    private boolean overImage(int x, int y) {
        return inspecting ? y < height - 44 : panel.contains(x, y);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        dragging = button == 0 && overImage(x, y);
        if (dragging) {
            lastX = Mouse.getEventX();
            lastY = Mouse.getEventY();
        }
        // GuiScreen walks the whole button list. Rebuild it after the press to avoid
        // activating a second button in the newly opened view.
        boolean wasInspecting = inspecting;
        super.mouseClicked(x, y, button);
        if (wasInspecting != inspecting) controls();
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (dragging && button == 0) {
            dragTo(Mouse.getEventX(), Mouse.getEventY());
            dragging = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

    // GUI drag callbacks run at tick rate and round to scaled GUI pixels.
    private void dragTo(int x, int y) {
        if (x == lastX && y == lastY) return;
        float scale = fov / mc.displayHeight;
        if (!inspecting) scale *= (float) height / panel.height();
        targetYaw += (x - lastX) * scale;
        targetPitch = MathHelper.clamp_float(targetPitch + (y - lastY) * scale, -90, 90);
        if (!inspecting) edit(new PanoramaFrame(targetYaw, targetPitch, fov));
        lastX = x;
        lastY = y;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (!overImage(x, y)) return;
        fov = MathHelper.clamp_float(fov - Integer.signum(wheel) * 5, 20, 120);
        if (!inspecting) edit(new PanoramaFrame(targetYaw, targetPitch, fov));
    }

    private void vanillaTilt() {
        // Vanilla blur tilts over time and crops a square 120 degree projection.
        pitch = targetPitch = MathHelper.sin(ticks / 400f) * 25 + 20;
        double scale = 240.0 / 256.0 * height / Math.max(width, height);
        fov = (float) Math.toDegrees(2 * Math.atan(Math.sqrt(3) * scale));
    }

    private void updateCamera() {
        long now = System.nanoTime();
        double seconds = (now - lastFrame) * 1.0e-9;
        lastFrame = now;
        if (dragging) dragTo(Mouse.getX(), Mouse.getY());
        float follow = (float) (1 - Math.exp(-seconds * 32));
        yaw += (targetYaw - yaw) * follow;
        pitch += (targetPitch - pitch) * follow;
        if (playback && !dragging && !inspecting) {
            float spin = (float) (seconds * PanoramaConfig.rotationSpeed * layout.speed);
            yaw -= spin;
            targetYaw -= spin;
            if (opening == null && !PanoramaConfig.customCamera()) {
                ticks += seconds * 20 * layout.speed;
                vanillaTilt();
            }
        }
        // Keep the drag continuous across north.
        if (Math.abs(yaw) >= 360) {
            float turn = Math.copySign(360f, yaw);
            yaw -= turn;
            targetYaw -= turn;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        updateCamera();
        PanoramaRenderer.preview = this;
        try {
            if (inspecting || layout == null) PanoramaRenderer.draw(mc, MenuPanorama::bind);
            else layout.draw(menuUi, partialTicks);
        } finally {
            PanoramaRenderer.preview = null;
        }
        if (inspecting) {
            drawRect(0, height - 44, width, height, 0xA0000000);
            drawCenteredString(fontRendererObj, text("hint", Math.round(fov)), width / 2, height - 39, 0xDDDDDD);
        } else {
            panel.draw(mc, width, height);
            drawCenteredString(fontRendererObj, text("title"), width / 2, 8, 0xFFFFFF);
            String details = text(
                "details",
                name.replace('_', ' ')
                    .replace('.', ':'),
                MenuPanorama.preview.faceSize);
            drawCenteredString(fontRendererObj, details, width / 2, height - 51, 0xBFC5D0);
            String hint = text("hint", Math.round(fov));
            if (dirty && opening == null) hint = text("automatic");
            else if (dragging || !playback) {
                hint = text(
                    "camera",
                    Math.round(MathHelper.wrapAngleTo180_float(yaw)),
                    Math.round(pitch),
                    Math.round(fov));
            }
            drawCenteredString(
                fontRendererObj,
                failed ? text("failed") : hint,
                width / 2,
                height - 39,
                failed ? 0xFF6666 : 0xFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
