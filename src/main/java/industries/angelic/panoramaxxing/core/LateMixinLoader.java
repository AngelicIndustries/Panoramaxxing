package industries.angelic.panoramaxxing.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import cpw.mods.fml.relauncher.FMLLaunchHandler;

@LateMixin
public final class LateMixinLoader implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.panoramaxxing.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        if (!FMLLaunchHandler.side()
            .isClient()) return Collections.emptyList();
        List<String> mixins = new ArrayList<>();
        if (loadedMods.contains("CustomMainMenu") || loadedMods.contains("custommainmenu")) {
            mixins.add("custommainmenu.MixinGuiCustom");
            mixins.add("custommainmenu.AccessorPanorama");
            mixins.add("custommainmenu.AccessorActionOpenGUI");
        }
        if (loadedMods.contains("angelica")) mixins.add("angelica.MixinPanoramaRenderer");
        if (loadedMods.contains("anextratouch")) mixins.add("anextratouch.MixinBreathHandler");
        if (loadedMods.contains("fluxloading")) mixins.add("fluxloading.MixinWorldLoadingScreenOverhaul");
        if (loadedMods.contains("angellib")) {
            mixins.add("angellib.MixinLegacyPanoramaOverlay");
        } else if (loadedMods.contains("clearmybackground")) {
            mixins.add("clearmybackground.MixinClientHelper");
        }
        if (loadedMods.contains("wawelauth")) {
            mixins.add("wawelauth.MixinAccountManagerScreen");
            if (loadedMods.contains("clearmybackground")) mixins.add("clearmybackground.AccessorClientHelper");
        }
        if (loadedMods.contains("vintage-resourcify")) {
            mixins.add("vintageresourcify.MixinPalette");
            if (!loadedMods.contains("clearmybackground")) mixins.add("vintageresourcify.MixinVanillaPanoramaBackdrop");
        }
        return mixins;
    }
}
