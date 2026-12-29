package industries.angelic.panoramaxxing.client;

/** Share the custom skybox with other screens without drawing the menu's controls. */
public interface CustomPanorama {

    void panoramaxxing$drawBackground(int width, int height);

    void panoramaxxing$drawPreview();

    boolean panoramaxxing$usesPackFaces();

    boolean panoramaxxing$hasGradient();
}
