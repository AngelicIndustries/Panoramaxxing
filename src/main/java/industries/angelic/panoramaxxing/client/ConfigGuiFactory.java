package industries.angelic.panoramaxxing.client;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;

import org.apache.logging.log4j.LogManager;

import cpw.mods.fml.client.FMLClientHandler;
import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import industries.angelic.panoramaxxing.Panoramaxxing;

public final class ConfigGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraft) {}

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return Screen.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    // Carbon replaces the registered factory when Forge config overrides are enabled.
    static GuiScreen forGallery(GuiScreen parent) {
        try {
            ModContainer mod = Loader.instance()
                .getIndexedModList()
                .get(Panoramaxxing.MODID);
            IModGuiFactory factory = mod == null ? null
                : FMLClientHandler.instance()
                    .getGuiFactoryFor(mod);
            if (factory != null && !(factory instanceof ConfigGuiFactory)) {
                Class<? extends GuiScreen> type = factory.mainConfigGuiClass();
                if (type != null) return type.getConstructor(GuiScreen.class)
                    .newInstance(parent);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Could not open the registered config screen", e);
        }
        return new Screen(parent);
    }

    public static final class Screen extends GuiConfig {

        public Screen(GuiScreen parent) {
            super(
                parent,
                new ConfigElement<>(PanoramaConfig.category()).getChildElements(),
                Panoramaxxing.MODID,
                false,
                false,
                "Panoramaxxing");
        }

        @Override
        public void initGui() {
            super.initGui();
            // At small GUI widths Forge places Done offscreen. Keep the built-in glyphs and hover hints.
            GuiButton[] footer = new GuiButton[4];
            for (Object item : buttonList) {
                GuiButton button = (GuiButton) item;
                if (button.id >= 2000 && button.id <= 2003) footer[button.id - 2000] = button;
            }
            for (GuiButton button : footer) if (button == null) return;
            if (footer[0].xPosition >= 4) return;
            int x = (width - footer[0].width - footer[3].width - 63) / 2;
            for (int i : new int[] { 0, 2, 1, 3 }) {
                GuiButton button = footer[i];
                if (i == 1 || i == 2) {
                    button.displayString = "";
                    button.width = 24;
                }
                button.xPosition = x;
                x += button.width + 5;
            }
        }
    }
}
