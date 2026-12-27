package industries.angelic.panoramaxxing.mixins.early.angelica;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import industries.angelic.panoramaxxing.client.CaptureVignette;

@Pseudo
@Mixin(targets = "net.coderbot.iris.shaderpack.ProgramSource", remap = false)
public abstract class MixinProgramSource {

    @Shadow
    public abstract String getName();

    @ModifyReturnValue(method = "getFragmentSource", at = @At("RETURN"), require = 0)
    private Optional<String> panoramaxxing$guardVignette(Optional<String> source) {
        if (!source.isPresent()) return source;
        return Optional.of(CaptureVignette.patch(getName(), source.get()));
    }
}
