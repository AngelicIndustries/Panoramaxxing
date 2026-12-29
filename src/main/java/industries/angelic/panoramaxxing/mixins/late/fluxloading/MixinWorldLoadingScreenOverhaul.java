package industries.angelic.panoramaxxing.mixins.late.fluxloading;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tttsaurus.fluxloading.core.WorldLoadingScreenOverhaul;
import com.tttsaurus.fluxloading.render.Texture2D;

import industries.angelic.panoramaxxing.client.LoadingPanorama;

@Mixin(value = WorldLoadingScreenOverhaul.class, remap = false)
public abstract class MixinWorldLoadingScreenOverhaul {

    @Shadow
    private static Texture2D texture;
    @Shadow
    private static double extraWaitTime;

    @Inject(method = "tryReadFromLocalLast", at = @At("HEAD"), cancellable = true)
    private static void panoramaxxing$useMenu(String folder, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!LoadingPanorama.canStart(mc)) return;
        Texture2D target = new Texture2D(mc.displayWidth, mc.displayHeight, null);
        if (!LoadingPanorama.start(mc, target.getGlTextureID())) {
            target.dispose();
            return;
        }
        WorldLoadingScreenOverhaul.updateTexture(target);
        ci.cancel();
    }

    @Inject(method = "onRenderGameOverlay", at = @At("HEAD"))
    private void panoramaxxing$checkWait(RenderGameOverlayEvent.Post event, CallbackInfo ci) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL && WorldLoadingScreenOverhaul.getCountingChunkLoaded()
            && LoadingPanorama.dimensionWaitExpired()) {
            WorldLoadingScreenOverhaul.setCountingChunkLoaded(false);
            WorldLoadingScreenOverhaul.setFinishedLoadingChunks(true);
            WorldLoadingScreenOverhaul.startFadeOutTimer();
        }
    }

    // FluxLoading still controls the loading text, chunk wait, shader effects and fade.
    @Inject(method = "drawOverlay(D)V", at = @At("HEAD"))
    private static void panoramaxxing$refresh(double time, CallbackInfo ci) {
        LoadingPanorama.draw(time >= extraWaitTime);
    }

    @Inject(
        method = "onRenderGameOverlay",
        at = @At(
            value = "INVOKE",
            target = "Lcom/tttsaurus/fluxloading/render/Texture2D;dispose()V",
            shift = At.Shift.AFTER))
    private void panoramaxxing$finish(CallbackInfo ci) {
        if (LoadingPanorama.isActive()) {
            LoadingPanorama.close();
            texture = null;
        }
    }

    @Inject(method = "setDrawOverlay", at = @At("HEAD"))
    private static void panoramaxxing$leave(boolean visible, CallbackInfo ci) {
        if (!visible && LoadingPanorama.isActive()) {
            LoadingPanorama.close();
            WorldLoadingScreenOverhaul.setCountingChunkLoaded(false);
            WorldLoadingScreenOverhaul.resetFadeOutTimer();
            if (texture != null) texture.dispose();
            texture = null;
        }
    }
}
