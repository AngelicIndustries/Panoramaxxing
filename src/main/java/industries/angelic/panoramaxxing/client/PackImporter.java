package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.apache.logging.log4j.LogManager;

import com.google.common.io.ByteStreams;

/** Read a single installed pack, regardless of the currently enabled pack stack. */
final class PackImporter implements AutoCloseable {

    private static final String FACES = "assets/minecraft/" + PanoramaPack.FACE;
    private static final String SETTINGS = "assets/panoramaxxing/panorama.json";
    private static final String MASK = "assets/panoramaxxing/" + CaptureVignette.FILE;
    private static final long MAX_BYTES = 40L * 1024 * 1024;
    private final Path source;
    private final ZipFile zip;

    private PackImporter(File file) throws IOException {
        source = file.toPath();
        zip = file.isDirectory() ? null : new ZipFile(file);
    }

    @Override
    public void close() throws IOException {
        if (zip != null) zip.close();
    }

    private boolean has(String path) {
        if (zip == null) return Files.isRegularFile(source.resolve(path));
        return zip.getEntry(path) != null;
    }

    private InputStream open(String path) throws IOException {
        if (zip == null) return Files.newInputStream(source.resolve(path));
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) throw new IOException("Missing " + path);
        return zip.getInputStream(entry);
    }

    static final class Entry {

        final File file;
        final BufferedImage icon;
        final int size;

        private Entry(File file, BufferedImage icon, int size) {
            this.file = file;
            this.icon = icon;
            this.size = size;
        }
    }

    static Entry inspect(File file) throws IOException {
        try (PackImporter pack = new PackImporter(file)) {
            for (int i = 0; i < 6; i++) {
                if (!pack.has(FACES + i + ".png")) return null;
            }
            int[] size = new int[1];
            BufferedImage icon = null;
            if (pack.has("pack.png")) {
                try {
                    icon = pack.sample("pack.png", 64, null);
                } catch (IOException | RuntimeException invalid) {
                    LogManager.getLogger("Panoramaxxing")
                        .debug("Bad pack icon in {}", file, invalid);
                }
            }
            BufferedImage front = pack.sample(FACES + "0.png", icon == null ? 64 : 0, size);
            return new Entry(file, icon != null ? icon : front, size[0]);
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
                Entry entry = inspect(file);
                if (entry != null) packs.add(entry);
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Panoramaxxing")
                    .debug("Cannot inspect {}", file, e);
            }
        }
        return packs;
    }

    private BufferedImage sample(String path, int limit, int[] size) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("png")
            .next();
        try (InputStream data = open(path);
            ImageInputStream input = new MemoryCacheImageInputStream(ByteStreams.limit(data, MAX_BYTES))) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width < 1 || height < 1 || Math.max(width, height) > 16384)
                throw new IOException("Invalid image: " + path);
            if (size != null) {
                if (width != height || size[0] != 0 && width != size[0]) throw new IOException("Invalid face: " + path);
                size[0] = width;
            }
            if (limit == 0) return null;
            int step = (Math.max(width, height) + limit - 1) / limit;
            ImageReadParam param = reader.getDefaultReadParam();
            param.setSourceSubsampling(step, step, 0, 0);
            return reader.read(0, param);
        } finally {
            reader.dispose();
        }
    }

    static Result preview(Entry entry) throws IOException {
        if (entry.size > 2048) throw new IOException("Unsupported face size");
        try (PackImporter pack = new PackImporter(entry.file)) {
            Result result = new Result();
            int[] size = { entry.size };
            for (int i = 0; i < 6; i++) {
                if (Thread.currentThread()
                    .isInterrupted()) throw new IOException("Preview cancelled");
                result.faces[i] = pack.sample(FACES + i + ".png", 512, size);
            }
            if (pack.has(MASK)) {
                result.mask = pack.sample(MASK, CaptureVignette.MASK_SIZE, new int[] { CaptureVignette.MASK_SIZE });
            }
            result.settings = pack.settings();
            return result;
        }
    }

    private PanoramaSettings settings() throws IOException {
        if (!has(SETTINGS)) return new PanoramaSettings();
        try (InputStream in = open(SETTINGS)) {
            return PanoramaPack.read(in).settings;
        }
    }

    static String suggest(File file, Path root) {
        String name = file.getName()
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
        String name;
        PanoramaSettings settings;
    }

    static Result copy(File source, Path root, String name) throws IOException {
        if (!PanoramaFiles.validName(name)) throw new IOException("Invalid panorama name");
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, ".import-");
        Result result = new Result();
        try {
            try (PackImporter pack = new PackImporter(source)) {
                for (int i = 0; i < 6; i++) {
                    if (Thread.currentThread()
                        .isInterrupted()) throw new IOException("Import interrupted");
                    result.faces[i] = pack.image(
                        FACES + i + ".png",
                        MenuPanorama.face(stage.toFile(), i)
                            .toPath(),
                        i == 0 ? 0 : result.faces[0].getWidth());
                }
                if (pack.has(MASK)) {
                    result.mask = pack.image(MASK, stage.resolve(CaptureVignette.FILE), CaptureVignette.MASK_SIZE);
                }
                result.settings = pack.settings();
                result.settings.write(stage.toFile());
            }
            Path destination = PanoramaFiles.destination(root, name);
            Files.move(stage, destination);
            result.name = destination.getFileName()
                .toString();
            return result;
        } catch (IOException | RuntimeException error) {
            try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(stage)) {
                for (Path path : files) Files.deleteIfExists(path);
            }
            Files.deleteIfExists(stage);
            throw error;
        }
    }

    // Copy original PNG bytes and inspect the dimensions before allocating a pixel buffer.
    private BufferedImage image(String path, Path target, int expected) throws IOException {
        try (InputStream input = open(path)) {
            if (Files.copy(ByteStreams.limit(input, MAX_BYTES + 1), target) > MAX_BYTES)
                throw new IOException("Image too large: " + path);
        }
        ImageReader reader = ImageIO.getImageReadersByFormatName("png")
            .next();
        try (ImageInputStream input = ImageIO.createImageInputStream(target.toFile())) {
            reader.setInput(input, true, true);
            int size = reader.getWidth(0);
            if (size < 1 || size > 2048 || reader.getHeight(0) != size || (expected != 0 && expected != size))
                throw new IOException("Invalid image dimensions: " + path);
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }
}
