package industries.angelic.panoramaxxing.client;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

final class PackWriter {

    private static final int MAX_FORMAT = 104; // Java 26.4.1

    private PackWriter() {}

    private static JsonArray pair(int a, int b) {
        JsonArray array = new JsonArray();
        array.add(new JsonPrimitive(a));
        array.add(new JsonPrimitive(b));
        return array;
    }

    private static JsonObject metadata(String description) {
        JsonObject pack = new JsonObject();
        pack.addProperty("description", description);
        pack.addProperty("pack_format", 1);
        // Universal packs need both range syntaxes for Java 1.20.2 and 1.21.9 onward.
        pack.add("supported_formats", pair(1, MAX_FORMAT));
        pack.add("min_format", pair(1, 0));
        pack.add("max_format", pair(MAX_FORMAT, 0));
        JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    static String fileName(String name) {
        String base = name.replaceAll("[\\p{Cntrl}<>:\"/\\\\|?*]", "_")
            .trim()
            .replaceFirst("(?i)\\.zip$", "")
            .replaceFirst("[. ]+$", "");
        if (base.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?")) return "_" + base;
        return base;
    }

    static Path write(File capture, Path target, String description, JsonObject settings, int iconFace)
        throws IOException {
        return writeZip(target, description, MenuPanorama.face(capture, iconFace), zip -> {
            for (int i = 0; i < 6; i++) {
                zip.putNextEntry(new ZipEntry("assets/minecraft/" + PanoramaPack.FACE + i + ".png"));
                Files.copy(
                    MenuPanorama.face(capture, i)
                        .toPath(),
                    zip);
            }
            if (settings != null) {
                json(zip, "assets/panoramaxxing/panorama.json", settings);
                Path mask = new File(capture, CaptureVignette.FILE).toPath();
                if (Files.isRegularFile(mask)) {
                    zip.putNextEntry(new ZipEntry("assets/panoramaxxing/" + CaptureVignette.FILE));
                    Files.copy(mask, zip);
                }
            }
        });
    }

    interface Contents {

        void write(ZipOutputStream zip) throws IOException;
    }

    static Path writeZip(Path target, String description, File cover, Contents contents) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), "panorama-", ".tmp");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                zip.setLevel(0);
                json(zip, "pack.mcmeta", metadata(description));
                zip.putNextEntry(new ZipEntry("pack.png"));
                icon(cover, zip);
                contents.write(zip);
            }
            String name = target.getFileName()
                .toString();
            int suffix = name.length() - ".zip".length();
            return publish(temp, name.substring(0, suffix), name.substring(suffix));
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static Path publish(Path temp, String name, String extension) throws IOException {
        Path folder = temp.getParent();
        for (int i = 1;; i++) {
            Path target = folder.resolve(name + (i == 1 ? "" : " (" + i + ")") + extension);
            try {
                return Files.move(temp, target);
            } catch (FileAlreadyExistsException ignored) {
                // Keep previous exports.
            }
        }
    }

    private static void json(ZipOutputStream zip, String path, JsonObject object) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(
            object.toString()
                .getBytes(StandardCharsets.UTF_8));
    }

    private static void icon(File face, OutputStream output) throws IOException {
        BufferedImage source = ImportImages.readFile(face.toPath(), 128, null);
        BufferedImage icon = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = icon.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, 128, 128, null);
        } finally {
            graphics.dispose();
        }
        ImageIO.write(icon, "png", output);
    }
}
