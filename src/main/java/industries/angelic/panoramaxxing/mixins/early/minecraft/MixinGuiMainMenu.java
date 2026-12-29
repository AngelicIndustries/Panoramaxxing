package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiButtonLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import industries.angelic.panoramaxxing.client.GalleryButton;
import industries.angelic.panoramaxxing.client.LoadingPanorama;
import industries.angelic.panoramaxxing.client.MenuPanorama;
import industries.angelic.panoramaxxing.client.PanoramaConfig;
import industries.angelic.panoramaxxing.client.PanoramaRenderer;

// Keep the call site for Blur Legacy and the invoker used by ClearMyBackground.
@Mixin(value = GuiMainMenu.class, priority = 1100)
public abstract class MixinGuiMainMenu extends GuiScreen {

    @Shadow
    @Final
    private static ResourceLocation[] titlePanoramaPaths;

    @Shadow
    private int panoramaTimer;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void panoramaxxing$gallery(CallbackInfo ci) {
        for (Object button : buttonList) {
            if (button instanceof GuiButtonLanguage language) {
                GalleryButton.add(buttonList, language, null);
                return;
            }
        }
    }

    @Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true, require = 1)
    private void panoramaxxing$drawSkybox(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (mc.displayWidth <= 0 || mc.displayHeight <= 0) return;
        if (!LoadingPanorama.isDrawing()) {
            if (mc.theWorld != null || PanoramaRenderer.previewing()) {
                if (PanoramaRenderer.drawPreview(mc)) ci.cancel();
                return;
            }
            if (mc.currentScreen instanceof GuiMainMenu) PanoramaRenderer.customMenu = null;
            if (PanoramaRenderer.customMenu != null) {
                PanoramaRenderer.customMenu.panoramaxxing$drawBackground(width, height);
                ci.cancel();
                return;
            }
            if (PanoramaConfig.fluxLoadingPanorama) LoadingPanorama.remember((GuiMainMenu) (Object) this, partialTicks);
        }
        PanoramaRenderer.updateCamera(width, height, panoramaTimer + partialTicks);
        if (PanoramaRenderer.nativeBlur()) return;
        PanoramaRenderer.draw(mc, MenuPanorama.faces(titlePanoramaPaths));
        ci.cancel();
    }

    // Vanilla reads the array in drawPanorama. Angelica passes it to its renderer in renderSkybox.
    @ModifyExpressionValue(
        method = { "drawPanorama", "renderSkybox" },
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/gui/GuiMainMenu;titlePanoramaPaths:[Lnet/minecraft/util/ResourceLocation;"))
    private ResourceLocation[] panoramaxxing$selectedFaces(ResourceLocation[] original) {
        return MenuPanorama.faces(original);
    }

    @ModifyArg(
        method = "drawPanorama",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V", ordinal = 2, remap = false),
        index = 0,
        require = 0)
    private float panoramaxxing$pitch(float angle) {
        return PanoramaRenderer.blurredPitch(angle);
    }

    @ModifyArg(
        method = "drawPanorama",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V", ordinal = 3, remap = false),
        index = 0,
        require = 0)
    private float panoramaxxing$yaw(float angle) {
        return PanoramaRenderer.blurredYaw(angle);
    }

    @ModifyExpressionValue(
        method = "drawPanorama",
        at = @At(value = "CONSTANT", args = "floatValue=120.0"),
        require = 0)
    private float panoramaxxing$projection(float degrees) {
        return (float) Math.toDegrees(PanoramaRenderer.blurredProjection((float) Math.toRadians(degrees)));
    }

    @WrapWithCondition(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"),
        require = 2)
    private boolean panoramaxxing$showGradient(GuiMainMenu menu, int left, int top, int right, int bottom,
        int startColor, int endColor) {
        return PanoramaRenderer.gradient();
    }
}
