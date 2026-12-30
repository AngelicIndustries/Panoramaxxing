package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.EntityLivingBase;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import com.gtnewhorizons.angelica.api.shaders.ShaderPacks;
import com.ventooth.swansong.api.ShaderStateInfo;
import com.ventooth.swansong.shader.ShaderEngine;

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorMinecraft;

/** Extra world passes before the normal frame. No client tick or player update runs between faces. */
public final class CubeCapture {

    private static final int SHADER_SAMPLES = 8;
    private static boolean rendering;
    private static boolean vignetteActive;
    private static boolean measuring;
    private static double projectionScale;
    private static int shaderFrame = -1;
    private static int sample;

    final int[][] faces;
    final BufferedImage vignette;

    private CubeCapture(int[][] faces, BufferedImage vignette) {
        this.faces = faces;
        this.vignette = vignette;
    }

    public static boolean isRendering() {
        return rendering;
    }

    public static double projectionScale() {
        return projectionScale;
    }

    // Replay the same jitter sequence in each direction while the shader clock stays still.
    public static int shaderFrame(int frame) {
        if (!rendering) return frame;
        if (shaderFrame == -1) shaderFrame = frame;
        return shaderFrame + sample;
    }

    // Angelica evaluates this supplier only for programs that use the vignette uniform.
    public static boolean suppressVignette() {
        if (!rendering) return false;
        vignetteActive = true;
        return !measuring;
    }

    private static boolean swanSongActive() {
        if (!Loader.isModLoaded("swansong")) return false;
        try {
            return ShaderStateInfo.isInitialized();
        } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
            return false;
        }
    }

    private static boolean angelicaShadersActive() {
        if (Loader.isModLoaded("angelica")) {
            try {
                return ShaderPacks.isInUse();
            } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
                // Older versions of Angelica lack the shader pack API.
            }
        }
        return false;
    }

    static CubeCapture render(Minecraft mc, int outputSize, int maxSize, float partialTicks, boolean distantTerrain,
        CaptureToast toast) {
        boolean swanSong = swanSongActive();
        boolean shaders = swanSong || angelicaShadersActive();
        // Beddium finishes the visibility graph on a later pass after a camera turn.
        boolean warmTerrain = distantTerrain || Loader.isModLoaded("beddium");
        int passes = shaders ? SHADER_SAMPLES : warmTerrain ? 2 : 1;
        BufferedImage vignette = null;
        int padded = outputSize + outputSize / 4;
        int size = shaders && padded <= maxSize ? padded : outputSize;
        EntityLivingBase camera = mc.renderViewEntity;
        GameSettings settings = mc.gameSettings;
        int width = mc.displayWidth, height = mc.displayHeight;
        boolean hidden = settings.hideGUI, anaglyph = settings.anaglyph;
        // SwanSong rebinds its cached final target only when its scaled view changes.
        // Leave a distinct size even at half quality when the window matches the padded face.
        if (swanSong && size > outputSize && Math.abs(width - size) < 2 && Math.abs(height - size) < 2) {
            size -= 4;
        }
        int perspective = settings.thirdPersonView;
        float yaw = camera.rotationYaw, prevYaw = camera.prevRotationYaw;
        float pitch = camera.rotationPitch, prevPitch = camera.prevRotationPitch;
        Framebuffer main = mc.getFramebuffer();
        int binding = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        Framebuffer target = null;
        int[][] faces = new int[6][size * size];
        IntBuffer pixels = GLAllocation.createDirectIntBuffer(size * size);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            target = new Framebuffer(size, size, true);
            ((AccessorMinecraft) mc).panoramaxxing$setFramebuffer(target);
            mc.displayWidth = mc.displayHeight = size;
            settings.hideGUI = true;
            settings.thirdPersonView = 0;
            settings.anaglyph = false;
            projectionScale = (double) size / outputSize;
            // SwanSong caches the final shader pass target before RenderTickEvent.START.
            // Rebind it to the square target, then back to the game before normal rendering.
            if (swanSong) ShaderEngine.beginRenderAll();
            rendering = true;
            for (int face = 0; face < 6; face++) {
                toast.rendering(main, width, height, face);
                // South, west, north, east, up, down. Keep both ends of interpolation at the same angle.
                camera.prevRotationYaw = camera.rotationYaw = face < 4 ? face * 90 : 0;
                camera.prevRotationPitch = camera.rotationPitch = face == 4 ? -90 : face == 5 ? 90 : 0;
                // Warm the new frustum for DH and give temporal shaders a matching previous frame.
                for (int pass = 0; pass < passes; pass++) {
                    sample = pass;
                    target.bindFramebuffer(true);
                    mc.entityRenderer.renderWorld(partialTicks, System.nanoTime() + 50_000_000L);
                }
                readPixels(target, pixels, size);
                for (int row = size - 1; row >= 0; row--) {
                    pixels.get(faces[face], row * size, size);
                }
                if (face == 0 && shaders && vignetteActive) {
                    // Repeat the last sample with the pack's vignette for a single screen-space mask.
                    measuring = true;
                    target.bindFramebuffer(true);
                    mc.entityRenderer.renderWorld(partialTicks, System.nanoTime() + 50_000_000L);
                    measuring = false;
                    readPixels(target, pixels, size);
                    vignette = CaptureVignette.measure(faces[face], pixels, size);
                }
            }
            return new CubeCapture(faces, vignette);
        } finally {
            rendering = false;
            vignetteActive = measuring = false;
            shaderFrame = -1;
            camera.rotationYaw = yaw;
            camera.prevRotationYaw = prevYaw;
            camera.rotationPitch = pitch;
            camera.prevRotationPitch = prevPitch;
            settings.hideGUI = hidden;
            settings.thirdPersonView = perspective;
            settings.anaglyph = anaglyph;
            mc.displayWidth = width;
            mc.displayHeight = height;
            ((AccessorMinecraft) mc).panoramaxxing$setFramebuffer(main);
            try {
                if (swanSong && target != null) ShaderEngine.beginRenderAll();
            } finally {
                if (target != null) target.deleteFramebuffer();
                OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, binding);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
        }
    }

    private static void readPixels(Framebuffer target, IntBuffer pixels, int size) {
        target.bindFramebuffer(false);
        pixels.clear();
        GL11.glReadPixels(0, 0, size, size, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
    }
}
