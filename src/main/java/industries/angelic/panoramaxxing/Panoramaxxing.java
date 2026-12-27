package industries.angelic.panoramaxxing;

import cpw.mods.fml.common.Mod;

@Mod(
    modid = Panoramaxxing.MODID,
    name = "Panoramaxxing",
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:unimixins",
    customProperties = { @Mod.CustomProperty(k = "license", v = "LGPLv3"),
        @Mod.CustomProperty(k = "issueTrackerUrl", v = "https://github.com/AngelicIndustries/Panoramaxxing/issues") })
public final class Panoramaxxing {

    public static final String MODID = "panoramaxxing";
}
