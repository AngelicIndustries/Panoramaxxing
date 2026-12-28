package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;

/** Optional opening camera stored alongside one capture. */
final class PanoramaFrame {

    private static final String FILE = "frame.properties";
    final float yaw;
    final float pitch;
    final float fov;

    PanoramaFrame(float yaw, float pitch, float fov) {
        this.yaw = yaw % 360;
        this.pitch = pitch;
        this.fov = fov;
    }

    static PanoramaFrame read(File directory) {
        Path path = directory.toPath()
            .resolve(FILE);
        if (!Files.isRegularFile(path)) return null;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            values.load(in);
            float yaw = Float.parseFloat(values.getProperty("yaw", ""));
            float pitch = Float.parseFloat(values.getProperty("pitch", ""));
            float fov = Float.parseFloat(values.getProperty("fov", ""));
            if (Float.isFinite(yaw) && pitch >= -90 && pitch <= 90 && fov >= 20 && fov <= 120) {
                return new PanoramaFrame(yaw, pitch, fov);
            }
            throw new IllegalArgumentException("Camera outside supported range");
        } catch (IOException | IllegalArgumentException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Ignoring invalid frame {}", path, e);
            return null;
        }
    }

    static void write(File directory, PanoramaFrame frame) throws IOException {
        Path root = directory.toPath();
        Path path = root.resolve(FILE);
        if (frame == null) {
            Files.deleteIfExists(path);
            return;
        }
        Path temp = Files.createTempFile(root, "frame-", ".tmp");
        try {
            String data = "yaw=" + frame.yaw + "\npitch=" + frame.pitch + "\nfov=" + frame.fov + "\n";
            Files.write(temp, data.getBytes(StandardCharsets.US_ASCII));
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
