package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;

import com.google.common.io.ByteStreams;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import industries.angelic.panoramaxxing.Panoramaxxing;
import industries.angelic.panoramaxxing.mixins.early.minecraft.AccessorResourcePackEntry;

/** Resource pack overrides are scoped to the six textures that supplied them. */
public final class PanoramaPack {

    public static final String FACE = "textures/gui/title/background/panorama_";
    static final ResourceLocation SETTINGS = new ResourceLocation(Panoramaxxing.MODID, "panorama.json");
    static final ResourceLocation MASK = new ResourceLocation(Panoramaxxing.MODID, CaptureVignette.FILE);
    static final PanoramaPack EMPTY = new PanoramaPack();
    static PanoramaPack loaded = EMPTY;

    PanoramaSettings settings = new PanoramaSettings();
    CmmScene scene;
    private ResourceLocation mask;
    private static List<IResourcePack> resources = Collections.emptyList();
    private static String menuPath;
    private static PanoramaPack menuScene = EMPTY;
    // A fixed seed keeps the same choice through F3+T and later visits to the menu.
    private static final long SESSION = new Random().nextLong();
    File source;
    String facePrefix = PackImporter.FACES;
    ResourceLocation[] titleFaces;
    boolean titleGroup;
    static final ResourceLocation[] FACES = new ResourceLocation[6];
    static {
        for (int i = 0; i < FACES.length; i++) FACES[i] = new ResourceLocation(FACE + i + ".png");
    }

    public static boolean locked() {
        return loaded.source != null;
    }

    static File enabledFile(IResourcePack pack) {
        // Only user-selected packs lock the gallery. Minecraft, mods and server packs can also supply textures.
        ResourcePackRepository repository = Minecraft.getMinecraft()
            .getResourcePackRepository();
        if (repository != null) {
            for (ResourcePackRepository.Entry entry : repository.getRepositoryEntries()) {
                if (entry.getResourcePack() == pack) return ((AccessorResourcePackEntry) entry).panoramaxxing$file();
            }
        }
        return null;
    }

    private PanoramaPack() {}

    static JsonObject settings(PanoramaSettings settings) {
        PanoramaFrame view = settings.frame;
        PanoramaBlur blur = settings.selectedBlur();
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        if (view != null) {
            JsonObject camera = new JsonObject();
            camera.addProperty("yaw", view.yaw);
            camera.addProperty("pitch", view.pitch);
            camera.addProperty("verticalFov", view.fov);
            root.add("camera", camera);
        }
        JsonObject rotation = new JsonObject();
        rotation.addProperty("speed", settings.speed());
        if (settings.idle != null) rotation.add("idleCamera", settings.idle.json());
        root.add("rotation", rotation);
        JsonObject appearance = new JsonObject();
        boolean legacy = blur.type == PanoramaBlur.Type.BlurLegacy;
        // Older readers still get a valid vanilla preset, including the zero-strength case.
        appearance.addProperty("blurType", legacy ? "Vanilla" : blur.type.name());
        appearance
            .addProperty("blurStrength", legacy && blur.strength != 0 ? PanoramaBlur.DEFAULT.strength : blur.strength);
        if (legacy) appearance.addProperty("blurLegacyRadius", blur.strength);
        if (legacy || settings.selectedLegacyGradient()) appearance.add(
            "blurLegacy",
            settings.style()
                .json());
        appearance.addProperty("gradient", settings.gradient());
        if (settings.selectedLegacyGradient()) appearance.addProperty("legacyGradient", true);
        appearance.addProperty("colourFilter", settings.colour().filter.name());
        appearance.addProperty("filterStrength", settings.colour().strength);
        root.add("appearance", appearance);
        return root;
    }

    private static double number(JsonObject object, String key, double min, double max) {
        JsonPrimitive value = object.getAsJsonPrimitive(key);
        if (value != null && value.isNumber()) {
            double n = value.getAsDouble();
            if (n >= min && n <= max) return n;
        }
        throw new IllegalArgumentException("Invalid " + key);
    }

    private static Boolean flag(JsonObject object, String key) {
        if (!object.has(key)) return null;
        JsonPrimitive value = object.getAsJsonPrimitive(key);
        if (!value.isBoolean()) throw new IllegalArgumentException("Invalid " + key);
        return value.getAsBoolean();
    }

    private static JsonObject readObject(InputStream input) {
        return new JsonParser().parse(new InputStreamReader(ByteStreams.limit(input, 16384), StandardCharsets.UTF_8))
            .getAsJsonObject();
    }

    static PanoramaFrame readImmersiveView(InputStream input) {
        JsonObject view = readObject(input);
        // Immersive Panoramas captures face 0 at the player's yaw. Applying that yaw again would turn twice.
        number(view, "yaw", -Float.MAX_VALUE, Float.MAX_VALUE);
        float pitch = (float) number(view, "pitch", -90, 90);
        float fov = (float) number(view, "fov", 0, 180);
        // Zero means that the world FOV was unavailable. Its menu then falls back to 85 degrees.
        if (fov == 0 || fov == 180) fov = 85;
        return new PanoramaFrame(0, pitch, Math.max(20, Math.min(120, fov)));
    }

