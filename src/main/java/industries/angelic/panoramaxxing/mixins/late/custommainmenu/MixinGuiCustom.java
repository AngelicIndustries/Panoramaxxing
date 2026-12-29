package industries.angelic.panoramaxxing.mixins.late.custommainmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import industries.angelic.panoramaxxing.client.CustomPanorama;
import industries.angelic.panoramaxxing.client.GalleryButton;
import industries.angelic.panoramaxxing.client.LoadingPanorama;
import industries.angelic.panoramaxxing.client.MenuPanorama;
import industries.angelic.panoramaxxing.client.PanoramaConfig;
import industries.angelic.panoramaxxing.client.PanoramaPack;
import industries.angelic.panoramaxxing.client.PanoramaRenderer;
import lumien.custommainmenu.configuration.GuiConfig;
import lumien.custommainmenu.configuration.elements.Panorama;
import lumien.custommainmenu.gui.GuiCustom;
import lumien.custommainmenu.gui.GuiCustomButton;
import lumien.custommainmenu.lib.actions.ActionRefresh;
import lumien.custommainmenu.lib.textures.ITexture;

@Mixin(value = GuiCustom.class, remap = false)
public abstract class MixinGuiCustom extends GuiScreen implements CustomPanorama {

    @Shadow
    public GuiConfig guiConfig;
    @Shadow
    private int panoramaTimer;
    @Shadow
    private ITexture[] titlePanoramaPaths;

    @Shadow
    protected abstract void renderSkybox(int mouseX, int mouseY, float partialTicks);

    @Unique
    private long panoramaxxing$lastTick;

    // CMM substitutes a fake vanilla menu and an empty button list in Forge's init event.
    @Inject(method = { "initGui", "func_73866_w_" }, at = @At("TAIL"))
    private void panoramaxxing$gallery(CallbackInfo ci) {
        if (!"mainmenu".equals(guiConfig.name)) return;
        GuiCustomButton language = null, refresh = null;
        for (Object item : buttonList) {
            if (!(item instanceof GuiCustomButton button)) continue;
            if (button.b.action instanceof AccessorActionOpenGUI open
                && "languages".equalsIgnoreCase(open.panoramaxxing$guiName())) language = button;
            if (button.b.action instanceof ActionRefresh) refresh = button;
        }
        GalleryButton.add(buttonList, language, refresh);
    }

    @Inject(method = { "drawScreen", "func_73863_a" }, at = @At("HEAD"))
    private void panoramaxxing$selectBackground(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (mc.theWorld != null || PanoramaRenderer.previewing()) return;
        PanoramaRenderer.customMenu = guiConfig.panorama == null ? null : this;
        panoramaxxing$lastTick = Minecraft.getSystemTime();
    }

    @Override
    public String panoramaxxing$images() {
        return ((AccessorPanorama) guiConfig.panorama).panoramaxxing$images();
    }

    @Override
    public void panoramaxxing$resetImages(String images) {
        Panorama old = guiConfig.panorama;
        Panorama replacement = new Panorama(guiConfig, images, old.blur, old.gradient);
        replacement.animate = old.animate;
        replacement.animationSpeed = old.animationSpeed;
        replacement.position = old.position;
        replacement.synced = old.synced;
        guiConfig.panorama = replacement;
        titlePanoramaPaths = replacement.locations;
    }

    @Override
    public boolean panoramaxxing$hasGradient() {
        return guiConfig.panorama != null && guiConfig.panorama.gradient;
    }

    @Override
    public void panoramaxxing$drawPreview() {
        renderSkybox(0, 0, 0);
    }

    @Override
    public void panoramaxxing$drawBackground(int targetWidth, int targetHeight) {
        // CMM only ticks the active screen. Advance its native clock while a submenu is open.
        Panorama panorama = guiConfig.panorama;
        long elapsed = Minecraft.getSystemTime() - panoramaxxing$lastTick;
        int ticks = (int) (elapsed / 50L);
        if (panorama.animate) panoramaTimer += ticks * panorama.animationSpeed;
        panoramaxxing$lastTick += ticks * 50L;

        // Only the active screen gets resized. CMM sizes its skybox from the hidden menu's fields.
        int menuWidth = width, menuHeight = height;
        try {
            width = targetWidth;
            height = targetHeight;
            renderSkybox(0, 0, (elapsed % 50L) / 50f);
        } finally {
            width = menuWidth;
            height = menuHeight;
        }
    }

    @Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true)
    private void panoramaxxing$render(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        Panorama panorama = guiConfig.panorama;
        if (panorama == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return;
        if (!LoadingPanorama.isDrawing()) {
            if (mc.theWorld != null || PanoramaRenderer.previewing()) {
                if (PanoramaRenderer.drawPreview(mc)) ci.cancel();
                return;
            }
            if (PanoramaConfig.fluxLoadingPanorama) LoadingPanorama.remember(this, partialTicks);
        }
        float ticks = panorama.animate ? panoramaTimer + partialTicks : panorama.position;
        PanoramaRenderer.updateCamera(width, height, ticks, panorama.animationSpeed, panorama.animate);
        if (PanoramaRenderer.nativeBlur()) return;
        if (MenuPanorama.active() || PanoramaPack.locked()) PanoramaRenderer.draw(mc, MenuPanorama::bind);
        else PanoramaRenderer.draw(mc, face -> panorama.locations[face].bind());
        ci.cancel();
    }

    @Unique
    private static final ITexture[] panoramaxxing$localFaces = { () -> MenuPanorama.bind(0), () -> MenuPanorama.bind(1),
        () -> MenuPanorama.bind(2), () -> MenuPanorama.bind(3), () -> MenuPanorama.bind(4),
        () -> MenuPanorama.bind(5) };

    @ModifyExpressionValue(
        method = "drawPanorama",
        at = @At(
            value = "FIELD",
            target = "Llumien/custommainmenu/gui/GuiCustom;titlePanoramaPaths:[Llumien/custommainmenu/lib/textures/ITexture;"))
    private ITexture[] panoramaxxing$selectedFaces(ITexture[] original) {
        return MenuPanorama.active() || PanoramaPack.locked() ? panoramaxxing$localFaces : original;
    }

    @ModifyExpressionValue(
        method = { "drawScreen", "func_73863_a" },
        at = @At(value = "FIELD", target = "Llumien/custommainmenu/configuration/elements/Panorama;gradient:Z"))
    private boolean panoramaxxing$gradient(boolean enabled) {
        return enabled && PanoramaRenderer.gradient();
    }

    @ModifyArg(
        method = "drawPanorama",
        at = @At(value = "INVOKE", target = "Llumien/custommainmenu/util/GlStateManager;rotate(FFFF)V", ordinal = 2),
        index = 0)
    private float panoramaxxing$pitch(float angle) {
        return PanoramaRenderer.blurredPitch(angle);
    }

    @ModifyArg(
        method = "drawPanorama",
        at = @At(value = "INVOKE", target = "Llumien/custommainmenu/util/GlStateManager;rotate(FFFF)V", ordinal = 3),
        index = 0)
    private float panoramaxxing$yaw(float angle) {
        return PanoramaRenderer.blurredYaw(angle);
    }

    @ModifyExpressionValue(method = "drawPanorama", at = @At(value = "CONSTANT", args = "floatValue=120.0"))
    private float panoramaxxing$projection(float degrees) {
        return (float) Math.toDegrees(PanoramaRenderer.blurredProjection((float) Math.toRadians(degrees)));
    }
}
