package industries.angelic.panoramaxxing.client;

final class PanoramaColour {

    enum Filter {

        None(1, 0, 0, 0, 1, 0, 0, 0, 1),
        Greyscale(0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f),
        Sepia(0.393f, 0.769f, 0.189f, 0.349f, 0.686f, 0.168f, 0.272f, 0.534f, 0.131f);

        final float[] matrix;

        Filter(float... matrix) {
            this.matrix = matrix;
        }

    }

    static final PanoramaColour OFF = new PanoramaColour(Filter.None, 100);
    final Filter filter;
    final int strength;

    PanoramaColour(Filter filter, int strength) {
        if (strength < 0 || strength > 100) throw new IllegalArgumentException("Invalid filter strength");
        this.filter = filter;
        this.strength = strength;
    }

    boolean active() {
        return filter != Filter.None && strength > 0;
    }
}
