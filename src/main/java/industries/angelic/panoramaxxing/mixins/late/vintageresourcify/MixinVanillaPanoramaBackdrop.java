package industries.angelic.panoramaxxing.mixins.late.vintageresourcify;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.PanoramaGradient;

// Without ClearMyBackground, Resourcify falls back to black when AngelLib skips the gradient.
@Pseudo
@Mixin(targets = "industries.angelic.vintageresourcify.gui.VanillaPanoramaBackdrop", remap = false)
public abstract class MixinVanillaPanoramaBackdrop {

    @Inject(method = "drawOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void panoramaxxing$skipFallback(CallbackInfo ci) {
        if (!PanoramaGradient.enabled()) ci.cancel();
    }
}
