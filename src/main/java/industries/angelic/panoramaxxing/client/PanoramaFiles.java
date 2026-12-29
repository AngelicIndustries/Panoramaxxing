package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CancellationException;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

final class PanoramaFiles {

    private static final Pattern TIMESTAMP = Pattern
        .compile("[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]{2}[.][0-9]{2}[.][0-9]{2}(_[0-9]+)?");
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}\\p{N} _().-]+");

    private static final Pattern DEVICE = Pattern.compile("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?");

    private PanoramaFiles() {}

    static String timestamp() {
        return LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
    }

    static boolean validName(String name) {
        return !MenuPanorama.DEFAULT.equalsIgnoreCase(name) && !name.startsWith(".")
            && !name.endsWith(".")
            && name.trim()
                .equals(name)
            && NAME.matcher(name)
                .matches()
            && !DEVICE.matcher(name)
                .matches();
    }

    static String displayName(String name) {
        if (!TIMESTAMP.matcher(name)
            .matches()) return name;
        String stamp = name.substring(0, 19)
            .replace('_', ' ')
            .replace('.', ':');
        return name.length() == 19 ? stamp : stamp + " #" + name.substring(20);
    }

    static final class Writer {

        volatile int written;
        private volatile boolean cancelled;
        private boolean published;

        synchronized boolean cancel() {
            if (published) return false;
            cancelled = true;
            return true;
        }

        private synchronized Path publish(Path stage, Path destination) throws IOException {
            if (cancelled) throw new CancellationException();
            Path result = Files.move(stage, destination);
            published = true;
            return result;
        }
    }

    static void delete(Path directory) throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid panorama folder");
        // Never recursively delete the directory. Players may keep other files beside the faces.
        for (int i = 0; i < 6; i++) Files.deleteIfExists(directory.resolve("panorama_" + i + ".png"));
        Files.deleteIfExists(directory.resolve(CaptureVignette.FILE));
        Files.deleteIfExists(directory.resolve(PanoramaSettings.FILE));
        Files.deleteIfExists(directory.resolve(Favourites.MARKER));
        try {
            Files.delete(directory);
        } catch (DirectoryNotEmptyException ignored) {
            // Leave unrelated files alone.
        }
    }

    static Path destination(Path root, String base) {
        Path destination = root.resolve(base);
        for (int i = 2; Files.exists(destination); i++) {
            destination = root.resolve(base + "_" + i);
        }
        return destination;
    }

    static Path save(Path root, String name, int size, CubeCapture capture, Writer writer) throws IOException {
        int[][] faces = capture.faces;
        Files.createDirectories(root);
        String base = name.isEmpty() ? timestamp() : name;
        if (!validName(base)) throw new IOException("Invalid capture name");
        Path destination = destination(root, base);
        // Publish all six files together. A failed write must not leave a partial panorama.
        Path stage = Files.createTempDirectory(root, ".capture-");
        try {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            CubeStitcher stitcher = new CubeStitcher(size, faces);
            for (int i = 0; i < faces.length; i++) {
                if (writer.cancelled) throw new CancellationException();
                image.setRGB(0, 0, size, size, stitcher.face(i), 0, size);
                if (!ImageIO.write(
                    image,
                    "PNG",
                    stage.resolve("panorama_" + i + ".png")
                        .toFile())) {
                    throw new IOException("No PNG writer available");
                }
                writer.written = i + 1;
            }
            if (capture.vignette != null && !ImageIO.write(
                capture.vignette,
                "PNG",
                stage.resolve(CaptureVignette.FILE)
                    .toFile())) {
                throw new IOException("No PNG writer available");
            }
            return writer.publish(stage, destination);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(stage.resolve(CaptureVignette.FILE));
            for (int i = 0; i < faces.length; i++) Files.deleteIfExists(stage.resolve("panorama_" + i + ".png"));
            Files.deleteIfExists(stage);
            throw e;
        }
    }
}
