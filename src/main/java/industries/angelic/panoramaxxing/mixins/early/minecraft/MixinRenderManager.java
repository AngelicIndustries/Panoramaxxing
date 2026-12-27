package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import industries.angelic.panoramaxxing.client.CubeCapture;
import industries.angelic.panoramaxxing.client.PanoramaConfig;

@Mixin(RenderManager.class)
public abstract class MixinRenderManager {

    // Skip the body before either the normal or shader shadow pass submits its geometry.
    @Inject(method = "renderEntityStatic", at = @At("HEAD"), cancellable = true, require = 1)
    private void panoramaxxing$hideSelf(Entity entity, float partialTicks, boolean debug,
        CallbackInfoReturnable<Boolean> cir) {
        if (!CubeCapture.isRendering() || !PanoramaConfig.hideSelfInFreecam) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == mc.thePlayer && mc.renderViewEntity != mc.thePlayer) cir.setReturnValue(false);
    }
}
