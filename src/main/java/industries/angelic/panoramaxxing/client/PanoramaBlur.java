package industries.angelic.panoramaxxing.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.vecmath.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderLinkHelper;
import net.minecraft.client.util.JsonException;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

/** Screen-space blur after assembling the cube and before drawing the menu UI. */
final class PanoramaBlur {

    enum Type {

        Vanilla,
        Gaussian,
        Box,
        BlurLegacy
    }

    static final PanoramaBlur DEFAULT = new PanoramaBlur(Type.Vanilla, 50);
    static final PanoramaBlur OFF = new PanoramaBlur(Type.Vanilla, 0);
    private static final Pipeline pipeline = new Pipeline();
    private static boolean failed;

    final Type type;
    final int strength;

    PanoramaBlur(Type type, int strength) {
        if (strength < (type == Type.BlurLegacy ? -1 : 0) || strength > 100)
            throw new IllegalArgumentException("Invalid blur strength");
        this.type = type;
        // Older drafts used -1 for a radius inherited from Blur Legacy.
        this.strength = strength == -1 ? LegacyStyle.DEFAULT_RADIUS : strength;
    }

    boolean nativeBlur() {
        return type == DEFAULT.type && strength == DEFAULT.strength;
    }

    static void reload() {
        if (pipeline.source != null) {
            pipeline.close();
            Minecraft.getMinecraft()
                .getFramebuffer()
                .bindFramebuffer(true);
        }
        failed = false;
    }

    private float spacing(Framebuffer main) {
        if (type == Type.BlurLegacy) return 0;
        return strength * Math.max(main.framebufferWidth, main.framebufferHeight) / 12000F;
    }

    boolean prepare(Framebuffer main, PanoramaColour colour) {
        float step = spacing(main);
        if (failed || (step == 0 && !colour.active())
            || !OpenGlHelper.shadersSupported
            || !OpenGlHelper.isFramebufferEnabled()) return false;
        try {
            pipeline.prepare(main, type, step);
            return true;
        } catch (Exception error) {
            pipeline.close();
            main.bindFramebuffer(true);
            failed = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot prepare panorama filters", error);
            return false;
        }
    }

    double widthScale(Framebuffer main) {
        return (double) pipeline.source.framebufferWidth / main.framebufferWidth;
    }

    double heightScale(Framebuffer main) {
        return (double) pipeline.source.framebufferHeight / main.framebufferHeight;
    }

