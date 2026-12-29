package industries.angelic.panoramaxxing.client;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.FutureTask;

import javax.swing.SwingUtilities;

import cpw.mods.fml.common.Loader;

final class PackFilePicker {

    private PackFilePicker() {}

    static File choose(String title) throws Exception {
        if (Loader.isModLoaded("angellib")) {
            try {
                Class<?> util = Class.forName("industries.angelic.angellib.util.FileUtil");
                Object directory = util.getMethod("getDefaultFileSelectionDirectory")
                    .invoke(null);
                Object result = util.getMethod("pickFile", String.class, File.class, String[].class)
                    .invoke(null, title, directory, new String[] { "zip", "png", "json" });
                String status = result.getClass()
                    .getMethod("getStatus")
                    .invoke(result)
                    .toString();
                if ("CANCELLED".equals(status)) return null;
                if ("SELECTED".equals(status)) return (File) result.getClass()
                    .getMethod("getFile")
                    .invoke(result);
                throw new IOException("File picker unavailable");
            } catch (ClassNotFoundException | NoSuchMethodException | LinkageError ignored) {
                // AngelLib releases before the picker API use the standalone dialog.
            }
        }
        FutureTask<File> pick = new FutureTask<>(() -> {
            FileDialog dialog = new FileDialog((Frame) null, title, FileDialog.LOAD);
            try {
                dialog.setFilenameFilter((folder, name) -> {
                    String lower = name.toLowerCase(Locale.ROOT);
                    return lower.endsWith(".zip") || lower.endsWith(".png") || lower.equals("view.json");
                });
                dialog.setVisible(true);
                return dialog.getFile() == null ? null : new File(dialog.getDirectory(), dialog.getFile());
            } finally {
                dialog.dispose();
            }
        });
        SwingUtilities.invokeLater(pick);
        return pick.get();
    }
}
