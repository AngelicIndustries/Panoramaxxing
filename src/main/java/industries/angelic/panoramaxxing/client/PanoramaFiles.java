package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CancellationException;

import javax.imageio.ImageIO;

final class PanoramaFiles {

    private PanoramaFiles() {}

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

    static Path save(Path root, int size, CubeCapture capture, Writer writer) throws IOException {
        int[][] faces = capture.faces;
        Files.createDirectories(root);
        String stamp = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
        Path destination = root.resolve(stamp);
        for (int i = 2; Files.exists(destination); i++) {
            destination = root.resolve(stamp + "_" + i);
        }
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
