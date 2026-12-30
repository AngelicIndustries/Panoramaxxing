package industries.angelic.panoramaxxing.mixins.late.clearmybackground;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.clear.clearmybackground.ClientHelper", remap = false)
public interface AccessorClientHelper {

    @Invoker("renderMenuBackground")
    static void panoramaxxing$shade(Minecraft mc, int width, int height) {
        throw new AssertionError();
    }
}
