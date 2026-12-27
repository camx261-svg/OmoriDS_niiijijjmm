package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** An option of the player: an icon on a shape of its own, with its name below. */
@SuppressLint("ViewConstructor")
final class ChipView extends View {
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Spring size, turn = new Spring(0, 180, 0.7f);
    private final Drawable icon;
    private final String name;
    private final int petals;
    private final float depth;
    private long last;
    private long startAt;

    /**
     * @param name  written below; empty for none
     * @param order place in its row, which gives it its shape; -1 for a plain circle
     * @param pops  whether it makes an entrance
     */
    ChipView(Context c, int iconId, String name, String description, int order, boolean pops) {
        super(c);
        icon = c.getDrawable(iconId);
        this.name = name;
        petals = order < 0 ? 1 : new int[]{4, 6, 5, 8, 3}[order % 5];
        depth = order < 0 ? 0 : new float[]{0.10f, 0.08f, 0.09f, 0.07f, 0.09f}[order % 5];
        boolean moves = ValueAnimator.areAnimatorsEnabled();
        size = new Spring(pops && moves ? 0 : 1, 220, 0.6f);
        size.target = 1;
        startAt = SystemClock.uptimeMillis() + Math.max(0, order) * 70L;
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
        text.setShadowLayer(5 * dp, 0, 0, 0xFF000000);
        setContentDescription(description);
        setClickable(true);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        boolean busy = now < startAt;
        if (!busy) {
            float dt = last == 0 || now - last > 200 ? 0.016f : (now - last) / 1000f;
            busy = size.step(dt) | turn.step(dt);
            last = busy ? now : 0;
        }
        float label = name.isEmpty() ? 0 : 20 * dp;
        float r = Math.min((getHeight() - label) / 2f - 3 * dp, Math.min(getWidth() / 2f - 2 * dp, 32 * dp));
        float x = getWidth() / 2f, y = (getHeight() - label) / 2f, s = Math.max(0, size.value);
        StageView.flower(path, x, y, r * s, petals, depth, turn.value);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x8C000000);
        c.drawPath(path, fill);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(1.5f * dp);
        fill.setColor(0x59FFFFFF);
        c.drawPath(path, fill);
        int half = Math.round(r * 0.48f * s);
        icon.setBounds((int) x - half, (int) y - half, (int) x + half, (int) y + half);
        icon.draw(c);
        if (label > 0) {
            text.setTextSize(13 * dp);
            float w = text.measureText(name);
            if (w > getWidth()) text.setTextSize(13 * dp * getWidth() / w);
            c.drawText(name, x, getHeight() - 5 * dp, text);
        }
        if (busy) postInvalidateOnAnimation();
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
        if (ValueAnimator.areAnimatorsEnabled()) turn.target += (float) (2 * Math.PI / petals);
        postInvalidateOnAnimation();
        return super.performClick();
    }
}
