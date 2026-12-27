package industries.angelic.panoramaxxing.mixins.early.angelica;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Pseudo
@Mixin(targets = "net.coderbot.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public abstract class MixinShaderTimer {

    // Keep both frameTimeCounter and frameTime at their last gameplay values.
    @Inject(method = "beginFrame(J)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void panoramaxxing$freezeClock(long start, CallbackInfo ci) {
        if (CubeCapture.isRendering()) ci.cancel();
    }
}
