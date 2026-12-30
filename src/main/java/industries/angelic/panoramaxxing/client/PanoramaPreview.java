package industries.angelic.panoramaxxing.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import cpw.mods.fml.client.config.GuiSlider;
import cpw.mods.fml.client.config.GuiUtils;

final class PanoramaPreview extends GuiScreen {

    private enum Tool {
        CAMERA,
        MOTION,
        EFFECTS
    }

    private Tool tool = Tool.CAMERA;
    final IdleCamera idle = new IdleCamera();
    private IdleCamera.Options lastIdle;
    private final EffectsPanel effects = new EffectsPanel();
    private boolean showEffects;
    private static final String PREFIX = "panoramaxxing.preview.";
    private static final int APPLY = 0, MENU = 1, PLAY = 2, DEFAULTS = 3, BACK = 4, INSPECT = 5, USE_VIEW = 6,
        EXPORT = 7, SHOW_EFFECTS = 8, SAVE = 9, UNDO = 10, REDO = 11, SPEED = 13, YAW = 14, PITCH = 15, FOV = 16,
        INSPECT_MENU = 17, VISIBILITY = 18, TOOL = 20, MOTION_MODE = 23, RESET_SPEED = 24, RESET_SWAY = 25, SWAY = 26;
    private long fadeUntil;
    private final GuiScreen parent;
    private final String name;
    private final PanoramaFrame playerView;
    private final ReviewPanel panel = new ReviewPanel();
    private MenuLayout layout;
    final PlaybackButton playButton = new PlaybackButton(PLAY);
    private GuiButton resetSpeed, save, undo, redo, apply;
    private final PanoramaHistory history;
    private long savedUntil;
    private boolean menuUi = true;
    private PanoramaFrame inspectionView;
    private boolean inspecting;
    private boolean inspectMenu, hideControls;
    private boolean backgroundOnly;
    boolean destination;
    private boolean keepPreview;
    PanoramaSettings settings;
    private boolean rebuild;
    private boolean failed;
    private boolean dragging;
    private int lastX;
    private int lastY;
    private long lastFrame;
    private float targetYaw;
    private float targetPitch;
    private float ticks;
    float yaw;
    float pitch;
    float fov;

    PanoramaPreview(String name, EntityLivingBase camera, GuiScreen parent) {
        this.parent = parent;
        this.name = name;
        playerView = camera == null ? new PanoramaFrame(0, PanoramaConfig.pitch, PanoramaConfig.verticalFov)
            : new PanoramaFrame(-camera.rotationYaw, camera.rotationPitch, PanoramaConfig.verticalFov);
        settings = MenuPanorama.preview.settings.copy();
        history = new PanoramaHistory(settings);
    }

    static String text(String key, Object... args) {
        return I18n.format(PREFIX + key, args);
    }

    private void lookAt(PanoramaFrame frame) {
        yaw = targetYaw = frame.yaw;
        pitch = targetPitch = frame.pitch;
        fov = frame.fov;
    }

    private PanoramaFrame startView() {
        if (inspecting) return inspectionView;
        if (settings.frame != null) return settings.frame;
        if (layout == null) return playerView;
        float startYaw = -layout.position * 0.1f;
        if (vanillaCamera()) {
            return new PanoramaFrame(startYaw, tilt(layout.position), PanoramaRenderer.vanillaFov(width, height));
        }
        return new PanoramaFrame(startYaw, PanoramaConfig.pitch, PanoramaConfig.verticalFov);
    }

    private void rewind() {
        idle.reset();
        ticks = layout == null ? 0 : layout.position;
        lookAt(startView());
    }

    @Override
    public void initGui() {
        keepPreview = false;
        initCamera();
        controls();
    }

    private void initCamera() {
        layout = destination ? MenuLayout.vanilla() : MenuLayout.current();
        if (backgroundOnly && layout == null) layout = MenuLayout.vanilla();
        if (layout != null && !destination) layout.resize(mc, width, height);
        if (lastFrame == 0) {
            rewind();
            playButton.playing = canPlay();
        }
        if (!canPlay()) playButton.playing = false;
        lastFrame = System.nanoTime();
    }

