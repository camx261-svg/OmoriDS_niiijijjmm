package com.thor.noirpanel;

/**
 * Decides which picture goes behind the controls and when to take it: first the one on the page of
 * the film or series, if it was seen, and then a frame of the video every now and then.
 */
final class Backdrop<T> {
    enum Shot { NONE, COVER, FRAME }

    /** The page is photographed again as its pictures finish loading. */
    private static final long[] COVER_AT = {0, 1500, 4000};
    private static final long FIRST_FRAME = 2000, RETRY = 3000, FRAME_EVERY = 60_000, FADED = 700;
    private static final int FRAME_TRIES = 10;

    private T cover, shown;
    private Shot pending = Shot.NONE;
    private boolean playing;
    private String title = "";
    private long since, clearSince, due;
    private int shots, failures;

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
            playing = true;
            pending = Shot.NONE;
            clearSince = -1;
            due = time + FIRST_FRAME;
            failures = 0;
        }
        title = now.title;
        // NoirTV's controls take a moment to fade out, and would be seen in the picture.
        if (!clear) clearSince = -1;
        else if (clearSince < 0) clearSince = time;
        if (!clear || time - clearSince < FADED || time < due || failures == FRAME_TRIES) return Shot.NONE;
        due = time + RETRY;
        return pending = Shot.FRAME;
    }

    /** @param picture null when it could not be taken or is all black */
    void took(Shot shot, T picture) {
        if (shot != pending) return; // the user has moved on meanwhile
        pending = Shot.NONE;
        if (shot == Shot.FRAME) failures = picture == null ? failures + 1 : 0;
        if (picture == null) return;
        if (shot == Shot.COVER) {
            cover = picture;
        } else {
            shown = picture;
            due += FRAME_EVERY - RETRY;
        }
    }
}
