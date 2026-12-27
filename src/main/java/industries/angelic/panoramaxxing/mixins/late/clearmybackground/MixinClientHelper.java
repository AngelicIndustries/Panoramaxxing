package industries.angelic.panoramaxxing.mixins.late.clearmybackground;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.PanoramaConfig;
import industries.angelic.panoramaxxing.client.PanoramaGradient;

// AngelLib provides this draw call itself when installed.
@Pseudo
@Mixin(targets = "com.clear.clearmybackground.ClientHelper", remap = false)
public abstract class MixinClientHelper {

    @Inject(method = "renderPanorama", at = @At("RETURN"))
    private static void panoramaxxing$drawGradient(Minecraft mc, CallbackInfo ci) {
        if (!PanoramaConfig.titleGradient) return;
        ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        PanoramaGradient.draw(size.getScaledWidth(), size.getScaledHeight());
    }
}