    static PanoramaPreview background(Minecraft client, int width, int height) {
        return background(client, width, height, false);
    }

    static PanoramaPreview background(Minecraft client, int width, int height, boolean destination) {
        PanoramaPreview view = new PanoramaPreview("", null, null);
        view.destination = destination;
        view.mc = client;
        view.backgroundOnly = true;
        view.resizeBackground(width, height);
        return view;
    }

    void resizeBackground(int width, int height) {
        this.width = width;
        this.height = height;
        initCamera();
    }

    void playBackground(boolean play) {
        if (play && settings.idle == null && settings.speed() == 0) settings.speed = 2.0;
        if (!play && playButton.playing) {
            // Fold the current idle offset into the paused view without rewinding.
            yaw -= idle.yaw;
            targetYaw -= idle.yaw;
            pitch += idle.pitch;
            targetPitch += idle.pitch;
            idle.reset();
        }
        playButton.playing = play;
    }

    void panBackground(int dx, int dy) {
        if (dx == 0 && dy == 0) return;
        playBackground(false);
        float scale = fov / height;
        targetYaw += dx * scale;
        targetPitch = MathHelper.clamp_float(targetPitch - dy * scale, -90, 90);
        // Only this preview copy changes. Import always uses the source's opening view.
        settings.frame = new PanoramaFrame(targetYaw, targetPitch, fov);
    }

    void drawBackgroundPreview(boolean menu, int x, int y, float partialTicks) {
        updateCamera();
        PanoramaRenderer.preview = this;
        try {
            if (menu) drawMenu(x, y, partialTicks);
            else {
                PanoramaRenderer.draw(mc, MenuPanorama::bind);
                if (PanoramaRenderer.gradient()) PanoramaGradient.draw(width, height);
            }
        } finally {
            PanoramaRenderer.preview = null;
        }
    }

    private void drawMenu(int x, int y, float partialTicks) {
        MenuLayout menu = layout;
        if (menu == null) {
            menu = MenuLayout.vanilla();
            menu.resize(mc, width, height);
        }
        menu.screen.drawScreen(x, y, partialTicks);
    }

    private boolean canPlay() {
        return layout != null && layout.speed != 0 && (settings.idle != null || settings.speed() != 0);
    }

    private boolean vanillaCamera() {
        return !inspecting && settings.idle == null
            && settings.frame == null
            && !PanoramaConfig.customCamera(settings.speed());
    }

    boolean effectsVisible() {
        return Minecraft.getSystemTime() >= fadeUntil;
    }

    private String menuLabel() {
        return text(layout != null && menuUi ? "menuOn" : "menuOff");
    }

    String playbackHint() {
        return text(playButton.playing ? "stop" : "play");
    }

    void togglePlayback() {
        if (!canPlay()) return;
        playButton.playing = !playButton.playing;
        if (!playButton.playing) rewind();
    }

    private boolean editingEffects() {
        return !inspecting && tool == Tool.EFFECTS;
    }

