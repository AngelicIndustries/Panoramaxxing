package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;

import com.tttsaurus.fluxloading.core.WorldLoadingScreenOverhaul;
import com.tttsaurus.fluxloading.render.Texture2D;

/** Loaded only when FluxLoading is present and the destination has a mapping. */
public final class DimensionPanorama {

    private DimensionPanorama() {}

    public static void begin(Minecraft mc, int destination) {
        if (!LoadingPanorama.supported(mc) || !DimensionScenes.load(destination)) return;
        Texture2D target = new Texture2D(mc.displayWidth, mc.displayHeight, null);
        if (!LoadingPanorama.startDimension(mc, target.getGlTextureID())) {
            target.dispose();
            MenuPanorama.dimension.read(MenuPanorama.DEFAULT);
            return;
        }
        WorldLoadingScreenOverhaul.resetShader();
        WorldLoadingScreenOverhaul.setDrawOverlay(true);
        WorldLoadingScreenOverhaul.updateTexture(target);
        WorldLoadingScreenOverhaul.setFinishedLoadingChunks(false);
        WorldLoadingScreenOverhaul.resetChunkLoadedNum();
        WorldLoadingScreenOverhaul.resetFadeOutTimer();
        WorldLoadingScreenOverhaul.resetTargetChunkNum();
        WorldLoadingScreenOverhaul.setCountingChunkLoaded(true);
    }
}
