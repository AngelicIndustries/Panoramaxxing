package industries.angelic.panoramaxxing.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;

import org.apache.logging.log4j.LogManager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** The installed TX Loader scene. Never treat a resource pack, mod jar or local capture as writable menu assets. */
final class CmmScene {

    static final String KEY = ".cmm";
    static final String VANILLA = "minecraft:" + PanoramaPack.FACE + "%c.png";
    final String namespace;
    final String id;
    final Path directory;
    final PanoramaPack pack;
    private final Path config;
    private final String images;

    private CmmScene(String namespace, String id, Path directory, Path config, PanoramaPack pack) {
        this.namespace = namespace;
        this.id = id;
        this.directory = directory;
        this.config = config;
        this.pack = pack;
        images = namespace + ":" + ModpackAssets.DIRECTORY + id + ModpackAssets.TEMPLATE;
    }

    static CmmScene locate(String namespace, String id, String loader, PanoramaPack pack) {
        try {
            Path root = Minecraft.getMinecraft().mcDataDir.toPath()
                .toRealPath();
            Path directory = root.resolve("config/txloader")
                .resolve(loader)
                .resolve(namespace)
                .resolve(ModpackAssets.DIRECTORY)
                .resolve(id);
            Path config = root.resolve("config/CustomMainMenu/mainmenu.json");
            CmmScene result = new CmmScene(namespace, id, directory, config, pack);
            return result.intact() ? result : null;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot locate Custom Main Menu panorama", e);
            return null;
        }
    }

    private boolean intact() throws IOException {
        if (!directory.equals(directory.toRealPath()) || !config.equals(config.toRealPath())) return false;
        for (int i = 0; i < 6; i++) {
            if (!Files.isRegularFile(directory.resolve("panorama_" + i + ".png"), LinkOption.NOFOLLOW_LINKS))
                return false;
        }
        for (String name : new String[] { "panorama.json", CaptureVignette.FILE }) {
            Path file = directory.resolve(name);
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                return false;
        }
        return true;
    }

    static CmmScene current() {
        MenuLayout layout = MenuLayout.current();
        if (layout == null || !(layout.screen instanceof CustomPanorama menu)) return null;
        return PanoramaPack.forMenu(menu.panoramaxxing$images()).scene;
    }

    private static JsonObject panorama(String json) {
        return new JsonParser().parse(json)
            .getAsJsonObject()
            .getAsJsonObject("other")
            .getAsJsonObject("panorama");
    }

    private String checkedConfig() throws IOException {
        if (current() != this || !intact()) throw new IOException("Scene changed during review");
        String json = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        if (!images.equals(
            panorama(json).get("images")
                .getAsString()))
            throw new IOException("Menu path changed on disk");
        return json;
    }

    private static void replace(Path target, String value) throws IOException {
        Path pending = Files.createTempFile(target.getParent(), ".panorama-", ".tmp");
        try {
            Files.write(pending, value.getBytes(StandardCharsets.UTF_8));
            Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    void save(PanoramaSettings value) throws IOException {
        checkedConfig();
        JsonObject json = PanoramaPack.settings(value);
        replace(directory.resolve("panorama.json"), ModpackAssets.pretty(json));
        pack.settings = value.copy();
    }

    boolean delete() {
        if (!DimensionScenes.using(this)
            .isEmpty()) return false;
        try {
            String json = checkedConfig();
            // Preserve whitespace, comments and every unrelated menu setting. Refuse ambiguous references.
            String token = "\"" + images + "\"";
            if (json.indexOf(token) < 0 || json.indexOf(token) != json.lastIndexOf(token))
                throw new IOException("Cannot safely replace the menu path");
            String restored = json.replace(token, "\"" + VANILLA + "\"");
            if (!VANILLA.equals(
                panorama(restored).get("images")
                    .getAsString()))
                throw new IOException("Cannot restore vanilla panorama");
            removeFiles(restored);
            CustomPanorama menu = (CustomPanorama) MenuLayout.current().screen;
            menu.panoramaxxing$resetImages(VANILLA);
            PanoramaPack.invalidateMenu();
            return true;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot remove Custom Main Menu panorama {}", directory, e);
            return false;
        }
    }

    private void removeFiles(String restored) throws IOException {
        // Move only this scene's files aside until the menu points to vanilla. Roll back on write failure.
        Path staging = Files.createTempDirectory(directory.getParent(), ".remove-");
        List<Path> moved = new ArrayList<>();
        try {
            for (int i = 0; i < 8; i++) {
                String file = i < 6 ? "panorama_" + i + ".png" : i == 6 ? "panorama.json" : CaptureVignette.FILE;
                Path original = directory.resolve(file);
                if (i < 6 || Files.exists(original)) moved.add(Files.move(original, staging.resolve(file)));
            }
            replace(config, restored);
        } catch (IOException | RuntimeException e) {
            for (Path file : moved) Files.move(file, directory.resolve(file.getFileName()));
            Files.delete(staging);
            throw e;
        }
        try {
            for (Path file : moved) Files.delete(file);
            Files.delete(staging);
            Files.delete(directory);
        } catch (DirectoryNotEmptyException ignored) {
            // The player may keep other files beside the panorama.
        } catch (IOException cleanup) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot clean up removed panorama {}", staging, cleanup);
        }
    }
}
