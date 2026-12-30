package industries.angelic.panoramaxxing.mixins.late.wawelauth;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.client.PanoramaGradient;
import industries.angelic.panoramaxxing.mixins.late.clearmybackground.AccessorClientHelper;

@Pseudo
@Mixin(targets = "industries.angelic.wawelauth.client.gui.AccountManagerScreen", remap = false)
public abstract class MixinAccountManagerScreen {

    // Wawel stretches the panel gradient to cover the entire screen. Keep it behind the controls.
    @ModifyExpressionValue(
        method = "populate",
        at = @At(
            value = "INVOKE",
            target = "Lindustries/angelic/wawelauth/client/gui/WawelAuthStyle;panelBackground()Lcom/cleanroommc/modularui/api/drawable/IDrawable;"),
        require = 0)
    private IDrawable panoramaxxing$panelTint(IDrawable tint) {
        if (Minecraft.getMinecraft().theWorld != null) return tint;
        var panel = ((ModularScreen) (Object) this).getMainPanel();
        return (context, x, y, width, height, theme) -> {
            var area = panel.getArea();
            tint.draw(context, x + area.x(), y + area.y(), area.w(), area.h(), theme);
        };
    }

    @Inject(method = "drawPanoramaOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void panoramaxxing$menuOverlay(CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) return;
        ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = size.getScaledWidth(), height = size.getScaledHeight();
        if (PanoramaGradient.enabled()) PanoramaGradient.draw(width, height);
        if (Loader.isModLoaded("clearmybackground")) {
            AccessorClientHelper.panoramaxxing$shade(mc, width, height);
        }
        ci.cancel();
    }
}
