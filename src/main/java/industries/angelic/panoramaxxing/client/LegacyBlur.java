package industries.angelic.panoramaxxing.client;

import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.shader.Framebuffer;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.Loader;

/** Only link the optional public API. Older Blur and Blur Legacy releases share the mod id. */
final class LegacyBlur {

    private static Method render, gradient;

    private LegacyBlur() {}

    static void connect() {
        if (!Loader.isModLoaded("blur")) return;
        try {
            Class<?> api = Class.forName("com.tterrag.blur.client.BlurRenderer");
            Method pass = api.getMethod(
                "renderPanorama",
                Framebuffer.class,
                int.class,
                int.class,
                boolean.class,
                int.class,
                int.class,
                String.class);
            gradient = api.getMethod(
                "renderPanoramaGradient",
                int.class,
                int.class,
                int.class,
                int.class,
                int.class,
                boolean.class,
                boolean.class,
                int.class,
                int.class,
                String.class);
            api.getMethod("setManagedTitle", boolean.class)
                .invoke(null, true);
            render = pass;
        } catch (ClassNotFoundException | NoSuchMethodException oldVersion) {
            LogManager.getLogger("Panoramaxxing")
                .info("Blur Legacy panorama API unavailable");
        } catch (ReflectiveOperationException | LinkageError error) {
            disable(error);
        }
    }

    static boolean available() {
        return render != null;
    }

    private static boolean visible() {
        if (LoadingPanorama.isDrawing()) return !LoadingPanorama.fading();
        return PanoramaRenderer.preview == null || PanoramaRenderer.preview.effectsVisible();
    }

    static void apply(Framebuffer target, int radius, PanoramaSettings settings) {
        if (!available()) return;
        LegacyStyle style = settings.style();
        try {
            render.invoke(
                null,
                target,
                radius,
                style.downsample,
                visible(),
                style.fadeIn,
                style.fadeOut,
                style.blurCurve.name());
        } catch (ReflectiveOperationException error) {
            disable(error);
        }
    }

    static void gradient(Minecraft mc, PanoramaSettings settings) {
        LegacyStyle style = settings.style();
        // The FluxLoading shader owns the fade. GUI gradients replace destination alpha.
        boolean loading = LoadingPanorama.isDrawing();
        if (loading) GL11.glColorMask(true, true, true, false);
        try {
            ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            gradient.invoke(
                null,
                size.getScaledWidth(),
                size.getScaledHeight(),
                style.start,
                style.end,
                style.angle,
                style.rainbow,
                visible(),
                style.fadeIn,
                style.fadeOut,
                style.backgroundCurve.name());
        } catch (ReflectiveOperationException error) {
            disable(error);
        } finally {
            if (loading) GL11.glColorMask(true, true, true, true);
        }
    }

    private static void disable(Throwable error) {
        render = null;
        LogManager.getLogger("Panoramaxxing")
            .warn("Cannot use Blur Legacy panorama API", error);
    }
}
