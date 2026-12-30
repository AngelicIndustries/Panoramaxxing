package industries.angelic.panoramaxxing.client;

import java.nio.FloatBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.shader.Framebuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import com.tttsaurus.fluxloading.FluxLoadingConfig;
import com.tttsaurus.fluxloading.animation.SmoothDamp;
import com.tttsaurus.fluxloading.render.GlResourceManager;
import com.tttsaurus.fluxloading.render.shader.Shader;
import com.tttsaurus.fluxloading.render.shader.ShaderLoader;
import com.tttsaurus.fluxloading.render.shader.ShaderProgram;

/** Use FluxLoading's shader and easing without touching its live texture, timers or player controls. */
final class FluxPreview extends Gui {

    private final ShaderProgram shader;
    private final FloatBuffer vertices = BufferUtils.createFloatBuffer(9);
    private Framebuffer frame;
    private SmoothDamp fade;
    private long lastFrame;
    private boolean captured;

    FluxPreview() {
        Shader vertex = ShaderLoader.load("fluxloading:shaders/loading_screen_vertex.glsl", Shader.ShaderType.VERTEX);
        Shader fragment = ShaderLoader.load("fluxloading:shaders/loading_screen_frag.glsl", Shader.ShaderType.FRAGMENT);
        if (vertex == null || fragment == null) throw new IllegalStateException("Missing FluxLoading shaders");
        shader = new ShaderProgram(vertex, fragment);
        shader.setup();
        GlResourceManager.removeDisposable(shader);
        vertices.put(new float[] { -1, -1, 0, 3, -1, 0, -1, 3, 0 })
            .flip();
    }

    void fade() {
        if (!captured) return;
        fade = new SmoothDamp(0, 1, FluxLoadingConfig.FADE_OUT_DURATION);
        lastFrame = System.nanoTime();
    }

    void reset() {
        fade = null;
        captured = false;
    }

    private void releaseFrame() {
        if (frame == null) return;
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        frame.deleteFramebuffer();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        frame = null;
        reset();
    }

    void draw(Minecraft mc, int width, int height, boolean hidden) {
        if (hidden && fade == null) return;
        int w = mc.displayWidth, h = mc.displayHeight;
        if (frame != null && (frame.framebufferWidth != w || frame.framebufferHeight != h)) {
            releaseFrame();
        }
        float percentage = 0;
        if (fade != null) {
            long now = System.nanoTime();
            percentage = fade.evaluate((now - lastFrame) * 1e-9f);
            lastFrame = now;
            if (percentage >= 1) {
                reset();
                percentage = 0;
            }
        }
        if (hidden && fade == null) return;
        // During a crossfade the shader only sees the outgoing frame. Match its 0.6 multiplier
        // on the incoming frame until it takes over, except when revealing the clean panorama.
        if (fade != null && !hidden && FluxLoadingConfig.ENABLE_DARK_OVERLAY) drawRect(0, 0, width, height, 0x66000000);
        int source = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
        try {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            if (frame == null) frame = new Framebuffer(w, h, false);
            if (fade == null) {
                // FluxLoading samples screenshots top to bottom. Keep gradient alpha out of its fade.
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, frame.framebufferObject);
                GL30.glBlitFramebuffer(0, 0, w, h, 0, h, w, 0, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
                GL11.glColorMask(false, false, false, true);
                GL11.glClearColor(0, 0, 0, 1);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                GL11.glColorMask(true, true, true, true);
                captured = true;
            }
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, source);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            frame.bindFramebufferTexture();
            shader.use();
            try {
                shader.setUniform("screenTexture", 0);
                shader.setUniform("percentage", percentage);
                shader.setUniform("enableDissolving", FluxLoadingConfig.ENABLE_DISSOLVING_EFFECT);
                shader.setUniform("enableWaving", FluxLoadingConfig.ENABLE_WAVING_EFFECT);
                shader.setUniform("enableDarkOverlay", FluxLoadingConfig.ENABLE_DARK_OVERLAY);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
                GL20.glEnableVertexAttribArray(0);
                GL20.glVertexAttribPointer(0, 3, false, 0, vertices);
                GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
            } finally {
                shader.unuse();
            }
        } finally {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, source);
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
        }
        if (!hidden) {
            boolean chunks = FluxLoadingConfig.CHUNK_BUILDING_INDICATOR;
            String text = I18n.format(chunks ? "fluxloading.loading_wait" : "multiplayer.downloadingTerrain");
            drawCenteredString(mc.fontRenderer, text, width / 2, height / 2 - (chunks ? 4 : 50), 0xFFFFFF);
        }
    }

    void close() {
        releaseFrame();
        shader.dispose();
    }
}
