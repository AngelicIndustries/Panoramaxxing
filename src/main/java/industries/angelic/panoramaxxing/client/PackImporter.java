package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.apache.logging.log4j.LogManager;

/** Read one pack or a set of six loose faces, independent of the active resource packs. */
final class PackImporter implements AutoCloseable {

    static final int MAX_SIZE = ImportImages.MAX_SIZE;
    private static final String VIEW = "view.json";
    private static final Pattern LOOSE_FACE = Pattern.compile("(?i)(panorama|face)_([0-5])\\.png");
    static final String FACES = "assets/minecraft/" + PanoramaPack.FACE;
    private static final String SETTINGS = "assets/panoramaxxing/panorama.json";
    private static final String MASK = "assets/panoramaxxing/" + CaptureVignette.FILE;
    private final Path source;
    private final ZipFile zip;

    PackImporter(File file) throws IOException {
        source = file.toPath()
            .toRealPath();
        zip = file.isDirectory() ? null : new ZipFile(file);
    }

    @Override
    public void close() throws IOException {
        if (zip != null) zip.close();
    }

    boolean has(String path) {
        if (zip == null) return Files.isRegularFile(source.resolve(path));
        return zip.getEntry(path) != null;
    }

    InputStream open(String path) throws IOException {
        if (zip == null) {
            Path file = source.resolve(path)
                .toRealPath();
            if (!file.startsWith(source) || !Files.isRegularFile(file))
                throw new IOException("Invalid pack path: " + path);
            return Files.newInputStream(file);
        }
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) throw new IOException("Missing " + path);
        return zip.getInputStream(entry);
    }

    static final class Entry {

        final File file;
        private final String prefix;
        private final String scene;
        private final String[] looseFaces;
        private final PanoramaFrame opening;
        private PanoramaSettings duplicateSettings;
        final BufferedImage icon;
        final int size;

        private Entry(File file, String prefix, String scene, String[] looseFaces, BufferedImage icon, int size,
            PanoramaFrame opening) {
            this.file = file;
            this.prefix = prefix;
            this.scene = scene;
            this.looseFaces = looseFaces;
            this.opening = opening;
            this.icon = icon;
            this.size = size;
        }

        boolean loose() {
            return looseFaces != null;
        }

        String label() {
            return scene == null ? file.getName() : scene + " - " + file.getName();
        }

        boolean local() {
            return "panorama_".equals(prefix);
        }

        private String sidecar(String file) {
            if (prefix == null || !prefix.contains("/" + ModpackAssets.DIRECTORY) || !prefix.endsWith("/panorama_"))
                return null;
            return prefix.substring(0, prefix.lastIndexOf('/') + 1) + file;
        }

        private String mask() {
            return local() ? CaptureVignette.FILE : FACES.equals(prefix) ? MASK : sidecar(CaptureVignette.FILE);
        }

        private PanoramaSettings settings(PackImporter pack) throws IOException {
            if (duplicateSettings != null) return duplicateSettings;
            if (local()) return PanoramaSettings.read(file);
            if (FACES.equals(prefix)) return pack.settings(SETTINGS);
            String metadata = sidecar("panorama.json");
            if (metadata != null) return pack.settings(metadata);
            PanoramaSettings settings = new PanoramaSettings();
            settings.frame = opening;
            return settings;
        }

        String face(int index) {
            return loose() ? looseFaces[index] : prefix + index + ".png";
        }

        boolean sameSource(Entry other) {
            return file.equals(other.file) && face(0).equals(other.face(0));
        }
    }

    static final class FaceError extends IOException {

        final String key;
        final String file;

        FaceError(String key, String file) {
            super(key + ": " + file);
            this.key = key;
            this.file = file;
        }
    }

    // Match the selected family only. Never combine two captures sharing a directory.
    private static Entry inspectFaces(File picked) throws IOException {
        Matcher match = LOOSE_FACE.matcher(picked.getName());
        boolean pickedView = VIEW.equalsIgnoreCase(picked.getName());
        if (!pickedView && !match.matches()) throw new FaceError("faceName", picked.getName());
        String family = pickedView ? "panorama" : match.group(1);
        File folder = picked.getAbsoluteFile()
            .getParentFile();
        String[] faces = new String[6];
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder.toPath())) {
            for (Path path : files) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Scan cancelled");
                String name = path.getFileName()
                    .toString();
                Matcher candidate = LOOSE_FACE.matcher(name);
                if (!candidate.matches() || !family.equalsIgnoreCase(candidate.group(1)) || !Files.isRegularFile(path))
                    continue;
                int index = Integer.parseInt(candidate.group(2));
                if (faces[index] != null) throw new FaceError("duplicate", name);
                faces[index] = name;
            }
        }
        for (int i = 0; i < faces.length; i++) {
            if (faces[i] == null) throw new FaceError("missing", family + "_" + i + ".png");
        }
        try (PackImporter pack = new PackImporter(folder)) {
            int[] size = new int[1];
            for (String face : faces) {
                pack.sample(face, 0, size);
                if (size[0] > MAX_SIZE) throw new FaceError("large", face);
            }
            // Resolve the optional sidecar once so preview and import use the same opening view.
            PanoramaFrame opening = null;
            String view = pickedView ? picked.getName() : VIEW;
            if (pickedView || ("panorama".equalsIgnoreCase(family) && pack.has(view))) {
                try (InputStream in = pack.open(view)) {
                    opening = PanoramaPack.readImmersiveView(in);
                } catch (IOException | RuntimeException invalid) {
                    if (pickedView) throw new FaceError("invalidView", view);
                    LogManager.getLogger("Panoramaxxing")
                        .debug("Ignoring invalid panorama view in {}", folder);
                }
            }
            return new Entry(folder, null, null, faces, pack.sample(faces[0], 64, size), size[0], opening);
        }
    }

    static List<Entry> local(File directory, PanoramaSettings settings) throws IOException {
        try (PackImporter pack = new PackImporter(directory)) {
            int[] size = new int[1];
            pack.sample("panorama_0.png", 0, size);
            Entry entry = new Entry(directory, "panorama_", null, null, null, size[0], null);
            entry.duplicateSettings = settings;
            return Collections.singletonList(entry);
        }
    }

    static List<Entry> mainScene(File file, String prefix) throws IOException {
        // Duplicate the visible cube only, even for packs that also contain named scenes.
        List<Entry> entries = new ArrayList<>();
        try (PackImporter pack = new PackImporter(file)) {
            pack.addScene(entries, file, prefix, null);
        }
        return entries;
    }

    static List<Entry> inspectAll(File file) throws IOException {
        if (file.isFile()) {
            String name = file.getName()
                .toLowerCase(Locale.ROOT);
            if (name.endsWith(".json") && !VIEW.equals(name)) throw new FaceError("viewName", name);
            if (VIEW.equals(name) || name.endsWith(".png")) return Collections.singletonList(inspectFaces(file));
        }
        List<Entry> entries = new ArrayList<>();
        try (PackImporter pack = new PackImporter(file)) {
            pack.addScene(entries, file, FACES, null);
            for (Map.Entry<String, String> scene : PackScenes.discover(pack, pack.source, pack.zip)
                .entrySet()) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Pack scan cancelled");
                pack.addScene(entries, file, scene.getKey(), scene.getValue());
            }
        }
        return entries;
    }

    private void addScene(List<Entry> entries, File file, String prefix, String scene) {
        for (int i = 0; i < 6; i++) {
            if (!has(prefix + i + ".png")) return;
        }
        BufferedImage icon = null;
        if (FACES.equals(prefix) && has("pack.png")) {
            try {
                icon = sample("pack.png", 64, null);
            } catch (IOException | RuntimeException invalid) {
                LogManager.getLogger("Panoramaxxing")
                    .debug("Bad pack icon in {}", file, invalid);
            }
        }
        try {
            int[] size = new int[1];
            String front = prefix + "0.png";
            sample(front, 0, size);
            if (icon == null) icon = size[0] > MAX_SIZE ? new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                : sample(front, 64, size);
            entries.add(new Entry(file, prefix, scene, null, icon, size[0], null));
        } catch (IOException | RuntimeException invalid) {
            LogManager.getLogger("Panoramaxxing")
                .debug("Skipping invalid panorama {} in {}", prefix, file, invalid);
        }
    }

    static List<Entry> scan(File folder) throws IOException {
        File[] files = folder.listFiles();
        if (files == null) throw new IOException("Cannot list " + folder);
        Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        List<Entry> packs = new ArrayList<>();
        for (File file : files) {
            if (Thread.currentThread()
                .isInterrupted()) break;
            if (!file.isDirectory() && !file.getName()
                .toLowerCase(Locale.ROOT)
                .endsWith(".zip")) continue;
            try {
                packs.addAll(inspectAll(file));
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .debug("Cannot inspect {}", file, e);
            }
        }
        return packs;
    }

    BufferedImage sample(String path, int limit, int[] size) throws IOException {
        try (InputStream data = open(path)) {
            return ImportImages.sample(data, path, limit, size);
        }
    }

    static Result preview(Entry entry) throws IOException {
        return preview(entry, 512);
    }

    static Result preview(File file, String prefix, PanoramaSettings settings) throws IOException {
        // The first decoded face establishes the edge length for all six faces.
        Entry entry = new Entry(file, prefix, null, null, null, 0, null);
        entry.duplicateSettings = settings;
        return preview(entry, 1024);
    }

    private static Result preview(Entry entry, int limit) throws IOException {
        if (entry.size > MAX_SIZE) throw new IOException("Unsupported face size");
        try (PackImporter pack = new PackImporter(entry.file)) {
            Result result = new Result();
            int[] size = { entry.size };
            for (int i = 0; i < 6; i++) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Preview cancelled");
                result.faces[i] = pack.sample(entry.face(i), limit, size);
            }
            String mask = entry.mask();
            if (mask != null && pack.has(mask)) {
                result.mask = pack.sample(mask, CaptureVignette.MASK_SIZE, new int[] { CaptureVignette.MASK_SIZE });
            }
            result.settings = entry.settings(pack);
            return result;
        }
    }

    private PanoramaSettings settings(String metadata) throws IOException {
        if (!has(metadata)) return new PanoramaSettings();
        try (InputStream in = open(metadata)) {
            return PanoramaPack.read(in).settings;
        } catch (RuntimeException invalid) {
            // Match the menu when a pack has usable faces but invalid optional settings.
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid panorama settings in {}", source, invalid);
            return new PanoramaSettings();
        }
    }

    static String suggest(Entry entry, Path root) {
        String name = entry.label()
            .replaceFirst("(?i)\\.zip$", "")
            .replaceAll("[^\\p{L}\\p{M}\\p{N} _().-]", "_")
            .trim();
        if (name.length() > 40) name = name.substring(0, 40)
            .trim();
        if (!PanoramaFiles.validName(name)) name = PanoramaFiles.timestamp();
        return PanoramaFiles.destination(root, name)
            .getFileName()
            .toString();
    }

    static final class Result {

        final BufferedImage[] faces = new BufferedImage[6];
        BufferedImage mask;
        PanoramaSettings settings;
    }

    static String copy(Entry entry, Path root, String name, boolean downsample) throws IOException {
        if (!PanoramaFiles.validName(name)) throw new IOException("Invalid panorama name");
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, ".import-");
        try {
            try (PackImporter pack = new PackImporter(entry.file)) {
                for (int i = 0; i < 6; i++) {
                    if (Thread.currentThread()
                        .isInterrupted()) throw new IOException("Import interrupted");
                    pack.image(
                        entry.face(i),
                        MenuPanorama.face(stage.toFile(), i)
                            .toPath(),
                        entry.size,
                        downsample);
                }
                String mask = entry.mask();
                if (mask != null && pack.has(mask)) {
                    pack.image(mask, stage.resolve(CaptureVignette.FILE), CaptureVignette.MASK_SIZE, false);
                }
                entry.settings(pack)
                    .write(stage.toFile());
            }
            Path destination = PanoramaFiles.destination(root, name);
            Files.move(stage, destination);
            return destination.getFileName()
                .toString();
        } catch (IOException | RuntimeException error) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(stage)) {
                for (Path path : files) Files.deleteIfExists(path);
            }
            Files.deleteIfExists(stage);
            throw error;
        }
    }

    private void image(String path, Path target, int expected, boolean downsample) throws IOException {
        try (InputStream data = open(path)) {
            ImportImages.copy(data, path, target, expected, downsample);
        }
    }
}
