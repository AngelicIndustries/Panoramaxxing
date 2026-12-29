package industries.angelic.panoramaxxing.client;

import java.util.concurrent.CancellationException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import industries.angelic.panoramaxxing.Panoramaxxing;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorGuiAchievement;

/** Shared achievement panel for embedded capture progress and short HUD notifications. */
final class CaptureToast extends Gui {

    private static final int WIDTH = 176;
    private static final int CROSS_SIZE = 20;
    private static final int CROSS_LEFT = WIDTH - CROSS_SIZE - 6;
    private static final int CROSS_TOP = (32 - CROSS_SIZE) / 2;
    private static final ResourceLocation PANEL = new ResourceLocation(
        "textures/gui/achievement/achievement_background.png");
    private static final ResourceLocation CROSS = new ResourceLocation(Panoramaxxing.MODID, "textures/cross.png");
    private static final ResourceLocation CLICK = new ResourceLocation("gui.button.press");
    private final Minecraft mc = Minecraft.getMinecraft();
    private Framebuffer icon;
    private boolean needIcon;
    private String label;
    private String saved;
    private String warning;
    private long started;
    private long dismissAt;
    private boolean busy;
    private boolean polledClick;
    private long lastSwap;
    private int x;
    private int y;
    private int progress;
    private PanoramaFiles.Writer writer;

    void start() {
        clear();
        started = Minecraft.getSystemTime();
        busy = true;
        needIcon = true;
        progress = 0;
        label = text("creating");
    }

    void waiting() {
        progress = 20;
    }

    void timeout(boolean lighting) {
        warning = text(lighting ? "lightingTimeout" : "terrainTimeout");
    }

    void writing(PanoramaFiles.Writer writer) {
        this.writer = writer;
    }

    void finish(String status, String name) {
        label = name != null && warning != null ? warning : text(status);
        dismissAt = "using".equals(status) ? Minecraft.getSystemTime() + 2600 : 0;
        saved = name;
        writer = null;
        busy = false;
    }

    boolean busy() {
        return busy;
    }

    String saved() {
        return saved;
    }

    boolean visible() {
        return label != null;
    }

    void releaseIcon() {
        if (icon != null) icon.deleteFramebuffer();
        icon = null;
        needIcon = false;
    }

    void clear() {
        releaseIcon();
        warning = label = saved = null;
        dismissAt = 0;
        polledClick = false;
        writer = null;
        busy = false;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.toast." + key);
    }

