package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * The sections as a garden, which stands for NoirTV's home. The one chosen takes over the screen, and
 * touching its icon leads back home.
 */
@SuppressLint("ViewConstructor")
final class GardenView extends View {
    interface Listener {
        /** {@link Section#HOME} when the user leaves the chosen one. */
        void chosen(Section section);

        /** A game takes the whole screen, or gives it back. */
        default void playing(boolean on) { }
    }

    private static final Section[] ALL = Section.values();
    private static final long IDLE_FRAME_MS = 33, CALM_FRAME_MS = 80, NOTICE_MS = 3500;
    private static final float PETAL = 43, HOME = 60, BIG = 300, SMALL = 40, TRICK_S = 0.9f;
    private static final long HOLD_MS = 3000, TOUCH_MS = 700;

    private final Listener listener;
    private final Icons icons = new Icons();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random = new Random();
    private final Sparks sparks = new Sparks(getResources().getDisplayMetrics().density);

    private final Spring[] grown = new Spring[ALL.length], press = new Spring[ALL.length];
    private final float[] trick = new float[ALL.length]; // 1: at rest
    private final Shader[] skin = new Shader[ALL.length], glow = new Shader[ALL.length], sheet = new Shader[ALL.length];
    private final Spring take = new Spring(0, 90, 0.28f); // 1: the chosen section fills the screen
    private final Spring aside = new Spring(0, 110, 0.3f); // 1: its icon and name make room for its page
    private Map<String, Drawing> drawings; // read when first needed
    private Map<String, List<String>> told; // the stunts
    private Script script;
    private Act act; // the chosen section's character; null for the search, which has a page
    private Game game; // hidden behind the character, until it is held for long
    private final Spring play = new Spring(0, 60, 0.9f); // 1: the game has the screen
    private boolean held; // the character, by a finger that is still there
    private long heldAt, playedAt;
    private Section taken; // stays while the screen is given back
    private boolean open; // the chosen section has the screen, or is on its way

    private float u = 1; // one unit of the drawing, made for a view of 472 × 411
    private float seconds, nextTrick = 1.5f;
    private long lastFrame, enteredAt, noticeUntil;
    private boolean overPicture;
    private String notice = "", state = "";
    private int touched = -1;

    GardenView(Context c, Listener listener) {
        super(c);
        this.listener = listener;
        for (int i = 0; i < ALL.length; i++) {
            grown[i] = new Spring(0, 130, 0.62f);
            press[i] = new Spring(0, 420, 0.65f);
            trick[i] = 1;
        }
        line.setStyle(Paint.Style.STROKE);
        text.setColor(0xFFFFFFFF);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        setContentDescription("Secciones de NoirTV");
    }

    /** Everything sprouts from the middle again. */
    void enter() {
        for (Spring s : grown) {
            s.target = 0;
            s.settle();
            s.target = 1;
        }
        enteredAt = SystemClock.uptimeMillis();
        wake();
    }

    /** Back to the whole garden at once. */
    void reset() {
        open = false;
        taken = null;
        act = null;
        endGame();
        play.settle();
        game = null;
        take.target = 0;
        take.settle();
        aside.target = 0;
        aside.settle();
    }

    /** The size of the flower in the middle, in pixels; 0 when it is not in sight. */
    float homeRadius() { return open ? 0 : HOME * u; }

    boolean playing() { return game != null && play.target == 1; }

    private void startGame() {
        held = false;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        SharedPreferences saved = getContext().getSharedPreferences("juegos", Context.MODE_PRIVATE);
        game = act.game(new Game.Records() {
            @Override public int best(String name) { return saved.getInt(name, 0); }

            @Override public void best(String name, int score) { saved.edit().putInt(name, score).apply(); }
        });
        playedAt = SystemClock.uptimeMillis();
        play.target = 0;
        play.settle();
        play.target = 1;
        listener.playing(true);
    }

    private void endGame() {
        if (!playing()) return;
        play.target = 0;
        listener.playing(false);
    }

    Section taken() { return open ? taken : null; }

    /** Something plays behind: the picture shows through. */
    void setOverPicture(boolean over) {
        overPicture = over;
        wake();
    }

    /** What the chosen section says below its name. */
    void setState(String state) {
        this.state = state;
        if (act != null && open && state.startsWith("Listo")) act.ready();
        wake();
    }

