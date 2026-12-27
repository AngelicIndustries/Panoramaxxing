package industries.angelic.panoramaxxing.client;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.world.chunk.Chunk;

import org.apache.logging.log4j.LogManager;

import com.mitchej123.supernova.api.ExtendedChunk;
import com.mitchej123.supernova.api.ExtendedWorld;

import cpw.mods.fml.common.Loader;

final class SupernovaLighting {

    private static boolean unsupported;

    static boolean pending(EntityLivingBase camera, int distance) {
        if (unsupported || !Loader.isModLoaded("supernova")) return false;
        try {
            return Lighting.pending(camera, distance);
        } catch (LinkageError | RuntimeException e) {
            unsupported = true;
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot check Supernova lighting. Continuing with normal panorama capture.", e);
            return false;
        }
    }

    private static final class Lighting {

        static boolean pending(EntityLivingBase camera, int distance) {
            ExtendedWorld world = (ExtendedWorld) camera.worldObj;
            int centerX = MathHelper.floor_double(camera.posX) >> 4;
            int centerZ = MathHelper.floor_double(camera.posZ) >> 4;
            // Light can propagate one chunk beyond the chunk where an update starts.
            int radius = distance + 1;
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                    Chunk chunk = world.supernova$getAnyChunkImmediately(x, z);
                    if (chunk != null
                        && (world.supernova$hasChunkPendingLight(x, z) || !((ExtendedChunk) chunk).isLightReady()))
                        return true;
                }
            }
            return false;
        }
    }
}
