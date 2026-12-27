package industries.angelic.panoramaxxing.mixins.early.angelica;

import java.util.function.IntSupplier;

import net.coderbot.iris.gl.uniform.UniformHolder;
import net.coderbot.iris.gl.uniform.UniformUpdateFrequency;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.CaptureVignette;
import industries.angelic.panoramaxxing.client.CubeCapture;

@Pseudo
@Mixin(targets = "net.coderbot.iris.uniforms.SystemTimeUniforms", remap = false)
public abstract class MixinSystemTimeUniforms {

    @Inject(method = "addSystemTimeUniforms", at = @At("TAIL"), require = 0)
    private static void panoramaxxing$captureUniform(UniformHolder uniforms, CallbackInfo ci) {
        uniforms.uniform1b(UniformUpdateFrequency.PER_FRAME, CaptureVignette.UNIFORM, CubeCapture::suppressVignette);
    }

    @ModifyArg(
        method = "addSystemTimeUniforms",
        at = @At(
            value = "INVOKE",
            target = "Lnet/coderbot/iris/gl/uniform/UniformHolder;uniform1i(Lnet/coderbot/iris/gl/uniform/UniformUpdateFrequency;Ljava/lang/String;Ljava/util/function/IntSupplier;)Lnet/coderbot/iris/gl/uniform/UniformHolder;"),
        index = 2,
        require = 0)
    private static IntSupplier panoramaxxing$sampleFrame(IntSupplier frame) {
        return () -> CubeCapture.shaderFrame(frame.getAsInt());
    }
}
