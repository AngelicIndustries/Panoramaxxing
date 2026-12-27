package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;

import com.blamejared.controlling.api.ComboModifier;
import com.blamejared.controlling.api.ControllingApi;

import cpw.mods.fml.common.Loader;

public final class CaptureKey {

    private static KeyBinding combo;

    private CaptureKey() {}

    static KeyBinding create() {
        if (Loader.isModLoaded("controlling")) {
            try {
                combo = Controlling.create();
                if (combo != null) return combo;
            } catch (LinkageError e) {
                LogManager.getLogger("Panoramaxxing")
                    .warn("Controlling combo bindings unavailable", e);
            }
        }
        return new KeyBinding("panoramaxxing.capture.key", Keyboard.KEY_NONE, "key.categories.misc");
    }

    public static boolean replacesScreenshot() {
        if (combo == null || combo.getKeyCode() != Keyboard.getEventKey() || !combo.getIsKeyPressed()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        return mc.currentScreen == null && mc.theWorld != null
            && mc.gameSettings.keyBindScreenshot.getKeyCode() == combo.getKeyCode();
    }

    private static final class Controlling {

        static KeyBinding create() {
            if (!ControllingApi.supportsComboKeyBinding(Minecraft.getMinecraft().gameSettings.keyBindScreenshot))
                return null;
            // A separate options key prevents vanilla loading the combo as plain F2 after removing Controlling.
            KeyBinding binding = new KeyBinding("panoramaxxing.capture.combo", Keyboard.KEY_F2, "key.categories.misc");
            ControllingApi.setDefaultComboKeyBinding(binding, ComboModifier.SHIFT);
            return binding;
        }
    }
}
