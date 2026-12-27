package industries.angelic.panoramaxxing.client;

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

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorMinecraft;

/** Extra world passes before the normal frame. No client tick or player update runs between faces. */
public final class CubeCapture {

    private static boolean rendering;
    private static double projectionScale;
    private static int shaderFrame = -1;

    private CubeCapture() {}

    public static boolean isRendering() {
        return rendering;
    }

    public static double projectionScale() {
        return projectionScale;
    }

    // Freeze the frame visible to GLSL. Angelica's internal frame still advances so its
    // uniform cache and previous matrices update for every warm-up and saved pass.
    public static int shaderFrame(int frame) {
        if (!rendering) return frame;
        if (shaderFrame == -1) shaderFrame = frame;
        return shaderFrame;
    }

    private static boolean shadersActive() {
        if (Loader.isModLoaded("angelica")) {
            try {
                return ShaderPacks.isInUse();
            } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
                // Older versions of Angelica lack the shader pack API.
            }
        }
        return false;
    }

    static int[][] render(Minecraft mc, int outputSize, int maxSize, float partialTicks) {
        boolean shaders = shadersActive();
        int padded = outputSize + outputSize / 4;
        int size = shaders && padded <= maxSize ? padded : outputSize;
        EntityLivingBase camera = mc.renderViewEntity;
        GameSettings settings = mc.gameSettings;
        int width = mc.displayWidth, height = mc.displayHeight;
        boolean hidden = settings.hideGUI, anaglyph = settings.anaglyph;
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
            rendering = true;
            for (int face = 0; face < 6; face++) {
                // South, west, north, east, up, down. Keep both ends of interpolation at the same angle.
                camera.prevRotationYaw = camera.rotationYaw = face < 4 ? face * 90 : 0;
                camera.prevRotationPitch = camera.rotationPitch = face == 4 ? -90 : face == 5 ? 90 : 0;
                // Give temporal effects a previous frame looking in the same direction.
                for (int pass = 0; pass < (shaders ? 2 : 1); pass++) {
                    target.bindFramebuffer(true);
                    mc.entityRenderer.renderWorld(partialTicks, System.nanoTime() + 50_000_000L);
                }
                target.bindFramebuffer(false);
                pixels.clear();
                GL11.glReadPixels(0, 0, size, size, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
                for (int row = size - 1; row >= 0; row--) {
                    pixels.get(faces[face], row * size, size);
                }
            }
            return faces;
        } finally {
            rendering = false;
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
