package industries.angelic.panoramaxxing.client;

import org.embeddedt.embeddium.impl.gl.device.RenderDevice;

import com.ventooth.beddium.modules.TerrainRendering.CeleritasWorldRenderer;

public final class BeddiumCapture {

    private BeddiumCapture() {}

    public static int settleSections() {
        CeleritasWorldRenderer renderer = CeleritasWorldRenderer.instanceNullable();
        if (renderer == null) return 0;
        var sections = renderer.getRenderSectionManager();
        if (sections == null || sections.isInShadowPass()) return 0;

        // Finish visibility for this direction before checking the build queue. It can be
        // empty while the graph is still discovering the sections behind the player.
        RenderDevice.enterManagedCode();
        try {
            sections.finishAllGraphUpdates();
            sections.updateChunks(true);
            sections.uploadChunks();
            if (sections.needsUpdate() || !renderer.isTerrainRenderComplete()) return -1;
            return renderer.getVisibleChunkCount();
        } finally {
            RenderDevice.exitManagedCode();
        }
    }
}