    static PanoramaPack read(InputStream input) {
        JsonObject root = readObject(input);
        number(root, "version", 1, 1);
        PanoramaPack pack = new PanoramaPack();
        if (root.has("camera")) {
            JsonObject camera = root.getAsJsonObject("camera");
            pack.settings.frame = new PanoramaFrame(
                (float) number(camera, "yaw", -Float.MAX_VALUE, Float.MAX_VALUE),
                (float) number(camera, "pitch", -90, 90),
                (float) number(camera, "verticalFov", 20, 120));
        }
        if (root.has("rotation")) {
            JsonObject rotation = root.getAsJsonObject("rotation");
            pack.settings.speed = number(rotation, "speed", -60, 60);
            if (rotation.has("idleCamera") && rotation.get("idleCamera")
                .isJsonObject()) pack.settings.idle = IdleCamera.Options.read(rotation.getAsJsonObject("idleCamera"));
        }
        if (root.has("appearance")) {
            JsonObject appearance = root.getAsJsonObject("appearance");
            if (appearance.has("blurStrength")) {
                double strength = number(appearance, "blurStrength", 0, 100);
                if (strength != Math.rint(strength))
                    throw new IllegalArgumentException("Expected integer blur strength");
                PanoramaBlur.Type type = appearance.has("blurType") ? PanoramaBlur.Type.valueOf(
                    appearance.get("blurType")
                        .getAsString())
                    : PanoramaBlur.DEFAULT.type;
                pack.settings.blur = new PanoramaBlur(type, (int) strength);
            } else if (Boolean.TRUE.equals(flag(appearance, "sharp"))) {
                pack.settings.blur = PanoramaBlur.OFF;
            }
            if (appearance.has("blurLegacyRadius")) {
                double radius = number(appearance, "blurLegacyRadius", -1, 100);
                if (radius == Math.rint(radius))
                    pack.settings.blur = new PanoramaBlur(PanoramaBlur.Type.BlurLegacy, (int) radius);
            }
            if (appearance.has("blurLegacy") && appearance.get("blurLegacy")
                .isJsonObject()) pack.settings.legacy = LegacyStyle.read(appearance.getAsJsonObject("blurLegacy"));
            pack.settings.gradient = flag(appearance, "gradient");
            pack.settings.legacyGradient = Boolean.TRUE.equals(flag(appearance, "legacyGradient"));
            if (appearance.has("colourFilter")) {
                try {
                    double strength = appearance.has("filterStrength") ? number(appearance, "filterStrength", 0, 100)
                        : 100;
                    if (strength != Math.rint(strength)) throw new IllegalArgumentException("Invalid filter strength");
                    PanoramaColour.Filter filter = PanoramaColour.Filter.valueOf(
                        appearance.get("colourFilter")
                            .getAsString());
                    pack.settings.colour = new PanoramaColour(filter, (int) strength);
                } catch (RuntimeException invalid) {
                    // A filter added by a newer version must not discard the rest of the pack.
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring unsupported panorama colour filter", invalid);
                }
            }
        }
        return pack;
    }

    private static IResourcePack owner(List<IResourcePack> packs, ResourceLocation path) {
        for (int i = packs.size() - 1; i >= 0; i--) {
            IResourcePack pack = packs.get(i);
            if (pack.resourceExists(path)) return pack;
        }
        return null;
    }

    private static List<String> shuffled(List<String> titles, String key) {
        List<String> order = new ArrayList<>(titles);
        Collections.shuffle(order, new Random(SESSION ^ key.hashCode()));
        return order;
    }

    // Never borrow faces or settings from a different pack with the same scene ID.
    private static PanoramaPack namedTitle(IResourcePack provider, String name) {
        String path = DimensionManifest.directory(name)
            .replaceFirst("/", ":");
        ResourceLocation[] faces = new ResourceLocation[6];
        for (int i = 0; i < faces.length; i++) {
            faces[i] = new ResourceLocation(path + "panorama_" + i + ".png");
            if (owner(resources, faces[i]) != provider) return EMPTY;
        }
        PanoramaPack chosen = resolve(
            faces,
            new ResourceLocation(path + "panorama.json"),
            new ResourceLocation(path + CaptureVignette.FILE),
            false);
        if (chosen != EMPTY) {
            chosen.titleFaces = faces;
            chosen.facePrefix = "assets/" + DimensionManifest.directory(name) + "panorama_";
        }
        return chosen;
    }

