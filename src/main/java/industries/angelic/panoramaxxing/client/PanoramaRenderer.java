package industries.angelic.panoramaxxing.client;

import java.util.function.IntConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

public final class PanoramaRenderer {

    public static CustomPanorama customMenu;
    static PanoramaPreview preview;
    private static PanoramaFrame frame;
    private static boolean restart;
    private static double viewYaw;
    private static final double NEAR = 0.05;
    private static long lastDraw = Minecraft.getSystemTime();
    private static double yaw;
    private static float blurProjection;
    private static boolean customCamera;

    private PanoramaRenderer() {}

    private static PanoramaPack pack() {
        if (preview != null || MenuPanorama.active()
            || (customMenu != null && !customMenu.panoramaxxing$usesPackFaces())) {
            return PanoramaPack.EMPTY;
        }
        return PanoramaPack.loaded;
    }

    public static boolean sharp() {
        Boolean value = pack().sharp;
        return value == null ? PanoramaConfig.sharpPanorama : value;
    }

    public static boolean gradient() {
        Boolean value = pack().gradient;
        return value == null ? PanoramaConfig.titleGradient : value;
    }

    static void leaveWorld() {
        // Restart once on returning to the title, never when opening a submenu.
        restart = true;
    }

    public static boolean drawSharpPreview(Minecraft mc) {
        if (preview == null || !PanoramaConfig.sharpPanorama) return false;
        draw(mc, MenuPanorama::bind);
        return true;
    }

    public static void updateCamera(int width, int height, float vanillaTicks) {
        updateCamera(width, height, vanillaTicks, 1, true);
    }

    public static void updateCamera(int width, int height, float vanillaTicks, int speed, boolean animate) {
        MenuPanorama.prepare();
        // Advance once per skybox, not once per sample of the blur pass.
        long now = Minecraft.getSystemTime();
        PanoramaPack overrides = pack();
        PanoramaFrame next = overrides.frame == null ? MenuPanorama.selectedFrame() : overrides.frame;
        double rotation = overrides.speed == null ? PanoramaConfig.rotationSpeed : overrides.speed;
        if (restart || next != frame) {
            restart = false;
            frame = next;
            yaw = frame == null ? 0 : frame.yaw;
            lastDraw = now;
        }
        customCamera = frame != null || PanoramaConfig.customCamera(sharp(), rotation);
        if (animate) {
            yaw = customCamera ? (yaw - (now - lastDraw) * rotation * speed / 1000.0) % 360.0 : -vanillaTicks * 0.1;
        }
        viewYaw = yaw;
        if (!animate) viewYaw = frame == null ? -vanillaTicks * 0.1 : frame.yaw;
        lastDraw = now;
        if (customCamera && !sharp()) {
            blurProjection = projection(width, height, verticalFov());
        }
    }

    private static float verticalFov() {
        if (preview != null) return preview.fov;
        return frame == null ? PanoramaConfig.verticalFov : frame.fov;
    }

    private static float projection(int width, int height, float fov) {
        // Vanilla and Angelica crop a 240-pixel square out of the 256-pixel blur texture.
        double scale = 240.0 / 256.0 * height / Math.max(width, height);
        return (float) (2.0 * Math.atan(Math.tan(Math.toRadians(fov * 0.5)) / scale));
    }

    public static float blurredPitch(float original) {
        if (preview != null) return preview.pitch;
        if (frame != null) return frame.pitch;
        return customCamera ? PanoramaConfig.pitch : original;
    }

    public static float blurredYaw(float original) {
        if (preview != null) return preview.yaw;
        return customCamera ? (float) viewYaw : original;
    }

    public static float blurredProjection(float originalRadians) {
        if (preview != null) return projection(preview.width, preview.height, preview.fov);
        return customCamera ? blurProjection : originalRadians;
    }

    public static void draw(Minecraft mc, ResourceLocation[] faces) {
        draw(
            mc,
            face -> mc.getTextureManager()
                .bindTexture(faces[face]));
    }

    public static void draw(Minecraft mc, IntConsumer bindFace) {
        double halfHeight = NEAR * Math.tan(Math.toRadians(verticalFov() * 0.5));
        double halfWidth = halfHeight * mc.displayWidth / mc.displayHeight;

        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_TRANSFORM_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glFrustum(-halfWidth, halfWidth, -halfHeight, halfHeight, NEAR, 4.0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glLoadIdentity();
            // Panorama 0 faces +Z, with the top of the image at -Y.
            GL11.glRotatef(180f, 1f, 0f, 0f);
            GL11.glRotatef(blurredPitch(PanoramaConfig.pitch), 1f, 0f, 0f);
            GL11.glRotatef(preview == null ? (float) viewYaw : preview.yaw, 0f, 1f, 0f);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            for (int face = 0; face < 6; face++) {
                bindFace.accept(face);
                drawFace(face);
            }
            if (MenuPanorama.bindVignette() || pack().bindMask()) {
                // Apply the pack's edge shading once, in screen space, after drawing the whole cube.
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_ZERO, GL11.GL_SRC_COLOR);
                drawFace(0);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopAttrib();
        }
    }

    private static void drawFace(int face) {
        GL11.glPushMatrix();
        try {
            if (face < 4) {
                GL11.glRotatef(face * 90f, 0f, 1f, 0f);
            } else {
                GL11.glRotatef(face == 4 ? 90f : -90f, 1f, 0f, 0f);
            }
            Tessellator mesh = Tessellator.instance;
            mesh.startDrawingQuads();
            mesh.addVertexWithUV(-1, -1, 1, 0, 0);
            mesh.addVertexWithUV(1, -1, 1, 1, 0);
            mesh.addVertexWithUV(1, 1, 1, 1, 1);
            mesh.addVertexWithUV(-1, 1, 1, 0, 1);
            mesh.draw();
        } finally {
            GL11.glPopMatrix();
        }
    }
}