    void finish(PanoramaColour colour) {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            pipeline.render(colour);
        } finally {
            OpenGlHelper.func_153161_d(program);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColorMask(true, true, true, true);
        }
    }

    // Never use the displayed image for scratch space. Every pass reads a completed
    // texture and writes to a different framebuffer. Only the last pass touches main.
    private static final class Pipeline {

        private final List<Framebuffer> targets = new ArrayList<>();
        private final List<Shader> passes = new ArrayList<>();
        private Framebuffer source, output;
        private Shader horizontal, vertical, resolve;
        private BlurKernel kernel;
        private Type lastType;
        private float lastStep;
        private int scale;

        void prepare(Framebuffer main, Type type, float step) throws JsonException {
            if (type != lastType || step != lastStep) {
                kernel = step > 0 ? new BlurKernel(type, step) : null;
                lastType = type;
                lastStep = step;
            }
            int factor = kernel == null ? 1 : kernel.scale;
            // A fixed border per level keeps changing strength allocation-free within a level.
            // Draw real panorama outside the viewport instead of smearing the last column.
            int border = kernel == null ? 0 : (2 * BlurKernel.PAIRS + 2) * factor;
            int width = roundUp(main.framebufferWidth + 2 * border, factor);
            int height = roundUp(main.framebufferHeight + 2 * border, factor);
            if (main != output || source == null
                || width != source.framebufferWidth
                || height != source.framebufferHeight
                || (kernel != null) != (horizontal != null)
                || factor != scale) {
                close();
                if (ShaderLinkHelper.getStaticShaderLinkHelper() == null)
                    ShaderLinkHelper.setNewStaticShaderLinkHelper();
                output = main;
                scale = factor;
                source = target(width, height, factor == 1 && kernel != null);
                Framebuffer in = source;
                for (int n = 2; n <= factor; n *= 2) {
                    Framebuffer half = target(width / n, height / n, true);
                    Shader reduce = pass("pmx_reduce", in, half);
                    reduce.getShaderManager()
                        .func_147991_a("InTexel")
                        .func_148087_a(1f / in.framebufferWidth, 1f / in.framebufferHeight);
                    in = half;
                }
                if (kernel != null) {
                    Framebuffer swap = target(width / factor, height / factor, true);
                    horizontal = pass("pmx_filter", in, swap);
                    vertical = pass("pmx_filter", swap, in);
                }
                resolve = pass("pmx_resolve", in, main);
            }
            source.bindFramebuffer(true);
        }

        private static int roundUp(int size, int factor) {
            return ((size + factor - 1) / factor) * factor;
        }

        void render(PanoramaColour colour) {
            if (kernel != null) {
                configure(horizontal, (float) scale / source.framebufferWidth, 0);
                configure(vertical, 0, (float) scale / source.framebufferHeight);
            }
            var manager = resolve.getShaderManager();
            manager.func_147991_a("Crop")
                .func_148087_a(
                    (float) output.framebufferWidth / source.framebufferWidth,
                    (float) output.framebufferHeight / source.framebufferHeight);
            float[] m = colour.filter.matrix;
            manager.func_147991_a("RedRow")
                .func_148095_a(m[0], m[1], m[2]);
            manager.func_147991_a("GreenRow")
                .func_148095_a(m[3], m[4], m[5]);
            manager.func_147991_a("BlueRow")
                .func_148095_a(m[6], m[7], m[8]);
            manager.func_147991_a("Amount")
                .func_148090_a(colour.active() ? colour.strength / 100F : 0);
            for (Shader pass : passes) pass.loadShader(0);
        }

        private void configure(Shader shader, float dx, float dy) {
            var manager = shader.getShaderManager();
            manager.func_147991_a("StepUV")
                .func_148087_a(dx, dy);
            manager.func_147991_a("Middle")
                .func_148090_a(kernel.center);
            for (int i = 0; i < BlurKernel.PAIRS; i += 2) {
                manager.func_147991_a("Pair" + i / 2)
                    .func_148081_a(kernel.offset[i], kernel.weight[i], kernel.offset[i + 1], kernel.weight[i + 1]);
            }
        }

        private Framebuffer target(int width, int height, boolean intermediate) {
            Framebuffer buffer = new Framebuffer(Math.max(1, width), Math.max(1, height), false);
            targets.add(buffer);
            buffer.setFramebufferFilter(GL11.GL_LINEAR);
            buffer.bindFramebufferTexture();
            if (intermediate && GLContext.getCapabilities().OpenGL30) {
                // Preserve fractional intensities across reductions and the two blur axes.
                GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D,
                    0,
                    GL30.GL_RGBA16F,
                    width,
                    height,
                    0,
                    GL11.GL_RGBA,
                    GL11.GL_FLOAT,
                    (ByteBuffer) null);
            }
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            buffer.unbindFramebufferTexture();
            return buffer;
        }

        private Shader pass(String name, Framebuffer in, Framebuffer out) throws JsonException {
            Shader shader = new Shader(
                Minecraft.getMinecraft()
                    .getResourceManager(),
                name,
                in,
                out);
            passes.add(shader);
            Matrix4f matrix = new Matrix4f();
            matrix.setIdentity();
            matrix.m00 = 2F / out.framebufferTextureWidth;
            matrix.m11 = -2F / out.framebufferTextureHeight;
            matrix.m03 = -1;
            matrix.m13 = 1;
            shader.setProjectionMatrix(matrix);
            return shader;
        }

        void close() {
            for (Shader pass : passes) pass.deleteShader();
            for (Framebuffer target : targets) target.deleteFramebuffer();
            targets.clear();
            passes.clear();
            output = source = null;
            horizontal = vertical = resolve = null;
        }
    }
}