    static void selectTitle(IResourcePack provider, List<String> titles) {
        if (titles.isEmpty()) return;
        for (String name : shuffled(titles, provider.getPackName())) {
            if (DimensionManifest.TITLE.equals(name)) return;
            PanoramaPack chosen = namedTitle(provider, name);
            if (chosen == EMPTY) continue;
            chosen.source = loaded.source;
            loaded = chosen;
            return;
        }
    }

    // CMM loads its menu after resource reload. Resolve the scene once when that menu first draws.
    static PanoramaPack forMenu(String images) {
        if (images == null) return EMPTY;
        if (images.equals(FACE + "%c.png") || images.equals("minecraft:" + FACE + "%c.png")) return loaded;
        if (images.equals(menuPath)) return menuScene;
        menuPath = images;
        menuScene = EMPTY;
        int split = images.indexOf(':');
        if (split < 1
            || images.length() <= split + 1 + ModpackAssets.DIRECTORY.length() + ModpackAssets.TEMPLATE.length()
            || !images.startsWith(ModpackAssets.DIRECTORY, split + 1)
            || !images.endsWith(ModpackAssets.TEMPLATE)) return EMPTY;
        String namespace = images.substring(0, split);
        String scene = images
            .substring(split + 1 + ModpackAssets.DIRECTORY.length(), images.length() - ModpackAssets.TEMPLATE.length());
        if (!ModpackAssets.valid(namespace) || !ModpackAssets.valid(scene)) return EMPTY;
        String directory = namespace + ":" + ModpackAssets.DIRECTORY + scene + "/";
        ResourceLocation[] faces = new ResourceLocation[6];
        for (int i = 0; i < faces.length; i++) faces[i] = new ResourceLocation(directory + "panorama_" + i + ".png");
        menuScene = resolve(
            faces,
            new ResourceLocation(directory + "panorama.json"),
            new ResourceLocation(directory + CaptureVignette.FILE),
            false);
        if (menuScene != EMPTY) {
            IResourcePack provider = owner(resources, faces[0]);
            String type = provider.getPackName();
            if ("TX Loader Resources".equals(type) || "TX Loader Forced Resources".equals(type)) {
                String loader = "TX Loader Resources".equals(type) ? "load" : "forceload";
                String first = namespace + ":" + scene;
                List<String> titles = DimensionScenes.menuTitles(first);
                if (!titles.isEmpty()) {
                    for (String name : shuffled(titles, first)) {
                        if (first.equals(name)) break;
                        if (DimensionManifest.TITLE.equals(name)) continue;
                        PanoramaPack chosen = namedTitle(provider, name);
                        if (chosen == EMPTY) continue;
                        menuScene = chosen;
                        namespace = name.substring(0, name.indexOf(':'));
                        scene = name.substring(name.indexOf(':') + 1);
                        break;
                    }
                    menuScene.titleGroup = true;
                }
                menuScene.scene = CmmScene.locate(namespace, scene, loader, menuScene, images);
            }
        }
        return menuScene;
    }

    static void invalidateMenu() {
        menuPath = null;
        menuScene = EMPTY;
    }

    public static void reload(List<IResourcePack> packs) {
        PanoramaBlur.reload();
        resources = new ArrayList<>(packs);
        invalidateMenu();
        loaded = resolve(FACES, SETTINGS, MASK, true);
        DimensionScenes.reload(resources);
    }

    private static void restoreTexture(ResourceLocation location) {
        // Removing a pack replaces cached textures with a permanent missing-texture object in 1.7.10.
        // Reload only those placeholders once the selected pack owns the resource again.
        TextureManager manager = Minecraft.getMinecraft()
            .getTextureManager();
        if (manager != null && manager.getTexture(location) == TextureUtil.missingTexture)
            manager.loadTexture(location, new SimpleTexture(location));
    }

    private static PanoramaPack resolve(ResourceLocation[] faces, ResourceLocation metadata, ResourceLocation vignette,
        boolean vanilla) {
        try {
            IResourcePack pack = owner(resources, faces[0]);
            if (pack == null) return EMPTY;
            for (int i = 1; i < faces.length; i++) {
                if (owner(resources, faces[i]) != pack) return EMPTY;
            }
            PanoramaPack current = new PanoramaPack();
            if (pack.resourceExists(metadata)) {
                try (InputStream input = pack.getInputStream(metadata)) {
                    current = read(input);
                    if (owner(resources, vignette) == pack) current.mask = vignette;
                } catch (IOException | RuntimeException invalid) {
                    LogManager.getLogger("Panoramaxxing")
                        .warn("Ignoring invalid panorama settings {}", metadata, invalid);
                }
            }
            for (ResourceLocation face : faces) restoreTexture(face);
            if (current.mask != null) restoreTexture(current.mask);
            if (vanilla) current.source = enabledFile(pack);
            return current;
        } catch (RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid panorama pack settings", e);
            return EMPTY;
        }
    }

    boolean bindMask() {
        if (mask == null) return false;
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(mask);
        return true;
    }
}
