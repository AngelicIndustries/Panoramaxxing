package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.Loader;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorGuiMainMenu;
import lumien.custommainmenu.CustomMainMenu;
import lumien.custommainmenu.configuration.elements.Panorama;
import lumien.custommainmenu.gui.GuiCustom;

/** Draw the title controls at their real size. The preview owns all input. */
final class MenuLayout {

    private static GuiMainMenu vanilla;
    private static boolean refreshControls;

    static void invalidateControls() {
        refreshControls = true;
    }

    final GuiScreen screen;
    final int speed;
    final int position;

    private MenuLayout(GuiScreen screen, int speed, int position) {
        this.screen = screen;
        this.speed = speed;
        this.position = position;
    }

    static MenuLayout current() {
        if (Loader.isModLoaded("CustomMainMenu") || Loader.isModLoaded("custommainmenu")) return Custom.current();
        return vanilla();
    }

    private static MenuLayout vanilla() {
        if (vanilla == null) vanilla = new GuiMainMenu();
        return new MenuLayout(vanilla, 1, 0);
    }

    void resize(Minecraft mc, int width, int height) {
        if (refreshControls || screen.width != width || screen.height != height) {
            screen.setWorldAndResolution(mc, width, height);
            refreshControls = false;
        }
    }

    void draw(boolean controls, float partialTicks) {
        if (controls) {
            screen.drawScreen(-1, -1, partialTicks);
            return;
        }
        CustomPanorama custom = screen instanceof CustomPanorama ? (CustomPanorama) screen : null;
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        try {
            if (custom != null) custom.panoramaxxing$drawPreview();
            else((AccessorGuiMainMenu) screen).panoramaxxing$renderSkybox(0, 0, 0);
        } finally {
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
        if (PanoramaRenderer.gradient() && (custom == null || custom.panoramaxxing$hasGradient())) {
            PanoramaGradient.draw(screen.width, screen.height);
        }
    }

    // Keep optional classes out of the standalone verifier. CMM chooses a layout by GUI scale.
    private static final class Custom {

        static MenuLayout current() {
            GuiCustom menu = CustomMainMenu.INSTANCE.config.getGUI("mainmenu");
            if (menu == null) return vanilla();
            Panorama panorama = menu.guiConfig.panorama;
            if (panorama == null) return null;
            return new MenuLayout(
                menu,
                panorama.animate ? panorama.animationSpeed : 0,
                panorama.animate ? 0 : panorama.position);
        }
    }
}
