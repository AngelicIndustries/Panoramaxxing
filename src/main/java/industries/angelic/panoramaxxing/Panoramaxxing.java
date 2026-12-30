package industries.angelic.panoramaxxing;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import industries.angelic.panoramaxxing.client.PanoramaCapture;
import industries.angelic.panoramaxxing.client.PanoramaConfig;

@Mod(
    modid = Panoramaxxing.MODID,
    name = "Panoramaxxing",
    version = Tags.VERSION,
    guiFactory = "industries.angelic.panoramaxxing.client.ConfigGuiFactory",
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:unimixins",
    customProperties = { @Mod.CustomProperty(k = "license", v = "LGPLv3"),
        @Mod.CustomProperty(k = "issueTrackerUrl", v = "https://github.com/AngelicIndustries/Panoramaxxing/issues"),
        @Mod.CustomProperty(k = "iconFile", v = "assets/panoramaxxing/logo.png"),
        @Mod.CustomProperty(k = "backgroundFile", v = "assets/panoramaxxing/background.png") })
public final class Panoramaxxing {

    public static final String MODID = "panoramaxxing";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide()
            .isClient()) PanoramaConfig.init(event.getSuggestedConfigurationFile());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide()
            .isClient()) PanoramaCapture.init();
    }
}