    /** The chosen section has a page to show: its icon goes to the corner, where it still leads home. */
    void setAside(boolean on) {
        if (aside.target == (on ? 1 : 0)) return;
        aside.target = on ? 1 : 0;
        wake();
    }

    void release() {
        endGame();
        held = false;
        open = false;
        aside.target = 0;
        take.target = 0;
        wake();
    }

    void notice(String text) {
        notice = text;
        noticeUntil = SystemClock.uptimeMillis() + NOTICE_MS;
        wake();
    }

    private static boolean moves() { return ValueAnimator.areAnimatorsEnabled(); }

    private void wake() {
        if (!moves()) {
            for (int i = 0; i < ALL.length; i++) {
                grown[i].settle();
                press[i].settle();
            }
            take.settle();
            aside.settle();
        }
        postInvalidateOnAnimation();
    }

    // ---- Places

    private float cx() { return getWidth() / 2f; }

    private float cy() { return getHeight() / 2f - 9 * u; }

    private float x(int i, float spread) {
        return i == 0 ? cx() : cx() + (float) Math.sin((i - 1) * Math.PI / 4) * (getWidth() / 2f - 54 * u) * spread;
    }

    private float y(int i, float spread) {
        return i == 0 ? cy() : cy() - (float) Math.cos((i - 1) * Math.PI / 4) * (getHeight() / 2f - 61 * u) * spread;
    }

    /** The middle of the chosen section's icon. */
    private float bigX() {
        return act != null ? getWidth() - Act.ASIDE * unit() : mix(getWidth() - 0.40f * BIG * u, getWidth() - 36 * u);
    }

    private float bigY() { return act != null ? getHeight() - Act.ASIDE * unit() : mix(getHeight() - 0.36f * BIG * u, 35 * u); }

    /** One of the units of {@link Act}, in pixels. */
    private float unit() { return u * 472 / 620; }

    private float mix(float whole, float small) { return whole + (small - whole) * aside.value; }

