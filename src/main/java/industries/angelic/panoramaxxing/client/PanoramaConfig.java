package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import cpw.mods.fml.client.config.GuiConfigEntries.NumberSliderEntry;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.panoramaxxing.Panoramaxxing;

public final class PanoramaConfig {

    private static final String CATEGORY = "panorama";
    private static final String PREFIX = Panoramaxxing.MODID + ".config.";
    private static final double DEFAULT_SPEED = 2.0;
    private static final int DEFAULT_PITCH = 15;
    private static final int DEFAULT_FOV = 70;
    private static Configuration config;
    private static Property selected, shuffle;

    static PanoramaColour colour = PanoramaColour.OFF;
    static PanoramaBlur blur = PanoramaBlur.DEFAULT;
    public static boolean titleGradient = true;
    public static boolean fluxLoadingPanorama;
    private static final Map<Integer, List<String>> dimensions = new HashMap<>();

    public static boolean hideSelfInFreecam = true;
    static double rotationSpeed = DEFAULT_SPEED;
    static int pitch = DEFAULT_PITCH;
    static int verticalFov = DEFAULT_FOV;

    static boolean showGalleryButton;
    static LegacyStyle legacy = new LegacyStyle();
    static boolean legacyGradient;
    private static final String STYLE = CATEGORY + ".blurlegacy";

    static boolean customCamera(double speed) {
        return speed != DEFAULT_SPEED || pitch != DEFAULT_PITCH || verticalFov != DEFAULT_FOV;
    }

    private PanoramaConfig() {}

    public static void init(File file) {
        LegacyBlur.connect();
        PickerCompat.connect();
        config = new Configuration(file);
        if (config.hasKey(CATEGORY, "sharpPanorama")) {
            Property legacy = config.getCategory(CATEGORY)
                .remove("sharpPanorama");
            if (!config.hasKey(CATEGORY, "blurStrength") && legacy.getBoolean(false)) {
                config.get(CATEGORY, "blurStrength", PanoramaBlur.DEFAULT.strength)
                    .setValue(0);
            }
        }
        config.setCategoryPropertyOrder(
            CATEGORY,
            new ArrayList<>(
                Arrays.asList(
                    "showGalleryButton",
                    "blurStrength",
                    "blurType",
                    "colourFilter",
                    "filterStrength",
                    "titleGradient",
                    "rotationSpeed",
                    "pitch",
                    "verticalFov",
                    "fluxLoadingPanorama",
                    "dimensionPanoramas",
                    "menuPanorama",
                    "shuffleFavourites",
                    "hideSelfInFreecam")));
        sync();
        PanoramaGradient.connectAngelLib();
        FMLCommonHandler.instance()
            .bus()
            .register(new PanoramaConfig());
    }

    static ConfigCategory category() {
        selected.setValidValues(
            MenuPanorama.choices()
                .toArray(new String[0]));
        return config.getCategory(CATEGORY);
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (!Panoramaxxing.MODID.equals(event.modID)) return;
        boolean wasVisible = showGalleryButton;
        sync();
        if (wasVisible != showGalleryButton) MenuLayout.invalidateControls();
    }

    static boolean shuffleEnabled() {
        return shuffle != null && shuffle.getBoolean(false);
    }

    static void toggleShuffle() {
        shuffle.setValue(!shuffleEnabled());
        config.save();
    }

    static String selection() {
        return selected == null ? MenuPanorama.DEFAULT : selected.getString();
    }

    static void select(String name) {
        selected.setValue(name);
        config.save();
    }

