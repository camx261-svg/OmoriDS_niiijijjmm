package com.thor.noirpanel;

import android.graphics.Bitmap;
import android.graphics.Rect;

/** A background for the panel and the colour that goes with it. Kept in memory only. */
final class Art {
    static final int RED = 0xFFE50914;
    /** Enough blur to hide the writing on the page, little enough to make out the artwork. */
    private static final int WIDTH = 320, BLUR = 2;

    final Bitmap picture;
    final int accent;

    private Art(Bitmap picture, int accent) {
        this.picture = picture;
        this.accent = accent;
    }

    /** From the given part of a screenshot; null when there is nothing to see in it. */
    static Art from(Bitmap screen, Rect part) {
        Rect r = new Rect(part);
        if (!r.intersect(0, 0, screen.getWidth(), screen.getHeight()) || r.width() < 32 || r.height() < 32) return null;
        Bitmap small = Bitmap.createBitmap(screen, r.left, r.top, r.width(), r.height());
        int height = Math.max(16, WIDTH * r.height() / r.width());
        // By halves, so that every pixel counts and not only a few of them.
        while (small.getWidth() > WIDTH * 2 && small.getHeight() > height * 2) {
            small = Bitmap.createScaledBitmap(small, small.getWidth() / 2, small.getHeight() / 2, true);
        }
        small = Bitmap.createScaledBitmap(small, WIDTH, height, true);
        int[] px = new int[WIDTH * height];
        small.getPixels(px, 0, WIDTH, 0, 0, WIDTH, height);
        if (Tint.blank(px)) return null;
        int accent = Tint.accent(px, RED);
        Tint.soften(px, WIDTH, height, BLUR);
        return new Art(Bitmap.createBitmap(px, WIDTH, height, Bitmap.Config.ARGB_8888), accent);
    }
}
