package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.MathHelper;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Shared wheel motion, pixel-aligned hit testing and vanilla scrollbar for panorama lists. */
public abstract class PanoramaScroll extends GuiScreen {

    private static final int SCROLLBAR_WIDTH = 6;
    private final ScrollingExtrasCompat extras = ScrollingExtrasCompat.create();
    private int top, barX;
    private double wheelStep;
    int visibleHeight, maxScroll, scale;
    private int thumbHeight;
    double scroll, displayedScroll;
    private double scrollTarget, scrollVelocity;
    private long lastScrollFrame;
    private boolean dragging;
    private double dragOffset;

    abstract boolean allowWheel();

    final void layoutScroll(int top, int viewport, int barX, int content, int step, double position) {
        this.top = top;
        this.barX = barX;
        visibleHeight = viewport;
        wheelStep = step * 0.5;
        scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        maxScroll = Math.max(0, content - visibleHeight);
        jumpTo(position);
        displayedScroll = scroll;
        if (maxScroll > 0) {
            thumbHeight = MathHelper.clamp_int(visibleHeight * visibleHeight / content, 32, visibleHeight - 8);
        }
        dragging = false;
    }

    final boolean pressScrollbar(int x, int y) {
        if (maxScroll > 0 && x >= barX && x < barX + SCROLLBAR_WIDTH) {
            jumpTo(scroll);
            dragging = true;
            double pointer = eventY(y);
            dragOffset = pointer - thumbTop();
            if (dragOffset < 0 || dragOffset >= thumbHeight) {
                dragOffset = thumbHeight / 2.0;
                drag(pointer);
            }
            return true;
        }
        return false;
    }

    final void advanceScroll() {
        // GuiScreen delivers drag events at 20 Hz and rounds them to whole GUI pixels.
        if (dragging && Mouse.isButtonDown(0)) drag(pointerY(Mouse.getY()));
        else updateScroll();
        // Use the same display-pixel offset for the grid and its hit boxes at every GUI scale.
        displayedScroll = Math.round(scroll * scale) / (double) scale;
    }

    private double thumbTop() {
        return top + MathHelper.clamp_double(scroll, 0, maxScroll) * (visibleHeight - thumbHeight) / maxScroll;
    }

    // GuiSlot draws its scrollbar as part of the entire list. Use the same bevel and proportions for the grid.
    final void drawScrollbar() {
        int x = barX;
        int right = x + SCROLLBAR_WIDTH;
        drawRect(x, top, right, top + visibleHeight, 0xFF000000);
        GL11.glPushMatrix();
        GL11.glTranslated(0, Math.round(thumbTop() * scale) / (double) scale, 0);
        drawRect(x, 0, right, thumbHeight, 0xFF808080);
        drawRect(x, 0, right - 1, thumbHeight - 1, 0xFFC0C0C0);
        GL11.glPopMatrix();
    }

    private double pointerY(int rawY) {
        return (mc.displayHeight - rawY - 0.5) / scale;
    }

    private double eventY(int y) {
        int rawY = Mouse.getEventY();
        // Direct GUI calls can supply coordinates independently of the current mouse event.
        return height - rawY * height / mc.displayHeight - 1 == y ? pointerY(rawY) : y + 0.5;
    }

    private void drag(double pointer) {
        double position = (pointer - top - dragOffset) / (visibleHeight - thumbHeight);
        jumpTo(MathHelper.clamp_double(position, 0, 1) * maxScroll);
    }

    final void jumpTo(double position) {
        if (extras != null) extras.stop();
        scroll = scrollTarget = MathHelper.clamp_double(position, 0, maxScroll);
        scrollVelocity = 0;
    }

    public boolean isScrollingLocally() {
        return scroll != scrollTarget || dragging;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (!allowWheel() || wheel == 0 || dragging || maxScroll == 0) return;
        double step = -Integer.signum(wheel) * wheelStep;
        if (extras != null && extras.wheel(scroll, step, maxScroll)) {
            scrollVelocity = 0;
            return;
        }
        // Keep momentum between notches, but discard any queued travel on reversal.
        if ((scrollTarget - scroll) * step < 0) jumpTo(scroll);
        if (scroll == scrollTarget) lastScrollFrame = 0;
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget + step));
    }

    private void updateScroll() {
        if (extras != null && extras.moving()) {
            double next = extras.advance(scroll);
            int margin = extras.moving() ? ScrollingExtrasCompat.OVERSCROLL : 0;
            scroll = scrollTarget = MathHelper.clamp_double(next, -margin, maxScroll + margin);
            return;
        }
        if (scroll == scrollTarget) return;
        long now = System.nanoTime();
        double dt = lastScrollFrame == 0 ? 0 : (now - lastScrollFrame) * 1.0e-9;
        lastScrollFrame = now;
        // Display.sync can carry one 30 FPS menu interval into the first moving frame.
        if (scrollVelocity == 0) dt = Math.min(dt, 1.0 / 60);
        // Exact critically damped spring. At 30/s a single notch covers 98% of its distance in 195 ms.
        double rate = 30;
        double decay = Math.exp(-rate * dt);
        double offset = scroll - scrollTarget;
        double change = (scrollVelocity + rate * offset) * dt;
        scroll = scrollTarget + (offset + change) * decay;
        scrollVelocity = (scrollVelocity - rate * change) * decay;
        if (Math.abs(scrollTarget - scroll) < 0.1) jumpTo(scrollTarget);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0 && dragging) {
            drag(eventY(y));
            dragging = false;
        }
        super.mouseMovedOrUp(x, y, button);
    }

}
