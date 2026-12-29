package industries.angelic.panoramaxxing.client;

/** Opening camera for a panorama. */
final class PanoramaFrame {

    final float yaw;
    final float pitch;
    final float fov;

    PanoramaFrame(float yaw, float pitch, float fov) {
        this.yaw = yaw % 360;
        this.pitch = pitch;
        this.fov = fov;
    }
}
