package industries.angelic.panoramaxxing.client;

import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.Gui;

import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.Loader;

public final class PanoramaGradient extends Gui {

    private static final PanoramaGradient INSTANCE = new PanoramaGradient();

    private PanoramaGradient() {}

    public static boolean enabled() {
        return PanoramaConfig.titleGradient
            && (PanoramaRenderer.customMenu == null || PanoramaRenderer.customMenu.panoramaxxing$hasGradient());
    }

    static void connectAngelLib() {
        if (!Loader.isModLoaded("angellib")) return;
        try {
            Class.forName("industries.angelic.angellib.gui.PanoramaOverlayRenderer")
                .getMethod("setGradientEnabledProvider", BooleanSupplier.class)
                .invoke(null, (BooleanSupplier) PanoramaGradient::enabled);
        } catch (NoSuchMethodException ignored) {
            // Published AngelLib 1.0.4 uses MixinLegacyPanoramaOverlay until the provider API ships.
        } catch (ReflectiveOperationException e) {
            FMLLog.warning("[Panoramaxxing] Could not register the AngelLib panorama gradient provider: %s", e);
        }
    }

    public static void draw(int width, int height) {
        INSTANCE.drawGradientRect(0, 0, width, height, 0x80FFFFFF, 0x00FFFFFF);
        INSTANCE.drawGradientRect(0, 0, width, height, 0, 0x80000000);
    }
}
