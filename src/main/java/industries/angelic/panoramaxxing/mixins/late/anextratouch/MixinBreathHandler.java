package industries.angelic.panoramaxxing.mixins.late.anextratouch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Pseudo
@Mixin(targets = "industries.angelic.anextratouch.handlers.client.effects.BreathHandler", remap = false)
public abstract class MixinBreathHandler {

    // AET draws its own list of puffs, including breath spawned before the countdown.
    @Inject(method = "onRenderWorldLast", at = @At("HEAD"), cancellable = true, require = 0)
    private void panoramaxxing$hideBreath(CallbackInfo ci) {
        if (CubeCapture.isRendering()) ci.cancel();
    }
}
