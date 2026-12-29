package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    private static MenuPanorama selected = new MenuPanorama("capture");
    static final MenuPanorama dimension = new MenuPanorama("dimension");
    static MenuPanorama preview = new MenuPanorama("preview");

    private final ResourceLocation[] faces = new ResourceLocation[6];
    private final FaceTexture[] textures = new FaceTexture[6];
    private final FaceTexture vignette = new FaceTexture();
    private boolean hasVignette;
    PanoramaSettings settings = new PanoramaSettings();
    int faceSize;
    private String loaded = DEFAULT;
    CmmScene scene;

    private MenuPanorama(String slot) {
        for (int i = 0; i < 6; i++) {
            faces[i] = new ResourceLocation(Panoramaxxing.MODID, slot + "/face_" + i);
            textures[i] = new FaceTexture();
        }
    }

    static boolean applySaved(String name) {
        // CMM draws its installed scene when there is no local override.
        String selection = CmmScene.KEY.equals(name) ? DEFAULT : name;
        if (PanoramaPack.locked() || !load(selection)) return false;
        PanoramaConfig.select(selection);
        return true;
    }

    static void applyPreview() {
        if (preview.scene != null) {
            applySaved(CmmScene.KEY);
            return;
        }
        if (PanoramaPack.locked()) return;
        MenuPanorama previous = selected;
        selected = preview;
        preview = previous;
        PanoramaConfig.select(selected.loaded);
    }

    static PanoramaSettings displayedSettings() {
        return displayed().settings;
    }

    boolean saveSettings(PanoramaSettings value) {
        try {
            if (scene != null) scene.save(value);
            else value.write(new File(root(), loaded));
            // Review stays open after Save. Later edits must not mutate the saved view.
            settings = value.copy();
            if (selected.loaded.equals(loaded)) selected.settings = settings.copy();
            if (dimension.loaded.equals(loaded)) dimension.settings = settings.copy();
            return true;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .error("Cannot save frame for {}", loaded, e);
            return false;
        }
    }

    private static MenuPanorama displayed() {
        if (LoadingPanorama.drawingDimension()) return dimension;
        return PanoramaRenderer.preview == null ? selected : preview;
    }

    static File root() {
        return new File(Minecraft.getMinecraft().mcDataDir, "panoramas");
    }

    static File face(File dir, int index) {
        return new File(dir, "panorama_" + index + ".png");
    }

    static List<String> choices() {
        List<String> names = captures();
        names.add(0, DEFAULT);
        return names;
    }

    static List<String> captures() {
        List<String> names = new ArrayList<>();
        Map<String, Long> timestamps = new HashMap<>();
        File[] directories = root().listFiles(File::isDirectory);
        if (directories != null) {
            for (File dir : directories) {
                if (!PanoramaFiles.validName(dir.getName())) continue;
                boolean complete = true;
                for (int i = 0; i < 6; i++) {
                    if (!face(dir, i).isFile()) complete = false;
                }
                if (complete) {
                    names.add(dir.getName());
                    // Editing frame.properties changes the directory timestamp, not the capture.
                    timestamps.put(dir.getName(), face(dir, 0).lastModified());
                }
            }
        }
        names.sort(
            Comparator.<String>comparingLong(timestamps::get)
                .thenComparingInt(String::length)
                .thenComparing(Comparator.naturalOrder())
                .reversed());
        return names;
    }

    private static boolean firstMenu = true;

    static void prepare() {
        if (firstMenu) {
            firstMenu = false;
            if (!PanoramaPack.locked() && PanoramaConfig.shuffleEnabled()) Favourites.shuffle();
        }
        // Leave the local preference intact so disabling the pack restores it.
        String name = PanoramaPack.locked() ? DEFAULT : PanoramaConfig.selection();
        if (!load(name)) {
            PanoramaConfig.select(DEFAULT);
            load(DEFAULT);
        }
    }

    static boolean delete(String name) {
        if (!PanoramaFiles.validName(name) || Favourites.isStarred(name)) return false;
        try {
            PanoramaFiles.delete(
                root().toPath()
                    .resolve(name));
        } catch (IOException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot delete panorama {}", name, e);
            return false;
        }
        PanoramaConfig.forget(name);
        if (name.equals(selected.loaded)) selected.read(DEFAULT);
        if (name.equals(dimension.loaded)) dimension.read(DEFAULT);
        if (name.equals(preview.loaded)) preview.read(DEFAULT);
        return true;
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
            settings = new PanoramaSettings();
            loaded = DEFAULT;
            scene = null;
            return true;
        }
        if (!PanoramaFiles.validName(name)) return false;
        return readDirectory(name, new File(root(), name), null);
    }

    boolean readScene(CmmScene source) {
        return readDirectory(CmmScene.KEY, source.directory.toFile(), source);
    }

    private interface FaceReader {

        BufferedImage read(int index, int limit, int[] size) throws IOException;
    }

    boolean readDestination(DimensionScenes.Scene destination) {
        if (!uploadFaces(destination.name, destination::face)) return false;
        register(destination.name, faceSize, destination.vignette(), destination.settings());
        return true;
    }

    private boolean uploadFaces(String name, FaceReader reader) {
        // An 8192px cube would retain over a gigabyte of decoded pixels on the heap.
        // Upload one face at a time, keeping the previous cube intact until all six succeed.
        FaceTexture[] pending = new FaceTexture[6];
        int[] size = new int[1];
        int limit = Math.min(ImportImages.MAX_SIZE, GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE));
        try {
            if (limit <= 0) throw new IOException("No texture storage available");
            for (int i = 0; i < pending.length; i++) {
                BufferedImage image = reader.read(i, limit, size);
                pending[i] = new FaceTexture();
                pending[i].upload(image);
            }
        } catch (IOException | RuntimeException e) {
            for (FaceTexture texture : pending) {
                if (texture != null) texture.deleteGlTexture();
            }
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot load panorama {}", name, e);
            return false;
        }
        for (int i = 0; i < pending.length; i++) {
            textures[i].deleteGlTexture();
            textures[i] = pending[i];
        }
        faceSize = size[0];
        return true;
    }

    private boolean readDirectory(String name, File directory, CmmScene source) {
        if (!uploadFaces(name, (i, limit, size) -> ImportImages.readFile(face(directory, i).toPath(), limit, size)))
            return false;
        BufferedImage overlay = null;
        File mask = new File(directory, CaptureVignette.FILE);
        if (mask.isFile()) {
            try {
                BufferedImage image = ImageIO.read(mask);
                if (image != null && image.getWidth() == CaptureVignette.MASK_SIZE
                    && image.getHeight() == CaptureVignette.MASK_SIZE) {
                    overlay = image;
                }
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .warn("Cannot read panorama vignette {}", mask, e);
            }
        }
        register(
            name,
            faceSize,
            overlay,
            source == null ? PanoramaSettings.read(directory) : source.pack.settings.copy());
        scene = source;
        return true;
    }

    void install(String name, BufferedImage[] images, BufferedImage overlay, PanoramaSettings view) {
        for (int i = 0; i < images.length; i++) textures[i].upload(images[i]);
        register(name, images[0].getWidth(), overlay, view);
    }

    private void register(String name, int size, BufferedImage overlay, PanoramaSettings view) {
        TextureManager manager = Minecraft.getMinecraft()
            .getTextureManager();
        for (int i = 0; i < textures.length; i++) manager.loadTexture(faces[i], textures[i]);
        hasVignette = overlay != null;
        if (hasVignette) vignette.upload(overlay);
        faceSize = size;
        settings = view;
        loaded = name;
        scene = null;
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
        if (active()) return displayed().faces;
        ResourceLocation[] title = PanoramaRenderer.pack().titleFaces;
        return title == null ? original : title;
    }

    public static void bind(int index) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(faces(PanoramaPack.FACES)[index]);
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
