package industries.angelic.panoramaxxing.client;

import java.util.ArrayList;
import java.util.List;

/** Only Done hands the checked captures back to the caller. Keep their selection order. */
abstract class GallerySelection {

    final String title, reset, hint;
    final List<String> choices;

    GallerySelection(String title, String reset, String hint, List<String> initial) {
        this.title = title;
        this.reset = reset;
        this.hint = hint;
        choices = new ArrayList<>(initial);
    }

    void toggle(String name, List<String> available) {
        choices.retainAll(available);
        if (!choices.remove(name)) choices.add(name);
    }

    abstract String description();

    abstract void accept();
}
