package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiMainMenu.class)
public interface AccessorGuiMainMenu {

    @Accessor("field_110351_G")
    void panoramaxxing$setBlurTexture(ResourceLocation location);

    @Invoker("renderSkybox")
    void panoramaxxing$renderSkybox(int mouseX, int mouseY, float partialTicks);
}
