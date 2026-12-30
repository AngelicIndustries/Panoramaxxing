package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.io.FileUtils;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import com.google.common.hash.HashingInputStream;
import com.google.common.io.ByteStreams;
import com.google.common.io.CountingInputStream;
import com.google.gson.JsonObject;

/** Read an export without modifying the gallery. Only publish() may create local captures. */
final class PackDraft {

    static final class Problem extends IOException {

        final String key, detail;

        Problem(String key, String detail) {
            super(key + " " + detail);
            this.key = key;
            this.detail = detail;
        }
    }

    private final File source;
    private final Map<String, Scene> scenes = new LinkedHashMap<>();
    private final DimensionManifest manifest;
    private final String prefix;
    final boolean assets;
    final String name, namespace;
    boolean settings;
    int imports;

    private PackDraft(File source, boolean assets, PackImporter pack) throws IOException {
        this.source = source;
        this.assets = assets;
        prefix = assets ? "config/txloader/load/" : "assets/";
        String path = assets ? findManifest(source.toPath()) : DimensionManifest.PACK_PATH;
        if (!pack.has(path)) throw new Problem("noMap", "");
        try (InputStream input = pack.open(path)) {
            manifest = DimensionManifest.read(input, true);
        }
        String base = PackWriter.fileName(manifest.packName);
        name = base.isEmpty() ? PackWriter.fileName(source.getName()) : base;
        // Early combined packs shipped a vanilla title without listing it in the map.
        if (!assets && manifest.titles.isEmpty() && pack.has(PackImporter.FACES + "0.png"))
            manifest.titles.add(DimensionManifest.TITLE);
        for (String ref : manifest.titles) scenes.computeIfAbsent(ref, Scene::new);
        for (List<String> refs : manifest.dimensions.values()) {
            for (String ref : refs) scenes.computeIfAbsent(ref, Scene::new);
        }
        if (scenes.isEmpty()) throw new Problem("empty", "");
        String domain = manifest.namespace;
        for (String ref : scenes.keySet()) {
            if (DimensionManifest.TITLE.equals(ref)) continue;
            String next = ref.substring(0, ref.indexOf(':'));
            if (!domain.isEmpty() && !next.equals(domain)) throw new Problem("domains", "");
            domain = next;
        }
        namespace = domain.isEmpty() ? "modpack" : domain;
        if (!ModpackAssets.valid(namespace)) throw new Problem("invalid", "");
    }

    private static String findManifest(Path folder) throws IOException {
        String directory = "config/panoramaxxing/dimensions/";
        Path root = folder.toRealPath();
        Path maps = root.resolve(directory);
        if (!Files.isDirectory(maps) || !maps.toRealPath()
            .startsWith(root)) throw new Problem("noFolder", "");
        try (Stream<Path> paths = Files.list(maps)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                .filter(
                    p -> p.toString()
                        .endsWith(".json"))
                .limit(2)
                .collect(Collectors.toList());
            if (files.isEmpty()) throw new Problem("noFolder", "");
            if (files.size() != 1) throw new Problem("many", "");
            return directory + files.get(0)
                .getFileName();
        }
    }

    static PackDraft inspect(File source, boolean assets) throws IOException {
        try (PackImporter pack = new PackImporter(source)) {
            PackDraft draft = new PackDraft(source, assets, pack);
            Map<Long, List<File>> candidates = new HashMap<>();
            for (String local : MenuPanorama.captures()) {
                File dir = new File(MenuPanorama.root(), local);
                long length = MenuPanorama.face(dir, 0)
                    .length();
                candidates.computeIfAbsent(length, ignored -> new ArrayList<>())
                    .add(dir);
            }
            for (Scene scene : draft.scenes.values()) {
                scene.inspect(pack);
                List<File> matches = candidates.get(scene.firstLength);
                if (matches != null) {
                    for (Iterator<File> it = matches.iterator(); it.hasNext();) {
                        File dir = it.next();
                        if (scene.matches(dir)) {
                            scene.local = dir.getName();
                            it.remove();
                            break;
                        }
                    }
                }
                if (scene.local == null) draft.imports++;
            }
            return draft;
        }
    }

    int titles() {
        return manifest.titles.size();
    }

    int dimensions() {
        return manifest.dimensions.size();
    }

    int total() {
        return scenes.size();
    }

