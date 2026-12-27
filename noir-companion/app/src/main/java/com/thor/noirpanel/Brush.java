package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

import java.util.Map;

/** What the stunts and the games draw with. */
class Brush {
    Map<String, Drawing> drawings;
    Cast cast;
    float w = 620, h = 540;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    Brush() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
    }

    static float sin(double x) { return (float) Math.sin(x); }

    static float cos(double x) { return (float) Math.cos(x); }

    static float part(float v) { return Math.max(0, Math.min(1, v)); }

    static float ease(float v) { return 1 - (1 - v) * (1 - v) * (1 - v); }

    /** One of the drawings, around a place. */
    void piece(Canvas c, String name, float x, float y, float turn, float size, int ink, float a) {
        if (a <= 0) return;
        int saved = a < 1 ? c.saveLayerAlpha(-60, -60, w + 60, h + 60, (int) (255 * a)) : c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(size, size);
        drawings.get(name).draw(c, ink, 0xFF000000);
        c.restoreToCount(saved);
    }

    /** Always the same number for the same i, from 0 to 1. */
    static float any(double i) {
        double v = Math.sin(i * 127.1 + 3) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    static int alpha(int color, float a) { return color & 0xFFFFFF | (int) (255 * part(a)) << 24; }

    void cover(Canvas c, int color, float a) {
        fill.setColor(alpha(color, a));
        c.drawRect(-20, -20, w + 20, h + 20, fill);
    }

    void words(Canvas c, String s, float x, float y, float size, int color) {
        text.setTextSize(size);
        text.setColor(color);
        c.drawText(s, x, y, text);
    }

    void oval(Canvas c, float x, float y, float rx, float ry, int color) {
        fill.setColor(color);
        c.drawOval(x - rx, y - ry, x + rx, y + ry, fill);
    }

    void put(Canvas c, String name, float x, float y, float turn, float size) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(size, size);
        drawings.get(name).draw(c, 0xFFFFFFFF, 0xFF000000);
        c.restore();
    }
}