    private float radius(int i) { return (i == 0 ? HOME : PETAL) * u; }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        u = Math.min(w / 472f, h / 411f);
        for (int i = 0; i < ALL.length; i++) {
            float r = radius(i);
            int main = ALL[i].main;
            skin[i] = new LinearGradient(-r, -r, r, r, ALL[i].light, main, Shader.TileMode.CLAMP);
            glow[i] = new RadialGradient(0, 0, r * 1.75f, main & 0xFFFFFF | 0x80000000, main & 0xFFFFFF, Shader.TileMode.CLAMP);
            sheet[i] = new LinearGradient(0, 0, w, h, shade(main, 0.68f), main, Shader.TileMode.CLAMP);
        }
    }

    private static int shade(int color, float k) {
        return 0xFF000000 | (int) ((color >> 16 & 255) * k) << 16 | (int) ((color >> 8 & 255) * k) << 8 | (int) ((color & 255) * k);
    }

    // ---- Drawing

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 || now - lastFrame > 200 ? 0.016f : (now - lastFrame) / 1000f;
        lastFrame = now;
        boolean busy = step(now, dt);

        if (overPicture) c.drawColor(0xB0000000);
        float t = Math.max(0, take.value);
        if (game != null && play.value > 0.99f) {
            drawGame(c, now, 1);
            return;
        }
        if (t < 0.98f) {
            drawWave(c, t);
            for (int i = 0; i < ALL.length; i++) if (ALL[i] != taken) drawPetal(c, i, t);
        }
        if (taken != null) drawTaken(c, taken.ordinal(), t);
        sparks.draw(c, taken == null ? 0xFFFFFF : taken.light);
        if (now < noticeUntil) drawNotice(c);
        if (game != null) drawGame(c, now, play.value);

        if (busy || act != null && act.lively()) postInvalidateOnAnimation();
        else if (moves() || act != null) postInvalidateDelayed(act != null && act.calm() ? CALM_FRAME_MS : IDLE_FRAME_MS);
        else if (now < noticeUntil) postInvalidateDelayed(noticeUntil - now);
    }

    private boolean step(long now, float dt) {
        if (held && now - heldAt >= HOLD_MS) startGame();
        if (game != null) {
            play.step(dt);
            if (!moves()) play.settle();
            game.advance(dt);
            if (play.target == 0 && play.value < 0.01f) game = null;
        }
        boolean busy = held | game != null | sparks.step(dt) | take.step(dt) | aside.step(dt);
        for (int i = 0; i < ALL.length; i++) {
            busy |= press[i].step(dt);
            if (now >= enteredAt + i * 45L) busy |= grown[i].step(dt);
            else busy = true;
            if (trick[i] < 1) {
                trick[i] = Math.min(1, trick[i] + dt / TRICK_S);
                busy = true;
            }
        }
        if (!open && take.value < 0.02f && take.target == 0) {
            taken = null;
            act = null;
        }
        if (act != null && !playing()) act.step(dt, Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        if (moves()) {
            seconds += dt;
            if (seconds > nextTrick) {
                trick[open ? taken.ordinal() : random.nextInt(ALL.length)] = 0;
                nextTrick = seconds + (open ? 3.5f : 1.3f + 1.2f * random.nextFloat());
            }
        }
        return busy;
    }

    /** @param in how much of the screen it has, from 0 to 1: it opens from the character */
    private void drawGame(Canvas c, long now, float in) {
        float k = unit();
        c.save();
        if (in < 1) {
            path.rewind();
            path.addCircle(bigX(), bigY(), 1.25f * (float) Math.hypot(getWidth(), getHeight()) * Math.max(0, in), Path.Direction.CW);
            c.clipPath(path);
        }
        c.scale(k, k);
        game.draw(c);
        // The way out.
        float x = getWidth() / k - 44, y = 44;
        fill.setColor(0xB8000000);
        c.drawCircle(x, y, 30, fill);
        path.rewind();
        path.moveTo(x - 17, y - 1);
        path.lineTo(x, y - 16);
        path.lineTo(x + 17, y - 1);
        path.lineTo(x + 11, y - 1);
        path.lineTo(x + 11, y + 14);
        path.lineTo(x - 11, y + 14);
        path.lineTo(x - 11, y - 1);
        path.close();
        fill.setColor(0xFFFFFFFF);
        c.drawPath(path, fill);
        c.restore();
        if (now < noticeUntil) drawNotice(c);
        // Left alone, it does not need as many frames.
        if (now - playedAt < 60_000) postInvalidateOnAnimation();
        else postInvalidateDelayed(IDLE_FRAME_MS);
    }

    private void drawWave(Canvas c, float t) {
        float r = 78 * u * Math.max(0, grown[0].value) * (1 + t);
        path.rewind();
        for (int i = 0; i < 360; i++) {
            double a = Math.PI * i / 180, q = r + 3 * u * Math.sin(26 * a - seconds * 2);
            float px = cx() + (float) (q * Math.sin(a)), py = cy() - (float) (q * Math.cos(a));
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        line.setStrokeWidth(3 * u);
        line.setColor(0x38FFFFFF);
        c.drawPath(path, line);
    }

    private float turn(int i) { return i * 0.4f + (i == 0 ? 0.35f : i % 2 == 0 ? 0.22f : -0.22f) * seconds; }

    /** Each floats at its own pace. */
    private float sway(int i) { return i == 0 ? 0 : 3 * u * (float) Math.sin(seconds * (1.1 + i * 0.13) + i * 2); }

    private void drawPetal(Canvas c, int i, float t) {
        float in = Math.max(0, grown[i].value), spread = grown[i].value * (1 + 0.8f * t);
        float x = x(i, spread), y = y(i, spread) + sway(i);
        float r = radius(i) * in * (1 - 0.14f * press[i].value) * Math.max(0, 1 - t);
        if (r <= 0) return;
        c.save();
        c.translate(x, y);
        fill.setColor(0xFFFFFFFF); // its alpha counts for the shaders too
        // Home is where the user already is: part of the background, not one more button.
        boolean home = i == 0;
        if (!home) {
            fill.setShader(glow[i]);
            c.drawCircle(0, 0, radius(i) * 1.75f, fill);
        }
        StageView.flower(path, 0, 0, r, ALL[i].petals, ALL[i].depth * (1 + 0.8f * press[i].value), turn(i));
        if (!home) {
            fill.setShader(skin[i]);
            c.drawPath(path, fill);
            fill.setShader(null);
        }
        line.setStrokeWidth(1.7f * u);
        line.setColor(home ? 0x40FFFFFF : 0xCCFFFFFF);
        c.drawPath(path, line);
        icons.draw(c, ALL[i], 0, home ? -r * 0.15f : 0, r * (home ? 0.95f : 1.02f),
                home ? 0xFF8A8A94 : 0xFFFFFFFF, home ? 0xFF000000 : ALL[i].main, trick[i]);
        text.setAlpha((int) ((home ? 150 : 255) * Math.min(1, in) * Math.max(0, 1 - 2 * t)));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(14 * u);
        text.setShadowLayer(4 * u, 0, 0, 0xFF000000);
        if (i == 0) text.clearShadowLayer();
        c.drawText(ALL[i].label, 0, i == 0 ? r * 0.62f : radius(i) + 16 * u, text);
        text.clearShadowLayer();
        text.setAlpha(255);
        c.restore();
    }

    /** From a petal in its place to the whole screen, with the icon peeking out of the corner. */
    private void drawTaken(Canvas c, int i, float t) {
        Section s = ALL[i];
        float w = getWidth(), h = getHeight(), k = Math.min(1, t);
        float x = x(i, 1), y = y(i, 1) + sway(i) * (1 - k);
        float r = radius(i) * (1 - 0.14f * press[i].value) + 1.35f * (float) Math.hypot(w, h) * t;
        StageView.flower(path, x, y, r, s.petals, s.depth, turn(i));
        c.save();
        c.translate(x, y);
        path.offset(-x, -y);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(skin[i]);
        c.drawPath(path, fill);
        path.offset(x, y);
        c.restore();
        fill.setShader(sheet[i]);
        fill.setAlpha((int) (255 * k));
        c.drawPath(path, fill);
        fill.setShader(null);
        fill.setAlpha(255);
        line.setStrokeWidth(1.7f * u);
        line.setColor(0xCCFFFFFF);
        c.drawPath(path, line);

        if (act != null) {
            drawAct(c, i, t, x, y);
            return;
        }
        float big = mix(BIG, SMALL) * u, ix = x + (bigX() - x) * t, iy = y + (bigY() - y) * t;
        iy += 4 * u * k * (1 - aside.value) * (float) Math.sin(seconds * 1.4);
        // A flower of light turns behind the icon.
        StageView.flower(path, ix, iy, mix(190, 28) * u * t, s.petals, s.depth, seconds * 0.12f);
        fill.setColor(0x1FFFFFFF);
        c.drawPath(path, fill);
        float small = radius(i) * (i == 0 ? 0.95f : 1.02f);
        c.save();
        c.rotate(-10 * t, ix, iy);
        icons.draw(c, s, ix, iy, small + (big - small) * t, 0xFFFFFFFF, s.main, trick[i]);
        c.restore();

        int alpha = (int) (255 * Math.max(0, Math.min(1, 2 * t - 1)));
        if (alpha == 0) return;
        text.setTextAlign(Paint.Align.LEFT);
        text.setAlpha(alpha);
        text.setTextSize(mix(54, 26) * u);
        c.drawText(s.label, mix(26, 68) * u - 40 * u * (1 - k), mix(122, 43) * u, text);
        // The rest is only for the empty page.
        alpha = (int) (alpha * Math.max(0, Math.min(1, 1 - 2 * aside.value)));
        text.setAlpha(alpha);
        text.setTextSize(16 * u);
        c.drawText(state, 29 * u, 150 * u, text);
        text.setTextSize(13 * u);
        text.setAlpha(alpha * 4 / 5);
        c.drawText("Toca el icono para volver a Inicio", 26 * u, h - 20 * u, text);
        text.setAlpha(255);
    }

    /** The petal's icon grows into the character. */
    private void drawAct(Canvas c, int i, float t, float x, float y) {
        float k = unit(), small = radius(i) * 1.02f;
        float ix = x + (bigX() - x) * t, iy = y + (bigY() - y) * t, size = small + (Act.SIZE * k - small) * t;
        if (held) { // something is about to happen
            float v = Math.min(1, (SystemClock.uptimeMillis() - heldAt) / (float) HOLD_MS);
            ix += 11 * v * v * u * (float) Math.sin(seconds * 71);
            iy += 8 * v * v * u * (float) Math.sin(seconds * 57);
            size *= 1 + 0.16f * v * v;
        }
        c.save();
        if (t < 0.98f) c.clipPath(path);
        c.scale(k, k);
        act.draw(c, ix / k, iy / k, size / k, t,
                (on, px, py, ps) -> icons.draw(on, ALL[i], px, py, ps, 0xFFFFFFFF, ALL[i].main, trick[i]));
        c.restore();
        text.setTextAlign(Paint.Align.LEFT);
        text.setAlpha((int) (255 * Math.max(0, Math.min(1, 2 * t - 1))));
        text.setTextSize(26 * u);
        c.drawText(ALL[i].label, 68 * u - 40 * u * (1 - Math.min(1, t)), 41 * u, text);
        text.setAlpha(255);
    }

    private List<String> asset(String name) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getContext().getAssets().open(name), StandardCharsets.UTF_8))) {
            return r.lines().collect(Collectors.toList());
        } catch (IOException e) {
            throw new IllegalStateException(e); // it is part of the app
        }
    }

    private void cast(Section section) {
        if (script == null) {
            drawings = Drawing.read(asset("dibujos.txt"));
            told = Show.read(asset("animaciones.txt"));
            script = new Script(asset("frases.txt"), random);
        }
        act = script.speaks(section) ? new Act(section, drawings, told, script, getWidth(), getHeight(), unit()) : null;
    }

    private void drawNotice(Canvas c) {
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(15 * u);
        float half = Math.min(getWidth() / 2f - 8 * u, text.measureText(notice) / 2 + 18 * u), y = aside.target == 1 ? 35 * u : getHeight() - 30 * u;
        fill.setColor(0xF01C1C22);
        c.drawRoundRect(cx() - half, y - 21 * u, cx() + half, y + 21 * u, 21 * u, 21 * u, fill);
        c.drawText(notice, cx(), y + 5 * u, text);
    }

    // ---- Touch

    private int find(float px, float py) {
        int best = -1;
        float least = 1.35f;
        for (int i = 0; i < ALL.length; i++) {
            float d = (float) Math.hypot(px - x(i, 1), py - y(i, 1)) / radius(i);
            if (d < least) {
                least = d;
                best = i;
            }
        }
        return best;
    }

    @SuppressLint("ClickableViewAccessibility") // there is one action for each place, not one for the view
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (playing()) {
            play(e, action);
            wake();
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            touched = open ? -1 : find(e.getX(), e.getY());
            held = open && act != null && game == null && onIcon(e);
            heldAt = SystemClock.uptimeMillis();
            pressed = open;
            if (touched >= 0) press[touched].target = 1;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (held && !onIcon(e)) held = false;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            int was = touched;
            // Holding the character and thinking better of it is not going home.
            boolean brief = SystemClock.uptimeMillis() - heldAt < TOUCH_MS;
            held = false;
            touched = -1;
            if (was >= 0) press[was].target = 0;
            if (action == MotionEvent.ACTION_UP) {
                if (open) {
                    if (!pressed) return true; // it began before the section opened, or in a game
                    trick[taken.ordinal()] = 0;
                    boolean home = onIcon(e);
                    if (act != null && !home) act.poke();
                    if (home && (act == null || brief)) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        release();
                        listener.chosen(Section.HOME);
                    }
                } else if (was >= 0 && was == find(e.getX(), e.getY())) choose(was);
            }
        }
        wake();
        return true;
    }

    private boolean onIcon(MotionEvent e) { return Math.hypot(e.getX() - bigX(), e.getY() - bigY()) < mix(BIG * 0.55f, 40) * u; }

    private boolean pressed; // the finger went down on the open section

    private void play(MotionEvent e, int action) {
        float k = unit(), x = e.getX() / k, y = e.getY() / k;
        boolean first = action == MotionEvent.ACTION_DOWN, last = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        playedAt = SystemClock.uptimeMillis();
        pressed = false;
        if (first && Math.hypot(x - getWidth() / k + 44, y - 44) < 46) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            endGame();
            return;
        }
        if (first) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        game.touch(first, last, x, y);
    }

    private void choose(int i) {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        trick[i] = 0;
        if (i == 0) { // for when NoirTV has wandered off by itself
            listener.chosen(Section.HOME);
            return;
        }
        taken = ALL[i];
        cast(taken);
        open = true;
        aside.target = 0;
        aside.settle();
        state = "";
        noticeUntil = 0;
        take.target = 0;
        take.settle();
        take.target = 1;
        nextTrick = seconds + 4;
        if (moves()) sparks.burst(x(i, 1), y(i, 1), radius(i));
        listener.chosen(taken);
    }
}