    private void controls() {
        panel.resize(mc, width, height, !inspecting && tool != Tool.CAMERA ? EffectsPanel.width(width) : 0);
        dragging = rebuild = false;
        buttonList.clear();
        int y = height - 26;
        playButton.enabled = canPlay();
        playButton.yPosition = y;
        buttonList.add(playButton);
        if (inspecting) {
            // Leave room for Forge's version lines and the title screen copyright.
            if (inspectMenu) {
                playButton.yPosition = height - 76;
                y = height - 34;
            }
            PreviewVisibilityButton visibility = new PreviewVisibilityButton(VISIBILITY, width, height);
            visibility.xPosition = width - 26;
            visibility.yPosition = y;
            visibility.hidden = hideControls || inspectMenu;
            buttonList.add(visibility);
            buttonList.add(new IconButton(INSPECT_MENU, width - 48, y, IconButton.Icon.MENU));
            if (visibility.hidden) return;

            int backX = width - 100;
            int start = Math.min(width / 2 - 110, backX - 190);
            buttonList.add(new GuiButton(SHOW_EFFECTS, 6, 6, 86, 20, text(showEffects ? "effectsOn" : "effectsOff")));
            buttonList.add(new GuiButton(DEFAULTS, start, y, 86, 20, text("reset")));
            buttonList.add(new GuiButton(USE_VIEW, start + 90, y, 96, 20, text("useView")));
            buttonList.add(new GuiButton(BACK, backX, y, 50, 20, I18n.format("gui.back")));
            return;
        }
        buttonList.add(new GuiButton(BACK, width - 56, y, 50, 20, I18n.format("gui.back")));

        int extra = Math.min(32, (width - 320) / 6);
        int x = 6;
        for (Tool item : Tool.values()) {
            GuiButton tab = new GuiButton(TOOL + item.ordinal(), x, 4, 54 + extra, 20, text("tool." + item.name()));
            tab.enabled = item != tool;
            buttonList.add(tab);
            x += tab.width + 2;
        }
        int inspectX = width - 62 - extra;
        GuiButton menu = new GuiButton(MENU, inspectX - 72 - extra, 4, 70 + extra, 20, menuLabel());
        menu.enabled = layout != null;
        buttonList.add(menu);
        buttonList.add(new GuiButton(INSPECT, inspectX, 4, 56 + extra, 20, text("inspect")));
        // Keep the editor tools together, independent of the width of the menu actions.
        save = new IconButton(SAVE, 32, y, IconButton.Icon.SAVE);
        undo = new IconButton(UNDO, 54, y, IconButton.Icon.UNDO);
        redo = new IconButton(REDO, 76, y, IconButton.Icon.REDO);
        buttonList.add(save);
        buttonList.add(undo);
        buttonList.add(redo);
        buttonList.add(new GuiButton(DEFAULTS, 98, y, 20, 20, GuiUtils.RESET_CHAR));
        updateTools();

        int exportWidth = Math.min(54 + extra, 46 + (width - 320) / 2);
        int exportX = width - 60 - exportWidth;
        int applyWidth = Math.min(102 + extra, exportX - 126);
        apply = new GuiButton(APPLY, exportX - 4 - applyWidth, y, applyWidth, 20, text("apply"));
        apply.enabled = !PanoramaPack.locked();
        buttonList.add(apply);
        buttonList.add(new GuiButton(EXPORT, exportX, y, exportWidth, 20, text("export")));
        toolControls(28);
    }

    private void updateTools() {
        save.enabled = settings.differsFrom(MenuPanorama.preview.settings);
        undo.enabled = history.canUndo();
        redo.enabled = history.canRedo();
        if (save.enabled) savedUntil = 0;
    }

    private void restore(boolean forward) {
        PanoramaSettings previous = history.step(forward);
        if (previous == null) return;
        boolean resume = playButton.playing || !canPlay();
        settings = previous;
        lastIdle = null;
        failed = false;
        savedUntil = fadeUntil = 0;
        rewind();
        playButton.playing = resume && canPlay();
        rebuild = true;
    }

    private void toolControls(int y) {
        int w = Math.min(160, (width - 20) / 3);
        int x = (width - 3 * w - 8) / 2;
        switch (tool) {
            case CAMERA:
                // Sliders edit the opening camera. Playback never writes the animated angle back.
                PanoramaFrame start = startView();
                slider(YAW, x, y, w, "yaw", -180, 180, MathHelper.wrapAngleTo180_float(start.yaw));
                slider(PITCH, x + w + 4, y, w, "pitch", -90, 90, start.pitch);
                slider(FOV, x + 2 * (w + 4), y, w, "fov", 20, 120, start.fov);
                break;
            case MOTION:
                motionControls(y, EffectsPanel.width(width));
                break;
            case EFFECTS:
                buttonList.addAll(
                    effects.build(
                        fontRendererObj,
                        width,
                        settings,
                        () -> fadeUntil = Minecraft.getSystemTime() + settings.style().fadeOut + 300));
                break;
        }
    }

