package com.thor.noirpanel;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** The player's controls: a ring that is the progress bar, a flower to pause, and both sides to skip. */
@SuppressLint("ViewConstructor")
final class StageView extends View {
    interface Listener {
        void play();

        /** @param side -1 for the left one, 1 for the right one */
        void side(int side);

        /** The finger is on the ring; {@code released} when it lets go there. */
        void seek(long position, boolean released);

        /** @param seconds of animation so far; stands still while the video does */
        void frame(float seconds);
    }

    private static final int PETALS = 9, WAVES = 26;
    private static final int GLASS = 0x80000000, FAINT = 0x55FFFFFF, EDGE = 0x59FFFFFF, RIM = 0xCCFFFFFF;
    private static final long IDLE_FRAME_MS = 33;

    private static final class Spark { float x, y, vx, vy, life, size, spin; int petals; }

    private final Listener listener;
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();

    private final Spring alive = new Spring(1, 120, 0.65f); // 1 playing, 0 paused
    private final Spring press = new Spring(0, 500, 0.6f);
    private final Spring grab = new Spring(0, 300, 0.5f);
    private final Spring enter = new Spring(0, 70, 0.45f);
    private final Spring[] sides = {new Spring(0, 260, 0.75f), new Spring(0, 260, 0.75f)};
    private final float[] ripples = {1, 1}; // 0 just touched, 1 gone

    private int accent = Art.RED, accentFrom = Art.RED, accentTo = Art.RED;
    private float accentAt = 1;
    private String leftLabel = "−10", rightLabel = "+10";
    private long position, duration; // duration 0: unknown or live
    private boolean playing = true;
    private Dial.Zone touched = Dial.Zone.NONE;
    private float chosen; // where the finger is on the ring
    private int notch;
    private float seconds;
    private long lastFrame;

    StageView(Context c, Listener listener) {
        super(c);
        this.listener = listener;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        setContentDescription("Pausa o reproducción");
    }

    /** Plays the entrance again; for when a video has just started. */
    void enter() {
        enter.value = 0;
        enter.target = 1;
        wake();
    }

    void setSides(String left, String right) {
        leftLabel = left;
        rightLabel = right;
        wake();
    }

    void setAccent(int color) {
        if (color == accentTo) return;
        accentFrom = accent;
        accentTo = color;
        accentAt = 0;
        wake();
    }

    /** @param duration 0 when there is nothing to move through */
    void setTime(long position, long duration, boolean playing) {
        if (this.position / 1000 == position / 1000 && this.duration == duration && this.playing == playing) return;
        this.position = position;
        this.duration = duration;
        if (this.playing != playing) {
            this.playing = playing;
            alive.target = playing ? 1 : 0;
            burst();
        }
        wake();
    }

    boolean dragging() { return touched == Dial.Zone.RING; }

    private void wake() {
        if (!moves()) {
            for (Spring s : new Spring[]{alive, press, grab, enter, sides[0], sides[1]}) s.settle();
        }
        postInvalidateOnAnimation();
    }

    private static boolean moves() { return ValueAnimator.areAnimatorsEnabled(); }

    // ---- Shape of things

    private float cx() { return getWidth() / 2f; }
    private float cy() { return getHeight() / 2f; }
    private float ring() { return Math.min(getHeight() / 2f - 20 * dp, getWidth() * 0.29f); }
    private float flower() { return ring() * 0.60f; }

    /** A circle with waves on its edge. */
    static void flower(Path p, float x, float y, float r, int petals, float depth, float turn) {
        p.rewind();
        int steps = petals * 16;
        for (int i = 0; i < steps; i++) {
            double t = 2 * Math.PI * i / steps;
            double q = r * (1 + depth * Math.cos(petals * t));
            float px = x + (float) (q * Math.sin(t + turn)), py = y - (float) (q * Math.cos(t + turn));
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.close();
    }

    // ---- Drawing

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 || now - lastFrame > 200 ? 0.016f : (now - lastFrame) / 1000f;
        lastFrame = now;
        boolean busy = step(dt);
        seconds += dt * Math.max(0, Math.min(1, alive.value));
        listener.frame(seconds);

        drawSide(c, 0, leftLabel);
        drawSide(c, 1, rightLabel);
        drawRing(c);
        drawFlower(c);
        drawSparks(c);

        if (busy) postInvalidateOnAnimation();
        else if (playing && moves()) postInvalidateDelayed(IDLE_FRAME_MS);
        else lastFrame = 0;
    }

