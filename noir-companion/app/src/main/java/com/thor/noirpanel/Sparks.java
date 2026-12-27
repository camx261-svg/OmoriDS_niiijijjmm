package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Little petals that fly off and fall. */
final class Sparks {
    private static final class Spark { float x, y, vx, vy, life, size, spin; boolean white; }

    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;

    Sparks(float dp) { this.dp = dp; }

    /** From the edge of a circle outwards. */
    void burst(float x, float y, float r) {
        sparks.clear();
        for (int i = 0; i < 16; i++) {
            Spark s = new Spark();
            double a = 2 * Math.PI * (i + random.nextFloat()) / 16;
            float v = (150 + 170 * random.nextFloat()) * dp;
            s.x = x + r * (float) Math.sin(a);
            s.y = y - r * (float) Math.cos(a);
            s.vx = v * (float) Math.sin(a);
            s.vy = -v * (float) Math.cos(a);
            s.size = (4 + 6 * random.nextFloat()) * dp;
            s.spin = random.nextFloat() * 2 - 1;
            s.white = i % 3 == 0;
            s.life = 0.7f + 0.3f * random.nextFloat();
            sparks.add(s);
        }
    }

    /** @return whether any is still in the air */
    boolean step(float dt) {
        for (Iterator<Spark> it = sparks.iterator(); it.hasNext(); ) {
            Spark s = it.next();
            s.life -= dt / 0.8f;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vx *= 1 - 2 * dt;
            s.vy += 260 * dp * dt;
            if (s.life <= 0) it.remove();
        }
        return !sparks.isEmpty();
    }

    void draw(Canvas c, int color) {
        for (Spark s : sparks) {
            StageView.flower(path, s.x, s.y, s.size * s.life, s.white ? 4 : 5, 0.2f, s.spin * s.life * 6);
            int a = (int) (255 * Math.min(1, s.life * 1.5f));
            fill.setColor((s.white ? 0xFFFFFF : color & 0xFFFFFF) | a << 24);
            c.drawPath(path, fill);
        }
    }
}
