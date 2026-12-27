package com.thor.noirpanel;

import android.graphics.Bitmap;
import android.graphics.Rect;

/** A background for the panel and the colour that goes with it. Kept in memory only. */
final class Art {
    static final int RED = 0xFFE50914;
    private static final int SMALL = 320, BLUR = 2, SHARP = 1600;

    final Bitmap picture;
    final int accent;
    /** How much of its light to let through, so that the controls stand out. */
    final float dim;

    private Art(Bitmap picture, int accent, float dim) {
        this.picture = picture;
        this.accent = accent;
        this.dim = dim;
    }

    /** The page of a film: blurred, because NoirTV writes over its picture. Null if there is nothing to see. */
    static Art ofPage(Bitmap screen, Rect part) {
        Rect r = new Rect(part);
        if (!r.intersect(0, 0, screen.getWidth(), screen.getHeight()) || r.width() < 32 || r.height() < 32) return null;
        Bitmap small = shrink(Bitmap.createBitmap(screen, r.left, r.top, r.width(), r.height()), SMALL);
        int w = small.getWidth(), h = small.getHeight();
        int[] px = pixels(small);
        if (Tint.blank(px)) return null;
        int accent = Tint.accent(px, RED);
        Tint.soften(px, w, h, BLUR);
        return new Art(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), accent, 1);
    }

    /** A frame of the video, as it is. Null if there is nothing to see in it. */
    static Art ofFrame(Bitmap screen, Rect part) {
        Rect r = new Rect(part);
        if (!r.intersect(0, 0, screen.getWidth(), screen.getHeight()) || r.width() < 32 || r.height() < 32) return null;
        Bitmap frame = Bitmap.createBitmap(screen, r.left, r.top, r.width(), r.height());
        Bitmap small = shrink(frame, SMALL);
        int w = small.getWidth(), h = small.getHeight();
        int[] px = pixels(small);
        if (Tint.blank(px)) return null;
        int[] in = Tint.withoutBars(px, w, h); // left, top, right, bottom
        float k = frame.getWidth() / (float) w;
        int left = Math.round(in[0] * k), top = Math.round(in[1] * k);
        int right = Math.min(frame.getWidth(), Math.round(in[2] * k)), bottom = Math.min(frame.getHeight(), Math.round(in[3] * k));
        frame = Bitmap.createBitmap(frame, left, top, right - left, bottom - top);
        if (frame.getWidth() > SHARP) {
            frame = Bitmap.createScaledBitmap(frame, SHARP, SHARP * frame.getHeight() / frame.getWidth(), true);
        }
        return new Art(frame, Tint.accent(px, RED), Tint.dim(px));
    }

    /** A card's picture out of a screenshot. Null when there is nothing in it yet. */
    static Bitmap cut(Bitmap screen, Rect part) {
        Rect r = new Rect(part);
        if (!r.intersect(0, 0, screen.getWidth(), screen.getHeight()) || r.width() < 24 || r.height() < 24) return null;
        Bitmap b = Bitmap.createBitmap(screen, r.left, r.top, r.width(), r.height());
        if (Tint.flat(pixels(shrink(b, 24)))) return null;
        return b.copy(Bitmap.Config.RGB_565, false);
    }

    private static Bitmap shrink(Bitmap b, int width) {
        int height = Math.max(16, width * b.getHeight() / b.getWidth());
        // By halves, so that every pixel counts and not only a few of them.
        while (b.getWidth() > width * 2 && b.getHeight() > height * 2) {
            b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
        }
        return Bitmap.createScaledBitmap(b, width, height, true);
    }

    private static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }
}
