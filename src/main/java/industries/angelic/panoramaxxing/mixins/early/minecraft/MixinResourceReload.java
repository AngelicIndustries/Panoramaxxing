package industries.angelic.panoramaxxing.mixins.early.minecraft;

import java.util.List;

import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.panoramaxxing.client.PanoramaPack;

@Mixin(SimpleReloadableResourceManager.class)
public abstract class MixinResourceReload {

    // In 1.7.10 IResource does not identify the pack it came from.
    @Inject(method = "reloadResources", at = @At("RETURN"), require = 1)
    private void panoramaxxing$reload(List<IResourcePack> packs, CallbackInfo ci) {
        PanoramaPack.reload(packs);
    }
}
