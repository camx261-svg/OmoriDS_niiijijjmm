package com.thor.noirpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** The picture behind everything. It drifts from side to side, so that all of it gets seen. */
final class ArtView extends View {
    private static final long FADE_MS = 900;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final Matrix matrix = new Matrix();
    private Art now, before;
    private long since;
    private float seconds;

    ArtView(Context c) { super(c); }

    void show(Art art) {
        if (art == now) return;
        before = now;
        now = art;
        since = SystemClock.uptimeMillis();
        invalidate();
    }

    void drift(float seconds) {
        this.seconds = seconds;
        if (now != null) invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        // The title and the options sit on these edges.
        shade.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xB3000000, 0x26000000, 0, 0x26000000, 0xA6000000},
                new float[]{0, 0.2f, 0.45f, 0.7f, 1}, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(0xFF000000);
        float f = Math.min(1, (SystemClock.uptimeMillis() - since) / (float) FADE_MS);
        if (f < 1) {
            // Fading in over the previous one, or out into black.
            draw(c, before, now == null ? 1 - f : 1);
            postInvalidateOnAnimation();
        } else {
            before = null;
        }
        draw(c, now, f);
        if (now != null || before != null) c.drawRect(0, 0, getWidth(), getHeight(), shade);
    }

    private void draw(Canvas c, Art art, float alpha) {
        if (art == null || alpha <= 0) return;
        float w = art.picture.getWidth(), h = art.picture.getHeight();
        float scale = Math.max(getWidth() / w, getHeight() / h) * (1.05f + 0.03f * (float) Math.sin(seconds / 9));
        float spareX = w * scale - getWidth(), spareY = h * scale - getHeight();
        matrix.setScale(scale, scale);
        matrix.postTranslate(-spareX * (0.5f + 0.42f * (float) Math.sin(seconds / 14)),
                -spareY * (0.5f + 0.4f * (float) Math.sin(seconds / 11)));
        int dim = Math.round(255 * art.dim);
        paint.setColorFilter(new LightingColorFilter(dim << 16 | dim << 8 | dim, 0));
        paint.setAlpha(Math.round(255 * alpha));
        c.drawBitmap(art.picture, matrix, paint);
    }
}
