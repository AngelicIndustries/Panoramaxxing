package industries.angelic.panoramaxxing.mixins.late.angelica;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import industries.angelic.panoramaxxing.client.PanoramaRenderer;

// Angelica replaces the entire vanilla skybox, including the camera transforms.
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.render.PanoramaRenderer", remap = false)
public abstract class MixinPanoramaRenderer {

    @ModifyArg(
        method = "drawCubeFaces",
        at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;rotateX(F)Lorg/joml/Matrix4f;", ordinal = 1),
        index = 0,
        require = 0)
    private float panoramaxxing$pitch(float angle) {
        return (float) Math.toRadians(PanoramaRenderer.blurredPitch((float) Math.toDegrees(angle)));
    }

    @ModifyArg(
        method = "drawCubeFaces",
        at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;rotateY(F)Lorg/joml/Matrix4f;"),
        index = 0,
        require = 0)
    private float panoramaxxing$yaw(float angle) {
        return (float) Math.toRadians(PanoramaRenderer.blurredYaw((float) Math.toDegrees(angle)));
    }

    @ModifyArg(
        method = "drawCubeFaces",
        at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;setPerspective(FFFF)Lorg/joml/Matrix4f;"),
        index = 0,
        require = 0)
    private float panoramaxxing$projection(float radians) {
        return PanoramaRenderer.blurredProjection(radians);
    }
}
