package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.culling.ClippingHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Mixin(EntityRenderer.class)
public abstract class MixinCaptureFrustum {

    @Unique
    private boolean panoramaxxing$restoreFrustum;

    // FalseTweaks can reuse the first frustum of a whole display frame. Our six cameras and
    // the regular view that follows them share that frame, but each needs its own planes.
    @ModifyExpressionValue(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/culling/ClippingHelperImpl;getInstance()Lnet/minecraft/client/renderer/culling/ClippingHelper;"))
    private ClippingHelper panoramaxxing$refreshFrustum(ClippingHelper helper) {
        boolean capture = CubeCapture.isRendering();
        if ((capture || panoramaxxing$restoreFrustum) && helper instanceof AccessorClippingHelper access) {
            access.panoramaxxing$refresh();
        }
        panoramaxxing$restoreFrustum = capture;
        return helper;
    }
}
