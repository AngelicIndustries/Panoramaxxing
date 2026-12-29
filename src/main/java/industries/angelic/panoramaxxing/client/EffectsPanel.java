package industries.angelic.panoramaxxing.client;

import static industries.angelic.panoramaxxing.client.PanoramaPreview.text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.config.GuiSlider;

/** Controls beside the live menu. Blur and gradient are independent choices. */
final class EffectsPanel extends Gui {

    private enum Page {
        EFFECTS,
        GRADIENT,
        FADES,
        SAMPLING
    }

    private static final int X = 6;
    private Page page = Page.EFFECTS;
    private final Map<GuiButton, Runnable> clicks = new IdentityHashMap<>();
    private final Map<GuiButton, Runnable> resets = new IdentityHashMap<>();
    private final Map<GuiButton, String> hints = new IdentityHashMap<>();
    private final Map<Integer, String> curveHints = new HashMap<>();
    private final List<Runnable> labels = new ArrayList<>();
    private final List<Endpoint> fields = new ArrayList<>();
    private final List<GuiButton> buttons = new ArrayList<>();
    private PanoramaSettings settings;
    private FontRenderer font;
    private int width;
    private int strength, radius;

    static int width(int screenWidth) {
        return Math.max(124, Math.min(164, screenWidth / 3));
    }

    List<GuiButton> build(FontRenderer font, int screenWidth, PanoramaSettings draft, Runnable testFade) {
        this.font = font;
        width = width(screenWidth);
        if (settings != draft) {
            settings = draft;
            page = Page.EFFECTS;
            boolean legacy = draft.blur().type == PanoramaBlur.Type.BlurLegacy;
            strength = legacy ? PanoramaBlur.DEFAULT.strength : draft.blur().strength;
            radius = legacy ? draft.blur().strength : LegacyStyle.DEFAULT_RADIUS;
        }
        clicks.clear();
        resets.clear();
        hints.clear();
        curveHints.clear();
        labels.clear();
        fields.clear();
        buttons.clear();
        if (page != Page.EFFECTS && page != Page.FADES) button(28, text("effectsBack"), this::back, null);
        switch (page) {
            case EFFECTS -> overview();
            case GRADIENT -> gradient();
            case FADES -> fades(testFade);
            case SAMPLING -> sampling();
        }
        return buttons;
    }

    private void overview() {
        PanoramaBlur blur = settings.blur();
        boolean legacy = blur.type == PanoramaBlur.Type.BlurLegacy;
        button(
            28,
            text("blurChoice", legacy ? "Blur Legacy" : blur.type.name()),
            this::cycleBlur,
            () -> settings.blur = null);
        slider(
            50,
            legacy ? width - 42 : width,
            legacy ? "radius" : "strength",
            100,
            blur.strength,
            value -> settings.blur = new PanoramaBlur(blur.type, value),
            () -> settings.blur = null);
        if (legacy) {
            GuiButton sample = button(
                X + width - 40,
                50,
                40,
                sampleName(settings.style().downsample),
                () -> page = Page.SAMPLING,
                this::resetSampling);
            hints.put(sample, text("sample"));
        }

        boolean custom = settings.useLegacyGradient();
        String gradient = custom ? "Blur Legacy" : settings.gradient() ? "Vanilla" : text("off");
        button(76, text("gradientChoice", gradient), this::cycleGradient, this::resetGradient);
        int y = 102;
        if (custom) {
            button(98, text("editGradient"), () -> page = Page.GRADIENT, this::resetGradient);
            labels.add(this::gradientStrip);
            y = 126;
        }

        PanoramaColour colour = settings.colour();
        button(y, text("filterChoice", colour.filter.name()), this::cycleColour, () -> settings.colour = null);
        if (colour.filter != PanoramaColour.Filter.None) {
            slider(
                y + 22,
                width,
                "strength",
                100,
                colour.strength,
                value -> settings.colour = new PanoramaColour(colour.filter, value),
                () -> settings.colour = null);
            y += 22;
        }
        if (LegacyBlur.available()) {
            GuiButton fades = button(y + 26, text("fades"), () -> page = Page.FADES, null);
            fades.enabled = legacy || custom;
            if (!fades.enabled) hints.put(fades, text("fadeRequires"));
        }
    }

    private void cycleBlur() {
        PanoramaBlur current = settings.blur();
        // Sliders can change without rebuilding this panel.
        if (current.type == PanoramaBlur.Type.BlurLegacy) radius = current.strength;
        else strength = current.strength;
        PanoramaBlur.Type next = switch (current.type) {
            case Vanilla -> PanoramaBlur.Type.Gaussian;
            case Gaussian -> PanoramaBlur.Type.Box;
            case Box -> LegacyBlur.available() ? PanoramaBlur.Type.BlurLegacy : PanoramaBlur.Type.Vanilla;
            case BlurLegacy -> PanoramaBlur.Type.Vanilla;
        };
        settings.blur = new PanoramaBlur(next, next == PanoramaBlur.Type.BlurLegacy ? radius : strength);
    }