    private void motionControls(int y, int w) {
        buttonList
            .add(new GuiButton(MOTION_MODE, 6, y, w, 20, text(settings.idle == null ? "vanillaMotion" : "idleMotion")));
        if (settings.idle == null) {
            slider(SPEED, 6, y + 24, w, "speed", -60, 60, settings.speed());
            resetSpeed = new GuiButton(RESET_SPEED, 6, y + 46, w, 20, text("resetSpeed"));
            resetSpeed.enabled = settings.speed != null;
            buttonList.add(resetSpeed);
            return;
        }
        for (IdleCamera.Setting option : IdleCamera.Setting.values()) {
            y += 24;
            GuiSlider slider = new GuiSlider(
                SWAY + option.ordinal(),
                6,
                y,
                w,
                20,
                text("idle." + option.key) + " ",
                option.unit,
                option.min,
                option.max,
                settings.idle.get(option),
                true,
                true,
                control -> {
                    double value = Math.round(control.getValue() * 100) / 100.0;
                    settings.idle.set(option, value);
                    control.displayString = control.dispString + value + option.unit;
                });
            slider.displayString = slider.dispString + settings.idle.get(option) + option.unit;
            buttonList.add(slider);
        }
        buttonList.add(new GuiButton(RESET_SWAY, 6, y + 24, w, 20, text("resetSway")));
    }

    private void slider(int id, int x, int y, int width, String label, int min, int max, double value) {
        GuiSlider slider = new GuiSlider(
            id,
            x,
            y,
            width,
            20,
            text(label) + " ",
            "",
            min,
            max,
            value,
            false,
            true,
            this::adjust);
        if (id == SPEED) slider.displayString = slider.dispString + settings.speed();
        buttonList.add(slider);
    }

    private void adjust(GuiSlider slider) {
        int value = slider.getValueInt();
        switch (slider.id) {
            case SPEED:
                double speed = Math.round(slider.getValue() * 10) / 10.0;
                slider.displayString = slider.dispString + speed;
                if (settings.speed() == speed) break;
                boolean automatic = vanillaCamera();
                settings.speed = speed;
                resetSpeed.enabled = true;
                playButton.playing = canPlay();
                if (!playButton.playing || automatic != vanillaCamera()) rewind();
                playButton.enabled = playButton.playing;
                break;
            default:
                PanoramaFrame start = startView();
                edit(
                    new PanoramaFrame(
                        slider.id == YAW ? value : start.yaw,
                        slider.id == PITCH ? value : start.pitch,
                        slider.id == FOV ? value : start.fov));
                rewind();
                break;
        }
    }

    private void resetRotation(boolean resetAll) {
        // Keep an explicit pause, but resume if zero speed had disabled playback.
        boolean resume = playButton.playing || !canPlay();
        if (resetAll) {
            settings = new PanoramaSettings();
            lastIdle = null;
            rewind();
        } else {
            if (settings.speed == null) return;
            boolean automatic = vanillaCamera();
            settings.speed = null;
            // Changing the rate should not restart the pan. Only the vanilla projection may change.
            if (automatic != vanillaCamera()) {
                PanoramaFrame view = startView();
                pitch = targetPitch = view.pitch;
                fov = view.fov;
                ticks = layout.position;
            }
        }
        failed = false;
        playButton.playing = resume && canPlay();
    }

    private void resetControl(int id) {
        if (id >= SWAY && id < SWAY + IdleCamera.Setting.values().length) {
            IdleCamera.Setting option = IdleCamera.Setting.values()[id - SWAY];
            settings.idle.set(option, option.initial);
            controls();
            return;
        }
        switch (id) {
            case SPEED:
                resetRotation(false);
                break;
            case YAW:
            case PITCH:
            case FOV:
                edit(null);
                rewind();
                break;
            default:
                return;
        }
        controls();
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (inspecting && (key == Keyboard.KEY_F1 || (key == Keyboard.KEY_ESCAPE && (hideControls || inspectMenu)))) {
            toggleControls();
            controls();
            return;
        }
        if (!inspecting && isCtrlKeyDown() && (key == Keyboard.KEY_Z || key == Keyboard.KEY_Y)) {
            if (!Mouse.isButtonDown(0)) {
                history.record(settings);
                restore(key == Keyboard.KEY_Y || isShiftKeyDown());
                if (rebuild) controls();
            }
            return;
        }
        if (editingEffects() && effects.key(character, key)) {
            history.record(settings);
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            if (editingEffects() && effects.back()) {
                controls();
                return;
            }
            if (inspecting) {
                returnToReview();
                controls();
            } else mc.displayGuiScreen(parent);
        } else super.keyTyped(character, key);
    }

