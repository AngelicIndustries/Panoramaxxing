package industries.angelic.panoramaxxing.mixins.early.angelica;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.CeleritasWorldRenderer", remap = false)
public abstract class MixinCeleritasWorldRenderer {

    // Request Celeritas' synchronous terrain update. Its normal async path can draw the previous face's chunks.
    @ModifyVariable(method = "setupTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private boolean panoramaxxing$updateChunksImmediately(boolean immediate) {
        return immediate || CubeCapture.isRendering();
    }
}
