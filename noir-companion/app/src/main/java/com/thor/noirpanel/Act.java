package com.thor.noirpanel;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.List;
import java.util.Map;

/**
 * A section's character on its background, saying things now and then. Measured in units of its own: the screen is
 * about 620 × 540 of them.
 */
final class Act {
    /** The character's middle, from the lower right corner, and its size. */
    static final float ASIDE = 142, SIZE = 405;
    private static final float QUIET_S = 14, QUIET_MORE_S = 6, BORED_S = 180, CALM_S = 60, OUT_S = 0.45f;

    private final Section section;
    private final Map<String, Drawing> drawings;
    private final Map<String, List<String>> told;
    private final Script script;
    private final Motifs motifs;
    private final Cast cast;
    private final Speech speech;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float w, h;

    private final Stunts.Stage stage = new Stunts.Stage();
    private Bitmap small; // where the view is drawn to see it badly
    private String filter; // the one the paint has
    private final Paint filtered = new Paint();
    private Stunts stunt; // null for most lines
    private float stuntAge, stuntOut; // the second goes up to 1 as it leaves
    private float seconds, untouched, quiet = 0.5f; // how long until the next line
    private boolean ready, bored;
    private Cast.Mood mood = Cast.Mood.PLAIN;

    /** @param scale of a unit, in pixels */
    Act(Section section, Map<String, Drawing> drawings, Map<String, List<String>> told, Script script, float width, float height, float scale) {
        this.section = section;
        this.drawings = drawings;
        this.told = told;
        this.script = script;
        w = width / scale;
        h = height / scale;
        String name = name(section);
        motifs = new Motifs(drawings, name, section, scale);
        cast = new Cast(drawings, name, section);
        speech = new Speech(section);
        speech.say(new Script.Line('d', "", "Abriendo…"));
        mood = Cast.mood(section, "", 0);
    }

    private static String name(Section s) {
        switch (s) {
            case ANIME: return "anime";
            case MOVIES: return "pelis";
            case SERIES: return "series";
            case SPORTS: return "deportes";
            case KIDS: return "infantil";
            case LIBRARY: return "biblio";
            default: return "vivo";
        }
    }

    /** NoirTV shows the section: there is time to talk. */
    void ready() {
        if (ready) return;
        ready = true;
        speech.hush();
        quiet = 0.5f;
    }

    /** Anywhere but on the character: it says something else. */
    void poke() {
        touched();
        if (ready && !speech.talking() && (stunt == null || stuntAge > Stunts.ENOUGH_S)) {
            speech.hush();
            if (stunt != null) stuntOut = Math.max(stuntOut, 0.01f);
            quiet = 0;
        }
    }

    void touched() {
        untouched = 0;
        bored = false;
    }

    /** Nothing much happens: it can be drawn less often. */
    boolean calm() { return untouched > CALM_S && !lively(); }

    /** Something moves fast. */
    boolean lively() { return speech.talking() || stunt != null; }

    /** The one that hides behind this character. */
    Game game(Game.Records records) { return Game.of(section, drawings, new Cast(drawings, name(section), section), records, w, h); }

    void say(Script.Line line) {
        ready = true;
        speech.say(line);
        stunt = line.stunt.isEmpty() || !ValueAnimator.areAnimatorsEnabled() ? null : Stunts.of(line, told, drawings);
        if (stunt != null) {
            stunt.cast = cast;
            stunt.w = w;
            stunt.h = h;
        }
        stuntAge = stuntOut = 0;
    }

    /** @param hour of the day, from 0 to 23 */
    void step(float dt, int hour) {
        boolean moves = ValueAnimator.areAnimatorsEnabled();
        if (moves && !(stunt != null && stage.still)) seconds += dt * (calm() ? 0.5f : 1);
        untouched += dt;
        speech.step(dt);
        if (!moves) speech.settle(dt);
        boolean talks = speech.talking();
        cast.heat += ((section == Section.SPORTS && ready && talks ? 1 : 0) - cast.heat) * Math.min(1, dt * (talks ? 0.9f : 0.6f));
        mood = speech.silent() || !ready ? Cast.mood(section, "", 0) : Cast.mood(section, speech.line().text, speech.at());
        if (stunt != null) {
            // It goes with the words, and from then on with the clock.
            stuntAge = speech.silent() || speech.said() >= 1 ? stuntAge + dt
                    : Math.max(stuntAge, talks ? 0.3f + speech.said() * (Stunts.SAID_S - 0.3f) : stuntAge + dt);
            if (stuntOut > 0) stuntOut += dt / OUT_S;
            if (stuntOut >= 1) stunt = null;
        }
        if (!ready || talks) return;
        if (!speech.silent()) {
            boolean enough = speech.after() > speech.stays() && (stunt == null || stuntAge > Stunts.ENOUGH_S + 0.8f);
            if (enough) {
                speech.hush();
                if (stunt != null && stuntOut == 0) stuntOut = 0.01f;
            }
            return;
        }
        if (stunt != null) return;
        quiet -= dt;
        if (quiet > 0) return;
        boolean now = untouched > BORED_S && !bored;
        bored |= now;
        say(script.next(section, Script.isNight(hour), now));
        quiet = QUIET_S + QUIET_MORE_S * (float) Math.random();
    }

