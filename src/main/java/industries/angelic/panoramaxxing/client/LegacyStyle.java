package industries.angelic.panoramaxxing.client;

import java.util.Locale;

import org.apache.logging.log4j.LogManager;

import com.google.gson.JsonObject;

/** The visual options travel with the panorama. Screen exclusions belong to Blur Legacy. */
final class LegacyStyle {

    static final int DEFAULT_RADIUS = 12;

    enum Curve {

        LINEAR,
        SINE,
        QUAD,
        CUBIC;

    }

    int downsample;
    int start = 0x75000000, end = 0x75000000;
    int angle;
    boolean rainbow;
    int fadeIn = 200, fadeOut = 200;
    Curve blurCurve = Curve.SINE, backgroundCurve = Curve.SINE;

    static String hex(int argb) {
        return String.format(Locale.ROOT, "%08X", argb);
    }

    boolean matches(LegacyStyle other) {
        return other != null && downsample == other.downsample
            && start == other.start
            && end == other.end
            && angle == other.angle
            && rainbow == other.rainbow
            && fadeIn == other.fadeIn
            && fadeOut == other.fadeOut
            && blurCurve == other.blurCurve
            && backgroundCurve == other.backgroundCurve;
    }

    JsonObject json() {
        JsonObject out = new JsonObject();
        out.addProperty("downsample", downsample);
        out.addProperty("gradientStartColor", hex(start));
        out.addProperty("gradientEndColor", hex(end));
        out.addProperty("gradientRotation", angle);
        out.addProperty("rainbowMode", rainbow);
        out.addProperty("fadeTime", fadeIn);
        out.addProperty("fadeOutTime", fadeOut);
        out.addProperty("blurAnimationCurve", blurCurve.name());
        out.addProperty("backgroundAnimationCurve", backgroundCurve.name());
        return out;
    }

    static LegacyStyle read(JsonObject json) {
        if (json == null) return null;
        LegacyStyle result = new LegacyStyle();
        try {
            result.downsample = number(json, "downsample", 0, 4);
            if (result.downsample == 3) result.downsample = 2;
            if (json.has("gradientStartColor")) result.start = color(
                json.get("gradientStartColor")
                    .getAsString());
            if (json.has("gradientEndColor")) result.end = color(
                json.get("gradientEndColor")
                    .getAsString());
            result.angle = number(json, "gradientRotation", 0, 360);
            result.rainbow = json.has("rainbowMode") && json.get("rainbowMode")
                .getAsBoolean();
            result.fadeIn = number(json, "fadeTime", 200, 2000);
            result.fadeOut = number(json, "fadeOutTime", 200, 2000);
            if (json.has("blurAnimationCurve")) result.blurCurve = Curve.valueOf(
                json.get("blurAnimationCurve")
                    .getAsString());
            if (json.has("backgroundAnimationCurve")) result.backgroundCurve = Curve.valueOf(
                json.get("backgroundAnimationCurve")
                    .getAsString());
            return result;
        } catch (RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid Blur Legacy appearance", e);
            return null;
        }
    }

    static int color(String value) {
        if (!value.matches("[0-9a-fA-F]{8}")) throw new IllegalArgumentException("Expected AARRGGBB");
        return (int) Long.parseLong(value, 16);
    }

    private static int number(JsonObject json, String key, int fallback, int max) {
        if (!json.has(key)) return fallback;
        int n = Integer.parseInt(
            json.get(key)
                .getAsString());
        if (n < 0 || n > max) throw new IllegalArgumentException(key);
        return n;
    }
}
