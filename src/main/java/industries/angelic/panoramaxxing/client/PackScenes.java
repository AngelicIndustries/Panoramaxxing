package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.apache.logging.log4j.LogManager;

import com.google.common.io.ByteStreams;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Index cubemap prefixes in one pack. Different manifests may point to the same six PNGs. */
final class PackScenes {

    private static final String BACKGROUND = "textures/gui/title/background";
    private static final Pattern FIRST_FACE = Pattern.compile("assets/([a-z0-9_.-]+)/" + BACKGROUND + "/(.+)_0\\.png");
    private static final Pattern MANIFEST = Pattern.compile("assets/[a-z0-9_.-]+/panoramas\\.json");
    private static final Pattern IDENTIFIER = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private final Map<String, String> scenes = new TreeMap<>();
    private final Set<String> manifests = new TreeSet<>();

    static Map<String, String> discover(PackImporter pack, Path root, ZipFile zip) throws IOException {
        PackScenes index = new PackScenes();
        if (zip != null) {
            Enumeration<? extends ZipEntry> files = zip.entries();
            while (files.hasMoreElements()) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Pack scan cancelled");
                index.visit(
                    files.nextElement()
                        .getName());
            }
        } else {
            index.visitFolder(root);
        }
        for (String path : index.manifests) {
            try (InputStream in = pack.open(path)) {
                index.readVistas(in);
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .debug("Skipping invalid {} in {}", path, root, e);
            }
        }
        if (pack.has(DimensionManifest.PACK_PATH)) {
            try (InputStream in = pack.open(DimensionManifest.PACK_PATH)) {
                DimensionManifest manifest = DimensionManifest.read(in);
                index.addScenes(manifest.titles);
                manifest.dimensions.values()
                    .forEach(index::addScenes);
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .debug("Ignoring dimension manifest in {}", root, e);
            }
        }
        // The normal pack entry owns its icon, settings and vignette even when Vistas references it.
        index.scenes.remove(PackImporter.FACES);
        return index.scenes;
    }

    private void addScenes(Iterable<String> names) {
        for (String name : names) {
            if (DimensionManifest.TITLE.equals(name)) continue;
            String prefix = "assets/" + DimensionManifest.directory(name) + "panorama_";
            scenes.put(prefix, name.substring(name.indexOf(':') + 1));
        }
    }

    private void visitFolder(Path root) throws IOException {
        Path assets = root.resolve("assets");
        if (!Files.isDirectory(assets) || !assets.toRealPath()
            .startsWith(root)) return;
        try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(assets)) {
            for (Path namespace : namespaces) {
                if (!Files.isDirectory(namespace) || !namespace.toRealPath()
                    .startsWith(root)) continue;
                if (Files.isRegularFile(namespace.resolve("panoramas.json"))) {
                    visit("assets/" + namespace.getFileName() + "/panoramas.json");
                }
                Path background = namespace.resolve(BACKGROUND);
                if (Files.isDirectory(background) && background.toRealPath()
                    .startsWith(root)) {
                    visitBackground(root, background);
                }
            }
        }
    }

    private void visitBackground(Path root, Path background) throws IOException {
        try (Stream<Path> files = Files.walk(background)) {
            Iterator<Path> paths = files.iterator();
            while (paths.hasNext()) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Pack scan cancelled");
                visit(
                    root.relativize(paths.next())
                        .toString()
                        .replace(File.separatorChar, '/'));
            }
        }
    }

    // Panorandom accepts named sets as well as nested folders under title/background.
    private void visit(String path) {
        if (path.endsWith("_0.png")) {
            Matcher face = FIRST_FACE.matcher(path);
            if (!face.matches() || !valid(path)) return;
            String name = face.group(2);
            String label = name.endsWith("/panorama") ? name.substring(0, name.lastIndexOf('/')) : name;
            if (!face.group(1)
                .equals("minecraft")) label += " (" + face.group(1) + ")";
            scenes.put(path.substring(0, path.length() - "0.png".length()), label);
        } else if (path.endsWith("/panoramas.json") && MANIFEST.matcher(path)
            .matches() && valid(path)) {
                manifests.add(path);
            }
    }

    private static boolean valid(String id) {
        if (!IDENTIFIER.matcher(id)
            .matches()) return false;
        for (String part : id.split("[:/]", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) return false;
        }
        return true;
    }

    private void readVistas(InputStream input) {
        JsonObject groups = new JsonParser()
            .parse(new InputStreamReader(ByteStreams.limit(input, 256 * 1024), StandardCharsets.UTF_8))
            .getAsJsonObject();
        for (Map.Entry<String, JsonElement> group : groups.entrySet()) {
            if (!valid(group.getKey()) || !group.getValue()
                .isJsonObject()) continue;
            JsonElement layers = group.getValue()
                .getAsJsonObject()
                .get("cubemaps");
            if (layers == null || !layers.isJsonArray()) continue;
            // A local panorama has one cube. Number separately importable layers by manifest order.
            int layer = 0;
            for (JsonElement cube : layers.getAsJsonArray()) {
                layer++;
                if (!cube.isJsonObject()) continue;
                JsonElement value = cube.getAsJsonObject()
                    .get("cubemapId");
                if (value == null || !value.isJsonPrimitive()
                    || !value.getAsJsonPrimitive()
                        .isString())
                    continue;
                String id = value.getAsString();
                if (!valid(id)) continue;
                String path = id.indexOf(':') < 0 ? "minecraft/" + id : id.replace(':', '/');
                String name = group.getKey();
                if (layers.getAsJsonArray()
                    .size() > 1) name += " " + layer;
                scenes.putIfAbsent("assets/" + path + "_", name);
            }
        }
    }
}