    private void toggleControls() {
        hideControls = !(hideControls || inspectMenu);
        inspectMenu = false;
    }

    private void returnToReview() {
        inspecting = false;
        rewind();
    }

    private void edit(PanoramaFrame frame) {
        settings.frame = frame;
        failed = false;
        playButton.playing = false;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id >= TOOL && button.id < TOOL + Tool.values().length) {
            tool = Tool.values()[button.id - TOOL];
            rebuild = true;
            return;
        }
        if (editingEffects() && effects.click(button, false)) {
            rebuild = true;
            return;
        }
        switch (button.id) {
            case UNDO:
            case REDO:
                restore(button.id == REDO);
                break;
            case RESET_SWAY:
                settings.idle = new IdleCamera.Options();
                idle.reset();
                rebuild = true;
                break;
            case RESET_SPEED:
                resetRotation(false);
                rebuild = true;
                break;
            case MOTION_MODE:
                if (settings.idle == null) settings.idle = lastIdle == null ? new IdleCamera.Options() : lastIdle;
                else {
                    lastIdle = settings.idle;
                    settings.idle = null;
                }
                playButton.playing = canPlay();
                rewind();
                rebuild = true;
                break;
            case SHOW_EFFECTS:
                showEffects = !showEffects;
                rebuild = true;
                break;
            case EXPORT:
                keepPreview = true;
                mc.displayGuiScreen(new PanoramaExport(this, name));
                break;
            case SAVE:
            case APPLY:
                if (button.id == APPLY && PanoramaPack.locked()) return;
                failed = settings.differsFrom(MenuPanorama.preview.settings)
                    && !MenuPanorama.preview.saveSettings(settings);
                if (failed) return;
                if (parent instanceof PanoramaGallery) ((PanoramaGallery) parent).invalidate(name);
                if (button.id == SAVE) {
                    savedUntil = Minecraft.getSystemTime() + 1400;
                    return;
                }
                MenuPanorama.applyPreview();
                mc.displayGuiScreen(null);
                if (mc.theWorld != null) PanoramaCapture.applied();
                break;
            case INSPECT_MENU:
                inspectMenu = !inspectMenu;
                rebuild = true;
                break;
            case VISIBILITY:
                toggleControls();
                rebuild = true;
                break;
            case MENU:
                menuUi = !menuUi;
                button.displayString = menuLabel();
                break;
            case PLAY:
                togglePlayback();
                break;
            case DEFAULTS:
                if (inspecting) {
                    inspectionView = playerView;
                    rewind();
                } else {
                    resetRotation(true);
                    rebuild = true;
                }
                break;
            case BACK:
                if (inspecting) returnToReview();
                else mc.displayGuiScreen(parent);
                break;
            case INSPECT:
                inspecting = true;
                inspectMenu = hideControls = false;
                showEffects = tool == Tool.EFFECTS;
                inspectionView = settings.frame == null ? playerView : settings.frame;
                rewind();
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
        if (!keepPreview) MenuPanorama.preview.read(MenuPanorama.DEFAULT);
    }

    @Override
    public void updateScreen() {
        if (editingEffects()) effects.tick();
    }

    boolean pickColor(int argb, boolean start, IntConsumer apply) {
        keepPreview = true;
        LegacyStyle sample = LegacyStyle.read(
            settings.style()
                .json());
        // Rainbow normally replaces both RGB values. Show the chosen endpoints while picking.
        sample.rainbow = false;
        if (PickerCompat.show(this, argb, apply, value -> {
            if (start) sample.start = value;
            else sample.end = value;
            drawPickerBackground(sample);
        })) return true;
        keepPreview = false;
        return false;
    }

    private void drawPickerBackground(LegacyStyle sample) {
        updateCamera();
        LegacyStyle draft = settings.legacy;
        PanoramaRenderer.preview = this;
        try {
            settings.legacy = sample;
            PanoramaRenderer.draw(mc, MenuPanorama::bind);
        } finally {
            settings.legacy = draft;
            PanoramaRenderer.preview = null;
        }
    }

