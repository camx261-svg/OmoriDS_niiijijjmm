package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** One line of a list: a flower with its number or a tick, and what it says. */
@SuppressLint("ViewConstructor")
final class RowView extends View {
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Spring size;
    private final long startAt;
    private long last;
    private Menu.Item item;
    private int accent;
    private boolean waiting; // pressed, and NoirTV has not answered yet

    RowView(Context c, Menu.Item item, int accent, int order) {
        super(c);
        boolean moves = ValueAnimator.areAnimatorsEnabled();
        size = new Spring(moves ? 0 : 1, 240, 0.4f);
        size.target = 1;
        startAt = SystemClock.uptimeMillis() + Math.min(order, 8) * 45L;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        setClickable(true);
        set(item, accent);
    }

    Menu.Item item() { return item; }

    void set(Menu.Item item, int accent) {
        this.item = item;
        this.accent = accent;
        setContentDescription((item.number > 0 ? "Episodio " + item.number + ": " : "") + item.label);
        invalidate();
    }

    void setWaiting(boolean waiting) {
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
        float in = Math.max(0, size.value), w = getWidth(), h = getHeight(), mid = h / 2;
        c.save();
        c.translate((1 - in) * 60 * dp, 0);
        c.scale(0.94f + 0.06f * in, 0.94f + 0.06f * in, w / 2, mid);
        int alpha = (int) (255 * Math.min(1, in));
        boolean on = item.selected || waiting;

        fill.setColor(on ? accent : 0xFF000000);
        fill.setAlpha(on ? alpha : alpha * 6 / 10);
        c.drawRoundRect(dp, dp, w - dp, h - dp, 24 * dp, 24 * dp, fill);
        line.setStrokeWidth(1.5f * dp);
        line.setColor(0xFFFFFFFF);
        line.setAlpha(on ? alpha * 8 / 10 : alpha / 4);
        c.drawRoundRect(dp, dp, w - dp, h - dp, 24 * dp, 24 * dp, line);

        float r = Math.min(25 * dp, mid - 8 * dp), x = 14 * dp + r;
        StageView.flower(path, x, mid, r, 7, 0.08f, waiting ? now / 400f : 0.3f);
        fill.setColor(on ? 0xFFFFFFFF : accent);
        fill.setAlpha(alpha);
        c.drawPath(path, fill);
        int ink = on ? accent : 0xFFFFFFFF;
        if (item.number > 0) {
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize((item.number > 999 ? 14 : 18) * dp);
            text.setColor(ink);
            text.setAlpha(alpha);
            c.drawText(String.valueOf(item.number), x, mid + 6.5f * dp, text);
        } else if (item.selected) {
            line.setColor(ink);
            line.setAlpha(alpha);
            line.setStrokeWidth(3.5f * dp);
            path.rewind();
            path.moveTo(x - 8 * dp, mid);
            path.lineTo(x - 2 * dp, mid + 6 * dp);
            path.lineTo(x + 9 * dp, mid - 7 * dp);
            c.drawPath(path, line);
        }

        float left = x + r + 14 * dp, room = w - left - 16 * dp;
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(0xFFFFFFFF);
        text.setAlpha(alpha);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextSize(17 * dp);
        boolean two = !item.detail.isEmpty();
        c.drawText(TextUtils.ellipsize(item.label, text, room, TextUtils.TruncateAt.END).toString(),
                left, two ? mid - 3 * dp : mid + 6 * dp, text);
        if (two) {
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(14 * dp);
            text.setAlpha(alpha * 85 / 100);
            c.drawText(TextUtils.ellipsize(item.detail, text, room, TextUtils.TruncateAt.END).toString(),
                    left, mid + 17 * dp, text);
        }
        c.restore();
        if (busy || waiting && ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation();
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called by the superclass
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) size.target = 0.85f;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) size.target = 1;
        postInvalidateOnAnimation();
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        return super.performClick();
    }
}
