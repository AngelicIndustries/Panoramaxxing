package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Each manifest owns its scenes. Resource pack priority applies separately to each destination. */
final class DimensionScenes {

    private static final Logger LOG = LogManager.getLogger("Panoramaxxing");
    private static final ResourceLocation MANIFEST = new ResourceLocation("panoramaxxing", "dimensions.json");
    private static final List<Map<Integer, List<Scene>>> resourcePacks = new ArrayList<>();
    private static List<Map<Integer, List<Scene>>> folders = Collections.emptyList();
    private static final Map<String, List<String>> menuTitles = new HashMap<>();
    private static int revision;
    private static final Map<Integer, String> last = new HashMap<>();

    private DimensionScenes() {}

    private static Path config() {
        return Minecraft.getMinecraft().mcDataDir.toPath()
            .resolve("config");
    }

    static void reload(List<IResourcePack> packs) {
        resourcePacks.clear();
        for (int i = packs.size() - 1; i >= 0; i--) {
            IResourcePack pack = packs.get(i);
            try {
                if (!pack.resourceExists(MANIFEST)) continue;
                File archive = PanoramaPack.enabledFile(pack);
                if (archive == null) continue;
                try (InputStream input = pack.getInputStream(MANIFEST)) {
                    DimensionManifest manifest = DimensionManifest.read(input);
                    if (archive.equals(PanoramaPack.loaded.source)) PanoramaPack.selectTitle(pack, manifest.titles);
                    Map<Integer, List<Scene>> map = parse(manifest, pack, archive);
                    if (!map.isEmpty()) resourcePacks.add(map);
                }
            } catch (IOException | RuntimeException e) {
                LOG.warn("Ignoring dimension panoramas in {}", pack.getPackName(), e);
            }
        }
        menuTitles.clear();
        folders = new ArrayList<>();
        for (DimensionManifest manifest : installed()) {
            if (manifest.titles.size() > 1) menuTitles.putIfAbsent(manifest.titles.get(0), manifest.titles);
            folders.add(parse(manifest, null, null));
        }
        revision++;
    }

    static List<String> menuTitles(String first) {
        return menuTitles.getOrDefault(first, Collections.emptyList());
    }

    private static List<DimensionManifest> installed() {
        List<DimensionManifest> maps = new ArrayList<>();
        Path folder = config().resolve("panoramaxxing/dimensions");
        if (!Files.isDirectory(folder)) return maps;
        try (Stream<Path> files = Files.list(folder)) {
            files.filter(
                p -> p.toString()
                    .endsWith(".json") && Files.isRegularFile(p))
                .sorted()
                .forEach(path -> {
                    try (InputStream input = Files.newInputStream(path)) {
                        maps.add(DimensionManifest.read(input));
                    } catch (IOException | RuntimeException e) {
                        LOG.warn("Ignoring dimension panorama map {}", path, e);
                    }
                });
        } catch (IOException | RuntimeException e) {
            LOG.warn("Cannot list dimension panorama maps in {}", folder, e);
        }
        return maps;
    }

    private static Map<Integer, List<Scene>> parse(DimensionManifest manifest, IResourcePack pack, File archive) {
        Map<Integer, List<Scene>> map = new HashMap<>();
        manifest.dimensions.forEach((id, names) -> {
            List<Scene> scenes = new ArrayList<>();
            for (String name : names) {
                if (pack == null && DimensionManifest.TITLE.equals(name)) continue;
                Scene scene = new Scene(name, pack, archive);
                // An incomplete pack entry must not lock the editor or hide a working local choice.
                if (pack == null || scene.hasPackFaces()) scenes.add(scene);
            }
            if (!scenes.isEmpty()) map.put(id, scenes);
        });
        return map;
    }

    static List<Integer> using(CmmScene menu) {
        // Re-read on Delete in case the author has just installed a new map.
        TreeSet<Integer> ids = new TreeSet<>();
        for (DimensionManifest manifest : installed()) {
            parse(manifest, null, null).forEach((id, choices) -> {
                for (Scene scene : choices) {
                    if (scene.directory.toAbsolutePath()
                        .normalize()
                        .equals(menu.directory)) ids.add(id);
                }
            });
        }
        return new ArrayList<>(ids);
    }

    static int revision() {
        return revision;
    }

    static boolean locked() {
        return !resourcePacks.isEmpty();
    }

    static void addDestinations(Set<Integer> ids) {
        for (Map<Integer, List<Scene>> map : resourcePacks) ids.addAll(map.keySet());
        for (Map<Integer, List<Scene>> map : folders) ids.addAll(map.keySet());
    }

