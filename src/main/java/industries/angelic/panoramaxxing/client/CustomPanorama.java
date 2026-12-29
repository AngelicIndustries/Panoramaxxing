package industries.angelic.panoramaxxing.client;

/** Share the custom skybox with other screens without drawing the menu's controls. */
public interface CustomPanorama {

    void panoramaxxing$drawBackground(int width, int height);

    void panoramaxxing$drawPreview();

    String panoramaxxing$images();

    void panoramaxxing$resetImages(String images);

    boolean panoramaxxing$hasGradient();
}