    private static HashCode fingerprint(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file);
            HashingInputStream stream = new HashingInputStream(Hashing.sha256(), input)) {
            drain(stream);
            return stream.hash();
        }
    }

    private static void drain(InputStream stream) throws IOException {
        byte[] buffer = new byte[65536];
        while (stream.read(buffer) != -1) {
            if (Thread.currentThread()
                .isInterrupted()) throw new InterruptedIOException();
        }
    }

    private final class Scene {

        final String ref, folder, metadata;
        final HashCode[] faces = new HashCode[6];
        HashCode mask;
        long firstLength;
        int size;
        PanoramaSettings view;
        JsonObject appearance;
        String local;

        Scene(String ref) {
            this.ref = ref;
            folder = prefix + DimensionManifest.directory(ref);
            metadata = prefix + DimensionManifest.metadata(ref);
        }

        private HashCode check(PackImporter pack, String path, int[] edge) throws IOException {
            if (!pack.has(path)) throw new Problem("missing", ref + " / " + fileName(path));
            try (InputStream input = pack.open(path);
                CountingInputStream counted = new CountingInputStream(
                    ByteStreams.limit(input, ImportImages.MAX_BYTES + 1));
                HashingInputStream stream = new HashingInputStream(Hashing.sha256(), counted)) {
                ImportImages.sample(stream, path, 64, edge);
                drain(stream);
                if (counted.getCount() > ImportImages.MAX_BYTES) throw new IOException("Image too large");
                if (size == 0) firstLength = counted.getCount();
                return stream.hash();
            } catch (IOException | RuntimeException invalid) {
                throw new Problem("damaged", ref + " / " + fileName(path));
            }
        }

        void inspect(PackImporter pack) throws IOException {
            int[] edge = { 0 };
            for (int i = 0; i < 6; i++) {
                faces[i] = check(pack, folder + "panorama_" + i + ".png", edge);
                size = edge[0];
            }
            String path = metadata + "panorama.json";
            if (pack.has(path)) {
                try (InputStream input = pack.open(path)) {
                    view = PanoramaPack.read(input).settings;
                    appearance = PanoramaPack.settings(view);
                    settings = true;
                } catch (IOException | RuntimeException invalid) {
                    throw new Problem("damaged", ref + " / panorama.json");
                }
            }
            if (pack.has(metadata + CaptureVignette.FILE)) {
                mask = check(pack, metadata + CaptureVignette.FILE, new int[] { CaptureVignette.MASK_SIZE });
                settings = true;
            }
        }

        boolean matches(File dir) throws IOException {
            try {
                for (int i = 0; i < 6; i++) {
                    if (!faces[i].equals(
                        fingerprint(
                            MenuPanorama.face(dir, i)
                                .toPath())))
                        return false;
                }
                if (appearance != null && !appearance.equals(PanoramaPack.settings(PanoramaSettings.read(dir))))
                    return false;
                Path vignette = dir.toPath()
                    .resolve(CaptureVignette.FILE);
                if (mask != null) return mask.equals(fingerprint(vignette));
                return appearance == null || !Files.exists(vignette);
            } catch (InterruptedIOException stop) {
                throw stop;
            } catch (IOException unreadable) {
                return false;
            }
        }

        String id() {
            return ref.substring(ref.indexOf(':') + 1);
        }

        void stage(PackImporter pack, Path temp) throws IOException {
            Path dir = Files.createTempDirectory(temp, "scene-");
            for (int i = 0; i < 6; i++) {
                String face = "panorama_" + i + ".png";
                copy(pack, folder + face, dir.resolve(face), size, faces[i]);
            }
            if (mask != null) copy(
                pack,
                metadata + CaptureVignette.FILE,
                dir.resolve(CaptureVignette.FILE),
                CaptureVignette.MASK_SIZE,
                mask);
            if (view != null) view.write(dir.toFile());
            stage = dir;
        }

        Path stage;
    }

    private static String fileName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static void copy(PackImporter pack, String path, Path target, int size, HashCode expected)
        throws IOException {
        try (InputStream input = pack.open(path)) {
            ImportImages.copy(input, path, target, size, false);
        }
        if (!expected.equals(fingerprint(target))) throw new Problem("changed", "");
    }

    // All files must pass validation before any new directory is made visible.
    void publish() throws IOException {
        Path root = MenuPanorama.root()
            .toPath();
        Files.createDirectories(root);
        Path temp = Files.createTempDirectory(root, ".pack-");
        List<Path> added = new ArrayList<>();
        try {
            try (PackImporter pack = new PackImporter(source)) {
                for (Scene scene : scenes.values()) {
                    if (scene.local == null) scene.stage(pack, temp);
                    else if (!scene.matches(
                        root.resolve(scene.local)
                            .toFile()))
                        throw new Problem("changed", "");
                }
            }
            for (Scene scene : scenes.values()) {
                if (scene.local != null) continue;
                String id = DimensionManifest.TITLE.equals(scene.ref) ? name : scene.id();
                if (!PanoramaFiles.validName(id) || id.length() > 64) id = "Panorama";
                Path destination = PanoramaFiles.destination(root, id);
                Files.move(scene.stage, destination);
                added.add(destination);
                scene.local = destination.getFileName()
                    .toString();
            }
        } catch (IOException | RuntimeException failed) {
            for (Path path : added) PanoramaFiles.delete(path);
            throw failed;
        } finally {
            FileUtils.deleteQuietly(temp.toFile());
        }
    }

    private List<String> localNames(List<String> refs) {
        List<String> names = new ArrayList<>();
        for (String ref : refs) names.add(scenes.get(ref).local);
        return names;
    }

    void restore(List<String> titles, Map<Integer, List<String>> destinations, Map<String, String> ids) {
        titles.clear();
        titles.addAll(localNames(manifest.titles));
        destinations.clear();
        manifest.dimensions.forEach((key, refs) -> destinations.put(key, localNames(refs)));
        ids.clear();
        for (Scene scene : scenes.values()) {
            if (!DimensionManifest.TITLE.equals(scene.ref)) ids.put(scene.local, scene.id());
        }
    }
}
