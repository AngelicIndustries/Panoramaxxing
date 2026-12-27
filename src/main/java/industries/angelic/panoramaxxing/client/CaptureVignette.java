package industries.angelic.panoramaxxing.client;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Guard only the known screen-space darkening operations in preprocessed fragment shaders. */
public final class CaptureVignette {

    static final String FILE = "vignette.png";
    static final int MASK_SIZE = 128;
    public static final String UNIFORM = "panoramaxxingCapturing";
    private static final Pattern MAIN = Pattern.compile("(?m)^\\s*void\\s+main\\s*\\(\\s*(?:void)?\\s*\\)\\s*\\{");
    private static final Pattern BSL = Pattern
        .compile("(?m)^[ \\t]*color\\s*\\*=\\s*1\\.0\\s*-\\s*screenDist\\s*\\*\\s*[0-9]+\\.[0-9]+\\s*;");
    private static final Pattern COMPLEMENTARY = Pattern.compile("(?m)^[ \\t]*color\\s*\\*=\\s*vignette\\s*;");

    private CaptureVignette() {}

    // Fit the brightness loss to a*r + b*r^2. Only the radial falloff survives, never scene detail.
    static BufferedImage measure(int[] plain, IntBuffer shaded, int size) {
        double r2 = 0, r3 = 0, r4 = 0, loss1 = 0, loss2 = 0;
        int step = Math.max(1, size / MASK_SIZE);
        for (int y = step / 2; y < size; y += step) {
            for (int x = step / 2; x < size; x += step) {
                int before = brightness(plain[(size - 1 - y) * size + x]);
                if (before < 60) continue;
                double loss = 1.0 - (double) brightness(shaded.get(y * size + x)) / before;
                double r = radius(x, y, size);
                r2 += r * r;
                r3 += r * r * r;
                r4 += r * r * r * r;
                loss1 += loss * r;
                loss2 += loss * r * r;
            }
        }
        double determinant = r2 * r4 - r3 * r3;
        if (determinant < 1) return null;
        double a = (loss1 * r4 - loss2 * r3) / determinant;
        double b = (loss2 * r2 - loss1 * r3) / determinant;
        if (0.5 * a + 0.25 * b < 0.01) return null;
        BufferedImage mask = new BufferedImage(MASK_SIZE, MASK_SIZE, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < MASK_SIZE; y++) {
            for (int x = 0; x < MASK_SIZE; x++) {
                double r = radius(x, y, MASK_SIZE);
                double transmission = 1 - r * (a + b * r);
                int gray = (int) Math.round(255 * Math.min(1, Math.max(0, transmission)));
                mask.setRGB(x, y, gray * 0x010101);
            }
        }
        return mask;
    }

    private static int brightness(int rgb) {
        return (rgb & 255) + ((rgb >>> 8) & 255) + ((rgb >>> 16) & 255);
    }

    private static double radius(int x, int y, int size) {
        return Math.hypot(x + 0.5 - size * 0.5, y + 0.5 - size * 0.5) / size;
    }

    public static String patch(String program, String source) {
        Pattern operation;
        if ("composite5".equals(program) && source.contains("float screenDist") && source.contains("BSLTonemap")) {
            operation = BSL;
        } else if ("final".equals(program) && source.contains("float vignette = 1.0 - dot(texCoordMin, texCoordMin)")) {
            // Euphoria inlines GetLuminance after the shared radial term.
            operation = COMPLEMENTARY;
        } else return source;
        if (source.contains(UNIFORM)) return source;

        Matcher main = MAIN.matcher(source);
        Matcher color = operation.matcher(source);
        if (!main.find() || !color.find(main.end())) return source;
        String guarded = "if (!" + UNIFORM
            + ") { "
            + color.group()
                .trim()
            + " }";
        return new StringBuilder(source).replace(color.start(), color.end(), guarded)
            .insert(main.start(), "uniform bool " + UNIFORM + ";\n")
            .toString();
    }
}
