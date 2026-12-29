package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.commons.io.FileUtils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

/** A TX Loader folder and a Custom Main Menu fragment, never installed by the exporter. */
final class ModpackAssets {

    static final String ROOT = "panorama-exports";
    static final String DIRECTORY = "textures/gui/panoramas/";
    static final String TEMPLATE = "/panorama_%c.png";
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting()
        .create();
    private static final Pattern ID = Pattern.compile("[a-z0-9_-][a-z0-9_.-]*");

    private ModpackAssets() {}

    static String pretty(JsonObject json) {
        return JSON.toJson(json);
    }

    static boolean valid(String value) {
        return ID.matcher(value)
            .matches()
            && PackWriter.fileName(value)
                .equals(value);
    }

    static String suggest(String name) {
        String id = name.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9_-]+", "_");
        id = id.substring(0, Math.min(id.length(), 48))
            .replaceAll("^_+|_+$", "");
        return valid(id) ? id : "panorama";
    }

    static String snippet(String namespace, String scene) {
        JsonObject block = new JsonObject();
        block.addProperty("images", namespace + ":" + DIRECTORY + scene + TEMPLATE);
        // Leave CMM's hooks enabled so a player's own selection can use its own motion and effects.
        block.addProperty("animate", true);
        block.addProperty("animationSpeed", 1);
        block.addProperty("blur", true);
        block.addProperty("gradient", true);
        return "\"panorama\": " + JSON.toJson(block);
    }

    static Path write(File capture, Path root, String namespace, String scene, JsonObject settings) throws IOException {
        if (!valid(namespace) || !valid(scene)) throw new IOException("Invalid panorama resource location");
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, ".export-");
        try {
            Path directory = Files.createDirectories(
                stage.resolve("config/txloader/load")
                    .resolve(namespace)
                    .resolve(DIRECTORY)
                    .resolve(scene));
            for (int i = 0; i < 6; i++) {
                Path face = MenuPanorama.face(capture, i)
                    .toPath();
                Files.copy(face, directory.resolve(face.getFileName()));
            }
            if (settings != null) {
                Files.write(directory.resolve("panorama.json"), pretty(settings).getBytes(StandardCharsets.UTF_8));
                Path mask = capture.toPath()
                    .resolve(CaptureVignette.FILE);
                if (Files.isRegularFile(mask)) Files.copy(mask, directory.resolve(CaptureVignette.FILE));
            }
            String fragment = snippet(namespace, scene);
            Files.write(
                stage.resolve("custommainmenu.json"),
                ("{\n  " + fragment.replace("\n", "\n  ") + "\n}\n").getBytes(StandardCharsets.UTF_8));
            for (int i = 1;; i++) {
                Path target = root.resolve(namespace + "-" + scene + (i == 1 ? "" : " (" + i + ")"));
                try {
                    return Files.move(stage, target);
                } catch (FileAlreadyExistsException ignored) {
                    // Keep earlier exports, with stable resource paths inside each copy.
                }
            }
        } catch (IOException | RuntimeException error) {
            FileUtils.deleteDirectory(stage.toFile());
            throw error;
        }
    }
}