    // Queue a tiny center crop on the GPU before the HUD. No full-size screenshot or CPU readback.
    void thumbnail() {
        if (!needIcon) return;
        needIcon = false;
        if (!OpenGlHelper.isFramebufferEnabled() || !GLContext.getCapabilities().OpenGL30) return;
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            icon = new Framebuffer(32, 32, false);
            icon.setFramebufferFilter(GL11.GL_LINEAR);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mc.getFramebuffer().framebufferObject);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, icon.framebufferObject);
            int side = Math.min(mc.displayWidth, mc.displayHeight);
            int left = (mc.displayWidth - side) / 2;
            int bottom = (mc.displayHeight - side) / 2;
            GL30.glBlitFramebuffer(
                left,
                bottom,
                left + side,
                bottom + side,
                0,
                32,
                32,
                0,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_LINEAR);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            GL11.glPopAttrib();
        }
    }

    void draw() {
        if (label == null) return;
        long now = Minecraft.getSystemTime();
        if (mc.thePlayer == null || (dismissAt != 0 && now >= dismissAt)) {
            clear();
            return;
        }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat)) return;
        paint(mc.displayWidth, mc.displayHeight, null, now);
    }

    void drawEmbedded(int w, int h, int mouseX, int mouseY) {
        x = (w - WIDTH) / 2;
        y = h / 2 - 16;
        GL11.glColor4f(1, 1, 1, 1);
        if (busy && writer != null) {
            int done = writer.written;
            progress = 66 + 34 * done / 6;
        }
        drawPanel(Minecraft.getSystemTime(), true, mouseX - x, mouseY - y);
    }

    // The six faces must share a single game tick. On slow captures, present the previous
    // world frame with fresh progress between faces, without advancing the world or shaders.
    void rendering(Framebuffer main, int width, int height, int face) {
        long now = Minecraft.getSystemTime();
        progress = 30 + face * 6;
        if (now - lastSwap < 65 || !GLContext.getCapabilities().OpenGL30) return;
        lastSwap = now;
        paint(width, height, main, now);
        Display.update(true);
        if (Mouse.isButtonDown(0)) {
            ScaledResolution scale = new ScaledResolution(mc, width, height);
            int mx = Mouse.getX() * scale.getScaledWidth() / width - x;
            int my = scale.getScaledHeight() - Mouse.getY() * scale.getScaledHeight() / height - 1 - y;
            if (overCross(mx, my)) {
                polledClick = true;
                playClick();
                throw new CancellationException();
            }
        }
    }

    private void paint(int width, int height, Framebuffer previous, long now) {
        ScaledResolution scale = new ScaledResolution(mc, width, height);
        int w = scale.getScaledWidth(), h = scale.getScaledHeight();
        int read = 0, draw = 0;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (previous != null) {
                read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
                draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous.framebufferObject);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
                GL30.glBlitFramebuffer(
                    0,
                    0,
                    width,
                    height,
                    0,
                    0,
                    width,
                    height,
                    GL11.GL_COLOR_BUFFER_BIT,
                    GL11.GL_NEAREST);
            }
            GL11.glViewport(0, 0, width, height);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();
            GL11.glOrtho(0, w, h, 0, -100, 100);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glLoadIdentity();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            int mx = Mouse.getX() * w / width;
            int my = h - Mouse.getY() * h / height - 1;
            if (previous != null) drawEmbedded(w, h, mx, my);
            else {
                x = w - WIDTH;
                y = ((AccessorGuiAchievement) mc.guiAchievement).panoramaxxing$started() == 0 ? 0 : 33;
                drawPanel(now, mc.currentScreen instanceof GuiChat, mx - x, my - y);
            }
        } finally {
            if (previous != null) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            }
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawPanel(long now, boolean cursor, int mx, int my) {
        mc.getTextureManager()
            .bindTexture(PANEL);
        // Extend only the plain middle of the vanilla achievement panel.
        drawTexturedModalRect(x, y, 96, 202, WIDTH - 80, 32);
        drawTexturedModalRect(x + WIDTH - 80, y, 176, 202, 80, 32);
        if (icon == null && (!needIcon || !busy)) {
            mc.getTextureManager()
                .bindTexture(TextureMap.locationItemsTexture);
            drawTexturedModelRectFromIcon(x + 8, y + 8, Items.painting.getIconFromDamage(0), 16, 16);
        } else if (icon != null && (now - started >= 180 || !busy)) {
            // Only the world's RGB is meaningful. GUI shaders can leave zero alpha in the main target.
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            icon.bindFramebufferTexture();
            func_146110_a(x + 8, y + 8, 0, 0, 16, 16, 16, 16);
            GL11.glPopAttrib();
        } else {
            LoadingSpinner.draw(x + 15, y + 15, now);
        }
        if (busy) drawProgress(now);
        else mc.fontRenderer.drawString(label, x + 30, y + 12, 0xFFFF55);
        drawCross(cursor && overCross(mx, my));
    }

    private void drawProgress(long now) {
        int percent = progress == 0 ? (int) Math.min(20, (now - started) / 100) : progress;
        if (progress == 20) percent += (int) Math.min(10, Math.max(0, now - started - 2000) / 500);

        // Match AAC's world loading widget, with a blue fill.
        int left = x + 30, right = x + CROSS_LEFT - 7;
        mc.fontRenderer.drawStringWithShadow(label, left, y + 8, 0xFFFFFF);
        drawRect(left, y + 21, right, y + 23, 0xFF111611);
        drawRect(left, y + 21, left + Math.max(1, (right - left) * percent / 100), y + 23, 0xFF459EFF);
    }

    private void drawCross(boolean hover) {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(CROSS);
        func_152125_a(x + CROSS_LEFT, y + CROSS_TOP, hover ? 16 : 0, 0, 16, 16, CROSS_SIZE, CROSS_SIZE, 32, 16);
        if (hover) {
            String hint = text(busy ? "cancel" : "dismiss");
            int end = x + WIDTH - 5;
            int start = end - mc.fontRenderer.getStringWidth(hint);
            drawRect(start - 3, y + 33, end + 3, y + 47, 0xEE100010);
            mc.fontRenderer.drawStringWithShadow(hint, start, y + 36, 0xFFFFFF);
        }
    }

    private boolean overCross(int mx, int my) {
        return mx >= CROSS_LEFT - 2 && mx < CROSS_LEFT + CROSS_SIZE + 2
            && my >= CROSS_TOP - 2
            && my < CROSS_TOP + CROSS_SIZE + 2;
    }

    private void playClick() {
        mc.getSoundHandler()
            .playSound(PositionedSoundRecord.func_147674_a(CLICK, 1.0F));
    }

    void endInputTick() {
        polledClick = false;
    }

    boolean click(PanoramaCapture capture, int mouseX, int mouseY) {
        int mx = mouseX - x, my = mouseY - y;
        if (label == null || mx < 0 || mx >= WIDTH || my < 0 || my >= 32) return false;
        if (overCross(mx, my)) {
            // The setup screen can deliver the same press already handled between cube faces.
            if (polledClick) {
                polledClick = false;
                return true;
            }
            playClick();
            if (busy) capture.cancel();
            else clear();
        }
        return true;
    }
}