    /**
     * @param x    where the character is by now, in units, and how big
     * @param here how much of the screen is taken, from 0 to 1
     */
    void draw(Canvas c, float x, float y, float size, float here, Icon icon) {
        stage.rest(w, h);
        if (stunt != null) {
            stunt.stage(stage, stuntAge);
            stage.soften(1 - Math.max(0, Math.min(1, stuntOut)));
        }
        String f = stage.filter;
        if ("pixel".equals(f) || "blur".equals(f)) {
            boolean pixels = f.equals("pixel");
            int sw = Math.round(w / 9), sh = Math.round(h / 9);
            if (small == null) small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            small.eraseColor(0);
            Canvas to = new Canvas(small);
            to.scale(sw / w, sh / h);
            view(to, x, y, size, here, icon, true);
            filtered.setColorFilter(null);
            filter = null;
            filtered.setFilterBitmap(!pixels);
            c.save();
            c.scale(w / sw, h / sh);
            c.drawBitmap(small, 0, 0, filtered);
            c.restore();
            bubble(c, Math.max(0, Math.min(1, 2 * here - 1)));
            return;
        }
        int saved = c.save();
        if (f != null) {
            if (!f.equals(filter)) filtered.setColorFilter(new ColorMatrixColorFilter(matrix(filter = f)));
            c.saveLayer(0, 0, w, h, filtered);
            c.drawColor(0xFF000000 | section.main >> 1 & 0x7F7F7F);
        }
        view(c, x, y, size, here, icon, false);
        c.restoreToCount(saved);
    }

    private static ColorMatrix matrix(String filter) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(0);
        ColorMatrix color = new ColorMatrix();
        if (filter.equals("sepia")) color.setScale(1.05f, 0.88f, 0.66f, 1);
        else if (filter.equals("green")) color.setScale(0.35f, 1.1f, 0.4f, 1);
        else color.setScale(0.95f, 0.95f, 0.95f, 1);
        m.postConcat(color);
        return m;
    }

    private void bubble(Canvas c, float alpha) {
        c.save();
        c.translate(stage.bubbleX, stage.bubbleY);
        c.rotate(stage.bubbleTurn, speech.x(), speech.y());
        c.scale(stage.bubbleSize, stage.bubbleSize, speech.x(), speech.y());
        speech.draw(c, seconds, alpha);
        c.restore();
    }

    /** @param apart without the bubble */
    private void view(Canvas c, float x, float y, float size, float here, Icon icon, boolean apart) {
        c.translate(stage.x + stage.atX, stage.y + stage.atY);
        c.rotate(stage.turn);
        c.scale(stage.size, stage.size);
        c.translate(-stage.atX, -stage.atY);
        float all = Math.max(0, Math.min(1, here)), late = Math.max(0, Math.min(1, 2 * here - 1));
        float eyes = Math.max(0, Math.min(1, 3 * here - 1));
        motifs.draw(c, w, h, seconds, all);
        StageView.flower(path, x, y, 262 * Math.max(0, here), section.petals, section.depth * 0.8f, seconds * 0.15f);
        fill.setColor(section.light);
        fill.setAlpha(150);
        c.drawPath(path, fill);
        cast.move(seconds, ready && speech.talking(), mood);

        Stunts s = stunt;
        float t = stuntAge, in = 1 - Math.max(0, Math.min(1, stuntOut));
        int layer = (int) (255 * in * late);
        if (s != null) {
            s.move(cast.pose, t);
            // Back to its place as the stunt leaves.
            cast.pose.moveX *= in;
            cast.pose.moveY *= in;
            cast.pose.moveTurn *= in;
            cast.pose.size = 1 + (cast.pose.size - 1) * in;
            cast.pose.wide = 1 + (cast.pose.wide - 1) * in;
            cast.pose.tall = 1 + (cast.pose.tall - 1) * in;
            cast.pose.tinted *= in;
            if (in < 0.5f) {
                cast.pose.look = null;
                cast.pose.bare = false;
            }
            int saved = open(c, layer);
            s.back(c, t);
            c.restoreToCount(saved);
        }
        if (eyes == 0) icon.draw(c, x, y, size);
        else cast.draw(c, x, y, size, seconds, mood, eyes, s == null ? null : at -> {
            // The grid is small: the layer has to reach far above it.
            int saved = layer == 255 ? at.save() : at.saveLayerAlpha(-80, -110, 130, 70, layer);
            s.hat(at, t);
            at.restoreToCount(saved);
        });
        if (section == Section.SERIES && mood == Cast.Mood.ASLEEP) snore(c, x, y);
        if (s != null) {
            int saved = open(c, layer);
            s.front(c, t);
            c.restoreToCount(saved);
        }
        c.save();
        c.scale(1 / stage.size, 1 / stage.size, stage.atX, stage.atY); // it can always be read
        if (!apart) bubble(c, late);
        c.restore();
        if (s != null) {
            int saved = open(c, layer);
            s.top(c, t);
            c.restoreToCount(saved);
        }
    }

    interface Icon { void draw(Canvas c, float x, float y, float size); }

    private int open(Canvas c, int alpha) { return alpha == 255 ? c.save() : c.saveLayerAlpha(-60, -60, w + 60, h + 60, alpha); }

    private void snore(Canvas c, float x, float y) {
        fill.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 3; i++) {
            float v = (seconds * 0.8f + i / 3f) % 1;
            fill.setColor(Stunts.alpha(0xFFFFFF, 1 - v));
            fill.setTextSize(22 + v * 24);
            c.drawText("z", x - 90 - v * 20 + i * 12, y - 180 - v * 60, fill);
        }
    }
}
