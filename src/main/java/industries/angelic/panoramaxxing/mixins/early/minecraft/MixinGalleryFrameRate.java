package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import industries.angelic.panoramaxxing.client.PanoramaGallery;

@Mixin(Minecraft.class)
public abstract class MixinGalleryFrameRate {

    // Scrolling Extras controls the cap during its animations. Leave other menu limits alone.
    @ModifyReturnValue(method = "getLimitFramerate", at = @At("RETURN"), require = 0)
    private int panoramaxxing$scrollLimit(int menuLimit) {
        Minecraft mc = (Minecraft) (Object) this;
        if (menuLimit == 30 && mc.theWorld == null
            && mc.currentScreen instanceof PanoramaGallery
            && ((PanoramaGallery) mc.currentScreen).isScrollingLocally()) {
            return mc.gameSettings.limitFramerate;
        }
        return menuLimit;
    }
}
