package industries.angelic.panoramaxxing.client;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.FutureTask;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import net.minecraft.util.Util;

import org.apache.commons.io.IOUtils;

import cpw.mods.fml.common.Loader;

final class PackFilePicker {

    private PackFilePicker() {}

    static File choose(String title) throws Exception {
        return file(title, null, false);
    }

    static File openZip(String title) throws Exception {
        return file(title, null, true);
    }

    static File saveZip(String title, String suggestion) throws Exception {
        File selected = file(title, suggestion + ".zip", true);
        if (selected == null) return null;
        if (selected.isDirectory()) throw new IOException("Expected a ZIP file");
        if (selected.getName()
            .toLowerCase(Locale.ROOT)
            .endsWith(".zip")) return selected;
        return new File(selected.getParentFile(), selected.getName() + ".zip");
    }

    private static File file(String title, String defaultName, boolean zipOnly) throws Exception {
        if (Loader.isModLoaded("angellib")) {
            try {
                Class<?> util = Class.forName("industries.angelic.angellib.util.FileUtil");
                Object directory = util.getMethod("getDefaultFileSelectionDirectory")
                    .invoke(null);
                Object result = defaultName != null
                    ? util.getMethod("pickSaveFile", String.class, File.class, String.class, String.class)
                        .invoke(null, title, directory, defaultName, "zip")
                    : util.getMethod("pickFile", String.class, File.class, String[].class)
                        .invoke(
                            null,
                            title,
                            directory,
                            zipOnly ? new String[] { "zip" } : new String[] { "zip", "png", "json" });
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
            FileDialog dialog = new FileDialog(
                (Frame) null,
                title,
                defaultName == null ? FileDialog.LOAD : FileDialog.SAVE);
            try {
                if (defaultName != null) {
                    dialog.setDirectory(System.getProperty("user.home"));
                    dialog.setFile(defaultName);
                } else dialog.setFilenameFilter((folder, name) -> {
                    String lower = name.toLowerCase(Locale.ROOT);
                    return lower.endsWith(".zip") || !zipOnly && (lower.endsWith(".png") || lower.equals("view.json"));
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

    // AWT FileDialog cannot select directories on Windows or Linux.
    static File folder(String title) throws Exception {
        Util.EnumOS os = Util.getOSType();
        if (os == Util.EnumOS.OSX) {
            String script = "on run argv\ntry\n" + "return POSIX path of (choose folder with prompt (item 1 of argv))\n"
                + "on error number -128\nreturn \"\"\nend try\nend run";
            return directory(start("osascript", "-e", script, title), false);
        }
        if (os == Util.EnumOS.WINDOWS) {
            ProcessBuilder picker = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-STA",
                "-Command",
                "Add-Type -AssemblyName System.Windows.Forms; " + "[Console]::OutputEncoding = [Text.Encoding]::UTF8; "
                    + "$d = New-Object System.Windows.Forms.FolderBrowserDialog; "
                    + "$d.Description = $env:PANORAMAXXING_TITLE; "
                    + "if ($d.ShowDialog() -eq 'OK') { $d.SelectedPath }");
            picker.environment()
                .put("PANORAMAXXING_TITLE", title);
            return directory(
                picker.redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start(),
                false);
        }
        String home = System.getProperty("user.home");
        Process picker;
        try {
            picker = start(
                "zenity",
                "--file-selection",
                "--directory",
                "--title=" + title,
                "--filename=" + home + File.separator);
        } catch (IOException noZenity) {
            try {
                picker = start("kdialog", "--title", title, "--getexistingdirectory", home);
            } catch (IOException noKdialog) {
                // Minimal Linux desktops may have neither helper.
                FutureTask<File> pick = new FutureTask<>(() -> {
                    JFileChooser dialog = new JFileChooser(home);
                    dialog.setDialogTitle(title);
                    dialog.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                    return dialog.showOpenDialog(null) == JFileChooser.APPROVE_OPTION ? dialog.getSelectedFile() : null;
                });
                SwingUtilities.invokeLater(pick);
                return pick.get();
            }
        }
        return directory(picker, true);
    }

    private static Process start(String... command) throws IOException {
        return new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT)
            .start();
    }

    private static File directory(Process process, boolean cancelOnOne) throws IOException, InterruptedException {
        String path;
        try (java.io.InputStream output = process.getInputStream()) {
            path = IOUtils.toString(output, StandardCharsets.UTF_8)
                .replaceFirst("\\r?\\n$", "");
        }
        int status = process.waitFor();
        if (cancelOnOne && status == 1) return null;
        if (status != 0) throw new IOException("Folder picker exited with status " + status);
        if (path.isEmpty()) return null;
        File directory = new File(path);
        if (!directory.isAbsolute() || !directory.isDirectory()) throw new IOException("Invalid folder selection");
        return directory;
    }
}
