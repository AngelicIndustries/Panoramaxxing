package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;

import org.apache.commons.io.FileUtils;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** A snapshot of explicit local choices. A capture shared by several roles is written once. */
final class DimensionBundle {

    final Map<Integer, List<String>> assignments = new TreeMap<>();
    final List<String> titles;
    final Map<String, String> scenes = new TreeMap<>();
    private final File root = MenuPanorama.root();

    DimensionBundle(Map<Integer, List<String>> draft, List<String> selected, Map<String, String> preferredIds) {
        titles = new ArrayList<>(selected);
        for (String title : titles) scenes.put(title, "");
        draft.forEach((id, names) -> {
            if (names.isEmpty()) return;
            assignments.put(id, new ArrayList<>(names));
            for (String name : names) scenes.put(name, "");
        });
        // The same slug may come from multiple captures, e.g. "Lake View" and "Lake_View".
        Set<String> used = new HashSet<>();
        // Retain CMM image paths even when an identical gallery shot has a different name.
        for (String name : scenes.keySet()) {
            String id = preferredIds.get(name);
            if (id != null && used.add(id)) scenes.put(name, id);
        }
        scenes.replaceAll((name, existing) -> {
            if (!existing.isEmpty()) return existing;
            String base = ModpackAssets.suggest(name);
            if (!ModpackAssets.valid(base)) base = "_" + base;
            String id = base;
            for (int suffix = 2; !used.add(id); suffix++) id = base + "_" + suffix;
            return id;
        });
    }

    private String reference(String name, String namespace, boolean assets) {
        if (!assets && !titles.isEmpty()
            && titles.get(0)
                .equals(name))
            return DimensionManifest.TITLE;
        return namespace + ":" + scenes.get(name);
    }

    private JsonArray references(List<String> names, String namespace, boolean assets) {
        JsonArray choices = new JsonArray();
        for (String name : names) choices.add(new JsonPrimitive(reference(name, namespace, assets)));
        return choices;
    }

    private byte[] manifest(String base, String namespace, boolean assets) throws IOException {
        JsonObject map = new JsonObject();
        assignments.forEach((id, names) -> map.add(id.toString(), references(names, namespace, assets)));
        JsonObject json = new JsonObject();
        json.addProperty("version", 1);
        json.addProperty("packName", base);
        json.addProperty("namespace", namespace);
        if (!titles.isEmpty()) json.add("titles", references(titles, namespace, assets));
        json.add("dimensions", map);
        byte[] bytes = json(json);
        if (bytes.length > DimensionManifest.MAX_BYTES) throw new IOException("Dimension map too large");
        return bytes;
    }

    private static byte[] json(JsonObject object) {
        return ModpackAssets.pretty(object)
            .getBytes(StandardCharsets.UTF_8);
    }

    private interface Output {

        void copy(String path, Path source) throws IOException;

        void write(String path, byte[] bytes) throws IOException;
    }

    private void writeScenes(Output output, boolean assets, String namespace, boolean settings) throws IOException {
        String prefix = assets ? "config/txloader/load/" : "assets/";
        for (String name : scenes.keySet()) {
            File capture = new File(root, name);
            String ref = reference(name, namespace, assets);
            String folder = prefix + DimensionManifest.directory(ref);
            int[] size = new int[1];
            for (int i = 0; i < 6; i++) {
                Path file = MenuPanorama.face(capture, i)
                    .toPath();
                ImportImages.readFile(file, 0, size);
                if (size[0] > ImportImages.MAX_SIZE) throw new IOException("Oversized panorama " + file);
                output.copy(folder + file.getFileName(), file);
            }
            if (!settings) continue;
            String metadata = prefix + DimensionManifest.metadata(ref);
            output.write(metadata + "panorama.json", json(PanoramaPack.settings(PanoramaSettings.read(capture))));
            Path mask = capture.toPath()
                .resolve(CaptureVignette.FILE);
            if (Files.isRegularFile(mask)) {
                ImportImages.readFile(mask, 0, new int[] { CaptureVignette.MASK_SIZE });
                output.copy(metadata + CaptureVignette.FILE, mask);
            }
        }
    }

    Path write(Path destination, String base, String namespace, boolean assets, boolean settings) throws IOException {
        if (!ModpackAssets.valid(namespace) || base.isEmpty()
            || !base.equals(PackWriter.fileName(base))
            || scenes.isEmpty()) throw new IOException("Invalid dimension export");
        for (String name : scenes.keySet()) {
            if (!PanoramaFiles.validName(name)) throw new IOException("Invalid local panorama");
        }
        byte[] map = manifest(base, namespace, assets);
        if (assets) {
            Path stage = Files.createTempDirectory(destination, ".export-");
            try {
                Output output = new Output() {

                    private Path file(String name) throws IOException {
                        Path path = stage.resolve(name);
                        Files.createDirectories(path.getParent());
                        return path;
                    }

                    public void copy(String name, Path source) throws IOException {
                        Files.copy(source, file(name));
                    }

                    public void write(String name, byte[] bytes) throws IOException {
                        Files.write(file(name), bytes);
                    }
                };
                output.write("config/panoramaxxing/dimensions/" + namespace + ".json", map);
                writeScenes(output, true, namespace, settings);
                if (!titles.isEmpty()) ModpackAssets.writeSnippet(stage, namespace, scenes.get(titles.get(0)));
                return PackWriter.publish(stage, base, "");
            } catch (IOException | RuntimeException error) {
                FileUtils.deleteDirectory(stage.toFile());
                throw error;
            }
        }

        String coverName = titles.isEmpty() ? scenes.keySet()
            .iterator()
            .next() : titles.get(0);
        File cover = MenuPanorama.face(new File(root, coverName), 0);
        return PackWriter.writeZip(destination, base, cover, zip -> {
            Output output = new Output() {

                public void copy(String name, Path source) throws IOException {
                    zip.putNextEntry(new ZipEntry(name));
                    Files.copy(source, zip);
                }

                public void write(String name, byte[] bytes) throws IOException {
                    zip.putNextEntry(new ZipEntry(name));
                    zip.write(bytes);
                }
            };
            output.write(DimensionManifest.PACK_PATH, map);
            writeScenes(output, false, namespace, settings);
        });
    }
}
