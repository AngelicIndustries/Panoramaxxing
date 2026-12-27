package industries.angelic.panoramaxxing.mixins.late.angellib;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import industries.angelic.panoramaxxing.client.PanoramaConfig;

@Pseudo
@Mixin(targets = "industries.angelic.angellib.gui.PanoramaOverlayRenderer", remap = false)
public abstract class MixinLegacyPanoramaOverlay {

    // Only older releases read this field directly during drawing.
    @ModifyExpressionValue(
        method = "drawMilkyPanorama(II)Z",
        at = @At(value = "FIELD", target = "Lindustries/angelic/angellib/Config;milkyPanorama:Z"),
        require = 0)
    private static boolean panoramaxxing$useMenuSetting(boolean original) {
        return PanoramaConfig.titleGradient;
    }
}
