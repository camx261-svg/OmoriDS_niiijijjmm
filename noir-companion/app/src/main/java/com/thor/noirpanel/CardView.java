package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Something to watch: a poster with its title below, or a channel with its logo on the left. */
@SuppressLint("ViewConstructor")
final class CardView extends View {
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF frame = new RectF();
    private final Matrix matrix = new Matrix();
    private final Icons icons = new Icons();
    private final Section section;
    private final boolean poster;
    private final Spring size;
    private final long startAt;
    private long last;
    private Shelf.Card card;
    private Bitmap picture; // as of the last drawing
    private final Pictures pictures;
    private final Runnable arrived = this::invalidate;
    private boolean waiting; // pressed, and NoirTV has not answered yet

    CardView(Context c, Section section, Shelf.Card card, boolean poster, int order, Pictures pictures) {
        super(c);
        this.pictures = pictures;
        this.section = section;
        this.card = card;
        this.poster = poster;
        size = new Spring(ValueAnimator.areAnimatorsEnabled() ? 0 : 1, 200, 0.15f);
        size.target = 1;
        startAt = SystemClock.uptimeMillis() + Math.min(order, 6) * 60L;
        line.setStyle(Paint.Style.STROKE);
        setClickable(true);
        setContentDescription(card.title);
    }

    Shelf.Card card() { return card; }

    void set(Shelf.Card card) {
        this.card = card;
        invalidate(); // there may be a better picture, too
    }

    void setWaiting(boolean waiting) {
        if (this.waiting == waiting) return;
        this.waiting = waiting;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        boolean busy = now < startAt;
        if (!busy) {
            float dt = last == 0 || now - last > 200 ? 0.016f : (now - last) / 1000f;
            busy = size.step(dt);
            last = busy ? now : 0;
        }
        float in = Math.max(0, size.value), w = getWidth(), h = getHeight();
        picture = pictures.get(card.key(), arrived);
        c.save();
        c.scale(in, in, w / 2, h / 2);
        if (poster) drawPoster(c, w, h, now);
        else drawChannel(c, w, h, now);
        c.restore();
        if (busy || waiting && ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation();
    }

    private void drawPoster(Canvas c, float w, float h, long now) {
        frame.set(3 * dp, 3 * dp, w - 3 * dp, h - 44 * dp);
        drawPicture(c, 18 * dp);
        line.setColor(waiting ? 0xFFFFFFFF : 0x80FFFFFF);
        line.setStrokeWidth((waiting ? 4 : 1.5f) * dp);
        c.drawRoundRect(frame, 18 * dp, 18 * dp, line);
        if (waiting) {
            StageView.flower(path, frame.centerX(), frame.centerY(), 30 * dp, section.petals, section.depth, now / 400f);
            fill.setColor(0xF2FFFFFF);
            c.drawPath(path, fill);
        }
        text.setTextAlign(Paint.Align.CENTER);
        write(c, card.title, w / 2, h - 23 * dp, w - 8 * dp, 14, true);
        write(c, card.detail, w / 2, h - 6 * dp, w - 8 * dp, 12, false);
    }

    private void drawChannel(Canvas c, float w, float h, long now) {
        frame.set(dp, dp, w - dp, h - dp);
        fill.setColor(waiting ? 0xCC000000 : 0x66000000);
        c.drawRoundRect(frame, 22 * dp, 22 * dp, fill);
        line.setColor(waiting ? 0xFFFFFFFF : 0x50FFFFFF);
        line.setStrokeWidth((waiting ? 3 : 1.5f) * dp);
        c.drawRoundRect(frame, 22 * dp, 22 * dp, line);
        float side = h - 20 * dp, mid = h / 2;
        if (picture != null && !waiting) {
            frame.set(10 * dp, 10 * dp, 10 * dp + side, h - 10 * dp);
            drawPicture(c, 14 * dp);
        } else {
            float x = 10 * dp + side / 2;
            StageView.flower(path, x, mid, side / 2, 7, 0.08f, waiting ? now / 400f : 0.3f);
            fill.setColor(waiting ? 0xFFFFFFFF : 0x38FFFFFF);
            c.drawPath(path, fill);
            text.setTextAlign(Paint.Align.CENTER);
            if (!waiting) write(c, card.number, x, mid + 5 * dp, side, 15, true);
        }
        float left = side + 20 * dp, room = w - left - 10 * dp;
        String below = card.detail.isEmpty() ? card.number : card.detail;
        text.setTextAlign(Paint.Align.LEFT);
        write(c, card.title, left, below.isEmpty() ? mid + 5 * dp : mid - 2 * dp, room, 15, true);
        write(c, below, left, mid + 16 * dp, room, 12, false);
    }

    /** Fills the frame, cutting off what sticks out. */
    private void drawPicture(Canvas c, float corner) {
        if (picture == null) {
            fill.setColor(0x66000000);
            c.drawRoundRect(frame, corner, corner, fill);
            icons.draw(c, section, frame.centerX(), frame.centerY(), frame.width() * 0.45f, 0x59FFFFFF, section.main, 1);
            return;
        }
        float k = Math.max(frame.width() / picture.getWidth(), frame.height() / picture.getHeight());
        matrix.setScale(k, k);
        matrix.postTranslate(frame.centerX() - k * picture.getWidth() / 2, frame.centerY() - k * picture.getHeight() / 2);
        BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(matrix);
        fill.setColor(0xFFFFFFFF); // its alpha counts for the shader too
        fill.setShader(shader);
        c.drawRoundRect(frame, corner, corner, fill);
        fill.setShader(null);
    }

    private void write(Canvas c, String s, float x, float y, float room, int sp, boolean strong) {
        if (s.isEmpty()) return;
        text.setTypeface(strong ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setTextSize(sp * dp);
        text.setColor(strong ? 0xFFFFFFFF : 0xD9FFFFFF);
        c.drawText(TextUtils.ellipsize(s, text, room, TextUtils.TruncateAt.END).toString(), x, y, text);
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called by the superclass
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) size.target = 0.92f;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) size.target = 1;
        postInvalidateOnAnimation();
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        return super.performClick();
    }
}
