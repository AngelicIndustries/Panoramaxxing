package industries.angelic.panoramaxxing.client;

/**
 * Build a dense, symmetric one-dimensional kernel. Each linear texture read
 * covers two neighbouring texels, even between pyramid levels.
 */
final class BlurKernel {

    static final int PAIRS = 6;
    final float[] offset = new float[PAIRS];
    final float[] weight = new float[PAIRS];
    final int scale;
    final float center;

    BlurKernel(PanoramaBlur.Type type, double spacing) {
        // Match the variance of the old discrete kernels at the same strength.
        double sigma = spacing * switch (type) {
            case Vanilla -> Math.sqrt(2);
            case Gaussian -> Math.sqrt(2.34);
            case Box -> 2;
            default -> throw new IllegalArgumentException("External blur");
        };
        int factor = 1;
        while (sigma >= 4 * factor) factor *= 2;
        scale = factor;
        // Each 1:3:3:1 reduction contributes 3/4 of an input texel of variance.
        double radius = Math.sqrt(sigma * sigma - (scale * scale - 1) * 0.25) / scale;
        double middle = tap(type, radius, 0);
        double total = middle;
        for (int i = 0; i < PAIRS; i++) {
            int x = 2 * i + 1;
            double a = tap(type, radius, x), b = tap(type, radius, x + 1);
            if (a + b == 0) break;
            offset[i] = (float) (x + b / (a + b));
            weight[i] = (float) (a + b);
            total += 2 * (a + b);
        }
        center = (float) (middle / total);
        for (int i = 0; i < PAIRS; i++) weight[i] /= total;
    }

    private static double tap(PanoramaBlur.Type type, double sigma, int x) {
        if (type == PanoramaBlur.Type.Box) {
            // Partial coverage at the outer two pixels avoids jumps as the box grows.
            return Math.max(0, Math.min(1, Math.sqrt(3 * sigma * sigma + 0.25) + 0.5 - x));
        }
        if (type == PanoramaBlur.Type.Gaussian) return Math.exp(-0.5 * x * x / (sigma * sigma));
        // Continuous equivalent of three successive box filters.
        double u = x / (2 * sigma);
        if (u < 0.5) return 0.75 - u * u;
        return u < 1.5 ? 0.5 * (1.5 - u) * (1.5 - u) : 0;
    }
}
