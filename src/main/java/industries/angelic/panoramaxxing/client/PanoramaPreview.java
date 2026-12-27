package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import industries.angelic.panoramaxxing.Panoramaxxing;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorGuiMainMenu;

final class PanoramaPreview extends GuiScreen {

    private static final String PREFIX = "panoramaxxing.preview.";
    private static final ResourceLocation BLUR = new ResourceLocation(Panoramaxxing.MODID, "preview/blur");
    private final String name;
    private final float startYaw;
    private final float startPitch;
    private GuiMainMenu skybox;
    private boolean playback;
    private boolean dragging;
    private int lastX;
    private int lastY;
    private long lastFrame;
    private float targetYaw;
    private float targetPitch;
    private float vanillaTicks;
    private boolean manual;
    float yaw;
    float pitch;
    float fov;

    PanoramaPreview(String name, EntityLivingBase camera) {
        this.name = name;
        startYaw = -camera.rotationYaw;
        startPitch = camera.rotationPitch;
        reset();
    }

    private void reset() {
        manual = false;
        vanillaTicks = 0;
        yaw = targetYaw = startYaw % 360;
        pitch = targetPitch = playback ? PanoramaConfig.pitch : startPitch;
        fov = PanoramaConfig.verticalFov;
        lastFrame = System.nanoTime();
    }

    @Override
    public void initGui() {
        dragging = false;
        int w = Math.min(100, (width - 46) / 4);
        int x = width / 2 - 2 * w - 18;
        buttonList.add(new GuiButton(0, x, height - 26, w, 20, I18n.format("gui.back")));
        buttonList.add(new GuiButton(1, x + w + 4, height - 26, w, 20, I18n.format(PREFIX + "reset")));
        buttonList.add(new GuiButton(2, x + 2 * w + 8, height - 26, w, 20, modeLabel()));
        buttonList.add(new GuiButton(3, x + 3 * w + 12, height - 26, w + 24, 20, I18n.format(PREFIX + "apply")));
    }

    private String modeLabel() {
        return I18n.format(PREFIX + (playback ? "menu" : "sharp"));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case 0:
                mc.displayGuiScreen(null);
                break;
            case 1:
                reset();
                break;
            case 2:
                playback = !playback;
                button.displayString = modeLabel();
                reset();
                break;
            case 3:
                MenuPanorama.applyPreview();
                mc.displayGuiScreen(null);
                PanoramaCapture.applied();
                break;
        }
    }

    @Override
    public void onGuiClosed() {
        MenuPanorama.preview.read(MenuPanorama.DEFAULT);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        dragging = button == 0 && y >= 20 && y < height - 44;
        if (dragging) {
            lastX = Mouse.getEventX();
            lastY = Mouse.getEventY();
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (dragging && button == 0) {
            dragTo(Mouse.getEventX(), Mouse.getEventY());
            dragging = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

    // GUI drag callbacks run at tick rate and round to scaled GUI pixels. Sample the
    // actual pointer each frame, with event coordinates for the two ends of the drag.
    private void dragTo(int x, int y) {
        if (x == lastX && y == lastY) return;
        manual = true;
        float scale = fov / mc.displayHeight;
        targetYaw += (x - lastX) * scale;
        targetPitch = MathHelper.clamp_float(targetPitch + (y - lastY) * scale, -90, 90);
        lastX = x;
        lastY = y;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            manual = true;
            fov = MathHelper.clamp_float(fov - Integer.signum(wheel) * 5, 20, 120);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        double seconds = (now - lastFrame) * 1.0e-9;
        lastFrame = now;
        if (dragging) dragTo(Mouse.getX(), Mouse.getY());
        // Smooth only the drag. Keep automatic rotation at the configured speed.
        float follow = (float) (1 - Math.exp(-seconds * 32));
        yaw += (targetYaw - yaw) * follow;
        pitch += (targetPitch - pitch) * follow;
        if (playback && !dragging) {
            float spin = (float) (seconds * PanoramaConfig.rotationSpeed);
            yaw -= spin;
            targetYaw -= spin;
            if (!manual && !PanoramaConfig.customCamera()) {
                // Default vanilla blur tilts over time and crops a square 120 degree projection.
                vanillaTicks += seconds * 20;
                pitch = targetPitch = MathHelper.sin(vanillaTicks / 400f) * 25 + 20;
                double scale = 240.0 / 256.0 * height / Math.max(width, height);
                fov = (float) Math.toDegrees(2 * Math.atan(Math.sqrt(3) * scale));
            }
        }
        // Wrap both angles together so a drag across north never reverses direction.
        if (Math.abs(yaw) >= 360) {
            float turn = Math.copySign(360f, yaw);
            yaw -= turn;
            targetYaw -= turn;
        }

        PanoramaRenderer.preview = this;
        try {
            if (playback && !PanoramaConfig.sharpPanorama) drawBlurred();
            else PanoramaRenderer.draw(mc, MenuPanorama::bind);
        } finally {
            PanoramaRenderer.preview = null;
        }
        if (playback && PanoramaGradient.enabled()) PanoramaGradient.draw(width, height);

        drawRect(0, 0, width, 20, 0xA0000000);
        drawRect(0, height - 44, width, height, 0xA0000000);
        drawCenteredString(fontRendererObj, name, width / 2, 6, 0xFFFFFF);
        drawCenteredString(
            fontRendererObj,
            I18n.format(PREFIX + "hint", Math.round(fov)),
            width / 2,
            height - 39,
            0xDDDDDD);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawBlurred() {
        // Use the installed skybox renderer (vanilla or Angelica) without initializing a title screen.
        if (skybox == null) {
            skybox = new GuiMainMenu();
            skybox.mc = mc;
            if (mc.getTextureManager()
                .getTexture(BLUR) == null) {
                mc.getTextureManager()
                    .loadTexture(BLUR, new DynamicTexture(256, 256));
            }
            ((AccessorGuiMainMenu) skybox).panoramaxxing$setBlurTexture(BLUR);
        }
        skybox.width = width;
        skybox.height = height;
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        try {
            ((AccessorGuiMainMenu) skybox).panoramaxxing$renderSkybox(0, 0, 0);
        } finally {
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
    }
}
