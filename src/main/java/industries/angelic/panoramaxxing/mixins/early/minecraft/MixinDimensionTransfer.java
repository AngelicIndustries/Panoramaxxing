package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.client.DimensionPanorama;
import industries.angelic.panoramaxxing.client.PanoramaConfig;

@Mixin(Minecraft.class)
public abstract class MixinDimensionTransfer {

    // FluxLoading closes the previous overlay at HEAD. Both worlds are still available before the first progress draw.
    @Inject(
        method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/LoadingScreenRenderer;resetProgressAndMessage(Ljava/lang/String;)V"))
    private void panoramaxxing$transfer(WorldClient next, String message, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (next == null || mc.theWorld == null || next.provider.dimensionId == mc.theWorld.provider.dimensionId)
            return;
        String name = PanoramaConfig.dimensionPanorama(next.provider.dimensionId);
        if (name != null && Loader.isModLoaded("fluxloading")) DimensionPanorama.begin(mc, name);
    }
}
