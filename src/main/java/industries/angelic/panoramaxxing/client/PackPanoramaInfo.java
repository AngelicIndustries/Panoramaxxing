package industries.angelic.panoramaxxing.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;

final class PackPanoramaInfo extends GuiScreen {

    private final PanoramaGallery gallery;
    private final String name;

    PackPanoramaInfo(PanoramaGallery gallery, String name) {
        this.gallery = gallery;
        this.name = name;
    }

    private static String text(String key) {
        return I18n.format("panoramaxxing.gallery." + key);
    }

    @Override
    public void initGui() {
        int mid = width / 2;
        int y = height / 2 + 40;
        buttonList.add(new GuiButton(0, mid - 154, y, 150, 20, I18n.format("gui.done")));
        buttonList.add(new GuiButton(1, mid + 4, y, 150, 20, text("resourcepacks")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        mc.displayGuiScreen(button.id == 0 ? gallery : new GuiScreenResourcePacks(gallery));
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(gallery);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float ticks) {
        drawDefaultBackground();
        int mid = width / 2;
        int top = height / 2 - 64;
        int w = Math.min(300, width - 24);
        drawRect(mid - 156, top - 10, mid + 156, top + 96, 0xA0000000);
        drawCenteredString(fontRendererObj, text("packTitle"), mid, top, 0xFFFFFF);
        String label = name;
        if (fontRendererObj.getStringWidth(label) > w)
            label = fontRendererObj.trimStringToWidth(name, w - fontRendererObj.getStringWidth("...")) + "...";
        drawCenteredString(fontRendererObj, label, mid, top + 18, 0xFFFF55);
        int y = top + 40;
        for (String line : fontRendererObj.listFormattedStringToWidth(text("packInfo"), w)) {
            drawCenteredString(fontRendererObj, line, mid, y, 0xFFFFFF);
            y += 11;
        }
        super.drawScreen(mouseX, mouseY, ticks);
    }
}
