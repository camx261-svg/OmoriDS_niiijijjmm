package com.thor.noirpanel;

/**
 * Decides which picture goes behind the controls and when to take it: the cover seen on the page of
 * the film or series, or a frame of the video when it was started from elsewhere.
 */
final class Backdrop<T> {
    enum Shot { NONE, COVER, FRAME }

    /** The page is photographed again as its pictures finish loading. */
    private static final long[] COVER_AT = {0, 1500, 4000};
    private static final long FRAME_EVERY = 3000, FRAME_ANYWAY = 9000;
    private static final int FRAME_TRIES = 10;

    private T cover, shown;
    private Shot pending = Shot.NONE;
    private boolean playing, wanted;
    private String title = "";
    private long since, last;
    private int shots;

    /** What to show behind the controls now; null for the plain background. */
    T shown() { return shown; }

    /**
     * @param sections  NoirTV's section bar is on screen, so any page seen before was left behind
     * @param coverPage the page of a film or series, with its picture in view
     * @param clear     nothing drawn over the video
     */
    Shot next(Showing now, boolean sections, boolean coverPage, boolean clear, long time) {
        if (now.mode != Showing.Mode.BROWSING) return whilePlaying(now, clear, time);
        if (playing) {
            playing = false;
            shown = null;
            title = "";
            pending = Shot.NONE;
            shots = 0;
        }
        if (sections) {
            cover = null;
            pending = Shot.NONE;
        }
        if (!coverPage) {
            shots = 0;
            return Shot.NONE;
        }
        if (shots == 0) since = time;
        if (shots == COVER_AT.length || time - since < COVER_AT[shots]) return Shot.NONE;
        shots++;
        return pending = Shot.COVER;
    }

    private Shot whilePlaying(Showing now, boolean clear, long time) {
        boolean otherChannel = now.mode == Showing.Mode.LIVE && !title.isEmpty()
                && !now.title.isEmpty() && !now.title.equals(title);
        if (!playing || otherChannel) {
            if (!playing) shown = cover;
            wanted = otherChannel || shown == null;
            playing = true;
            pending = Shot.NONE;
            since = last = time;
            shots = 0;
        }
        title = now.title;
        if (!wanted || shots == FRAME_TRIES || time - last < FRAME_EVERY) return Shot.NONE;
        // Without NoirTV's controls on top if possible, but not at the price of waiting forever.
        if (!clear && time - since < FRAME_ANYWAY) return Shot.NONE;
        shots++;
        last = time;
        return pending = Shot.FRAME;
    }

    /** @param picture null when it could not be taken or is all black */
    void took(Shot shot, T picture) {
        if (shot != pending) return; // the user has moved on meanwhile
        pending = Shot.NONE;
        if (picture == null) return;
        if (shot == Shot.COVER) {
            cover = picture;
        } else {
            shown = picture;
            wanted = false;
        }
    }
}