    private void cycleGradient() {
        boolean custom = settings.gradient() && !settings.useLegacyGradient() && LegacyBlur.available();
        settings.gradient = !settings.gradient() || custom;
        settings.legacyGradient = custom;
    }

    private void cycleColour() {
        PanoramaColour current = settings.colour();
        PanoramaColour.Filter[] choices = PanoramaColour.Filter.values();
        settings.colour = new PanoramaColour(
            choices[(current.filter.ordinal() + 1) % choices.length],
            current.strength);
    }

    private void gradientStrip() {
        GL11.glPushMatrix();
        GL11.glTranslatef(X + 1, 121, 0);
        GL11.glRotatef(-90, 0, 0, 1);
        drawGradientRect(0, 0, 2, width - 2, settings.style().start | 0xFF000000, settings.style().end | 0xFF000000);
        GL11.glPopMatrix();
    }

    private void resetGradient() {
        settings.gradient = null;
        settings.legacyGradient = false;
    }

    private void gradient() {
        LegacyStyle style = settings.style();
        heading(54, text("legacyGradient"));
        fields.add(new Endpoint(true, 66));
        fields.add(new Endpoint(false, 114));
        slider(
            164,
            width,
            "angle",
            360,
            style.angle,
            value -> settings.editStyle().angle = value,
            () -> settings.editStyle().angle = PanoramaConfig.legacy.angle);
        button(
            188,
            text(style.rainbow ? "rainbowOn" : "rainbowOff"),
            () -> settings.editStyle().rainbow = !settings.style().rainbow,
            () -> settings.editStyle().rainbow = PanoramaConfig.legacy.rainbow);
    }

    private String sampleName(int factor) {
        return factor == 0 ? text("auto") : factor + "x";
    }

    private void resetSampling() {
        settings.editStyle().downsample = PanoramaConfig.legacy.downsample;
    }

    private void sampling() {
        heading(55, text("sample"));
        int y = 69;
        for (int factor : new int[] { 0, 1, 2, 4 }) {
            button(
                y,
                sampleName(factor),
                () -> settings.editStyle().downsample = factor,
                this::resetSampling).enabled = settings.style().downsample != factor;
            y += 23;
        }
    }

    private void fades(Runnable testFade) {
        LegacyStyle style = settings.style();
        slider(
            51,
            width,
            "in",
            2000,
            style.fadeIn,
            value -> settings.editStyle().fadeIn = value,
            () -> settings.editStyle().fadeIn = PanoramaConfig.legacy.fadeIn);
        slider(
            73,
            width,
            "out",
            2000,
            style.fadeOut,
            value -> settings.editStyle().fadeOut = value,
            () -> settings.editStyle().fadeOut = PanoramaConfig.legacy.fadeOut);
        int y = 96;
        if (settings.blur().type == PanoramaBlur.Type.BlurLegacy) {
            curves(y, true);
            y += 58;
        }
        if (settings.useLegacyGradient()) curves(y, false);
        half(0, 28, text("effectsBack"), this::back, null);
        hints.put(half(1, 28, text("test"), testFade, null), text("testFade"));
    }

    private void curves(int y, boolean blur) {
        heading(y, text(blur ? "blurCurve" : "backgroundCurve"));
        curveHints.put(y, text(blur ? "blurCurveHint" : "backgroundCurveHint"));
        LegacyStyle style = settings.style();
        for (LegacyStyle.Curve curve : LegacyStyle.Curve.values()) {
            GuiButton choice = half(
                curve.ordinal() % 2,
                y + 12 + 22 * (curve.ordinal() / 2),
                text(curve.name()),
                () -> setCurve(blur, curve),
                () -> setCurve(blur, blur ? PanoramaConfig.legacy.blurCurve : PanoramaConfig.legacy.backgroundCurve));
            hints.put(choice, text(curve.name() + "Hint"));
            choice.enabled = curve != (blur ? style.blurCurve : style.backgroundCurve);
        }
    }

    private void setCurve(boolean blur, LegacyStyle.Curve curve) {
        if (blur) settings.editStyle().blurCurve = curve;
        else settings.editStyle().backgroundCurve = curve;
    }

    private void heading(int y, String label) {
        labels.add(() -> drawCenteredString(font, label, X + width / 2, y, 0xFFFFFF));
    }

    private GuiButton half(int column, int y, String title, Runnable action, Runnable reset) {
        int left = (width - 2) / 2;
        return column == 0 ? button(X, y, left, title, action, reset)
            : button(X + left + 2, y, width - left - 2, title, action, reset);
    }

    private GuiButton button(int y, String title, Runnable action, Runnable reset) {
        return button(X, y, width, title, action, reset);
    }

