package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/** While NoirTV is being gone through: the section's flower, turning, with the others around it. */
@SuppressLint("ViewConstructor")
final class LoadingView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Icons icons = new Icons();
    private final Spring pop = new Spring(1, 200, 0.5f);
    private Scan scan;
    private long last;
    private float seconds;

    LoadingView(Context c) {
        super(c);
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
        fill.setStrokeCap(Paint.Cap.ROUND);
    }

    void set(Scan next) {
        if (scan == null || scan.now() != next.now()) {
            pop.value = 0.6f;
            pop.target = 1;
        }
        scan = next;
        setContentDescription("Cargando " + next.now().label);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (scan == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 || now - last > 200 ? 0.016f : (now - last) / 1000f;
        last = now;
        pop.step(dt);
        seconds += dt;
        Section s = scan.now();
        float u = Math.min(getWidth() / 472f, getHeight() / 340f), x = getWidth() / 2f, y = 118 * u;
        c.drawColor(0xFF000000);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(s.main & 0xFFFFFF | 0x30000000);
        StageView.flower(path, x, y, 104 * u * pop.value, s.petals, s.depth, -seconds * 0.5f);
        c.drawPath(path, fill);
        fill.setColor(s.main);
        StageView.flower(path, x, y, 78 * u * pop.value, s.petals, s.depth, seconds * 1.1f);
        c.drawPath(path, fill);
        icons.draw(c, s, x, y, 78 * u * pop.value, 0xFFFFFFFF, s.main, seconds % 1.6f < 0.9f ? seconds % 1.6f / 0.9f : 1);

        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextSize(24 * u);
        text.setAlpha(255);
        c.drawText("Cargando " + s.label + "…", x, 256 * u, text);
        text.setTypeface(Typeface.DEFAULT);
        text.setTextSize(15 * u);
        text.setAlpha(210);
        c.drawText(scan.cards == 0 ? "Buscando qué hay" : scan.cards + " encontrados", x, 280 * u, text);
        c.drawText("NoirTV se mueve solo: no lo toques todavía", x, 302 * u, text);

        int n = scan.all.size();
        if (n > 1) {
            for (int i = 0; i < n; i++) {
                float px = x + (i - (n - 1) / 2f) * 34 * u, py = 326 * u;
                Section other = scan.all.get(i);
                boolean done = i < scan.index, here = i == scan.index;
                StageView.flower(path, px, py, (here ? 11 + 2 * (float) Math.sin(seconds * 5) : 9) * u, other.petals, other.depth, 0);
                fill.setColor(done || here ? other.main : 0xFF3A3A44);
                c.drawPath(path, fill);
            }
        }
        if (ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation();
    }
}
