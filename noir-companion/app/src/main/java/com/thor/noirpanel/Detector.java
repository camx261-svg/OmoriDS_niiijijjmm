package com.thor.noirpanel;

import java.util.List;

/**
 * Follows what NoirTV shows over time. Its player hides every control after a moment, so between
 * two readable screens the last answer is kept.
 */
final class Detector {
    /** Readings in a row before believing a screen with nothing to read. */
    private static final int SETTLED = 2;

    private Showing now = Showing.BROWSING;
    private int bare, gone;

    /** Whether a video was playing the last time NoirTV could be read. */
    boolean inPlayer() { return now.mode != Showing.Mode.BROWSING; }

    String title() { return now.title; }

    /** @param present whether NoirTV is on screen at all */
    Showing observe(List<UiNode> nodes, boolean present, long screenArea) {
        gone = present ? 0 : gone + 1;
        boolean hidden = present && Finder.looksLikeHiddenPlayer(nodes, screenArea);
        bare = hidden ? bare + 1 : 0;

        if (!present) {
            if (gone >= SETTLED) now = Showing.BROWSING;
        } else if (Finder.browsing(nodes) || Finder.infoPage(nodes)) {
            now = Showing.BROWSING;
        } else if (Finder.playerControlsVisible(nodes)) {
            Showing seen = Finder.playing(nodes);
            if (seen != null) now = seen.with(now);
        } else if (hidden && bare >= SETTLED && now.mode == Showing.Mode.BROWSING) {
            now = Showing.PLAYER;
        }
        // Otherwise it is one of the player's own menus or a transition: nothing has changed.
        return now;
    }
}
