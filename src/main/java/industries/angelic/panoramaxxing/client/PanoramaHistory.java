package industries.angelic.panoramaxxing.client;

import java.util.ArrayList;
import java.util.List;

/** The editor keeps independent drafts. Saving does not discard the undo stack. */
final class PanoramaHistory {

    private static final int LIMIT = 100;
    private final List<PanoramaSettings> drafts = new ArrayList<>();
    private int index;

    PanoramaHistory(PanoramaSettings initial) {
        drafts.add(initial.copy());
    }

    boolean canUndo() {
        return index > 0;
    }

    boolean canRedo() {
        return index + 1 < drafts.size();
    }

    void record(PanoramaSettings draft) {
        if (!draft.differsFrom(drafts.get(index))) return;
        drafts.subList(index + 1, drafts.size())
            .clear();
        drafts.add(draft.copy());
        if (drafts.size() > LIMIT + 1) drafts.remove(0);
        else index++;
    }

    PanoramaSettings step(boolean forward) {
        if (forward ? !canRedo() : !canUndo()) return null;
        index += forward ? 1 : -1;
        return drafts.get(index)
            .copy();
    }
}
