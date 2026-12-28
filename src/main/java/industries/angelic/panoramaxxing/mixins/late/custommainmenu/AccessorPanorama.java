package industries.angelic.panoramaxxing.mixins.late.custommainmenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import lumien.custommainmenu.configuration.elements.Panorama;

@Mixin(value = Panorama.class, remap = false)
public interface AccessorPanorama {

    @Accessor("images")
    String panoramaxxing$images();
}
