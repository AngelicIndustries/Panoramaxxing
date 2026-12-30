package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaRenderSectionManager;
import com.gtnewhorizons.angelica.rendering.celeritas.CeleritasWorldRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.client.BeddiumCapture;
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
        if (CubeCapture.isRendering()) {
            panoramaxxing$restoreTerrain = true;
            // Each wave of new meshes can reveal more sections even with an empty build queue.
            // Settle the view before the shader warm-up records sky through missing terrain.
            long start = System.nanoTime();
            int previous = -1;
            int stable = 0;
            for (int step = 1; step <= 32; step++) {
                original.call(world, frustum, partialTicks);
                int visible = panoramaxxing$readySections();
                stable = visible >= 0 && visible == previous ? stable + 1 : 0;
                previous = visible;
                if (stable >= 2 || (step >= 3 && System.nanoTime() - start >= 250_000_000L)) break;
            }
            return;
        }
        if (panoramaxxing$restoreTerrain) {
            // Refresh the first normal frame too, so it does not inherit the downward view.
            panoramaxxing$restoreTerrain = false;
            original.call(world, frustum, partialTicks);
            original.call(world, frustum, partialTicks);
        }
        original.call(world, frustum, partialTicks);
    }

    @Unique
    private static int panoramaxxing$readySections() {
        try {
            if (Loader.isModLoaded("beddium")) return BeddiumCapture.settleSections();
            CeleritasWorldRenderer renderer = CeleritasWorldRenderer.getInstanceOrNull();
            AngelicaRenderSectionManager sections = renderer == null ? null : renderer.getRenderSectionManager();
            if (sections == null) return 0;
            if (sections.needsUpdate() || !renderer.isTerrainRenderComplete()) return -1;
            return sections.getVisibleChunkCount();
        } catch (NoClassDefFoundError | NoSuchMethodError ignored) {
            // Older renderers keep the original three terrain updates per face.
            return 0;
        }
    }
}
