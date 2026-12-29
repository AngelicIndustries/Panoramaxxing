package industries.angelic.panoramaxxing.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.logging.log4j.LogManager;

final class Favourites {

    static final String MARKER = ".favourite";
    private final Set<String> starred = new HashSet<>();

    Favourites(List<String> captures) {
        for (String name : captures) {
            if (isStarred(name)) starred.add(name);
        }
    }

    private static Path marker(String name) {
        return MenuPanorama.root()
            .toPath()
            .resolve(name)
            .resolve(MARKER);
    }

    static boolean isStarred(String name) {
        return Files.isRegularFile(marker(name));
    }

    boolean contains(String name) {
        return starred.contains(name);
    }

    boolean toggle(String name) {
        try {
            if (contains(name)) {
                Files.deleteIfExists(marker(name));
                starred.remove(name);
            } else {
                Files.createFile(marker(name));
                starred.add(name);
            }
            return true;
        } catch (IOException error) {
            LogManager.getLogger("Panoramaxxing")
                .warn("Cannot change favourite {}", name, error);
            return false;
        }
    }

    static void shuffle() {
        List<String> names = MenuPanorama.captures();
        String previous = PanoramaConfig.selection();
        names.removeIf(name -> previous.equals(name) || !isStarred(name));
        Collections.shuffle(names);
        for (String name : names) {
            if (MenuPanorama.load(name)) {
                PanoramaConfig.select(name);
                return;
            }
        }
    }
}
