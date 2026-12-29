package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;

/** Per-panorama overrides. Missing values follow the menu configuration. */
final class PanoramaSettings {

    static final String FILE = "frame.properties";
    PanoramaFrame frame;
    PanoramaBlur blur;
    PanoramaColour colour;
    Double speed;
    IdleCamera.Options idle;
    Boolean gradient;
    boolean legacyGradient;
    LegacyStyle legacy;

    LegacyStyle style() {
        return legacy == null ? PanoramaConfig.legacy : legacy;
    }

    LegacyStyle editStyle() {
        if (legacy == null) legacy = LegacyStyle.read(style().json());
        return legacy;
    }

    PanoramaSettings copy() {
        PanoramaSettings copy = new PanoramaSettings();
        copy.frame = frame;
        copy.blur = blur;
        copy.colour = colour;
        copy.speed = speed;
        if (idle != null) copy.idle = IdleCamera.Options.read(idle.json());
        copy.gradient = gradient;
        copy.legacyGradient = legacyGradient;
        if (legacy != null) copy.legacy = LegacyStyle.read(legacy.json());
        return copy;
    }

    boolean differsFrom(PanoramaSettings saved) {
        // Called every frame by the editor. Compare values without serialising the draft.
        return (frame != saved.frame && (frame == null || saved.frame == null
            || frame.yaw != saved.frame.yaw
            || frame.pitch != saved.frame.pitch
            || frame.fov != saved.frame.fov))
            || (blur != saved.blur && (blur == null || saved.blur == null
                || blur.type != saved.blur.type
                || blur.strength != saved.blur.strength))
            || (colour != saved.colour && (colour == null || saved.colour == null
                || colour.filter != saved.colour.filter
                || colour.strength != saved.colour.strength))
            || !Objects.equals(gradient, saved.gradient)
            || legacyGradient != saved.legacyGradient
            || (legacy != saved.legacy && (legacy == null || !legacy.matches(saved.legacy)))
            || (idle != saved.idle && (idle == null || !idle.matches(saved.idle)))
            || !Objects.equals(speed, saved.speed);
    }

    PanoramaBlur selectedBlur() {
        return blur == null ? PanoramaConfig.blur : blur;
    }

    PanoramaBlur blur() {
        PanoramaBlur selected = selectedBlur();
        if (selected.type == PanoramaBlur.Type.BlurLegacy && !LegacyBlur.available())
            return selected.strength == 0 ? PanoramaBlur.OFF : PanoramaBlur.DEFAULT;
        return selected;
    }

    PanoramaColour colour() {
        return colour == null ? PanoramaConfig.colour : colour;
    }

    double speed() {
        return speed == null ? PanoramaConfig.rotationSpeed : speed;
    }

    boolean useLegacyGradient() {
        return selectedLegacyGradient() && LegacyBlur.available();
    }

    boolean selectedLegacyGradient() {
        return gradient == null ? PanoramaConfig.titleGradient && PanoramaConfig.legacyGradient : legacyGradient;
    }

    boolean gradient() {
        return gradient == null ? PanoramaConfig.titleGradient : gradient;
    }

    static PanoramaSettings read(File directory) {
        PanoramaSettings saved = new PanoramaSettings();
        Path path = directory.toPath()
            .resolve(FILE);
        if (!Files.isRegularFile(path)) return saved;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            values.load(in);
            if (values.containsKey("speed")) {
                double speed = Double.parseDouble(values.getProperty("speed"));
                if (!(speed >= -60 && speed <= 60)) throw new IllegalArgumentException("Invalid rotation speed");
                saved.speed = speed;
            }
            if (values.containsKey("idleCamera")) {
                try {
                    saved.idle = IdleCamera.Options.read(
                        new com.google.gson.JsonParser().parse(values.getProperty("idleCamera"))
                            .getAsJsonObject());
                } catch (RuntimeException e) {
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring invalid idle camera in {}", path, e);
                }
            }
            if (values.containsKey("gradient")) {
                String gradient = values.getProperty("gradient");
                if (!"true".equals(gradient) && !"false".equals(gradient))
                    throw new IllegalArgumentException("Invalid gradient");
                saved.gradient = Boolean.valueOf(gradient);
                saved.legacyGradient = saved.gradient && Boolean.parseBoolean(values.getProperty("legacyGradient"));
            }
            if (values.containsKey("blurStrength")) {
                saved.blur = new PanoramaBlur(
                    PanoramaBlur.Type.valueOf(values.getProperty("blurType", "Vanilla")),
                    Integer.parseInt(values.getProperty("blurStrength")));
            }
            if (values.containsKey("colourFilter")) {
                try {
                    saved.colour = new PanoramaColour(
                        PanoramaColour.Filter.valueOf(values.getProperty("colourFilter")),
                        Integer.parseInt(values.getProperty("filterStrength", "100")));
                } catch (IllegalArgumentException invalid) {
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring invalid colour filter in {}", path, invalid);
                }
            }
            if (values.containsKey("blurLegacy")) {
                try {
                    saved.legacy = LegacyStyle.read(
                        new com.google.gson.JsonParser().parse(values.getProperty("blurLegacy"))
                            .getAsJsonObject());
                } catch (RuntimeException e) {
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring invalid Blur Legacy settings in {}", path, e);
                }
            }
            if (!values.containsKey("yaw")) return saved;
            float yaw = Float.parseFloat(values.getProperty("yaw", ""));
            float pitch = Float.parseFloat(values.getProperty("pitch", ""));
            float fov = Float.parseFloat(values.getProperty("fov", ""));
            if (Float.isFinite(yaw) && pitch >= -90 && pitch <= 90 && fov >= 20 && fov <= 120) {
                saved.frame = new PanoramaFrame(yaw, pitch, fov);
                return saved;
            }
            throw new IllegalArgumentException("Camera outside supported range");
        } catch (IOException | IllegalArgumentException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid frame {}", path, e);
            return saved;
        }
    }

    void write(File directory) throws IOException {
        Path root = directory.toPath();
        Path path = root.resolve(FILE);
        if (frame == null && blur == null
            && colour == null
            && speed == null
            && idle == null
            && gradient == null
            && legacy == null) {
            Files.deleteIfExists(path);
            return;
        }
        Path temp = Files.createTempFile(root, "frame-", ".tmp");
        try {
            String data = frame == null ? ""
                : "yaw=" + frame.yaw + "\npitch=" + frame.pitch + "\nfov=" + frame.fov + "\n";
            if (blur != null) data += "blurType=" + blur.type.name() + "\nblurStrength=" + blur.strength + "\n";
            if (colour != null)
                data += "colourFilter=" + colour.filter.name() + "\nfilterStrength=" + colour.strength + "\n";
            if (speed != null) data += "speed=" + speed + "\n";
            if (idle != null) data += "idleCamera=" + idle.json() + "\n";
            if (gradient != null) data += "gradient=" + gradient + "\n";
            if (legacyGradient) data += "legacyGradient=true\n";
            if (legacy != null) data += "blurLegacy=" + legacy.json() + "\n";
            Files.write(temp, data.getBytes(StandardCharsets.US_ASCII));
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
