package industries.angelic.panoramaxxing.mixins.early.minecraft;

import net.minecraft.client.gui.achievement.GuiAchievement;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiAchievement.class)
public interface AccessorGuiAchievement {

    @Accessor("field_146263_l")
    long panoramaxxing$started();
}
