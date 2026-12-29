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

    private DimensionManifest() {}

    static String directory(String name) {
        int colon = name.indexOf(':');
        return name.substring(0, colon) + "/" + ModpackAssets.DIRECTORY + name.substring(colon + 1) + "/";
    }

    static Map<Integer, List<String>> read(InputStream input) {
        JsonObject root = new JsonParser()
            .parse(new InputStreamReader(ByteStreams.limit(input, MAX_BYTES), StandardCharsets.UTF_8))
            .getAsJsonObject();
        if (!"1".equals(
            root.get("version")
                .getAsString()))
            throw new IllegalArgumentException("Unknown version");
        Map<Integer, List<String>> map = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("dimensions")
            .entrySet()) {
            int id;
            try {
                id = Integer.parseInt(entry.getKey());
            } catch (NumberFormatException invalid) {
                continue;
            }
            if (!entry.getValue()
                .isJsonArray()) continue;
            Set<String> choices = new LinkedHashSet<>();
            for (JsonElement value : entry.getValue()
                .getAsJsonArray()) {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive()
                    .isString()) continue;
                String name = value.getAsString();
                int colon = name.indexOf(':');
                if (colon < 1 || !ModpackAssets.valid(name.substring(0, colon))
                    || !ModpackAssets.valid(name.substring(colon + 1))) continue;
                choices.add(name);
            }
            if (!choices.isEmpty()) map.put(id, new ArrayList<>(choices));
        }
        return map;
    }
}
