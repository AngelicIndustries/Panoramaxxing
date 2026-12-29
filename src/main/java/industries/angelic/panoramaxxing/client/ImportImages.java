package industries.angelic.panoramaxxing.client;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileCacheImageInputStream;
import javax.imageio.stream.FileImageInputStream;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.google.common.io.ByteStreams;

/** Decode one face at a time. Original dimensions are checked before any subsampling. */
final class ImportImages {

    static final int MAX_SIZE = 8192;
    static final int REDUCED_SIZE = 2048;
    private static final long SMALL_BYTES = 40L << 20;
    // Allow 16-bit RGBA data plus PNG overhead, with a hard bound on ZIP entry expansion.
    private static final long MAX_BYTES = 544L << 20;

    private ImportImages() {}

    static BufferedImage sample(InputStream source, String path, int limit, int[] size) throws IOException {
        // Header probes read only the IHDR. Cache large compressed files on disk rather than in the Java heap.
        boolean small = limit == 0 || (size != null && size[0] > 0 && size[0] <= REDUCED_SIZE);
        try (ImageInputStream input = small ? new MemoryCacheImageInputStream(ByteStreams.limit(source, SMALL_BYTES))
            : new FileCacheImageInputStream(ByteStreams.limit(source, MAX_BYTES), null)) {
            return read(input, path, limit, size);
        }
    }

    static void copy(InputStream source, String path, Path target, int expected, boolean downsample)
        throws IOException {
        if (expected <= 0 || expected > MAX_SIZE) throw new IOException("Invalid face size: " + path);
        int[] size = { expected };
        if (downsample && expected > REDUCED_SIZE) {
            BufferedImage result = sample(source, path, REDUCED_SIZE, size);
            if (!ImageIO.write(result, "PNG", target.toFile())) throw new IOException("No PNG writer available");
        } else {
            // Preserve the exact PNG. Validate the staged file with a bounded decode before publishing it.
            long bytes = expected > REDUCED_SIZE ? MAX_BYTES : SMALL_BYTES;
            if (Files.copy(ByteStreams.limit(source, bytes + 1), target) > bytes)
                throw new IOException("Image too large: " + path);
            readFile(target, 512, size);
        }
    }

    static BufferedImage readFile(Path file, int limit, int[] size) throws IOException {
        try (ImageInputStream input = new FileImageInputStream(file.toFile())) {
            return read(input, file.toString(), limit, size);
        }
    }

    private static BufferedImage read(ImageInputStream input, String path, int limit, int[] size) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("png")
            .next();
        try {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (width < 1 || height < 1) throw new IOException("Invalid image: " + path);
            if (size != null) {
                if (width != height || size[0] != 0 && width != size[0])
                    throw new PackImporter.FaceError("dimensions", name);
                size[0] = width;
            }
            if (limit == 0) return null;
            int longest = Math.max(width, height);
            if (longest > MAX_SIZE) throw new PackImporter.FaceError("large", name);

            // Decode at most twice the requested edge, then filter to the exact output size.
            // A single integer subsampling step would turn a 2049px face into just 1025px.
            int step = (longest + 2 * limit - 1) / (2 * limit);
            ImageReadParam params = reader.getDefaultReadParam();
            params.setSourceSubsampling(step, step, 0, 0);
            BufferedImage decoded = reader.read(0, params);
            if (Thread.currentThread()
                .isInterrupted()) throw new InterruptedIOException();
            if (longest <= limit) return decoded;
            int w = Math.max(1, width * limit / longest);
            int h = Math.max(1, height * limit / longest);
            BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = result.createGraphics();
            try {
                graphics
                    .setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(decoded, 0, 0, w, h, null);
            } finally {
                graphics.dispose();
            }
            return result;
        } finally {
            reader.dispose();
        }
    }
}
