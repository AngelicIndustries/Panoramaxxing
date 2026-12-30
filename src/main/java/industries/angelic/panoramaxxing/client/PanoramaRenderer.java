package industries.angelic.panoramaxxing.client;

import java.util.function.IntConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

public final class PanoramaRenderer {

    public static CustomPanorama customMenu;
    static PanoramaPreview preview;
    private static PanoramaFrame frame;
    private static boolean restart;
    private static final IdleCamera idle = new IdleCamera();
    private static IdleCamera.Options motion;
    private static double viewYaw;
    private static final double NEAR = 0.05;
    private static long lastDraw;
    private static double yaw, vanillaTicks;
    private static float blurProjection;
    private static float vanillaPitch, vanillaFov;
    private static boolean customCamera;

    private PanoramaRenderer() {}

    static PanoramaPack pack() {
        if (preview != null || MenuPanorama.active()) return PanoramaPack.EMPTY;
        if (customMenu != null && !PanoramaPack.locked())
            return PanoramaPack.forMenu(customMenu.panoramaxxing$images());
        return PanoramaPack.loaded;
    }

    public static boolean overridesMenuFaces() {
        return MenuPanorama.active() || PanoramaPack.locked() || pack().titleFaces != null;
    }

    private static PanoramaSettings settings() {
        if (preview != null) return preview.settings;
        return MenuPanorama.active() ? MenuPanorama.displayedSettings() : pack().settings;
    }

    static PanoramaBlur blur() {
        return settings().blur();
    }

    public static boolean nativeBlur() {
        return !settings().useLegacyGradient() && blur().nativeBlur()
            && !settings().colour()
                .active();
    }

    static boolean allowsGradient() {
        return LoadingPanorama.drawingDimension() || (preview != null && preview.destination)
            || customMenu == null
            || customMenu.panoramaxxing$hasGradient();
    }

    public static boolean gradient() {
        return settings().gradient() && !settings().useLegacyGradient();
    }

    static void restartCamera() {
        // Restart on world transitions, never when opening a submenu.
        restart = true;
    }

    public static boolean previewing() {
        return preview != null;
    }

    public static boolean drawPreview(Minecraft mc) {
        if (preview == null || nativeBlur()) return false;
        draw(mc, MenuPanorama::bind);
        return true;
    }

    public static void updateCamera(int width, int height) {
        updateCamera(width, height, 1, true, 0);
    }

    public static void updateCamera(int width, int height, int speed, boolean animate, int position) {
        if (!LoadingPanorama.drawingDimension()) MenuPanorama.prepare();
        // Advance once per skybox, not once per sample of the blur pass.
        long now = LoadingPanorama.cameraTime();
        PanoramaSettings overrides = settings();
        PanoramaFrame next = overrides.frame;
        double rotation = overrides.speed();
        if (lastDraw == 0 || restart || next != frame || motion != overrides.idle) {
            motion = overrides.idle;
            idle.reset();
            restart = false;
            frame = next;
            yaw = frame == null ? 0 : frame.yaw;
            vanillaTicks = 0;
            lastDraw = now;
        }
        customCamera = frame != null || motion != null || PanoramaConfig.customCamera(rotation);
        idle.update(animate && speed != 0 ? motion : null, now);
        // Submenus may each construct, tick or pause a private GuiMainMenu. Keep the
        // vanilla pitch cycle and the pan on the same clock as the shared title scene.
        double seconds = (now - lastDraw) / 1.0e9;
        lastDraw = now;
        if (animate && motion == null) {
            yaw = (yaw - seconds * rotation * speed) % 360.0;
            vanillaTicks += seconds * 20 * speed;
        }
        // A panorama's yaw is the negative of the captured player's yaw.
        viewYaw = animate ? yaw - idle.yaw : frame == null ? -position * 0.1 : frame.yaw;
        if (!customCamera) {
            vanillaPitch = (float) Math.sin((animate ? vanillaTicks : position) / 400.0) * 25 + 20;
            vanillaFov = vanillaFov(width, height);
        }
        if (customCamera && nativeBlur()) {
            blurProjection = projection(width, height, verticalFov());
        }
    }

    static float vanillaFov(int width, int height) {
        double scale = 240.0 / 256.0 * height / Math.max(width, height);
        return (float) Math.toDegrees(2 * Math.atan(Math.sqrt(3) * scale));
    }

    private static float verticalFov() {
        if (preview != null) return preview.fov;
        if (!customCamera) return vanillaFov;
        return frame == null ? PanoramaConfig.verticalFov : frame.fov;
    }

