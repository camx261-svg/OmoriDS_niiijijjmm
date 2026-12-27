package com.thor.noirpanel;

/** The arithmetic of the ring: fractions of a turn, clockwise from the top. */
final class Dial {
    enum Zone { PLAY, RING, LEFT, RIGHT, NONE }

    private Dial() {}

    static float fraction(float dx, float dy) {
        double a = Math.atan2(dx, -dy) / (2 * Math.PI);
        return (float) (a < 0 ? a + 1 : a);
    }

    /** The next fraction while dragging: the start and the end of the video do not run into each other. */
    static float drag(float before, float now) {
        return Math.abs(now - before) > 0.5f ? (before > 0.5f ? 1 : 0) : now;
    }

    static Zone zone(float dx, float dy, float center, float ring, float reach, boolean canSeek) {
        float d = (float) Math.hypot(dx, dy);
        if (d <= center) return Zone.PLAY;
        if (canSeek && Math.abs(d - ring) <= reach) return Zone.RING;
        if (d < ring) return Zone.NONE;
        return dx < 0 ? Zone.LEFT : Zone.RIGHT;
    }
}
