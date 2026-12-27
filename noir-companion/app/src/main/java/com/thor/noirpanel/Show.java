package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A stunt told by assets/animaciones.txt, a thing in each line: where it goes, what it is and how it changes.
 * <pre>
 * f coche @1..2.5 x=1:-100,2.5:700 y=420 r=0~3/4
 * </pre>
 * It goes at the back (a), on the head (h), in front (f) or over the words (t); or it moves the character (m),
 * the whole view (v) or the bubble (b). What it is may be a drawing or one of those in {@link #draw}. Times are in
 * seconds, or p1 for when the first "…" is said and c1 for the first change of channel. See {@link Track}.
 */
final class Show extends Stunts {
    private static final class Thing {
        char layer;
        String what, of;
        float from, to = 1e6f;
        final Map<String, Track> tracks = new HashMap<>();
        final Map<String, String> words = new HashMap<>();
        int[] colors = {0xFFFFFFFF};

        boolean on(float t) {
            if (t < from || t >= to) return false;
            Track on = tracks.get("on"); // blinks this many times a second
            return on == null || (t * on.at(t)) % 1 < 0.5f;
        }

        float get(String name, float t, float otherwise) {
            Track k = tracks.get(name);
            return k == null ? otherwise : k.at(t);
        }

        int color(int i) { return colors[i % colors.length]; }
    }

    private static final float TAU = (float) (2 * Math.PI);
    private static final int[] RAINBOW = {0xFFE8403C, 0xFFF59331, 0xFFFFD23F, 0xFF46B35E, 0xFF3D85E0, 0xFF8A5BD8};

    private final List<Thing> things = new ArrayList<>();
    private final Path inside = new Path();

    /** The lines of each one, by its name. */
    static Map<String, List<String>> read(Iterable<String> lines) {
        Map<String, List<String>> all = new HashMap<>();
        List<String> now = null;
        for (String l : lines) {
            if (l.isEmpty() || l.charAt(0) == '#') continue;
            if (l.charAt(0) == '@') all.put(l.substring(1), now = new ArrayList<>());
            else if (now != null) now.add(l);
        }
        return all;
    }

    Show(List<String> lines, String said) {
        Track.Marks marks = (kind, which) -> {
            String s = kind == 'c' ? "/" : "…";
            int at = -1;
            for (int i = 0; i < which; i++) {
                int next = said.indexOf(s, at + 1);
                if (next < 0) break;
                at = next;
            }
            return 0.3f + (SAID_S - 0.3f) * Math.max(0, at) / said.length();
        };
        for (String l : lines) things.add(thing(l, marks));
    }

    private static Thing thing(String l, Track.Marks marks) {
        String[] parts = l.trim().split(" +");
        Thing g = new Thing();
        g.layer = parts[0].charAt(0);
        int first = 1;
        if (g.layer != 'm' && g.layer != 'v' && g.layer != 'b') {
            String[] what = parts[first++].split(":", 2);
            g.what = what[0];
            g.of = what.length > 1 ? what[1] : "";
        }
        for (int i = first; i < parts.length; i++) {
            if (parts[i].charAt(0) == '@') {
                String[] when = parts[i].substring(1).split("\\.\\.", 2);
                g.from = Track.time(when[0], marks);
                if (!when[1].isEmpty()) g.to = Track.time(when[1], marks);
                continue;
            }
            String[] f = parts[i].split("=", 2);
            if (f[0].equals("c")) {
                String[] cs = f[1].split("/");
                g.colors = new int[cs.length];
                for (int k = 0; k < cs.length; k++) g.colors[k] = 0xFF000000 | Integer.parseInt(cs[k], 16);
            } else if (f[0].equals("t") || f[0].equals("eyes") || f[0].equals("filter")) g.words.put(f[0], f[1].replace('_', ' '));
            else g.tracks.put(f[0], Track.of(f[1], marks, g.from));
        }
        return g;
    }

    // ---- What it does to the rest

    @Override void move(Cast.Pose p, float t) {
        for (Thing g : things) {
            if (g.layer != 'm' || !g.on(t)) continue;
            p.moveX += g.get("x", t, 0);
            p.moveY += g.get("y", t, 0);
            p.moveTurn += g.get("r", t, 0);
            p.size *= g.get("s", t, 1);
            p.wide *= g.get("sx", t, 1);
            p.tall *= g.get("sy", t, 1);
            p.up = Math.max(0, p.up * g.get("mouth", t, 1) + g.get("up", t, 0));
            p.tilt = p.tilt * g.get("mouth", t, 1) + g.get("tilt", t, 0);
            if (g.words.containsKey("eyes")) p.look = Cast.Look.valueOf(g.words.get("eyes"));
            p.gazeX = g.get("gx", t, p.gazeX);
            p.gazeY = g.get("gy", t, p.gazeY);
            p.lids = g.get("lids", t, p.lids);
            p.bare |= g.get("bare", t, 0) > 0.5f;
            if (g.tracks.containsKey("tint")) {
                p.tint = g.color(0);
                p.tinted = part(g.get("tint", t, 0));
            }
        }
    }

    @Override void stage(Stage s, float t) {
        for (Thing g : things) {
            if (g.layer == 'v' && g.on(t)) {
                s.x += g.get("x", t, 0);
                s.y += g.get("y", t, 0);
                s.turn += g.get("r", t, 0);
                s.size *= g.get("s", t, 1);
                s.atX = g.get("ox", t, s.atX);
                s.atY = g.get("oy", t, s.atY);
                if (g.words.containsKey("filter")) s.filter = g.words.get("filter");
                s.still |= g.get("stop", t, 0) > 0.5f;
            } else if (g.layer == 'b' && g.on(t)) {
                s.bubbleX += g.get("x", t, 0);
                s.bubbleY += g.get("y", t, 0);
                s.bubbleTurn += g.get("r", t, 0);
                s.bubbleSize *= g.get("s", t, 1);
            }
        }
    }

    // ---- What it draws

    @Override void back(Canvas c, float t) { layer(c, 'a', t); }

    @Override void hat(Canvas c, float t) { layer(c, 'h', t); }

    @Override void front(Canvas c, float t) { layer(c, 'f', t); }

    @Override void top(Canvas c, float t) { layer(c, 't', t); }

    private void layer(Canvas c, char layer, float t) {
        for (Thing g : things) if (g.layer == layer && g.on(t)) draw(c, g, t);
    }

    private void draw(Canvas c, Thing g, float t) {
        float a = part(g.get("a", t, 1)), x = g.get("x", t, 0), y = g.get("y", t, 0), s = g.get("s", t, 1);
        float w = g.get("w", t, 100), tall = g.get("h", t, w), wide = g.get("o", t, 0), age = t - Math.max(0, g.from);
        int n = Math.round(g.get("n", t, 20));
        if (a == 0) return;
        switch (g.what) {
            case "cover": cover(c, g.color(0), a); break;
            case "rect": case "oval": case "text": case "yo":
                c.save();
                c.translate(x, y);
                c.rotate(g.get("r", t, 0));
                c.scale(s * g.get("sx", t, 1), s * g.get("sy", t, 1));
                if (g.what.equals("yo")) cast.copy(c, t);
                else if (g.what.equals("text")) {
                    String[] rows = g.words.get("t").split("\\|");
                    float z = g.get("z", t, 40);
                    for (int i = 0; i < rows.length; i++) words(c, rows[i], 0, i * z * 1.15f, z, alpha(g.color(0), a));
                } else {
                    Paint p = wide > 0 ? line : fill;
                    p.setColor(alpha(g.color(0), a));
                    line.setStrokeWidth(wide);
                    if (g.what.equals("oval")) c.drawOval(-w / 2, -tall / 2, w / 2, tall / 2, p);
                    else c.drawRoundRect(-w / 2, -tall / 2, w / 2, tall / 2, g.get("q", t, 0), g.get("q", t, 0), p);
                }
                c.restore();
                break;
            case "line":
                line.setColor(alpha(g.color(0), a));
                line.setStrokeWidth(wide);
                c.drawLine(x, y, g.get("x2", t, 0), g.get("y2", t, 0), line);
                break;
            case "water":
                path.rewind();
                path.moveTo(-60, h + 60);
                for (float q = -60; q <= this.w + 80; q += 20) path.lineTo(q, y + 9 * sin(q / 46 + t * 4));
                path.lineTo(this.w + 80, h + 60);
                path.close();
                fill.setColor(alpha(g.color(0), a));
                c.drawPath(path, fill);
                break;
            case "rain": // vx, vy: screens a second
                for (int i = 0; i < n; i++) {
                    float u = part(any(i + 0.5)) + t * g.get("vy", t, 0) * (0.7f + 0.6f * any(i + 9));
                    float v = any(i + 30) + t * g.get("vx", t, 0) * (0.7f + 0.6f * any(i + 5));
                    bit(c, g, i, wrap(v) * (this.w + 120) - 60, wrap(u) * (h + 120) - 60,
                            i * 50 + t * g.get("spin", t, 0), s * (0.7f + 0.6f * any(i + 3)), a, t);
                }
                break;
            case "burst": // v: units a second, g: how fast it falls, life: seconds
                float life = g.get("life", t, 1.2f);
                if (age > life) break;
                for (int i = 0; i < n; i++) {
                    float q = any(i) * TAU, v = g.get("v", t, 300) * (0.4f + 0.8f * any(i + 11));
                    bit(c, g, i, x + v * age * cos(q), y + v * age * sin(q) + g.get("g", t, 0) * age * age, i * 60 + age * 300,
                            s * (0.7f + 0.6f * any(i + 3)), a * part(3 * (1 - age / life)), t);
                }
                break;
            case "swarm":
                for (int i = 0; i < n; i++) {
                    float q = i * TAU / n + t * g.get("v", t, 2) * (0.8f + 0.4f * any(i)), k = 0.55f + 0.45f * any(i + 7);
                    bit(c, g, i, x + w / 2 * k * cos(q), y + tall / 2 * k * sin(q * 1.3 + i), 12 * sin(t * 9 + i), s, a, t);
                }
                break;
            case "crowd": // from the back to the front, up to a part g of them
                float shown = g.get("g", t, 1) * n;
                for (int i = 0; i < n && i < shown; i++)
                    bit(c, g, i, x + w * (any(i) - 0.5f), y + tall * ((i + 0.5f) / n - 0.5f) - g.get("hop", t, 0) * Math.abs(sin(t * 9 + i * 2)),
                            0, s * Math.min(1, 4 * (shown - i) / n) * (0.85f + 0.3f * any(i + 4)), a, t);
                break;
            case "rays":
                path.rewind();
                for (int i = 0; i < n; i++) {
                    float q = i * TAU / n + (float) Math.toRadians(g.get("r", t, 0)), d = TAU / n / 4;
                    path.moveTo(x, y);
                    path.lineTo(x + w * cos(q - d), y + w * sin(q - d));
                    path.lineTo(x + w * cos(q + d), y + w * sin(q + d));
                    path.close();
                }
                fill.setColor(alpha(g.color(0), a));
                c.drawPath(path, fill);
                break;
            case "iris": // w: across what is still seen
                path.rewind();
                path.addRect(-60, -60, this.w + 60, h + 60, Path.Direction.CW);
                inside.rewind();
                if (w > 0) inside.addCircle(x, y, w / 2, Path.Direction.CW);
                path.op(inside, Path.Op.DIFFERENCE);
                fill.setColor(alpha(g.color(0), a));
                c.drawPath(path, fill);
                break;
            case "noise":
                for (int i = 0, k = (int) (t * 20); i < 160; i++) {
                    float nx = any(i + k * 7) * (this.w + 20) - 20, ny = any(i * 3 + k * 5) * h;
                    fill.setColor(alpha(i % 2 == 0 ? 0 : 0xFFFFFF, 0.55f * a));
                    c.drawRect(nx, ny, nx + 20 + any(i + 2) * 60, ny + 4, fill);
                }
                break;
            case "smoke": // up from a place
                for (int i = 0; i < n; i++) {
                    float u = wrap(t * 0.7f + i / (float) n), side = i % 2 == 0 ? -1 : 1;
                    oval(c, x + side * u * 34 + w * (any(i) - 0.5f), y - u * g.get("v", t, 170), (10 + 26 * u) * s, (10 + 26 * u) * s, alpha(g.color(i), a * (1 - u)));
                }
                break;
            case "wind":
                line.setStrokeWidth(5);
                for (int i = 0; i < n; i++) {
                    float u = wrap(any(i) + t * g.get("v", t, 1)) * (this.w + 300) - 200, wy = any(i + 8) * h;
                    line.setColor(alpha(g.color(0), a * (0.3f + 0.6f * any(i + 2))));
                    c.drawLine(u, wy, u + 60 + 90 * any(i + 4), wy, line);
                }
                break;
            case "rainbow": // g: how much of the arc
                line.setStrokeCap(Paint.Cap.BUTT);
                for (int i = 0; i < 6; i++) {
                    float q = w / 2 - i * wide;
                    line.setStrokeWidth(wide + 1);
                    line.setColor(alpha(RAINBOW[i], a));
                    c.drawArc(x - q, y - q, x + q, y + q, 180, 180 * part(g.get("g", t, 1)), false, line);
                }
                line.setStrokeCap(Paint.Cap.ROUND);
                break;
            case "bars":
                int[] bars = {0xFFE8E8E8, 0xFFE6DC2E, 0xFF35D0D8, 0xFF36C04A, 0xFFD23BD0, 0xFFD8262F, 0xFF2F48DD};
                for (int i = 0; i < 7; i++) {
                    fill.setColor(alpha(bars[i], a));
                    c.drawRect(i * this.w / 7, 0, (i + 1) * this.w / 7 + 1, h, fill);
                }
                break;
            case "bulbs": // each colour in turn
                path.rewind();
                path.moveTo(-10, y);
                for (int i = 0; i < 4; i++) path.rQuadTo(this.w / 8, 50, this.w / 4, 0);
                line.setColor(0xFF17171C);
                line.setStrokeWidth(4);
                c.drawPath(path, line);
                for (int i = 0; i < 16; i++) {
                    float q = i % 4 / 4f + 0.125f, by = y + 100 * q * (1 - q) + 14;
                    boolean lit = (int) (t * 5) % 4 == i % 4;
                    int color = RAINBOW[i * 5 % 6];
                    if (lit) oval(c, (i + 0.5f) * this.w / 16 - 10, by, 26, 30, alpha(color, 0.35f));
                    oval(c, (i + 0.5f) * this.w / 16 - 10, by, 10, 14, lit ? color : alpha(color, 0.45f));
                }
                break;
            case "quake":
                path.rewind();
                float end = part(g.get("g", t, 1)) * this.w;
                for (float q = 0; q <= end; q += 8) {
                    float tremor = (any(q) - 0.5f) * tall * part((q - 90) / 160);
                    if (q == 0) path.moveTo(q, y);
                    else path.lineTo(q, y + tremor);
                }
                line.setColor(alpha(g.color(0), a));
                line.setStrokeWidth(5);
                c.drawPath(path, line);
                break;
            default:
                bit(c, g, 0, x, y, g.get("r", t, 0), s, a, t);
        }
    }

    private static float wrap(float v) { return v - (float) Math.floor(v); }

    /** One of its drawings; or a word, if what it is made of begins with a sign. */
    private void bit(Canvas c, Thing g, int i, float x, float y, float turn, float size, float a, float t) {
        if (size <= 0.01f || a <= 0) return;
        String name = g.of.isEmpty() ? g.what : g.of;
        int saved = a < 1 ? c.saveLayerAlpha(-200, -200, w + 200, h + 200, (int) (255 * a)) : c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(size * g.get("sx", t, 1), size * g.get("sy", t, 1));
        if (name.equals("words")) {
            String[] all = g.words.get("t").split("\\|");
            words(c, all[i % all.length], 0, 0, 34, g.color(i));
        } else {
            boolean grid = name.startsWith("motivo.");
            if (grid) c.translate(-24, -24);
            Drawing d = drawings.get(name);
            if (d == null) throw new IllegalArgumentException(name);
            d.draw(c, g.color(i), grid ? 0xFF33333B : cast.section.main);
        }
        c.restoreToCount(saved);
    }
}
