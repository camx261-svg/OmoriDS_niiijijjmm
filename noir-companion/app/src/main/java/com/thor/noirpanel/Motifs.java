package com.thor.noirpanel;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.Map;

/** The little drawings that drift behind a character, like polka dots. Measured in the units of {@link Act}. */
final class Motifs {
    private static final float ACROSS = 112, DOWN = 92, SIZE = 1.15f, BOX = 60, LOOP_S = 7.2f;
    private static final int KINDS = 8;

    private final Section section;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Bitmap[] pictures = new Bitmap[KINDS];
    private final float scale;

    Motifs(Map<String, Drawing> drawings, String name, Section section, float scale) {
        this.section = section;
        this.scale = scale;
        for (int i = 0; i < KINDS; i++) {
            int side = Math.max(1, (int) Math.ceil(BOX * SIZE * scale));
            Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(SIZE * scale, SIZE * scale);
            c.translate((BOX - 48) / 2, (BOX - 48) / 2);
            drawings.get("motivo." + name + "." + i).draw(c, section.light, 0);
            pictures[i] = b;
        }
        paint.setColor(section.light);
    }

    /** How many cells the whole pattern moves each time round. */
    private int across() {
        switch (section) {
            case ANIME: case LIBRARY: return 1;
            case SPORTS: return 2;
            case LIVE: return -2;
            case KIDS: return -1;
            default: return 0;
        }
    }

    private int down() {
        switch (section) {
            case ANIME: case KIDS: return -2;
            case SERIES: case LIBRARY: return 2;
            default: return 0;
        }
    }

    void draw(Canvas c, float w, float h, float seconds, float alpha) {
        float t = seconds / LOOP_S, dy = down() * DOWN * t + 34;
        for (int r = (int) Math.floor((-60 - dy) / DOWN); r * DOWN + dy < h + 60; r++) {
            boolean odd = Math.floorMod(r, 2) == 1;
            // In a film strip each row goes its own way.
            float dx = 30 + (odd ? ACROSS / 2 : 0) + ACROSS * t * (section == Section.MOVIES ? odd ? 1 : -1 : across());
            float y = r * DOWN + dy;
            for (int q = (int) Math.floor((-120 - dx) / ACROSS); q * ACROSS + dx < w + 60; q++) {
                float x = q * ACROSS + dx;
                float swing = (float) Math.sin(2 * Math.PI * (t * 3 + q * 0.09 + r * 0.13));
                dot(c, x + ACROSS / 2, y, alpha);
                int seen = alpha(x, y, alpha);
                if (seen == 0) continue;
                paint.setAlpha(seen);
                c.save();
                c.translate(x + 7 * swing, y - 2.5f * swing * swing);
                c.rotate(20 * swing);
                c.scale(1 / scale, 1 / scale);
                Bitmap b = pictures[Math.floorMod(q * 3 + r * 5 + Math.floorDiv(r, 2), KINDS)];
                c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, paint);
                c.restore();
            }
        }
    }

    private void dot(Canvas c, float x, float y, float alpha) {
        paint.setAlpha(alpha(x, y, alpha));
        c.drawCircle(x, y, 4.5f, paint);
    }

    /** They fade behind the section's name. */
    private static int alpha(float x, float y, float alpha) {
        float away = Math.max((x - 270) / 90, (y - 78) / 34);
        return (int) (107 * alpha * Math.max(0.1f, Math.min(1, away)));
    }
}