    private static void sync() {
        selected = config
            .get(
                CATEGORY,
                "menuPanorama",
                MenuPanorama.DEFAULT,
                "Choose a local capture. An enabled panorama resource pack takes priority.")
            .setLanguageKey(PREFIX + "menuPanorama");
        shuffle = config.get(
            CATEGORY,
            "shuffleFavourites",
            false,
            "Choose a different favourite panorama when Minecraft starts. With no favourites, keep the current panorama.")
            .setLanguageKey(PREFIX + "shuffleFavourites");
        showGalleryButton = config.getBoolean(
            "showGalleryButton",
            CATEGORY,
            true,
            "Show the painting button beside Language on the main menu.",
            PREFIX + "showGalleryButton");
        int strength = slider(
            "blurStrength",
            PanoramaBlur.DEFAULT.strength,
            0,
            100,
            "Zero renders at display resolution without blur. Vanilla at 50 keeps the original menu renderer.");
        Property type = config
            .get(
                CATEGORY,
                "blurType",
                PanoramaBlur.DEFAULT.type.name(),
                "Choose Vanilla, Gaussian, Box or optional BlurLegacy. Zero strength disables blur.")
            .setLanguageKey(PREFIX + "blurType");
        boolean offerLegacy = LegacyBlur.available() || PanoramaBlur.Type.BlurLegacy.name()
            .equals(type.getString());
        type.setValidValues(
            Arrays.stream(PanoramaBlur.Type.values())
                .filter(t -> offerLegacy || t != PanoramaBlur.Type.BlurLegacy)
                .map(Enum::name)
                .toArray(String[]::new));
        try {
            PanoramaBlur.Type preset = PanoramaBlur.Type.valueOf(type.getString());
            Property old = config.getCategory(CATEGORY)
                .remove("useBlurLegacyRadius");
            if (old != null && old.getBoolean(true) && preset == PanoramaBlur.Type.BlurLegacy && strength > 0) {
                strength = LegacyStyle.DEFAULT_RADIUS;
                config.getCategory(CATEGORY)
                    .get("blurStrength")
                    .setValue(strength);
            }
            blur = new PanoramaBlur(preset, strength);
        } catch (IllegalArgumentException invalid) {
            type.setValue(PanoramaBlur.DEFAULT.type.name());
            blur = new PanoramaBlur(PanoramaBlur.DEFAULT.type, strength);
        }
        Property filter = config
            .get(
                CATEGORY,
                "colourFilter",
                PanoramaColour.Filter.None.name(),
                "Colour filter for the panorama background. Menu text and buttons keep their colours.")
            .setValidValues(
                Arrays.stream(PanoramaColour.Filter.values())
                    .map(Enum::name)
                    .toArray(String[]::new))
            .setLanguageKey(PREFIX + "colourFilter");
        int amount = slider("filterStrength", 100, 0, 100, "Blend the colour filter with the original panorama.");
        try {
            colour = new PanoramaColour(PanoramaColour.Filter.valueOf(filter.getString()), amount);
        } catch (IllegalArgumentException invalid) {
            filter.setValue(PanoramaColour.Filter.None.name());
            colour = new PanoramaColour(PanoramaColour.Filter.None, amount);
        }
        titleGradient = config.getBoolean(
            "titleGradient",
            CATEGORY,
            true,
            "Show the white and black gradients on menu and loading panoramas. Overrides AngelLib's milkyPanorama.",
            PREFIX + "titleGradient");
        Property speed = config.get(
            CATEGORY,
            "rotationSpeed",
            DEFAULT_SPEED,
            "Degrees per second (-60 to 60). Zero stops rotation. Negative values reverse it. Reset all three camera settings for vanilla motion.",
            -60.0,
            60.0)
            .setLanguageKey(PREFIX + "rotationSpeed");
        double value = speed.getDouble();
        rotationSpeed = Double.isFinite(value) ? Math.max(-60.0, Math.min(60.0, value)) : DEFAULT_SPEED;
        if (value != rotationSpeed) speed.setValue(rotationSpeed);
        pitch = slider("pitch", DEFAULT_PITCH, -90, 90, "Tilt in degrees. Positive looks down, negative looks up.");
        verticalFov = slider("verticalFov", DEFAULT_FOV, 20, 120, "Vertical field of view in degrees.");
        fluxLoadingPanorama = config.getBoolean(
            "fluxLoadingPanorama",
            CATEGORY,
            false,
            "Show the moving menu panorama instead of the saved screenshot when FluxLoading opens a world. Keeps save thumbnails.",
            PREFIX + "fluxLoadingPanorama");
        readDimensions();
        hideSelfInFreecam = config.getBoolean(
            "hideSelfInFreecam",
            CATEGORY,
            true,
            "Hide your own player in captures from a detached camera or tripod. Leaves the live view unchanged.",
            PREFIX + "hideSelfInFreecam");
        if (LegacyBlur.available()) {
            config.getCategory(STYLE)
                .setLanguageKey(PREFIX + "blurLegacy");
            legacyGradient = config.getBoolean(
                "gradient",
                STYLE,
                false,
                "Use the custom gradient when the panorama gradient is enabled.",
                PREFIX + "legacyGradient");
            legacy = readStyle();
        } else if (config.hasCategory(STYLE)) config.getCategory(STYLE)
            .setShowInGui(false);
        if (config.hasChanged()) config.save();
    }

    public static String dimensionPanorama(int dimension) {
        List<String> choices = dimensionChoices(dimension);
        return choices.isEmpty() ? null : choices.get(0);
    }

    static List<String> dimensionChoices(int id) {
        return dimensions.getOrDefault(id, Collections.emptyList());
    }

    static Map<Integer, List<String>> dimensionDraft() {
        Map<Integer, List<String>> draft = new HashMap<>();
        dimensions.forEach((id, choices) -> draft.put(id, new ArrayList<>(choices)));
        return draft;
    }

    static void saveDimensions(Map<Integer, List<String>> draft) {
        Set<Integer> changed = new TreeSet<>(dimensions.keySet());
        changed.addAll(draft.keySet());
        changed.removeIf(id -> dimensionChoices(id).equals(draft.getOrDefault(id, Collections.emptyList())));
        if (changed.isEmpty()) return;

        Property property = config.getCategory(CATEGORY)
            .get("dimensionPanoramas");
        List<String> lines = new ArrayList<>();
        // Preserve comments, unknown IDs and hand-edited lines for every untouched destination.
        for (String line : property.getStringList()) {
            Integer id = mappingId(line);
            if (id == null || !changed.contains(id)) lines.add(line);
        }
        for (int id : changed) {
            for (String name : draft.getOrDefault(id, Collections.emptyList())) lines.add(id + "=" + name);
        }
        property.setValues(lines.toArray(new String[0]));
        readDimensions();
        config.save();
    }