    static List<Scene> defaults(int id) {
        for (Map<Integer, List<Scene>> map : resourcePacks) {
            if (map.containsKey(id)) return map.get(id);
        }
        for (Map<Integer, List<Scene>> map : folders) {
            if (map.containsKey(id)) return map.get(id);
        }
        return Collections.emptyList();
    }

    static boolean load(int id) {
        return loadFrom(id, resourcePacks)
            || choose(id, PanoramaConfig.dimensionChoices(id), name -> name, MenuPanorama.dimension::read)
            || loadFrom(id, folders);
    }

    private static boolean loadFrom(int id, List<Map<Integer, List<Scene>>> sources) {
        for (Map<Integer, List<Scene>> source : sources) {
            if (choose(id, source.get(id), scene -> scene.name, MenuPanorama.dimension::readDestination)) return true;
        }
        return false;
    }

    private static <T> boolean choose(int id, List<T> choices, Function<T, String> key, Predicate<T> load) {
        if (choices == null || choices.isEmpty()) return false;
        List<T> order = new ArrayList<>(choices);
        Collections.shuffle(order);
        String previous = last.get(id);
        T repeat = null;
        for (T choice : order) {
            String name = key.apply(choice);
            if (name.equals(previous)) repeat = choice;
            else if (load.test(choice)) {
                last.put(id, name);
                return true;
            }
        }
        // A working repeat is preferable to a blank screen if the alternatives are incomplete.
        return repeat != null && load.test(repeat);
    }

    static final class Scene {

        final String name;
        private final IResourcePack pack;
        private final File archive;
        private final Path directory;
        private final String prefix;

        Scene(String name, IResourcePack pack, File archive) {
            this.name = name;
            this.pack = pack;
            this.archive = archive;
            String path = DimensionManifest.directory(name);
            prefix = path.replaceFirst("/", ":");
            directory = config().resolve("txloader/load")
                .resolve(path);
        }

        boolean fromPack() {
            return pack != null;
        }

        private boolean hasPackFaces() {
            for (int i = 0; i < 6; i++) {
                if (!pack.resourceExists(new ResourceLocation(prefix + "panorama_" + i + ".png"))) return false;
            }
            return true;
        }

        PackImporter.Result preview() throws IOException {
            // Use a private reader on the worker rather than the live resource manager.
            if (archive != null)
                return PackImporter.preview(archive, "assets/" + DimensionManifest.directory(name) + "panorama_", null);
            return PackImporter.preview(directory.toFile(), "panorama_", settings());
        }

        BufferedImage thumbnail() throws IOException {
            String face = "panorama_0.png";
            if (pack == null) return ImportImages.readFile(directory.resolve(face), 128, new int[1]);
            try (PackImporter reader = new PackImporter(archive)) {
                return reader.sample("assets/" + DimensionManifest.directory(name) + face, 128, new int[1]);
            }
        }

        private InputStream open(String file) throws IOException {
            if (pack == null) {
                Path path = directory.resolve(file);
                return Files.isRegularFile(path) ? Files.newInputStream(path) : null;
            }
            String resource = DimensionManifest.TITLE.equals(name) && !file.startsWith("panorama_") ? "panoramaxxing:"
                : prefix;
            ResourceLocation location = new ResourceLocation(resource + file);
            return pack.resourceExists(location) ? pack.getInputStream(location) : null;
        }

        BufferedImage face(int index, int limit, int[] size) throws IOException {
            String file = "panorama_" + index + ".png";
            try (InputStream input = open(file)) {
                if (input == null) throw new IOException("Missing " + prefix + file);
                return ImportImages.sample(input, file, limit, size);
            }
        }

        PanoramaSettings settings() {
            try (InputStream input = open("panorama.json")) {
                if (input != null) return PanoramaPack.read(input).settings;
            } catch (IOException | RuntimeException e) {
                LOG.warn("Ignoring invalid settings for {}", name, e);
            }
            return new PanoramaSettings();
        }

        BufferedImage vignette() {
            try (InputStream input = open(CaptureVignette.FILE)) {
                int[] size = { CaptureVignette.MASK_SIZE };
                if (input != null) return ImportImages.sample(input, CaptureVignette.FILE, size[0], size);
            } catch (IOException | RuntimeException e) {
                LOG.warn("Ignoring invalid vignette for {}", name, e);
            }
            return null;
        }
    }
}
