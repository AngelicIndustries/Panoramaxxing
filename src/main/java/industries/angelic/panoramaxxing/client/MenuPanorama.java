package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import industries.angelic.panoramaxxing.Panoramaxxing;

/** Keep preview textures separate so closing a preview never has to reload the current menu. */
public final class MenuPanorama {

    static final String DEFAULT = "Default";
    private static final Pattern NAME = Pattern
        .compile("[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]{2}[.][0-9]{2}[.][0-9]{2}(_[0-9]+)?");
    private static MenuPanorama selected = new MenuPanorama("capture");
    static MenuPanorama preview = new MenuPanorama("preview");

    private final ResourceLocation[] faces = new ResourceLocation[6];
    private final FaceTexture[] textures = new FaceTexture[6];
    private final FaceTexture vignette = new FaceTexture();
    private boolean hasVignette;
    PanoramaFrame frame;
    int faceSize;
    private String loaded = DEFAULT;

    private MenuPanorama(String slot) {
        for (int i = 0; i < 6; i++) {
            faces[i] = new ResourceLocation(Panoramaxxing.MODID, slot + "/face_" + i);
            textures[i] = new FaceTexture();
        }
    }

    static void applyPreview() {
        MenuPanorama previous = selected;
        selected = preview;
        preview = previous;
        PanoramaConfig.select(selected.loaded);
    }

    static PanoramaFrame selectedFrame() {
        return selected.frame;
    }

    boolean saveFrame(PanoramaFrame value) {
        try {
            PanoramaFrame.write(new File(root(), loaded), value);
            frame = value;
            return true;
        } catch (IOException e) {
            LogManager.getLogger("Panoramaxxing")
                .error("Cannot save frame for {}", loaded, e);
            return false;
        }
    }

    private static MenuPanorama displayed() {
        return PanoramaRenderer.preview == null ? selected : preview;
    }

    private static File root() {
        return new File(Minecraft.getMinecraft().mcDataDir, "panoramas");
    }

    private static File face(File dir, int index) {
        return new File(dir, "panorama_" + index + ".png");
    }

    static List<String> choices() {
        List<String> names = new ArrayList<>();
        File[] directories = root().listFiles(File::isDirectory);
        if (directories != null) {
            for (File dir : directories) {
                if (!NAME.matcher(dir.getName())
                    .matches()) continue;
                boolean complete = true;
                for (int i = 0; i < 6; i++) {
                    if (!face(dir, i).isFile()) complete = false;
                }
                if (complete) names.add(dir.getName());
            }
        }
        names.sort(Collections.reverseOrder());
        names.add(0, DEFAULT);
        return names;
    }

    static void prepare() {
        String name = PanoramaConfig.selection();
        if (!load(name)) {
            PanoramaConfig.select(DEFAULT);
            load(DEFAULT);
        }
    }

    static boolean load(String name) {
        return selected.read(name);
    }

    boolean read(String name) {
        if (loaded.equals(name)) return true;
        if (DEFAULT.equals(name)) {
            for (FaceTexture texture : textures) texture.deleteGlTexture();
            vignette.deleteGlTexture();
            hasVignette = false;
            frame = null;
            loaded = DEFAULT;
            return true;
        }
        if (!NAME.matcher(name)
            .matches()) return false;
        File directory = new File(root(), name);
        BufferedImage[] images = new BufferedImage[6];
        try {
            for (int i = 0; i < images.length; i++) {
                BufferedImage image = ImageIO.read(face(directory, i));
                if (image == null || image.getWidth() != image.getHeight()
                    || image.getWidth() > 2048
                    || (i > 0 && image.getWidth() != images[0].getWidth())) throw new IOException("Invalid face " + i);
                images[i] = image;
            }
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot read panorama {}", name, e);
            return false;
        }
        TextureManager manager = Minecraft.getMinecraft()
            .getTextureManager();
        for (int i = 0; i < images.length; i++) {
            textures[i].upload(images[i]);
            manager.loadTexture(faces[i], textures[i]);
        }
        hasVignette = false;
        File mask = new File(directory, CaptureVignette.FILE);
        if (mask.isFile()) {
            try {
                BufferedImage image = ImageIO.read(mask);
                if (image != null && image.getWidth() == CaptureVignette.MASK_SIZE
                    && image.getHeight() == CaptureVignette.MASK_SIZE) {
                    vignette.upload(image);
                    hasVignette = true;
                }
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .warn("Cannot read panorama vignette {}", mask, e);
            }
        }
        faceSize = images[0].getWidth();
        frame = PanoramaFrame.read(directory);
        loaded = name;
        return true;
    }

    public static boolean active() {
        return !DEFAULT.equals(displayed().loaded);
    }

    static boolean bindVignette() {
        if (!displayed().hasVignette) return false;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, displayed().vignette.getGlTextureId());
        return true;
    }

    public static ResourceLocation[] faces(ResourceLocation[] original) {
        return active() ? displayed().faces : original;
    }

    public static void bind(int index) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(displayed().faces[index]);
    }

    private static final class FaceTexture extends AbstractTexture {

        private void upload(BufferedImage image) {
            // Filter subpixel camera motion and clamp to the last texel, never the black GL_CLAMP border.
            TextureUtil.uploadTextureImageAllocate(getGlTextureId(), image, true, true);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            if (GLContext.getCapabilities().OpenGL30) {
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            }
        }

        @Override
        public void loadTexture(IResourceManager manager) {
            // Uploaded above. A pack reload should leave a local capture alone.
        }
    }
}
