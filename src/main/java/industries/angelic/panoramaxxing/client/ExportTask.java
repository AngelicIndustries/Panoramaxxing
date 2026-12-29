package industries.angelic.panoramaxxing.client;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import net.minecraft.client.resources.I18n;

import org.apache.logging.log4j.LogManager;

/** Pick a ZIP file or the parent of a new assets folder before starting any writes. */
final class ExportTask {

    interface Writer {

        Path write(Path destination) throws IOException;
    }

    private volatile boolean choosing = true;
    volatile boolean finished;
    Path saved;
    boolean failed;

    ExportTask(boolean assets, String suggestion, Writer writer) {
        String title = I18n.format("panoramaxxing.export." + (assets ? "parent" : "export"), suggestion);
        Thread worker = new Thread(() -> {
            try {
                File selection = assets ? PackFilePicker.folder(title) : PackFilePicker.saveZip(title, suggestion);
                if (selection == null) return;
                choosing = false;
                saved = writer.write(
                    selection.getAbsoluteFile()
                        .toPath());
            } catch (Exception | LinkageError error) {
                failed = true;
                LogManager.getLogger("Panoramaxxing")
                    .error("Cannot export panorama", error);
            } finally {
                finished = true;
            }
        }, "Panoramaxxing export");
        worker.setDaemon(true);
        worker.start();
    }

    String status(boolean assets) {
        return I18n.format("panoramaxxing.export." + (choosing ? "choosing" : assets ? "writingAssets" : "writing"));
    }
}
