package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorGuiMainMenu;

/** Render the menu or destination skybox into FluxLoading's texture without drawing over the world behind the fade. */
public final class LoadingPanorama {

    private static GuiScreen menu;
    private static long lastFrame, lastFrameNanos;
    private static boolean drawing;
    private static Framebuffer scene;
    private static int target;
    private static boolean dimension;
    private static long firstHudFrame;

    private LoadingPanorama() {}

    public static void remember(GuiScreen current) {
        menu = current;
        lastFrame = Minecraft.getSystemTime();
        lastFrameNanos = System.nanoTime();
    }

    // AA Core shifts lastFrame to sample future vanilla frames during world loading.
    // Anchor those samples to the title clock, independent of the hidden screen's timer.
    static long cameraTime() {
        if (drawing && !dimension && !(menu instanceof CustomPanorama))
            return lastFrameNanos + (Minecraft.getSystemTime() - lastFrame) * 1_000_000L;
        return System.nanoTime();
    }

    static Framebuffer scene() {
        return scene;
    }

    public static boolean isDrawing() {
        return drawing;
    }

    public static boolean isActive() {
        return scene != null;
    }

    public static boolean canStart(Minecraft mc) {
        // A CMM reload can replace the last panorama with an image-only menu.
        if (menu instanceof CustomPanorama && menu != PanoramaRenderer.customMenu) return false;
        return PanoramaConfig.fluxLoadingPanorama && menu != null && menu.width > 0 && menu.height > 0 && supported(mc);
    }

    static boolean supported(Minecraft mc) {
        return mc.displayWidth > 0 && mc.displayHeight > 0
            && OpenGlHelper.isFramebufferEnabled()
            && GLContext.getCapabilities().OpenGL30;
    }

    static boolean startDimension(Minecraft mc, int texture) {
        if (!start(mc, texture)) return false;
        dimension = true;
        PanoramaRenderer.restartCamera();
        firstHudFrame = 0;
        return true;
    }

    // Empty dimensions may never report a built chunk. Only count time once the destination is playable.
    public static boolean dimensionWaitExpired() {
        if (!dimension) return false;
        long now = Minecraft.getSystemTime();
        if (firstHudFrame == 0) firstHudFrame = now;
        return now - firstHudFrame >= 5000;
    }

    static boolean drawingDimension() {
        return drawing && dimension;
    }

    public static boolean start(Minecraft mc, int texture) {
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            releaseBuffers();
            scene = new Framebuffer(mc.displayWidth, mc.displayHeight, false);
            // Shader.loadShader clears the output and writes RGB only. FluxLoading samples its alpha too.
            scene.setFramebufferColor(0, 0, 0, 1);
            target = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, target);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE) return true;
            releaseBuffers();
            return false;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
            GL11.glPopAttrib();
        }
    }

    private static boolean fading;

    static boolean fading() {
        return fading;
    }

    public static void draw(boolean fadeOut) {
        fading = fadeOut;
        if (scene == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        int original = main.framebufferObject;
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_VIEWPORT_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_TRANSFORM_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            // Both vanilla and Angelica explicitly rebind the main framebuffer after their blur passes.
            drawing = true;
            main.framebufferObject = scene.framebufferObject;
            scene.bindFramebuffer(true);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();
            ScaledResolution resolution = dimension ? new ScaledResolution(mc, mc.displayWidth, mc.displayHeight)
                : null;
            int width = dimension ? resolution.getScaledWidth() : menu.width;
            int height = dimension ? resolution.getScaledHeight() : menu.height;
            GL11.glOrtho(0, width, height, 0, -1, 1);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glLoadIdentity();
            if (dimension) {
                PanoramaRenderer.updateCamera(width, height);
                PanoramaRenderer.draw(mc, MenuPanorama::bind);
            } else if (menu instanceof CustomPanorama) {
                ((CustomPanorama) menu).panoramaxxing$drawBackground(width, height);
            } else {
                ((AccessorGuiMainMenu) menu).panoramaxxing$renderSkybox(0, 0, 0);
            }
            if (PanoramaGradient.enabled()) {
                // Gui replaces destination alpha with the gradient's opacity. Only FluxLoading should fade the scene.
                GL11.glColorMask(true, true, true, false);
                PanoramaGradient.draw(width, height);
                GL11.glColorMask(true, true, true, true);
            }
            // The FluxLoading shader expects image rows in top-to-bottom order.
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target);
            int w = scene.framebufferWidth;
            int h = scene.framebufferHeight;
            GL30.glBlitFramebuffer(0, 0, w, h, 0, h, w, 0, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        } finally {
            main.framebufferObject = original;
            drawing = false;
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    public static void close() {
        releaseBuffers();
        if (dimension) {
            dimension = false;
            MenuPanorama.dimension.read(MenuPanorama.DEFAULT);
            PanoramaRenderer.restartCamera();
        }
        menu = null;
    }

    private static void releaseBuffers() {
        if (scene == null) return;
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL30.glDeleteFramebuffers(target);
        scene.deleteFramebuffer();
        scene = null;
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
    }
}