    private static float projection(int width, int height, float fov) {
        // Vanilla and Angelica crop a 240-pixel square out of the 256-pixel blur texture.
        double scale = 240.0 / 256.0 * height / Math.max(width, height);
        return (float) (2.0 * Math.atan(Math.tan(Math.toRadians(fov * 0.5)) / scale));
    }

    private static boolean menuCamera() {
        return LoadingPanorama.isDrawing() || Minecraft.getMinecraft().theWorld == null;
    }

    public static float blurredPitch(float original) {
        if (preview != null) return preview.pitch + preview.idle.pitch;
        if (!menuCamera()) return original;
        if (frame != null) return frame.pitch + idle.pitch;
        return customCamera ? PanoramaConfig.pitch + idle.pitch : vanillaPitch;
    }

    public static float blurredYaw(float original) {
        if (preview != null) return preview.yaw - preview.idle.yaw;
        return menuCamera() ? (float) viewYaw : original;
    }

    public static float blurredProjection(float originalRadians) {
        if (preview != null) return projection(preview.width, preview.height, preview.fov);
        return customCamera && menuCamera() ? blurProjection : originalRadians;
    }

    public static void draw(Minecraft mc, ResourceLocation[] faces) {
        draw(
            mc,
            face -> mc.getTextureManager()
                .bindTexture(faces[face]));
    }

    public static void draw(Minecraft mc, IntConsumer bindFace) {
        draw(mc, bindFace, blur(), settings().colour());
        if (settings().useLegacyGradient() && allowsGradient()) LegacyBlur.gradient(mc, settings());
    }

    static void draw(Minecraft mc, IntConsumer bindFace, PanoramaBlur filter, PanoramaColour colour) {
        double halfHeight = NEAR * Math.tan(Math.toRadians(verticalFov() * 0.5));
        double halfWidth = halfHeight * mc.displayWidth / mc.displayHeight;

        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_TRANSFORM_BIT
                | GL11.GL_VIEWPORT_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glViewport(0, 0, mc.displayWidth, mc.displayHeight);
            GL11.glColorMask(true, true, true, true);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glLoadIdentity();
            // Panorama 0 faces +Z, with the top of the image at -Y.
            GL11.glRotatef(180f, 1f, 0f, 0f);
            GL11.glRotatef(blurredPitch(vanillaPitch), 1f, 0f, 0f);
            GL11.glRotatef(blurredYaw((float) viewYaw), 0f, 1f, 0f);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            Framebuffer main = LoadingPanorama.isDrawing() ? LoadingPanorama.scene() : mc.getFramebuffer();
            boolean filtering = filter.prepare(main, colour);
            try {
                if (filtering) {
                    halfWidth *= filter.widthScale(main);
                    halfHeight *= filter.heightScale(main);
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                }
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glFrustum(-halfWidth, halfWidth, -halfHeight, halfHeight, NEAR, 4.0);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                boolean filterPack = filtering && filter.strength > 0 && !MenuPanorama.active();
                for (int face = 0; face < 6; face++) {
                    bindFace.accept(face);
                    if (filterPack) drawPackFace(face);
                    else drawFace(face);
                }
                if (filtering) filter.finish(colour);
            } finally {
                if (filtering) main.bindFramebuffer(true);
            }
            if (filter.type == PanoramaBlur.Type.BlurLegacy) LegacyBlur.apply(main, filter.strength, settings());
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

    // SimpleTexture defaults to nearest. Keep menu and pack-owned textures intact
    // for any other GUI that uses them and retain existing mipmaps when present.
    private static void drawPackFace(int face) {
        int texture = GL11.GL_TEXTURE_2D;
        int min = GL11.glGetTexParameteri(texture, GL11.GL_TEXTURE_MIN_FILTER);
        int mag = GL11.glGetTexParameteri(texture, GL11.GL_TEXTURE_MAG_FILTER);
        int s = GL11.glGetTexParameteri(texture, GL11.GL_TEXTURE_WRAP_S);
        int t = GL11.glGetTexParameteri(texture, GL11.GL_TEXTURE_WRAP_T);
        try {
            if (min == GL11.GL_NEAREST) GL11.glTexParameteri(texture, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            drawFace(face);
        } finally {
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_MIN_FILTER, min);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_MAG_FILTER, mag);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_WRAP_S, s);
            GL11.glTexParameteri(texture, GL11.GL_TEXTURE_WRAP_T, t);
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
