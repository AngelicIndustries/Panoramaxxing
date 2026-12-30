package industries.angelic.panoramaxxing.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.TransformerExclusions("industries.angelic.panoramaxxing.core")
public final class EarlyMixinLoader implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.panoramaxxing.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        if (!FMLLaunchHandler.side()
            .isClient()) return Collections.emptyList();
        List<String> mixins = new ArrayList<>();
        mixins.add("minecraft.MixinGuiMainMenu");
        mixins.add("minecraft.MixinGalleryFrameRate");
        mixins.add("minecraft.MixinDimensionTransfer");
        mixins.add("minecraft.MixinResourceReload");
        mixins.add("minecraft.AccessorResourcePackEntry");
        mixins.add("minecraft.AccessorGuiAchievement");
        mixins.add("minecraft.MixinGuiChat");
        mixins.add("minecraft.AccessorGuiMainMenu");
        mixins.add("minecraft.AccessorMinecraft");
        mixins.add("minecraft.MixinScreenshotKey");
        mixins.add("minecraft.MixinEntityRenderer");
        mixins.add("minecraft.MixinRenderManager");
        if (loadedCoreMods.contains("com.falsepattern.falsetweaks.asm.CoreLoadingPlugin")) {
            mixins.add("minecraft.AccessorClippingHelper");
            mixins.add("minecraft.MixinCaptureFrustum");
        }
        if (loadedCoreMods.contains("com.gtnewhorizons.angelica.loading.AngelicaTweaker")) {
            mixins.add("angelica.MixinCeleritasWorldRenderer");
            mixins.add("minecraft.MixinTerrainCapture");
            mixins.add("angelica.MixinRenderTargets");
            mixins.add("angelica.MixinShaderTimer");
            mixins.add("angelica.MixinSystemTimeUniforms");
            mixins.add("angelica.MixinProgramSource");
        } else if (loadedCoreMods.contains("com.ventooth.beddium.asm.CoreLoadingPlugin")) {
            mixins.add("minecraft.MixinTerrainCapture");
        }
        return mixins;
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
