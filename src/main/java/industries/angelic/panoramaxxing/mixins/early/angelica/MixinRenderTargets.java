package industries.angelic.panoramaxxing.mixins.early.angelica;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Pseudo
@Mixin(targets = "net.coderbot.iris.rendertarget.RenderTargets", remap = false)
public abstract class MixinRenderTargets {

    // Iris uses a per-framebuffer version for depth attachments. A new capture target can have the same
    // version as the window. Keep them distinct so Iris reattaches depth on both entry and return.
    @ModifyVariable(method = "resizeIfNeeded", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int panoramaxxing$depthVersion(int version) {
        return CubeCapture.isRendering() ? ~version : version;
    }
}
