package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface AccessorMinecraft {

    @Accessor("framebufferMc")
    void panoramaxxing$setFramebuffer(Framebuffer framebuffer);
}
