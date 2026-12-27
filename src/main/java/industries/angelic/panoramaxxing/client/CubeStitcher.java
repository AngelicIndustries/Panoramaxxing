package industries.angelic.panoramaxxing.client;

/** Reproject overlapping shader views on the PNG writer thread. One output buffer is reused for all six faces. */
final class CubeStitcher {

    // Each view extends to 1.25. Stop short of the outermost pixels affected by screen-space filters.
    private static final float MIN_DEPTH = 1f / 1.2f;

    private final int size, stride;
    private final int[][] views;
    private final int[] output;
    private float red, green, blue, weight;

    CubeStitcher(int size, int[][] views) {
        this.size = size;
        this.views = views;
        stride = (int) Math.sqrt(views[0].length);
        output = stride == size ? null : new int[size * size];
    }

    int[] face(int face) {
        if (output == null) return views[face];
        int border = (stride - size) / 2;
        for (int y = 0; y < size; y++) {
            float v = (2 * y + 1f) / size - 1;
            int row = (border + y) * stride + border;
            for (int x = 0; x < size; x++) {
                float u = (2 * x + 1f) / size - 1;
                if (Math.abs(u) <= MIN_DEPTH && Math.abs(v) <= MIN_DEPTH) {
                    output[y * size + x] = views[face][row + x];
                    continue;
                }
                // Convert pixel centers to world directions, in the same order as CubeCapture.
                switch (face) {
                    case 0:
                        output[y * size + x] = blend(-u, -v, 1);
                        break;
                    case 1:
                        output[y * size + x] = blend(-1, -v, -u);
                        break;
                    case 2:
                        output[y * size + x] = blend(u, -v, -1);
                        break;
                    case 3:
                        output[y * size + x] = blend(1, -v, u);
                        break;
                    case 4:
                        output[y * size + x] = blend(-u, 1, v);
                        break;
                    case 5:
                        output[y * size + x] = blend(-u, -1, -v);
                        break;
                }
            }
        }
        return output;
    }

    private int blend(float x, float y, float z) {
        red = green = blue = weight = 0;
        // Sample every view that sees this ray. At a corner all three views contribute equally.
        if (z > MIN_DEPTH) sample(0, -x, -y, z);
        if (-x > MIN_DEPTH) sample(1, -z, -y, -x);
        if (-z > MIN_DEPTH) sample(2, x, -y, -z);
        if (x > MIN_DEPTH) sample(3, z, -y, x);
        if (y > MIN_DEPTH) sample(4, -x, z, y);
        if (-y > MIN_DEPTH) sample(5, -x, -z, -y);
        return (Math.round(red / weight) << 16) | (Math.round(green / weight) << 8) | Math.round(blue / weight);
    }

    private void sample(int face, float u, float v, float depth) {
        float t = (depth - MIN_DEPTH) / (1 - MIN_DEPTH);
        float w = t * t * (3 - 2 * t);
        weight += w;
        float scale = size * 0.5f / depth;
        float x = (stride - 1) * 0.5f + u * scale;
        float y = (stride - 1) * 0.5f + v * scale;
        int offset = (int) y * stride + (int) x;
        float dx = x - (int) x, dy = y - (int) y;
        int[] view = views[face];
        add(view[offset], w * (1 - dx) * (1 - dy));
        add(view[offset + 1], w * dx * (1 - dy));
        add(view[offset + stride], w * (1 - dx) * dy);
        add(view[offset + stride + 1], w * dx * dy);
    }

    private void add(int rgb, float w) {
        red += ((rgb >> 16) & 255) * w;
        green += ((rgb >> 8) & 255) * w;
        blue += (rgb & 255) * w;
    }
}
