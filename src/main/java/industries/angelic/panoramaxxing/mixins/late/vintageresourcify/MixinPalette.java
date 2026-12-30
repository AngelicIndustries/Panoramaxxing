package industries.angelic.panoramaxxing.mixins.late.vintageresourcify;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Pseudo
@Mixin(targets = "industries.angelic.vintageresourcify.gui.ResourcifyStyle$Palette", remap = false)
public abstract class MixinPalette {

    // The backdrop already has the submenu shading. Leave cards, popups and in-world screens alone.
    @ModifyReturnValue(method = "getScreenScrim", at = @At("RETURN"), require = 0)
    private int panoramaxxing$screenTint(int original) {
        return Minecraft.getMinecraft().theWorld == null ? 0 : original;
    }
}
