package industries.angelic.panoramaxxing.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;

import com.google.common.io.ByteStreams;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import industries.angelic.panoramaxxing.Panoramaxxing;

/** Resource pack overrides are scoped to the six textures that supplied them. */
public final class PanoramaPack {

    public static final String FACE = "textures/gui/title/background/panorama_";
    static final ResourceLocation SETTINGS = new ResourceLocation(Panoramaxxing.MODID, "panorama.json");
    static final ResourceLocation MASK = new ResourceLocation(Panoramaxxing.MODID, CaptureVignette.FILE);
    static final PanoramaPack EMPTY = new PanoramaPack();
    static PanoramaPack loaded = EMPTY;

    final PanoramaSettings settings = new PanoramaSettings();
    private boolean mask;

    private PanoramaPack() {}

    static JsonObject settings(PanoramaSettings settings) {
        PanoramaFrame view = settings.frame;
        PanoramaBlur blur = settings.selectedBlur();
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        if (view != null) {
            JsonObject camera = new JsonObject();
            camera.addProperty("yaw", view.yaw);
            camera.addProperty("pitch", view.pitch);
            camera.addProperty("verticalFov", view.fov);
            root.add("camera", camera);
        }
        JsonObject rotation = new JsonObject();
        rotation.addProperty("speed", settings.speed());
        if (settings.idle != null) rotation.add("idleCamera", settings.idle.json());
        root.add("rotation", rotation);
        JsonObject appearance = new JsonObject();
        boolean legacy = blur.type == PanoramaBlur.Type.BlurLegacy;
        // Older readers still get a valid vanilla preset, including the zero-strength case.
        appearance.addProperty("blurType", legacy ? "Vanilla" : blur.type.name());
        appearance
            .addProperty("blurStrength", legacy && blur.strength != 0 ? PanoramaBlur.DEFAULT.strength : blur.strength);
        if (legacy) appearance.addProperty("blurLegacyRadius", blur.strength);
        if (legacy || settings.selectedLegacyGradient()) appearance.add(
            "blurLegacy",
            settings.style()
                .json());
        appearance.addProperty("gradient", settings.gradient());
        if (settings.selectedLegacyGradient()) appearance.addProperty("legacyGradient", true);
        appearance.addProperty("colourFilter", settings.colour().filter.name());
        appearance.addProperty("filterStrength", settings.colour().strength);
        root.add("appearance", appearance);
        return root;
    }

    private static double number(JsonObject object, String key, double min, double max) {
        JsonPrimitive value = object.getAsJsonPrimitive(key);
        if (value != null && value.isNumber()) {
            double n = value.getAsDouble();
            if (n >= min && n <= max) return n;
        }
        throw new IllegalArgumentException("Invalid " + key);
    }

    private static Boolean flag(JsonObject object, String key) {
        if (!object.has(key)) return null;
        JsonPrimitive value = object.getAsJsonPrimitive(key);
        if (!value.isBoolean()) throw new IllegalArgumentException("Invalid " + key);
        return value.getAsBoolean();
    }

    private static PanoramaPack read(InputStream input) {
        JsonObject root = new JsonParser()
            .parse(new InputStreamReader(ByteStreams.limit(input, 16384), StandardCharsets.UTF_8))
            .getAsJsonObject();
        number(root, "version", 1, 1);
        PanoramaPack pack = new PanoramaPack();
        if (root.has("camera")) {
            JsonObject camera = root.getAsJsonObject("camera");
            pack.settings.frame = new PanoramaFrame(
                (float) number(camera, "yaw", -Float.MAX_VALUE, Float.MAX_VALUE),
                (float) number(camera, "pitch", -90, 90),
                (float) number(camera, "verticalFov", 20, 120));
        }
        if (root.has("rotation")) {
            JsonObject rotation = root.getAsJsonObject("rotation");
            pack.settings.speed = number(rotation, "speed", -60, 60);
            if (rotation.has("idleCamera") && rotation.get("idleCamera")
                .isJsonObject()) pack.settings.idle = IdleCamera.Options.read(rotation.getAsJsonObject("idleCamera"));
        }
        if (root.has("appearance")) {
            JsonObject appearance = root.getAsJsonObject("appearance");
            if (appearance.has("blurStrength")) {
                double strength = number(appearance, "blurStrength", 0, 100);
                if (strength != Math.rint(strength))
                    throw new IllegalArgumentException("Expected integer blur strength");
                PanoramaBlur.Type type = appearance.has("blurType") ? PanoramaBlur.Type.valueOf(
                    appearance.get("blurType")
                        .getAsString())
                    : PanoramaBlur.DEFAULT.type;
                pack.settings.blur = new PanoramaBlur(type, (int) strength);
            } else if (Boolean.TRUE.equals(flag(appearance, "sharp"))) {
                pack.settings.blur = PanoramaBlur.OFF;
            }
            if (appearance.has("blurLegacyRadius")) {
                double radius = number(appearance, "blurLegacyRadius", -1, 100);
                if (radius == Math.rint(radius))
                    pack.settings.blur = new PanoramaBlur(PanoramaBlur.Type.BlurLegacy, (int) radius);
            }
            if (appearance.has("blurLegacy") && appearance.get("blurLegacy")
                .isJsonObject()) pack.settings.legacy = LegacyStyle.read(appearance.getAsJsonObject("blurLegacy"));
            pack.settings.gradient = flag(appearance, "gradient");
            pack.settings.legacyGradient = Boolean.TRUE.equals(flag(appearance, "legacyGradient"));
            if (appearance.has("colourFilter")) {
                try {
                    double strength = appearance.has("filterStrength") ? number(appearance, "filterStrength", 0, 100)
                        : 100;
                    if (strength != Math.rint(strength)) throw new IllegalArgumentException("Invalid filter strength");
                    PanoramaColour.Filter filter = PanoramaColour.Filter.valueOf(
                        appearance.get("colourFilter")
                            .getAsString());
                    pack.settings.colour = new PanoramaColour(filter, (int) strength);
                } catch (RuntimeException invalid) {
                    // A filter added by a newer version must not discard the rest of the pack.
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring unsupported panorama colour filter", invalid);
                }
            }
        }
        return pack;
    }

    private static IResourcePack owner(List<IResourcePack> packs, ResourceLocation path) {
        for (int i = packs.size() - 1; i >= 0; i--) {
            IResourcePack pack = packs.get(i);
            if (pack.resourceExists(path)) return pack;
        }
        return null;
    }

    public static void reload(List<IResourcePack> packs) {
        PanoramaBlur.reload();
        loaded = EMPTY;
        try {
            IResourcePack pack = owner(packs, new ResourceLocation(FACE + "0.png"));
            if (pack == null || !pack.resourceExists(SETTINGS)) return;
            for (int i = 1; i < 6; i++) {
                if (owner(packs, new ResourceLocation(FACE + i + ".png")) != pack) return;
            }
            try (InputStream input = pack.getInputStream(SETTINGS)) {
                PanoramaPack settings = read(input);
                settings.mask = owner(packs, MASK) == pack;
                loaded = settings;
            }
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid panorama pack settings", e);
        }
    }

    boolean bindMask() {
        if (!mask) return false;
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(MASK);
        return true;
    }
}
