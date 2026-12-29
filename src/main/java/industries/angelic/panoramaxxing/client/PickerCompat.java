package industries.angelic.panoramaxxing.client;

import java.lang.reflect.Method;
import java.util.function.IntConsumer;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.Property;

import org.apache.logging.log4j.LogManager;

import cpw.mods.fml.client.config.GuiConfigEntries.IConfigEntry;
import cpw.mods.fml.common.Loader;

/** Optional AngelLib API. Older installations keep editable hex fields. */
final class PickerCompat {

    private static Method open, live;
    private static Class<? extends IConfigEntry> entry;

    private PickerCompat() {}

    static void connect() {
        if (!Loader.isModLoaded("angellib")) return;
        try {
            open = Class.forName("industries.angelic.angellib.gui.ColorPicker")
                .getMethod("open", GuiScreen.class, int.class, boolean.class, IntConsumer.class);
            entry = Class.forName("industries.angelic.angellib.gui.ColorEntry")
                .asSubclass(IConfigEntry.class);
            live = open.getDeclaringClass()
                .getMethod("open", GuiScreen.class, int.class, boolean.class, IntConsumer.class, IntConsumer.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Earlier releases support only the original picker or no picker at all.
        }
    }

    static void configure(Property property) {
        if (entry != null) property.setConfigEntryClass(entry);
    }

    static boolean available() {
        return open != null;
    }

    static boolean show(GuiScreen parent, int argb, IntConsumer apply, IntConsumer background) {
        try {
            if (live != null) live.invoke(null, parent, argb, false, apply, background);
            else open.invoke(null, parent, argb, false, apply);
            return true;
        } catch (ReflectiveOperationException | LinkageError error) {
            open = null;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot open the colour picker", error);
            return false;
        }
    }
}