    private boolean step(float dt) {
        boolean busy = touched != Dial.Zone.NONE;
        for (Spring s : new Spring[]{alive, press, grab, enter, sides[0], sides[1]}) busy |= s.step(dt);
        for (int i = 0; i < 2; i++) {
            if (ripples[i] < 1) {
                ripples[i] = Math.min(1, ripples[i] + dt / 0.7f);
                busy = true;
            }
        }
        if (accentAt < 1) {
            accentAt = Math.min(1, accentAt + dt / 0.8f);
            accent = (int) new ArgbEvaluator().evaluate(accentAt, accentFrom, accentTo);
            busy = true;
        }
        for (Iterator<Spark> it = sparks.iterator(); it.hasNext(); ) {
            Spark s = it.next();
            s.life -= dt / 0.8f;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vx *= 1 - 2 * dt;
            s.vy += 260 * dp * dt;
            if (s.life <= 0) it.remove();
            busy = true;
        }
        return busy;
    }

    private void drawRing(Canvas c) {
        float r = ring() * (0.8f + 0.2f * enter.value), x = cx(), y = cy();
        box.set(x - r, y - r, x + r, y + r);
        line.setStrokeWidth(26 * dp);
        line.setColor(0x99000000);
        c.drawCircle(x, y, r, line);

        boolean known = duration > 0;
        float end = !known ? 1 : dragging() ? chosen : Math.min(1, (float) position / duration);
        float shown = end * Math.max(0, Math.min(1, enter.value));
        if (known) {
            line.setStrokeWidth(5 * dp);
            line.setColor(FAINT);
            c.drawCircle(x, y, r, line);
        }
        float height = 6 * dp * alive.value * (1 + 0.6f * grab.value);
        line.setStrokeWidth(7 * dp);
        line.setColor(accent);
        path.rewind();
        int steps = Math.max(2, (int) (360 * shown));
        for (int i = 0; i <= steps; i++) {
            float f = shown * i / steps;
            // Flat where it meets the start and the finger, so that the ends stay put.
            float ends = known ? Math.min(1, Math.min(f, shown - f) * 40) : 1;
            double t = 2 * Math.PI * f;
            double q = r + height * ends * Math.sin(WAVES * t - seconds * 5);
            float px = x + (float) (q * Math.sin(t)), py = y - (float) (q * Math.cos(t));
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        if (!known) path.close();
        c.drawPath(path, line);

        if (known) {
            c.save();
            c.rotate(360 * shown, x, y);
            float w = (4 + 3 * grab.value) * dp, h = (15 + 7 * grab.value) * dp;
            box.set(x - w, y - r - h, x + w, y - r + h);
            fill.setColor(0xFFFFFFFF);
            c.drawRoundRect(box, w, w, fill);
            c.restore();
        }
    }

    private void drawFlower(Canvas c) {
        float x = cx(), y = cy(), breath = 0.015f * (float) Math.sin(seconds * 2.2) * alive.value;
        float r = flower() * Math.max(0, enter.value) * (1 - 0.12f * press.value + breath);
        float depth = 0.085f * alive.value + 0.06f * press.value;
        flower(path, x, y, r, PETALS, depth, seconds * 0.35f);
        fill.setColor(accent);
        c.drawPath(path, fill);
        edge(c, RIM, 2);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setColor(0xFFFFFFFF);
        if (dragging()) {
            long to = (long) (chosen * duration), moved = to - position;
            fit(c, Timeline.clock(to), x, y + 6 * dp, 30, r * 1.7f);
            fit(c, (moved < 0 ? "−" : "+") + Timeline.clock(Math.abs(moved)), x, y + 28 * dp, 15, r * 1.5f);
            return;
        }
        boolean time = duration > 0;
        drawIcon(c, x, time ? y - r * 0.12f : y, r * (time ? 0.40f : 0.48f));
        if (time) fit(c, Timeline.clock(position), x, y + r * 0.60f, 17, r * 1.4f);
    }

    /** Sets the shape apart from a picture of its own colour. */
    private void edge(Canvas c, int color, float width) {
        line.setStrokeWidth(width * dp);
        line.setColor(color);
        c.drawPath(path, line);
    }

    /** Two bars that turn into a triangle. */
    private void drawIcon(Canvas c, float x, float y, float s) {
        float m = 1 - Math.max(0, Math.min(1, alive.value)); // 1: triangle
        float left = x - s * (0.75f - 0.1f * m), right = x + s * (0.75f + 0.15f * m);
        float gap = s * 0.2f * (1 - m), mid = (left + right) / 2, half = s / 2 * m;
        fill.setColor(0xFFFFFFFF);
        path.rewind();
        path.moveTo(left, y - s);
        path.lineTo(mid - gap, y - s + half);
        path.lineTo(mid - gap, y + s - half);
        path.lineTo(left, y + s);
        path.close();
        path.moveTo(mid + gap - 0.5f * m, y - s + half);
        path.lineTo(right, y - s + 2 * half);
        path.lineTo(right, y + s - 2 * half);
        path.lineTo(mid + gap - 0.5f * m, y + s - half);
        path.close();
        c.drawPath(path, fill);
    }

    private void drawSide(Canvas c, int i, String label) {
        int way = i == 0 ? -1 : 1;
        float room = cx() - ring() - 16 * dp;
        float x = cx() + way * (cx() - room / 2 + (1 - enter.value) * room + sides[i].value * 10 * dp);
        float y = cy(), r = Math.min(room * 0.40f, 52 * dp);
        if (ripples[i] < 1) {
            line.setStrokeWidth(3 * dp);
            for (int k = 0; k < 3; k++) {
                float at = ripples[i] * 1.4f - k * 0.2f;
                if (at <= 0 || at >= 1) continue;
                line.setColor(alpha(0xFFFFFF, (int) (170 * (1 - at))));
                c.drawCircle(x, y, r * (1 + at * 0.7f), line);
            }
        }
        // A pebble that leans the way it skips.
        flower(path, x, y, r * (1 + 0.1f * sides[i].value), 3, 0.09f, way * (float) Math.PI / 2 + sides[i].value * 0.5f);
        fill.setColor(GLASS);
        c.drawPath(path, fill);
        edge(c, EDGE, 1.5f);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setColor(0xFFFFFFFF);
        fit(c, label, x, y + 7 * dp, 22, r * 1.6f);
        if (i == 1 && duration > 0 && !dragging()) {
            // Black halo: this one sits straight on the picture.
            text.setShadowLayer(6 * dp, 0, 0, 0xFF000000);
            fit(c, "−" + Timeline.clock(duration - position), x, y + r + 30 * dp, 15, room);
            text.clearShadowLayer();
        }
    }

    private void drawSparks(Canvas c) {
        for (Spark s : sparks) {
            flower(path, s.x, s.y, s.size * s.life, s.petals, 0.2f, s.spin * s.life * 6);
            fill.setColor(alpha(s.petals == 4 ? 0xFFFFFF : accent, (int) (255 * Math.min(1, s.life * 1.5f))));
            c.drawPath(path, fill);
        }
    }

    private static int alpha(int color, int a) { return color & 0xFFFFFF | a << 24; }

    private void fit(Canvas c, String s, float x, float y, float sp, float width) {
        text.setTextSize(sp * dp);
        float w = text.measureText(s);
        if (w > width && width > 0) text.setTextSize(sp * dp * width / w);
        c.drawText(s, x, y, text);
    }

    /** Petals fly off the flower. */
    private void burst() {
        if (!moves() || getWidth() == 0) return;
        sparks.clear();
        for (int i = 0; i < 16; i++) {
            Spark s = new Spark();
            double a = 2 * Math.PI * (i + random.nextFloat()) / 16;
            float v = (150 + 170 * random.nextFloat()) * dp;
            s.x = cx() + flower() * (float) Math.sin(a);
            s.y = cy() - flower() * (float) Math.cos(a);
            s.vx = v * (float) Math.sin(a);
            s.vy = -v * (float) Math.cos(a);
            s.size = (4 + 6 * random.nextFloat()) * dp;
            s.spin = random.nextFloat() * 2 - 1;
            s.petals = i % 3 == 0 ? 4 : 5;
            s.life = 0.7f + 0.3f * random.nextFloat();
            sparks.add(s);
        }
    }

    // ---- Touch

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        float dx = e.getX() - cx(), dy = e.getY() - cy();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touched = Dial.zone(dx, dy, flower() + 6 * dp, ring(), 28 * dp, duration > 0);
                if (touched == Dial.Zone.NONE) return false;
                if (touched == Dial.Zone.PLAY) press.target = 1;
                if (touched == Dial.Zone.RING) {
                    grab.target = 1;
                    chosen = Dial.fraction(dx, dy);
                    moved();
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (touched != Dial.Zone.RING) break;
                chosen = Dial.drag(chosen, Dial.fraction(dx, dy));
                moved();
                break;
            case MotionEvent.ACTION_UP:
                release(e, dx, dy);
                break;
            case MotionEvent.ACTION_CANCEL:
                boolean seeking = dragging();
                letGo();
                if (seeking) listener.seek(-1, true);
                break;
            default:
                break;
        }
        wake();
        return true;
    }

    private void moved() {
        int now = (int) (chosen * 40);
        if (now != notch) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        notch = now;
        listener.seek((long) (chosen * duration), false);
    }

    private void release(MotionEvent e, float dx, float dy) {
        Dial.Zone was = touched;
        long to = (long) (chosen * duration);
        letGo();
        if (was == Dial.Zone.RING) {
            position = to;
            listener.seek(to, true);
        } else if (was == Dial.Zone.PLAY) {
            if (Math.hypot(dx, dy) > ring()) return; // slid away: changed their mind
            press.kick(-6);
            performClick();
        } else if (was != Dial.Zone.NONE) {
            int i = was == Dial.Zone.LEFT ? 0 : 1;
            if ((dx < 0) != (i == 0)) return;
            sides[i].kick(22);
            ripples[i] = 0;
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            listener.side(i == 0 ? -1 : 1);
        }
    }

    private void letGo() {
        touched = Dial.Zone.NONE;
        press.target = 0;
        grab.target = 0;
    }

    @Override public boolean performClick() {
        super.performClick();
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        listener.play();
        return true;
    }
}
