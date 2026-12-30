package industries.angelic.panoramaxxing.client;

import com.google.gson.JsonObject;

/** Idle motion is a temporary offset from the opening view. Never save it as the camera. */
final class IdleCamera {

    enum Setting {

        DELAY("delay", 0.15, 0, 60, " s"),
        INTENSITY("intensity", 0.6, 0, 10, ""),
        FREQUENCY("frequency", 0.16, 0.01, 2, " Hz"),
        FADE_IN("fadeIn", 5, 0, 20, " s");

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

    private boolean running;
    private long started;
    float yaw, pitch;

    void reset() {
        running = false;
        yaw = pitch = 0;
    }

    void update(Options options, long now) {
        if (options == null) {
            reset();
            return;
        }
        if (!running) {
            started = now;
            running = true;
        }

        // Anchor the delay and fade to playback so frame rate and menu input cannot restart them.
        double elapsed = (now - started) / 1_000_000_000.0;
        double active = elapsed - options.get(Setting.DELAY);
        if (active < 0) {
            yaw = pitch = 0;
            return;
        }
        double length = options.get(Setting.FADE_IN);
        double factor = length == 0 ? 1 : Math.min(1, active / length);
        float t = (float) (elapsed * (float) options.get(Setting.FREQUENCY));
        double scale = (float) options.get(Setting.INTENSITY) * Math.pow(factor, 3);
        pitch = (float) (SwayNoise.noise(t, 420) * scale);
        yaw = (float) (SwayNoise.noise(t, 1337) * scale);
    }
}
