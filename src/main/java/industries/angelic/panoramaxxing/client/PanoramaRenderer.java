package industries.angelic.panoramaxxing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

public final class PanoramaRenderer {

    private static final double NEAR = 0.05;
    private static final double HALF_HEIGHT = NEAR * Math.tan(Math.toRadians(35.0));
    private static final long REVOLUTION_MS = 180_000L;
    private static final long START_MS = Minecraft.getSystemTime();

    private PanoramaRenderer() {}

    public static void draw(Minecraft mc, ResourceLocation[] faces) {
        // ClearMyBackground can draw the same skybox multiple times with zero partial ticks.
        // Derive the angle once from elapsed time, independently of GuiMainMenu instances.
        long elapsed = (Minecraft.getSystemTime() - START_MS) % REVOLUTION_MS;
        float yaw = -360.0f * elapsed / REVOLUTION_MS;
        double halfWidth = HALF_HEIGHT * mc.displayWidth / mc.displayHeight;

        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_TRANSFORM_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glFrustum(-halfWidth, halfWidth, -HALF_HEIGHT, HALF_HEIGHT, NEAR, 4.0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glLoadIdentity();
            // Panorama 0 faces +Z, with the top of the image at -Y.
            GL11.glRotatef(180f, 1f, 0f, 0f);
            GL11.glRotatef(15f, 1f, 0f, 0f);
            GL11.glRotatef(yaw, 0f, 1f, 0f);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            for (int face = 0; face < 6; face++) {
                mc.getTextureManager()
                    .bindTexture(faces[face]);
                drawFace(face);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopAttrib();
        }
    }

    private static void drawFace(int face) {
        GL11.glPushMatrix();
        try {
            if (face < 4) {
                GL11.glRotatef(face * 90f, 0f, 1f, 0f);
            } else {
                GL11.glRotatef(face == 4 ? 90f : -90f, 1f, 0f, 0f);
            }
            Tessellator mesh = Tessellator.instance;
            mesh.startDrawingQuads();
            mesh.addVertexWithUV(-1, -1, 1, 0, 0);
            mesh.addVertexWithUV(1, -1, 1, 1, 0);
            mesh.addVertexWithUV(1, 1, 1, 1, 1);
            mesh.addVertexWithUV(-1, 1, 1, 0, 1);
            mesh.draw();
        } finally {
            GL11.glPopMatrix();
        }
    }
}
