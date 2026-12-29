package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.IdleCamera;

@Mixin(GuiScreen.class)
public abstract class MixinIdleInput {

    @Inject(method = "handleKeyboardInput", at = @At("HEAD"))
    private void panoramaxxing$key(CallbackInfo ci) {
        IdleCamera.activity();
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"))
    private void panoramaxxing$mouse(CallbackInfo ci) {
        if (Mouse.getEventButton() >= 0 || Mouse.getEventDWheel() != 0) IdleCamera.activity();
    }
}
