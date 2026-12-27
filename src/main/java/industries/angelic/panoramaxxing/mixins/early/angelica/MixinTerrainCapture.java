package industries.angelic.panoramaxxing.mixins.early.angelica;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Mixin(EntityRenderer.class)
public abstract class MixinTerrainCapture {

    @Unique
    private boolean panoramaxxing$restoreTerrain;

    @WrapOperation(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderGlobal;clipRenderersByFrustum(Lnet/minecraft/client/renderer/culling/ICamera;F)V"))
    private void panoramaxxing$prepareTerrain(RenderGlobal world, ICamera frustum, float partialTicks,
        Operation<Void> original) {
        boolean capturing = CubeCapture.isRendering();
        if (capturing || panoramaxxing$restoreTerrain) {
            // Refresh the first normal frame too, so it does not inherit the downward view.
            panoramaxxing$restoreTerrain = capturing;
            // Celeritas queues visibility and mesh building on successive frames. Prime both for this face.
            original.call(world, frustum, partialTicks);
            original.call(world, frustum, partialTicks);
        }
        original.call(world, frustum, partialTicks);
    }
}
