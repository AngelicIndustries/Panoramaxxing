package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiChat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.PanoramaCapture;

@Mixin(GuiChat.class)
public abstract class MixinGuiChat {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
    private void panoramaxxing$toast(int x, int y, int button, CallbackInfo ci) {
        if (button == 0 && PanoramaCapture.click(x, y)) ci.cancel();
    }
}