    private boolean overImage(int x, int y) {
        if (!inspecting) return panel.contains(x, y);
        return (hideControls || inspectMenu || y < height - 44) && controlAt(x, y) == null;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (!inspecting) history.record(settings);
        if (editingEffects() && effects.focus(this, x, y, button)) {
            controls();
            return;
        }
        if (mc.currentScreen != this) return;
        dragging = button == 0 && overImage(x, y);
        if (dragging) {
            lastX = Mouse.getEventX();
            lastY = Mouse.getEventY();
        }
        // GuiScreen walks the whole button list. Rebuild it after the press to avoid
        // activating a second button in the newly opened view.
        boolean wasInspecting = inspecting;
        if (!inspecting && button == 1) {
            GuiButton control = controlAt(x, y);
            if (editingEffects() && effects.click(control, true)) controls();
            else if (control != null) resetControl(control.id);
            return;
        }
        super.mouseClicked(x, y, button);
        if (wasInspecting != inspecting || rebuild) controls();
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (dragging && button == 0) {
            dragTo(Mouse.getEventX(), Mouse.getEventY());
            dragging = false;
        }
        super.mouseMovedOrUp(x, y, button);
        if (!inspecting && button >= 0) history.record(settings);
    }

    // GUI drag callbacks run at tick rate and round to scaled GUI pixels.
    private void dragTo(int x, int y) {
        if (x == lastX && y == lastY) return;
        float scale = fov / mc.displayHeight;
        if (!inspecting) scale *= (float) height / panel.height();
        targetYaw += (x - lastX) * scale;
        targetPitch = MathHelper.clamp_float(targetPitch + (y - lastY) * scale, -90, 90);
        useCameraInput();
        lastX = x;
        lastY = y;
    }

    private void useCameraInput() {
        PanoramaFrame camera = new PanoramaFrame(targetYaw, targetPitch, fov);
        if (inspecting) {
            inspectionView = camera;
            playButton.playing = false;
        } else {
            edit(camera);
            // The preview stays interactive while the camera sliders are open.
            if (tool == Tool.CAMERA) {
                for (Object item : buttonList) {
                    if (!(item instanceof GuiSlider slider)) continue;
                    slider.setValue(
                        slider.id == YAW ? MathHelper.wrapAngleTo180_float(camera.yaw)
                            : slider.id == PITCH ? camera.pitch : camera.fov);
                    slider.displayString = slider.dispString + slider.getValueInt();
                }
            }
        }
    }

    private GuiButton controlAt(int x, int y) {
        for (Object item : buttonList) {
            GuiButton b = (GuiButton) item;
            if (x >= b.xPosition && x < b.xPosition + b.width && y >= b.yPosition && y < b.yPosition + b.height)
                return b;
        }
        return null;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        if (!inspecting && !Mouse.isButtonDown(0)) history.record(settings);
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (!inspecting) {
            GuiButton control = controlAt(x, y);
            if (control instanceof GuiSlider slider) {
                double step = slider.id == SPEED ? 0.1 : slider.id >= SWAY ? 0.01 : 1;
                slider.setValue(slider.getValue() + Integer.signum(wheel) * step);
                slider.updateSlider();
                return;
            }
        }
        if (!overImage(x, y)) return;
        fov = MathHelper.clamp_float(fov - Integer.signum(wheel) * 5, 20, 120);
        useCameraInput();
    }

    private static float tilt(float ticks) {
        return MathHelper.sin(ticks / 400f) * 25 + 20;
    }

    private void vanillaTilt() {
        // Vanilla blur tilts over time and crops a square 120 degree projection.
        pitch = targetPitch = tilt(ticks);
        fov = PanoramaRenderer.vanillaFov(width, height);
    }

