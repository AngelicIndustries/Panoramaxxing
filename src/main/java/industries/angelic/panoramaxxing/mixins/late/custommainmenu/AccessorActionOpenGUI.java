package industries.angelic.panoramaxxing.mixins.late.custommainmenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import lumien.custommainmenu.lib.actions.ActionOpenGUI;

@Mixin(value = ActionOpenGUI.class, remap = false)
public interface AccessorActionOpenGUI {

    @Accessor("guiName")
    String panoramaxxing$guiName();
}
