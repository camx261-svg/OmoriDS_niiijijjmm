package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Shader;

import java.util.Map;
import java.util.Random;

/** A little game hidden behind a character: it opens when held for a while. Measured in the units of {@link Act}. */
abstract class Game extends Brush {
    interface Records {
        int best(String game);

        void best(String game, int score);
    }

    static final Random RANDOM = new Random();

    Records records;
    float t; // seconds since it began
    float touchX = 310, touchY = 270; // where the finger is, or was
    boolean touching;
    private Shader back;

    static Game of(Section s, Map<String, Drawing> drawings, Cast cast, Records records, float w, float h) {
        Game g = Games.of(s);
        g.drawings = drawings;
        g.cast = cast;
        g.records = records;
        g.w = w;
        g.h = h;
        cast.heat = 0;
        return g;
    }

    abstract void step(float dt);

    abstract void draw(Canvas c);

    void down(float x, float y) { }

    void drag(float x, float y, float dx, float dy) { }

    // ---- For all of them

    final void advance(float dt) {
        t += dt;
        step(dt);
    }

    final void touch(boolean first, boolean last, float x, float y) {
        float dx = x - touchX, dy = y - touchY;
        touchX = x;
        touchY = y;
        touching = !last;
        if (first) down(x, y);
        else if (!last) drag(x, y, dx, dy);
    }

    /** Keeps it if it is the best; true if so. */
    boolean record(String name, int score) {
        if (score <= records.best(name)) return false;
        records.best(name, score);
        return true;
    }

    void sky(Canvas c, int top, int bottom) {
        if (back == null) back = new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(back);
        c.drawRect(-20, -20, w + 20, h + 20, fill);
        fill.setShader(null);
    }

    void box(Canvas c, float left, float top, float right, float bottom, float round, int color) {
        fill.setColor(color);
        c.drawRoundRect(left, top, right, bottom, round, round, fill);
    }

    /** What has been done so far, in the corner. */
    void score(Canvas c, String number, String what, int best) {
        box(c, 16, 26, 196, best > 0 ? 132 : 110, 22, 0xB8000000);
        words(c, number, 106, 72, number.length() > 4 ? 32 : 44, 0xFFFFFFFF);
        words(c, what, 106, 97, 15, 0xE0FFFFFF);
        if (best > 0) words(c, "RÉCORD " + best, 106, 120, 15, 0xFFFFD95C);
    }

    void say(Canvas c, String text, float x, float y, float size, float toX, float toY) {
        String[] rows = text.split("\\|");
        this.text.setTextSize(size);
        float half = 0, tall = rows.length * size * 1.25f / 2 + 14;
        for (String r : rows) half = Math.max(half, this.text.measureText(r) / 2 + 22);
        path.rewind();
        float far = Math.max(1, distance(x, y, toX, toY)), acrossX = 18 * (y - toY) / far, acrossY = 18 * (toX - x) / far;
        path.moveTo(x - acrossX, y - acrossY);
        path.lineTo(x + (toX - x) * 0.9f, y + (toY - y) * 0.9f);
        path.lineTo(x + acrossX, y + acrossY);
        path.close();
        fill.setColor(0xFFFFFFFF);
        c.drawPath(path, fill);
        box(c, x - half, y - tall, x + half, y + tall, 24, 0xFFFFFFFF);
        for (int i = 0; i < rows.length; i++) words(c, rows[i], x, y - tall + 14 + size * (0.95f + 1.25f * i), size, 0xFF1C1C22);
    }

    /** Upright and still, ready to be posed. */
    Cast.Pose pose() {
        cast.pose.rest();
        cast.pose.turn = 6; // they lean a little by themselves
        return cast.pose;
    }

    void actor(Canvas c, float x, float y, float size, Cast.Hat hat) { cast.draw(c, x, y, size, t, Cast.Mood.PLAIN, 1, hat); }

    static float limit(float v, float least, float most) { return Math.max(least, Math.min(most, v)); }

    static float distance(float x, float y, float x2, float y2) { return (float) Math.hypot(x - x2, y - y2); }

    static String pick(String... of) { return of[RANDOM.nextInt(of.length)]; }
}
