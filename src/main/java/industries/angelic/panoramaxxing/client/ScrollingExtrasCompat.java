package industries.angelic.panoramaxxing.client;

import java.lang.reflect.Method;

import org.apache.logging.log4j.LogManager;

import cpw.mods.fml.common.Loader;

/** One wheel axis per gallery. Only the optional public API is linked, so older builds still work. */
final class ScrollingExtrasCompat {

    static final int OVERSCROLL = 12;
    private final Method enabled, wheel, position, active, stop;
    private Object axis;
    private boolean moving;

    static ScrollingExtrasCompat create() {
        if (!Loader.isModLoaded("scrollingextras")) return null;
        try {
            return new ScrollingExtrasCompat();
        } catch (ClassNotFoundException | NoSuchMethodException oldVersion) {
            return null;
        } catch (ReflectiveOperationException | LinkageError failure) {
            logFailure(failure);
            return null;
        }
    }

    private ScrollingExtrasCompat() throws ReflectiveOperationException {
        Class<?> api = Class.forName("industries.angelic.scrollingextras.api.ScrollingExtrasApi");
        Method create = api.getMethod("create");
        Class<?> type = create.getReturnType();
        enabled = api.getMethod("isEnabled");
        wheel = type.getMethod("wheel", float.class, float.class, float.class, float.class);
        position = type.getMethod("position");
        active = type.getMethod("isActive");
        stop = type.getMethod("stop");
        axis = create.invoke(null);
        type.getMethod("setOverscroll", float.class)
            .invoke(axis, (float) OVERSCROLL);
    }

    boolean wheel(double current, double step, int limit) {
        if (axis == null) return false;
        try {
            if (!(boolean) enabled.invoke(null)) {
                stop();
                return false;
            }
            wheel.invoke(axis, (float) current, (float) step, 0f, (float) limit);
            // Even an instant step needs one sample to collect its final position.
            moving = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError failure) {
            disable(failure);
            return false;
        }
    }

    boolean moving() {
        return moving;
    }

    double advance(double current) {
        try {
            float value = (float) position.invoke(axis);
            moving = (boolean) active.invoke(axis);
            return value;
        } catch (ReflectiveOperationException | LinkageError failure) {
            disable(failure);
            return current;
        }
    }

    void stop() {
        if (!moving) return;
        try {
            stop.invoke(axis);
            moving = false;
        } catch (ReflectiveOperationException | LinkageError failure) {
            disable(failure);
        }
    }

    private void disable(Throwable failure) {
        axis = null;
        moving = false;
        logFailure(failure);
    }

    private static void logFailure(Throwable failure) {
        LogManager.getLogger("Panoramaxxing")
            .warn("Using built-in gallery scrolling", failure);
    }
}
