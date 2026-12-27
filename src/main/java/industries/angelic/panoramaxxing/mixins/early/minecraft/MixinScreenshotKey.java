package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.CaptureKey;

@Mixin(Minecraft.class)
public abstract class MixinScreenshotKey {

    // Vanilla compares the raw event code here, bypassing Controlling's modifier check.
    @Inject(
        method = "func_152348_aa",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/settings/GameSettings;keyBindScreenshot:Lnet/minecraft/client/settings/KeyBinding;"),
        cancellable = true,
        require = 1)
    private void panoramaxxing$skipExtraScreenshot(CallbackInfo ci) {
        if (CaptureKey.replacesScreenshot()) ci.cancel();
    }
}
