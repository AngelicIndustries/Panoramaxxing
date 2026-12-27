package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.PanoramaRenderer;

// Keep the call site for Blur Legacy and the invoker used by ClearMyBackground.
@Mixin(value = GuiMainMenu.class, priority = 1100)
public abstract class MixinGuiMainMenu extends GuiScreen {

    @Shadow
    @Final
    private static ResourceLocation[] titlePanoramaPaths;

    @Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true, require = 1)
    private void panoramaxxing$drawSkybox(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (mc.theWorld != null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return;
        PanoramaRenderer.draw(mc, titlePanoramaPaths);
        ci.cancel();
    }
}
