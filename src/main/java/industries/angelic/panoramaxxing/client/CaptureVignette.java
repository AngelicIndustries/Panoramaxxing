package industries.angelic.panoramaxxing.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Guard only the known screen-space darkening operations in preprocessed fragment shaders. */
public final class CaptureVignette {

    public static final String UNIFORM = "panoramaxxingCapturing";
    private static final Pattern MAIN = Pattern.compile("(?m)^\\s*void\\s+main\\s*\\(\\s*(?:void)?\\s*\\)\\s*\\{");
    private static final Pattern BSL = Pattern
        .compile("(?m)^[ \\t]*color\\s*\\*=\\s*1\\.0\\s*-\\s*screenDist\\s*\\*\\s*[0-9]+\\.[0-9]+\\s*;");
    private static final Pattern COMPLEMENTARY = Pattern.compile("(?m)^[ \\t]*color\\s*\\*=\\s*vignette\\s*;");

    private CaptureVignette() {}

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
