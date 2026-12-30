package industries.angelic.panoramaxxing.client;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.io.ByteStreams;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Shared by the resource reload and the background importer, including packs that are not enabled. */
final class DimensionManifest {

    static final int MAX_BYTES = 65536;
    static final String PACK_PATH = "assets/panoramaxxing/dimensions.json";
    // A ZIP stores its first title at Minecraft's standard paths. Dimensions can share that same cube.
    static final String TITLE = "title";
    final Map<Integer, List<String>> dimensions = new LinkedHashMap<>();
    final List<String> titles;

    final String packName, namespace;

    private DimensionManifest(JsonObject root, boolean strict) {
        packName = strict && root.has("packName") ? root.get("packName")
            .getAsString() : "";
        namespace = strict && root.has("namespace") ? root.get("namespace")
            .getAsString() : "";
        titles = names(root.get("titles"));
        JsonElement map = root.get("dimensions");
        if (strict && root.has("titles")) checkList(root.get("titles"), titles);
        if (map == null) return;
        if (!map.isJsonObject()) {
            if (strict) throw new IllegalArgumentException("Invalid dimensions");
            return;
        }
        for (Map.Entry<String, JsonElement> entry : map.getAsJsonObject()
            .entrySet()) {
            try {
                int id = Integer.parseInt(entry.getKey());
                List<String> choices = names(entry.getValue());
                if (strict) {
                    checkList(entry.getValue(), choices);
                    if (dimensions.containsKey(id)) throw new IllegalArgumentException("Duplicate dimension");
                }
                if (!choices.isEmpty()) dimensions.put(id, choices);
            } catch (NumberFormatException invalid) {
                if (strict) throw invalid;
                // Keep the other destinations.
            }
        }
    }

    // Playback can skip a broken row. Editing it must never silently discard a choice.
    private static void checkList(JsonElement value, List<String> names) {
        if (!value.isJsonArray() || value.getAsJsonArray()
            .size() != names.size()) throw new IllegalArgumentException("Invalid or repeated scene");
    }

    private static List<String> names(JsonElement values) {
        Set<String> choices = new LinkedHashSet<>();
        if (values != null && values.isJsonArray()) {
            for (JsonElement value : values.getAsJsonArray()) {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive()
                    .isString()) continue;
                String name = value.getAsString();
                int colon = name.indexOf(':');
                if (TITLE.equals(name) || (colon > 0 && ModpackAssets.valid(name.substring(0, colon))
                    && ModpackAssets.valid(name.substring(colon + 1)))) choices.add(name);
            }
        }
        return new ArrayList<>(choices);
    }

    static String directory(String name) {
        if (TITLE.equals(name)) return "minecraft/textures/gui/title/background/";
        int colon = name.indexOf(':');
        return name.substring(0, colon) + "/" + ModpackAssets.DIRECTORY + name.substring(colon + 1) + "/";
    }

    static String metadata(String name) {
        return TITLE.equals(name) ? "panoramaxxing/" : directory(name);
    }

    static DimensionManifest read(InputStream input) {
        return read(input, false);
    }

    static DimensionManifest read(InputStream input, boolean strict) {
        JsonObject root = new JsonParser()
            .parse(new InputStreamReader(ByteStreams.limit(input, MAX_BYTES), StandardCharsets.UTF_8))
            .getAsJsonObject();
        if (!"1".equals(
            root.get("version")
                .getAsString()))
            throw new IllegalArgumentException("Unknown version");
        return new DimensionManifest(root, strict);
    }
}
