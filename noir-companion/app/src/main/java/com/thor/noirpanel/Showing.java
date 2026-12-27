package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What NoirTV is showing, as far as the panel can tell. */
final class Showing {
    /** PLAYER: a video is on, but its controls have not been seen yet, so its kind is unknown. */
    enum Mode { BROWSING, PLAYER, MOVIE, SERIES, LIVE }

    static final Showing BROWSING = new Showing(Mode.BROWSING, "", Collections.emptyList());
    static final Showing PLAYER = new Showing(Mode.PLAYER, "", Collections.emptyList());

    final Mode mode;
    final String title;
    /** Extra player buttons NoirTV offers for this video, in the order the panel shows them. */
    final List<String> options;

    Showing(Mode mode, String title, List<String> options) {
        this.mode = mode;
        this.title = title;
        this.options = options;
    }

    /** Buttons seen before for the same video still exist, even if something covers them now. */
    Showing with(Showing before) {
        if (title.isEmpty() || !title.equals(before.title) || before.options.isEmpty()) return this;
        if ((mode == Mode.LIVE) != (before.mode == Mode.LIVE) || options.containsAll(before.options)) return this;
        List<String> all = new ArrayList<>();
        for (String o : Finder.OPTIONS) if (options.contains(o) || before.options.contains(o)) all.add(o);
        return new Showing(before.mode == Mode.SERIES ? Mode.SERIES : mode, title, all);
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Showing)) return false;
        Showing s = (Showing) o;
        return mode == s.mode && title.equals(s.title) && options.equals(s.options);
    }

    @Override public int hashCode() { return 31 * (31 * mode.hashCode() + title.hashCode()) + options.hashCode(); }
}