    void updateCamera() {
        long now = System.nanoTime();
        double seconds = (now - lastFrame) * 1.0e-9;
        lastFrame = now;
        if (dragging) dragTo(Mouse.getX(), Mouse.getY());
        float follow = (float) (1 - Math.exp(-seconds * 32));
        yaw += (targetYaw - yaw) * follow;
        pitch += (targetPitch - pitch) * follow;
        idle.update(playButton.playing ? settings.idle : null, now);
        if (playButton.playing && !dragging && settings.idle == null) {
            int rate = backgroundOnly && (layout == null || layout.speed == 0) ? 1 : layout.speed;
            float spin = (float) (seconds * settings.speed() * rate);
            yaw -= spin;
            targetYaw -= spin;
            if (vanillaCamera()) {
                ticks += seconds * 20 * rate;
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
            if (inspecting && inspectMenu) {
                boolean hover = !dragging && controlAt(mouseX, mouseY) == null;
                drawMenu(hover ? mouseX : -1, hover ? mouseY : -1, partialTicks);
            } else if (inspecting && !showEffects)
                PanoramaRenderer.draw(mc, MenuPanorama::bind, PanoramaBlur.OFF, PanoramaColour.OFF);
            else if (layout == null) {
                PanoramaRenderer.draw(mc, MenuPanorama::bind);
                if (PanoramaRenderer.gradient()) PanoramaGradient.draw(width, height);
            } else layout.draw(!inspecting && menuUi, partialTicks);
        } finally {
            PanoramaRenderer.preview = null;
        }
        if (inspecting) {
            if (!hideControls && !inspectMenu) {
                drawRect(0, height - 44, width, height, 0xA0000000);
                drawCenteredString(fontRendererObj, text("hint", Math.round(fov)), width / 2, height - 39, 0xFFFFFF);
            }
        } else {
            apply.enabled = !PanoramaPack.locked();
            panel.draw(mc, width, height);
            // A continuous drag is a single change. Also catch edits returned by the colour picker.
            if (!Mouse.isButtonDown(0) && !dragging) history.record(settings);
            updateTools();
            if (failed) drawCenteredString(fontRendererObj, text("failed"), width / 2, height - 43, 0xFF5555);
        }
        if (editingEffects()) effects.draw();
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (playButton.contains(mouseX, mouseY)) {
            drawCreativeTabHoveringText(playbackHint(), 0, playButton.yPosition - 6);
        } else if (inspecting && !dragging) {
            GuiButton button = controlAt(mouseX, mouseY);
            if (button != null && button.id == INSPECT_MENU) drawCreativeTabHoveringText(
                I18n.format(inspectMenu ? "panoramaxxing.import.hideMenu" : "panoramaxxing.import.showMenu"),
                mouseX,
                mouseY);
        } else if (!inspecting && !dragging) {
            GuiButton button = controlAt(mouseX, mouseY);
            String hint = editingEffects() ? effects.hint(button, mouseX, mouseY) : null;
            if (hint != null) drawCreativeTabHoveringText(hint, mouseX, mouseY);
            else if (button == apply && !apply.enabled) {
                String locked = I18n.format("panoramaxxing.gallery.locked");
                drawHoveringText(
                    PanoramaGallery.nameTooltip(fontRendererObj, locked, mouseX, width),
                    mouseX,
                    mouseY,
                    fontRendererObj);
            } else if (button == undo) drawCreativeTabHoveringText(text("undo"), mouseX, mouseY);
            else if (button == redo) drawCreativeTabHoveringText(text("redo"), mouseX, mouseY);
            else if (button != null && button.id == DEFAULTS)
                drawCreativeTabHoveringText(text("defaults"), mouseX, mouseY);
            else if (button == save) drawCreativeTabHoveringText(
                text(Minecraft.getSystemTime() < savedUntil ? "saved" : "save"),
                mouseX,
                mouseY);
            else if (button != null && button.id == EXPORT) {
                List<String> lines = new ArrayList<>(
                    PanoramaGallery.nameTooltip(
                        fontRendererObj,
                        MenuPanorama.preview.scene == null ? PanoramaFiles.displayName(name)
                            : MenuPanorama.preview.scene.id,
                        mouseX,
                        width));
                lines.add(text("details", MenuPanorama.preview.faceSize));
                drawHoveringText(lines, mouseX, mouseY, fontRendererObj);
            }
        }
    }
}
