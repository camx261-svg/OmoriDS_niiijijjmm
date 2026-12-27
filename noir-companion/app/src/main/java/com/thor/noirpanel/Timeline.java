package com.thor.noirpanel;

import java.util.Locale;

/**
 * Where a video is, in milliseconds. NoirTV only tells while its controls are on screen; in between
 * the position is worked out from the time gone by. Immutable.
 */
final class Timeline {
    /** How long to compare two readings before deciding whether the video is moving. */
    private static final long JUDGE_MS = 1500;

    final long duration;
    final boolean playing;
    private final long position, at; // the last known position and when it was known
    private final long markPosition, markAt; // the reading that later ones are compared with

    private Timeline(long duration, boolean playing, long position, long at, long markPosition, long markAt) {
        this.duration = duration;
        this.playing = playing;
        this.position = position;
        this.at = at;
        this.markPosition = markPosition;
        this.markAt = markAt;
    }

    private static Timeline fresh(long duration, boolean playing, long position, long now) {
        return new Timeline(duration, playing, position, now, position, now);
    }

    /** @param before what was known until now, or null */
    static Timeline read(Timeline before, long position, long duration, long now) {
        if (before == null || before.duration != duration) return fresh(duration, true, position, now);
        long moved = position - before.markPosition, passed = now - before.markAt;
        // A jump, or too long without a reading: nothing to learn from comparing the two.
        if (moved < 0 || moved > passed * 3 + 3000 || passed > 6000) {
            return fresh(duration, before.playing, position, now);
        }
        if (passed < JUDGE_MS) {
            return new Timeline(duration, before.playing, position, now, before.markPosition, before.markAt);
        }
        return fresh(duration, moved > passed / 4, position, now);
    }

    long positionAt(long now) {
        long p = playing ? position + Math.max(0, now - at) : position;
        return Math.max(0, Math.min(duration, p));
    }

    Timeline toggled(long now) { return fresh(duration, !playing, positionAt(now), now); }

    Timeline movedTo(long target, long now) {
        return fresh(duration, playing, Math.max(0, Math.min(duration, target)), now);
    }

    static String clock(long millis) {
        long s = Math.max(0, millis) / 1000;
        return s >= 3600
                ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }
}
