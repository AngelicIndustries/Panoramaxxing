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

/** A snapshot of explicit local choices. Both export formats write the same map and scene bytes. */
final class DimensionBundle {

    final Map<Integer, List<String>> assignments = new TreeMap<>();
    final Map<String, String> scenes = new TreeMap<>();
    private final File root = MenuPanorama.root();

    DimensionBundle(Map<Integer, List<String>> draft) {
        draft.forEach((id, names) -> {
            if (names.isEmpty()) return;
            assignments.put(id, new ArrayList<>(names));
            for (String name : names) scenes.put(name, "");
        });
        // The same slug may come from multiple captures, e.g. "Lake View" and "Lake_View".
        Set<String> used = new HashSet<>();
        scenes.replaceAll((name, ignored) -> {
            String base = ModpackAssets.suggest(name);
            if (!ModpackAssets.valid(base)) base = "_" + base;
            String id = base;
            for (int suffix = 2; !used.add(id); suffix++) id = base + "_" + suffix;
            return id;
        });
    }

    private byte[] manifest(String namespace) throws IOException {
        JsonObject map = new JsonObject();
        assignments.forEach((id, names) -> {
            JsonArray choices = new JsonArray();
            for (String name : names)
                choices.add(new com.google.gson.JsonPrimitive(namespace + ":" + scenes.get(name)));
            map.add(id.toString(), choices);
        });
        JsonObject json = new JsonObject();
        json.addProperty("version", 1);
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

    private void writeScenes(Output output, String prefix, String namespace, boolean settings) throws IOException {
        for (Map.Entry<String, String> entry : scenes.entrySet()) {
            File capture = new File(root, entry.getKey());
            String folder = prefix + DimensionManifest.directory(namespace + ":" + entry.getValue());
            int[] size = new int[1];
            for (int i = 0; i < 6; i++) {
                Path file = MenuPanorama.face(capture, i)
                    .toPath();
                ImportImages.readFile(file, 0, size);
                if (size[0] > ImportImages.MAX_SIZE) throw new IOException("Oversized panorama " + file);
                output.copy(folder + file.getFileName(), file);
            }
            if (!settings) continue;
            output.write(folder + "panorama.json", json(PanoramaPack.settings(PanoramaSettings.read(capture))));
            Path mask = capture.toPath()
                .resolve(CaptureVignette.FILE);
            if (Files.isRegularFile(mask)) {
                ImportImages.readFile(mask, 0, new int[] { CaptureVignette.MASK_SIZE });
                output.copy(folder + CaptureVignette.FILE, mask);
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
        byte[] map = manifest(namespace);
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
                writeScenes(output, "config/txloader/load/", namespace, settings);
                return PackWriter.publish(stage, base, "");
            } catch (IOException | RuntimeException error) {
                FileUtils.deleteDirectory(stage.toFile());
                throw error;
            }
        }

        File cover = MenuPanorama.face(
            new File(
                root,
                scenes.keySet()
                    .iterator()
                    .next()),
            0);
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
            writeScenes(output, "assets/", namespace, settings);
        });
    }
}
