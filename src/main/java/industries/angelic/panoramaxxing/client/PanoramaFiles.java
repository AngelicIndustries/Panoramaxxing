package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.imageio.ImageIO;

final class PanoramaFiles {

    private PanoramaFiles() {}

    static Path save(Path root, int size, int[][] faces) throws IOException {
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
                image.setRGB(0, 0, size, size, stitcher.face(i), 0, size);
                if (!ImageIO.write(
                    image,
                    "PNG",
                    stage.resolve("panorama_" + i + ".png")
                        .toFile())) {
                    throw new IOException("No PNG writer available");
                }
            }
            return Files.move(stage, destination);
        } catch (IOException | RuntimeException e) {
            for (int i = 0; i < faces.length; i++) Files.deleteIfExists(stage.resolve("panorama_" + i + ".png"));
            Files.deleteIfExists(stage);
            throw e;
        }
    }
}
