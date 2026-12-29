package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.Arrays;

import org.apache.logging.log4j.LogManager;

/** Sample the saved opening view on the gallery worker, decoding only the faces in view. */
final class GalleryThumbnail {

    private static final int WIDTH = 320, HEIGHT = 180;
    private final File directory;
    private final BufferedImage[] faces = new BufferedImage[6];
    private final int[] size = new int[1];
    private PackImporter pack;
    private String prefix;
    BufferedImage image;

    private GalleryThumbnail(File directory) {
        this.directory = directory;
    }

    static GalleryThumbnail read(File directory, PanoramaPack resource) {
        GalleryThumbnail result = new GalleryThumbnail(directory);
        try (PackImporter pack = resource == null || resource.source == null ? null
            : new PackImporter(resource.source)) {
            result.pack = pack;
            if (pack != null) result.prefix = resource.facePrefix;
            result.image = result
                .project(resource == null ? PanoramaSettings.read(directory).frame : resource.settings.frame);
        } catch (InterruptedIOException ignored) {
            // Returning from Review can reopen this gallery. Leave the interrupted tile eligible for a retry.
            return null;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot load gallery thumbnail {}", directory, e);
        } finally {
            result.pack = null;
            Arrays.fill(result.faces, null);
        }
        return result;
    }

    String resolution() {
        return size[0] + "x" + size[0];
    }

    private BufferedImage loadFace(int index) throws IOException {
        if (pack != null) return pack.sample(prefix + index + ".png", WIDTH, size);
        return ImportImages.readFile(
            MenuPanorama.face(directory, index)
                .toPath(),
            WIDTH,
            size);
    }

    private BufferedImage project(PanoramaFrame frame) throws IOException {
        // With no saved angle, use a wide crop of the front face.
        double yaw = frame == null ? 0 : Math.toRadians(frame.yaw);
        double pitch = frame == null ? 0 : Math.toRadians(frame.pitch);
        double scale = frame == null ? 1.0 / WIDTH : Math.tan(Math.toRadians(frame.fov / 2)) / HEIGHT;
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        BufferedImage result = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < HEIGHT; y++) {
            if (Thread.currentThread()
                .isInterrupted()) throw new InterruptedIOException();
            double v = (2 * y + 1 - HEIGHT) * scale;
            double depth = cp - v * sp;
            for (int x = 0; x < WIDTH; x++) {
                double u = (2 * x + 1 - WIDTH) * scale;
                // Invert PanoramaRenderer's pitch and yaw. Positive screen Y points down.
                result.setRGB(x, y, color(u * cy - depth * sy, v * cp + sp, u * sy + depth * cy));
            }
        }
        return result;
    }

    private int color(double x, double y, double z) throws IOException {
        double ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
        if (az >= ax && az >= ay) return z > 0 ? pixel(0, x, y, az) : pixel(2, -x, y, az);
        if (ax >= ay) return x > 0 ? pixel(1, -z, y, ax) : pixel(3, z, y, ax);
        return y < 0 ? pixel(4, x, z, ay) : pixel(5, x, -z, ay);
    }

    private int pixel(int face, double u, double v, double depth) throws IOException {
        if (faces[face] == null) faces[face] = loadFace(face);
        BufferedImage image = faces[face];
        double scale = (image.getWidth() - 1) * 0.5;
        return image.getRGB((int) Math.round((1 + u / depth) * scale), (int) Math.round((1 + v / depth) * scale));
    }
}
