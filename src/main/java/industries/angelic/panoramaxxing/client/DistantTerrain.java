package industries.angelic.panoramaxxing.client;

import org.apache.logging.log4j.LogManager;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.core.api.internal.ClientApi;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.level.IDhClientLevel;
import com.seibel.distanthorizons.core.render.RenderBufferHandler;
import com.seibel.distanthorizons.core.util.threading.PriorityTaskPicker;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import com.seibel.distanthorizons.core.world.IDhClientWorld;

import cpw.mods.fml.common.Loader;

enum DistantTerrain {

    OFF,
    LOADING,
    READY;

    private static boolean unsupported;

    static DistantTerrain status() {
        if (unsupported || !Loader.isModLoaded("distanthorizons")) return OFF;
        try {
            return Horizons.status();
        } catch (LinkageError | RuntimeException e) {
            unsupported = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot check Distant Horizons terrain. Continuing with normal panorama capture.", e);
            return OFF;
        }
    }

    // Keep optional classes out of the capture path on clients without DH.
    private static final class Horizons {

        static DistantTerrain status() {
            if (DhApi.Delayed.configs == null || !DhApi.Delayed.configs.graphics()
                .renderingEnabled()
                .getValue() || ClientApi.INSTANCE.rendererDisabledBecauseOfExceptions) return OFF;

            IDhClientWorld world = SharedApi.tryGetDhClientWorld();
            if (world == null || ClientApi.RENDER_STATE.clientLevelWrapper == null) return LOADING;
            IDhClientLevel level = world.getClientLevel(ClientApi.RENDER_STATE.clientLevelWrapper);
            RenderBufferHandler buffers = level == null ? null : level.getRenderBufferHandler();
            if (buffers == null || buffers.lodQuadTree.getWaitingRenderLoadCount() > 0) return LOADING;

            // The tree covers all directions. Once dispatched, loads move to the render executor.
            // World generation is independent and can continue indefinitely.
            PriorityTaskPicker.Executor loads = ThreadPoolUtil.getRenderLoadingExecutor();
            return loads != null && (loads.getQueueSize() > 0 || loads.getRunningTaskCount() > 0) ? LOADING : READY;
        }
    }
}