    private GuiButton button(int x, int y, int w, String title, Runnable action, Runnable reset) {
        GuiButton button = new GuiButton(-1, x, y, w, 20, title);
        buttons.add(button);
        clicks.put(button, action);
        if (reset != null) resets.put(button, reset);
        return button;
    }

    private void slider(int y, int w, String label, int max, int value, IntConsumer change, Runnable reset) {
        GuiSlider slider = new GuiSlider(
            -1,
            X,
            y,
            w,
            20,
            text(label) + " ",
            "",
            0,
            max,
            value,
            false,
            true,
            control -> change.accept(control.getValueInt()));
        buttons.add(slider);
        resets.put(slider, reset);
    }

    private final class Endpoint {

        final boolean start;
        final int y;
        final GuiTextField field;

        Endpoint(boolean start, int y) {
            this.start = start;
            this.y = y;
            field = new GuiTextField(font, X + 58, y + 1, width - 59, 18);
            field.setMaxStringLength(7);
            refresh();
            slider(
                y + 22,
                width,
                "opacity",
                255,
                color() >>> 24,
                value -> opacity(value),
                () -> opacity(defaultColor() >>> 24));
        }

        int defaultColor() {
            return start ? PanoramaConfig.legacy.start : PanoramaConfig.legacy.end;
        }

        int color() {
            return start ? settings.style().start : settings.style().end;
        }

        void opacity(int value) {
            set((color() & 0xFFFFFF) | (value << 24));
        }

        void set(int value) {
            if (start) settings.editStyle().start = value;
            else settings.editStyle().end = value;
        }

        void refresh() {
            field.setTextColor(0xFFFFFF);
            field.setText(
                "#" + LegacyStyle.hex(color())
                    .substring(2));
        }

        void draw() {
            drawString(font, text(start ? "start" : "end"), X + 1, y + 6, 0xFFFFFF);
            drawRect(X + 34, y, X + 54, y + 20, PickerCompat.available() ? 0xFFA0A0A0 : 0xFF808080);
            drawRect(X + 35, y + 1, X + 53, y + 19, color() | 0xFF000000);
            field.drawTextBox();
        }

        void select() {
            field.setFocused(true);
            field.setCursorPosition(0);
            field.setSelectionPos(
                field.getText()
                    .length());
        }

        void key(char character, int key) {
            if (field.textboxKeyTyped(character, key)) {
                String value = field.getText()
                    .replaceFirst("^#", "");
                boolean valid = value.matches("[a-fA-F0-9]{6}");
                field.setTextColor(valid ? 0xFFFFFF : 0xFF5555);
                if (valid) set((color() & 0xFF000000) | Integer.parseInt(value, 16));
            }
        }
    }

    void tick() {
        for (Endpoint endpoint : fields) endpoint.field.updateCursorCounter();
    }

    void draw() {
        for (Runnable label : labels) label.run();
        for (Endpoint endpoint : fields) endpoint.draw();
    }

    boolean back() {
        if (page == Page.EFFECTS) return false;
        page = Page.EFFECTS;
        return true;
    }

    boolean key(char character, int key) {
        for (Endpoint e : fields) {
            if (!e.field.isFocused()) continue;
            if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN
                || key == Keyboard.KEY_NUMPADENTER
                || key == Keyboard.KEY_TAB) {
                e.field.setFocused(false);
                e.refresh();
                if (key == Keyboard.KEY_TAB) fields.get(e.start ? 1 : 0)
                    .select();
            } else e.key(character, key);
            return true;
        }
        return false;
    }

    boolean focus(PanoramaPreview owner, int x, int y, int button) {
        Endpoint selected = null;
        for (Endpoint e : fields) {
            boolean focused = e.field.isFocused();
            e.field.mouseClicked(x, y, button);
            if (focused && !e.field.isFocused()) e.refresh();
            if (e.field.isFocused() && !focused) selected = e;
            if (x >= X + 34 && x < X + 54 && y >= e.y && y < e.y + 20) {
                if (button == 1) {
                    e.set(e.defaultColor());
                    return true;
                }
                if (button == 0 && PickerCompat.available() && owner.pickColor(e.color(), e.start, e::set))
                    return false;
                selected = e;
            }
        }
        if (selected != null) selected.select();
        return false;
    }

    boolean click(GuiButton button, boolean reset) {
        Runnable action = (reset ? resets : clicks).get(button);
        if (action == null) return false;
        action.run();
        return true;
    }

    String hint(GuiButton button, int x, int y) {
        if (button != null) return hints.get(button);
        if (PickerCompat.available() && x >= X + 34 && x < X + 54) {
            for (Endpoint e : fields) if (y >= e.y && y < e.y + 20) return text("chooseColor");
        }
        if (x < X || x >= X + width) return null;
        for (Map.Entry<Integer, String> heading : curveHints.entrySet()) {
            if (y >= heading.getKey() - 1 && y < heading.getKey() + 10) return heading.getValue();
        }
        return null;
    }
}
