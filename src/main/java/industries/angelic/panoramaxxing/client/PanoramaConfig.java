package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;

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
    private static Property selected;

    public static boolean sharpPanorama;
    public static boolean titleGradient = true;
    public static boolean fluxLoadingPanorama;
    public static boolean hideSelfInFreecam = true;
    static double rotationSpeed = DEFAULT_SPEED;
    static int pitch = DEFAULT_PITCH;
    static int verticalFov = DEFAULT_FOV;

    static boolean customCamera() {
        return customCamera(sharpPanorama, rotationSpeed);
    }

    static boolean customCamera(boolean sharp, double speed) {
        return sharp || speed != DEFAULT_SPEED || pitch != DEFAULT_PITCH || verticalFov != DEFAULT_FOV;
    }

    private PanoramaConfig() {}

    public static void init(File file) {
        config = new Configuration(file);
        config.setCategoryPropertyOrder(
            CATEGORY,
            new ArrayList<>(
                Arrays.asList(
                    "sharpPanorama",
                    "titleGradient",
                    "rotationSpeed",
                    "pitch",
                    "verticalFov",
                    "fluxLoadingPanorama",
                    "menuPanorama",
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
        if (Panoramaxxing.MODID.equals(event.modID)) sync();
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
                "Choose a saved capture. Default restores the resource pack or Custom Main Menu scene.")
            .setLanguageKey(PREFIX + "menuPanorama");
        sharpPanorama = config.getBoolean(
            "sharpPanorama",
            CATEGORY,
            false,
            "Render at display resolution. Turn off to keep the original panorama blur.",
            PREFIX + "sharpPanorama");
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
            "Degrees per second (-60 to 60). Zero stops rotation. Negative values reverse it. Reset all three camera settings for vanilla motion with blur.",
            -60.0,
            60.0)
            .setLanguageKey(PREFIX + "rotationSpeed");
        double value = speed.getDouble();
        rotationSpeed = Double.isFinite(value) ? Math.max(-60.0, Math.min(60.0, value)) : DEFAULT_SPEED;
        if (value != rotationSpeed) speed.setValue(rotationSpeed);
        pitch = angle("pitch", DEFAULT_PITCH, -90, 90, "Tilt in degrees. Positive looks down, negative looks up.");
        verticalFov = angle("verticalFov", DEFAULT_FOV, 20, 120, "Vertical field of view in degrees.");
        fluxLoadingPanorama = config.getBoolean(
            "fluxLoadingPanorama",
            CATEGORY,
            false,
            "Show the moving menu panorama instead of the saved screenshot when FluxLoading opens a world. Keeps save thumbnails.",
            PREFIX + "fluxLoadingPanorama");
        hideSelfInFreecam = config.getBoolean(
            "hideSelfInFreecam",
            CATEGORY,
            true,
            "Hide your own player in captures from a detached camera or tripod. Leaves the live view unchanged.",
            PREFIX + "hideSelfInFreecam");
        if (config.hasChanged()) config.save();
    }

    private static int angle(String name, int initial, int min, int max, String comment) {
        Property property = config.get(CATEGORY, name, initial, comment, min, max)
            .setLanguageKey(PREFIX + name)
            .setConfigEntryClass(NumberSliderEntry.class);
        int value = Math.max(min, Math.min(max, property.getInt()));
        if (value != property.getInt()) property.setValue(value);
        return value;
    }
}
