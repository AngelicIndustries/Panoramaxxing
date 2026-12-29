package industries.angelic.panoramaxxing.client;

import org.lwjgl.input.Mouse;

import com.google.gson.JsonObject;

/** Idle motion is a temporary offset from the opening view. Never save it as the camera. */
public final class IdleCamera {

    enum Setting {

        DELAY("delay", 0.15, 0, 60, " s"),
        INTENSITY("intensity", 0.6, 0, 10, ""),
        FREQUENCY("frequency", 0.16, 0.01, 2, " Hz"),
        FADE_IN("fadeIn", 5, 0, 20, " s"),
        FADE_OUT("fadeOut", 0.75, 0, 20, " s");

        final String key, unit;
        final double initial, min, max;

        Setting(String key, double initial, double min, double max, String unit) {
            this.key = key;
            this.initial = initial;
            this.min = min;
            this.max = max;
            this.unit = unit;
        }
    }

    static final class Options {

        private final double[] values = new double[Setting.values().length];

        Options() {
            for (Setting setting : Setting.values()) set(setting, setting.initial);
        }

        double get(Setting setting) {
            return values[setting.ordinal()];
        }

        void set(Setting setting, double value) {
            if (value >= setting.min && value <= setting.max) values[setting.ordinal()] = value;
        }

        boolean matches(Options other) {
            return other != null && java.util.Arrays.equals(values, other.values);
        }

        JsonObject json() {
            JsonObject result = new JsonObject();
            for (Setting setting : Setting.values()) result.addProperty(setting.key, get(setting));
            return result;
        }

        static Options read(JsonObject json) {
            Options options = new Options();
            for (Setting setting : Setting.values()) {
                if (json.has(setting.key) && json.get(setting.key)
                    .isJsonPrimitive()
                    && json.getAsJsonPrimitive(setting.key)
                        .isNumber())
                    options.set(
                        setting,
                        json.get(setting.key)
                            .getAsDouble());
            }
            return options;
        }
    }

    private static long input;
    private int mouseX, mouseY;
    private long last, seenInput;
    private double elapsed, lastAction, factor, target;
    float yaw, pitch;

    public static void activity() {
        input++;
    }

    void reset() {
        last = 0;
        elapsed = lastAction = factor = target = 0;
        yaw = pitch = 0;
    }

    void update(Options options, long now) {
        if (options == null) {
            reset();
            return;
        }
        int x = Mouse.getX(), y = Mouse.getY();
        boolean moved = x != mouseX || y != mouseY || seenInput != input;
        mouseX = x;
        mouseY = y;
        seenInput = input;
        if (last != 0) advance(options, (now - last) / 1_000_000_000.0, moved);
        last = now;
    }

    // Match An Extra Touch's CameraHandler, including letting a fade-out finish before restarting.
    void advance(Options options, double seconds, boolean moved) {
        if (seconds <= 0) return;
        boolean first = elapsed == 0;
        elapsed += seconds;
        if (first || moved) lastAction = elapsed;
        if (first) return;

        if (elapsed - lastAction < (float) options.get(Setting.DELAY)) target = 0;
        else if (factor == target) target = 1;

        double length = (float) options.get(target > 0 ? Setting.FADE_IN : Setting.FADE_OUT);
        double step = length > 0 ? seconds / length : 1;
        if (factor < target) factor = Math.min(factor + step, target);
        else if (factor > target) factor = Math.max(factor - step, target);

        float t = (float) (elapsed * (float) options.get(Setting.FREQUENCY));
        double scale = (float) options.get(Setting.INTENSITY) * Math.pow(factor, 3);
        pitch = (float) (SwayNoise.noise(t, 420) * scale);
        yaw = (float) (SwayNoise.noise(t, 1337) * scale);
    }
}
