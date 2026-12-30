package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.renderer.culling.ClippingHelperImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClippingHelperImpl.class)
public interface AccessorClippingHelper {

    @Invoker("init")
    void panoramaxxing$refresh();
}
