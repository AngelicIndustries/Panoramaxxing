package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.CubeCapture;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @Shadow
    private float farPlaneDistance;

    // Vanilla points particle quads at the player. Freecam uses a separate EntityPlayer for the view.
    @ModifyArg(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;updateRenderInfo(Lnet/minecraft/entity/player/EntityPlayer;Z)V"),
        index = 0)
    private EntityPlayer panoramaxxing$particleCamera(EntityPlayer player) {
        if (!CubeCapture.isRendering()) return player;
        EntityLivingBase camera = Minecraft.getMinecraft().renderViewEntity;
        return camera instanceof EntityPlayer ? (EntityPlayer) camera : player;
    }

    @Inject(method = "setupCameraTransform", at = @At("RETURN"), require = 1)
    private void panoramaxxing$centerCamera(float partialTicks, int pass, CallbackInfo ci) {
        if (!CubeCapture.isRendering()) return;

        // The center square covers 90 degrees. Omit the first-person forward offset, bob, hurt and portal transforms
        // so all six projections share exactly the same eye point.
        EntityLivingBase camera = Minecraft.getMinecraft().renderViewEntity;
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        double extent = 0.05 * CubeCapture.projectionScale();
        GL11.glFrustum(-extent, extent, -extent, extent, 0.05, farPlaneDistance * 2);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();
        GL11.glRotatef(camera.rotationPitch, 1, 0, 0);
        GL11.glRotatef(camera.rotationYaw + 180, 0, 1, 0);
        GL11.glTranslatef(0, camera.yOffset - 1.62f, 0);
    }
}
