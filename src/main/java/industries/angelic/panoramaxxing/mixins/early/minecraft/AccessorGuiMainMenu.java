package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiMainMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiMainMenu.class)
public interface AccessorGuiMainMenu {

    @Invoker("renderSkybox")
    void panoramaxxing$renderSkybox(int mouseX, int mouseY, float partialTicks);
}