    static List<Integer> dimensionsUsing(String name) {
        List<Integer> ids = new ArrayList<>();
        dimensions.forEach((id, assigned) -> { if (assigned.contains(name)) ids.add(id); });
        ids.sort(null);
        return ids;
    }

    static void forget(String name) {
        if (name.equals(selection())) selected.setValue(MenuPanorama.DEFAULT);
        Property property = config.getCategory(CATEGORY)
            .get("dimensionPanoramas");
        String[] mappings = property.getStringList();
        String[] remaining = Arrays.stream(mappings)
            .filter(
                line -> line.indexOf('=') < 1 || !line.substring(line.indexOf('=') + 1)
                    .trim()
                    .equals(name))
            .toArray(String[]::new);
        if (remaining.length != mappings.length) {
            property.setValues(remaining);
            readDimensions();
        }
        if (config.hasChanged()) config.save();
    }

    private static void readDimensions() {
        String[] mappings = config.get(
            CATEGORY,
            "dimensionPanoramas",
            new String[0],
            "FluxLoading on dimension changes only. One destination ID=capture folder per line, e.g. -1=Nether. Repeat an ID for random selection. Leave empty to use pack defaults.")
            .setLanguageKey(PREFIX + "dimensionPanoramas")
            .getStringList();
        dimensions.clear();
        for (String mapping : mappings) {
            Integer id = mappingId(mapping);
            if (id == null) continue;
            String name = mapping.substring(mapping.indexOf('=') + 1)
                .trim();
            if (!PanoramaFiles.validName(name)) continue;
            List<String> choices = dimensions.computeIfAbsent(id, unused -> new ArrayList<>());
            if (!choices.contains(name)) choices.add(name);
        }
    }

    private static Integer mappingId(String mapping) {
        int split = mapping.indexOf('=');
        if (split < 1) return null;
        try {
            return Integer.valueOf(
                mapping.substring(0, split)
                    .trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static LegacyStyle readStyle() {
        LegacyStyle result = new LegacyStyle();
        Property scale = config.get(STYLE, "downsample", "Auto", "Render resolution for the blur pass.")
            .setValidValues(new String[] { "Auto", "1x", "2x", "4x" })
            .setLanguageKey(PREFIX + "downsample");
        switch (scale.getString()) {
            case "1x":
                result.downsample = 1;
                break;
            case "2x":
                result.downsample = 2;
                break;
            case "4x":
                result.downsample = 4;
                break;
            default:
                scale.setValue("Auto");
        }
        result.start = argb("gradientStartColor", result.start);
        result.end = argb("gradientEndColor", result.end);
        result.angle = slider(STYLE, "gradientRotation", 0, 0, 360, "Gradient angle in degrees.");
        result.rainbow = config.getBoolean(
            "rainbowMode",
            STYLE,
            false,
            "Cycle colours and keep each endpoint's opacity.",
            PREFIX + "rainbowMode");
        result.fadeIn = slider(STYLE, "fadeTime", result.fadeIn, 0, 2000, "Fade in duration in milliseconds.");
        result.fadeOut = slider(STYLE, "fadeOutTime", result.fadeOut, 0, 2000, "Fade out duration in milliseconds.");
        result.blurCurve = curve("blurAnimationCurve");
        result.backgroundCurve = curve("backgroundAnimationCurve");
        return result;
    }

    private static int argb(String name, int fallback) {
        Property p = config.get(STYLE, name, LegacyStyle.hex(fallback), "Eight hex digits in AARRGGBB order.")
            .setLanguageKey(PREFIX + name)
            .setValidationPattern(java.util.regex.Pattern.compile("[a-fA-F0-9]{8}"));
        PickerCompat.configure(p);
        try {
            return LegacyStyle.color(p.getString());
        } catch (IllegalArgumentException invalid) {
            p.setValue(LegacyStyle.hex(fallback));
            return fallback;
        }
    }

    private static LegacyStyle.Curve curve(String name) {
        Property p = config.get(STYLE, name, LegacyStyle.Curve.SINE.name(), "Transition easing.")
            .setLanguageKey(PREFIX + name)
            .setValidValues(
                Arrays.stream(LegacyStyle.Curve.values())
                    .map(Enum::name)
                    .toArray(String[]::new));
        try {
            return LegacyStyle.Curve.valueOf(p.getString());
        } catch (IllegalArgumentException invalid) {
            p.setValue("SINE");
            return LegacyStyle.Curve.SINE;
        }
    }

    private static int slider(String name, int initial, int min, int max, String comment) {
        return slider(CATEGORY, name, initial, min, max, comment);
    }

    private static int slider(String category, String name, int initial, int min, int max, String comment) {
        Property property = config.get(category, name, initial, comment, min, max)
            .setLanguageKey(PREFIX + name)
            .setConfigEntryClass(NumberSliderEntry.class);
        int value = Math.max(min, Math.min(max, property.getInt()));
        if (value != property.getInt()) property.setValue(value);
        return value;
    }
}
