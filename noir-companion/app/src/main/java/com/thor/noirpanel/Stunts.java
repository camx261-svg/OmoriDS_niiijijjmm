package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

import java.util.Map;

/**
 * What happens around a character while it says some of its lines. Each lasts about {@link #ENOUGH_S}, then stays as
 * it is until the line is over. Measured in the units of {@link Act}, where the character is at (478, 398).
 */
class Stunts {
    /** The whole line is said by {@link #SAID_S}. */
    static final float ENOUGH_S = 3.6f, SAID_S = 2.6f;
    static final float X = 478, Y = 398;

    void back(Canvas c, float t) { }

    /** On the character's grid, moving with its upper half. */
    void hat(Canvas c, float t) { }

    void front(Canvas c, float t) { }

    /** Over everything, the words too. */
    void top(Canvas c, float t) { }

    void move(Cast.Pose p, float t) { }

    // ---- To draw with

    Map<String, Drawing> drawings;
    float w = 620, h = 540;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    Stunts() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
    }

    static float sin(double x) { return (float) Math.sin(x); }

    static float cos(double x) { return (float) Math.cos(x); }

    static float part(float v) { return Math.max(0, Math.min(1, v)); }

    static float ease(float v) { return 1 - (1 - v) * (1 - v) * (1 - v); }

    /** Always the same number for the same i, from 0 to 1. */
    static float any(double i) {
        double v = Math.sin(i * 127.1 + 3) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    static int alpha(int color, float a) { return color & 0xFFFFFF | (int) (255 * part(a)) << 24; }

    void cover(Canvas c, int color, float a) {
        fill.setColor(alpha(color, a));
        c.drawRect(-20, -20, w + 20, h + 20, fill);
    }

    void words(Canvas c, String s, float x, float y, float size, int color) {
        text.setTextSize(size);
        text.setColor(color);
        c.drawText(s, x, y, text);
    }

    void oval(Canvas c, float x, float y, float rx, float ry, int color) {
        fill.setColor(color);
        c.drawOval(x - rx, y - ry, x + rx, y + ry, fill);
    }

    void put(Canvas c, String name, float x, float y, float turn, float size) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(size, size);
        drawings.get(name).draw(c, 0xFFFFFFFF, 0xFF000000);
        c.restore();
    }

    /** Something that falls on the head at a time. */
    void fall(Canvas c, String name, float t, float from) {
        float v = (t - from) / 0.35f;
        if (v < 0) return;
        float y = v < 1 ? -60 * (1 - v * v) : -3 * Math.abs(sin((v - 1) * 4)) * (float) Math.exp(-(v - 1) * 2);
        put(c, name, 0, y, 0, 1);
    }

    static Stunts of(String name, Map<String, Drawing> drawings) {
        Stunts s = make(name);
        s.drawings = drawings;
        return s;
    }

    private static Stunts make(String name) {
        switch (name) {
            case "paja": return new Stunts() {
                @Override void hat(Canvas c, float t) { fall(c, "paja", t, 1.1f); }
            };
            case "aura": return new Aura();
            case "manos": return new Hands();
            case "padrino": return new Godfather();
            case "titanic": return new Ship();
            case "invierno": return new Winter();
            case "pizza": return new Pizza();
            case "lewandowski": return new FiveGoals();
            case "var": return new Var();
            case "globos": return new Balloons();
            case "furby": return new Furby();
            case "sello": return new Stamp();
            case "casete": return new Tape();
            case "ovni": return new Ufo();
            case "golpes": return new Slaps();
            default: return new Stunts();
        }
    }

    private static final class Aura extends Stunts {
        private static final int[] COLORS = {0xD9FFB300, 0xD9FFE04A, 0xD9FFF7C2};

        @Override void back(Canvas c, float t) {
            float v = part((t - 1) / 0.3f);
            if (v == 0) return;
            for (int r = 0; r < 3; r++) {
                path.rewind();
                for (int i = 0; i < 44; i++) {
                    double a = i / 44.0 * 2 * Math.PI;
                    float q = (i % 2 == 1 ? 1 : 1.26f + 0.16f * sin(t * 30 + i * 5 + r)) * (238 - r * 32) * v;
                    if (i == 0) path.moveTo(X + q * sin(a), Y - 13 - q * 1.08f * cos(a));
                    else path.lineTo(X + q * sin(a), Y - 13 - q * 1.08f * cos(a));
                }
                path.close();
                fill.setColor(COLORS[r]);
                c.drawPath(path, fill);
            }
        }

        @Override void move(Cast.Pose p, float t) {
            if (t <= 1) return;
            p.moveX = 3 * sin(t * 70);
            p.moveY = -6;
        }

        @Override void hat(Canvas c, float t) { if (t > 1) put(c, "pelo", 0, 0, 0, 1); }

        @Override void top(Canvas c, float t) { if (t > 1 && t < 1.15f) cover(c, 0xFFFFFF, 0.8f); }
    }

    /** The witch does not let the secret out. */
    private static final class Hands extends Stunts {
        private static final float BACK = 3.1f; // it all starts over

        @Override void front(Canvas c, float t) {
            float v = part((t - 1.3f) / 0.5f);
            if (v == 0 || t > BACK) return;
            cover(c, 0x1B0530, 0.72f * v);
            for (int i = 0; i < 9; i++) {
                double a = i / 9.0 * 2 * Math.PI + 0.3;
                float r = 440 - 265 * ease(v) + 12 * sin(t * 5 + i);
                put(c, "mano", X + r * cos(a) * 0.95f, 385 + r * sin(a) * 0.9f, (float) Math.toDegrees(a) - 90, 1.7f);
            }
        }

        @Override void move(Cast.Pose p, float t) { if (t > 1.8f && t < BACK) p.size = 0.96f + 0.03f * sin(t * 16); }

        @Override void top(Canvas c, float t) {
            if (t < BACK) return;
            if (t < BACK + 0.15f) cover(c, 0xFFFFFF, 0.9f);
            if (t < BACK + 1.2f) {
                path.rewind();
                for (int i = 0; i < 2; i++) {
                    path.moveTo(230 + i * 80, 440);
                    path.rLineTo(76, -44);
                    path.rLineTo(0, 88);
                    path.close();
                }
                fill.setColor(0xCCFFFFFF);
                c.drawPath(path, fill);
            }
        }
    }

    private static final class Godfather extends Stunts {
        @Override void back(Canvas c, float t) { cover(c, 0, 0.55f * part((t - 0.3f) / 0.5f)); }

        @Override void hat(Canvas c, float t) {
            fall(c, "sombrero", t, 1.2f);
            if (t > 1.7f) put(c, "bigote", 0, 0, 0, 1);
        }

        @Override void front(Canvas c, float t) { if (t > 2) put(c, "rosa", 340, 480, -14 + 4 * sin(t * 3), 1.7f * part((t - 2) * 4)); }
    }

    private static final class Ship extends Stunts {
        private void water(Canvas c, float t, float y, float speed, int color) {
            path.rewind();
            path.moveTo(-20, h + 20);
            for (float x = -20; x <= w + 40; x += 20) path.lineTo(x, y + 9 * sin(x / 46 + t * speed));
            path.lineTo(w + 40, h + 20);
            path.close();
            fill.setColor(color);
            c.drawPath(path, fill);
        }

        @Override void front(Canvas c, float t) {
            float v = part((t - 0.7f) / 2.2f), y = h + 20 - 330 * v, r = ease(part((t - 1.3f) / 1.6f));
            water(c, t, y - 10, 3, 0x8C7CC4EA);
            put(c, "barco", 150, y - 26 + 150 * r * r, -48 * r, 1.25f);
            water(c, t, y + 4, -4, 0xB82A7FB8);
            if (v < 0.6f) return;
            line.setStrokeWidth(3);
            for (int i = 0; i < 6; i++) {
                float u = (t * 0.9f + i / 6f) % 1;
                line.setColor(alpha(0xFFFFFF, 1 - u));
                c.drawCircle(420 + i * 26 + 8 * sin(t * 6 + i), h - 20 - u * (h - 20 - y), 5 + i % 3 * 3, line);
            }
        }
    }

    private static final class Winter extends Stunts {
        @Override void back(Canvas c, float t) { cover(c, 0x1B3A66, 0.35f * part(t)); }

        @Override void hat(Canvas c, float t) { fall(c, "gorro", t, 0.9f); }

        @Override void top(Canvas c, float t) {
            fill.setColor(alpha(0xFFFFFF, 0.9f * part(t * 2)));
            for (int i = 0; i < 60; i++) {
                float u = (any(i) + t * (0.16f + 0.14f * any(i + 9))) % 1;
                float x = (any(i + 30) * 680 + 30 * sin(t * 1.5 + i) + t * 22 + 660) % 660 - 20;
                c.drawCircle(x, u * (h + 40) - 20, 2.5f + 4 * any(i + 5), fill);
            }
            float v = ease(part((t - 0.8f) / 2.4f));
            path.rewind();
            path.moveTo(0, h);
            path.lineTo(0, h - 32 * v);
            path.quadTo(90, h - 62 * v, 190, h - 30 * v);
            path.quadTo(290, h + 2 * v, 400, h - 44 * v);
            path.quadTo(510, h - 90 * v, w, h - 70 * v);
            path.lineTo(w, h);
            path.close();
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);
        }
    }

    private static final class Pizza extends Stunts {
        private static final float[][] CHEESE = {{8, 6}, {15, 9}, {33, 7}, {39, 11}};

        @Override void hat(Canvas c, float t) {
            if (t < 1.2f) return;
            float v = part((t - 1.2f) / 0.75f);
            c.save();
            c.translate(24 - 60 * (1 - v), 3 - 34 * (1 - v) - 90 * v * (1 - v));
            c.rotate(v < 1 ? v * 720 : 0);
            c.scale(1, v < 1 ? 1 : 0.5f);
            put(c, "pizza", 0, 0, 0, 1);
            c.restore();
            if (v < 1) return;
            fill.setColor(0xFFFFD25E);
            for (float[] d : CHEESE) c.drawRoundRect(d[0], 8, d[0] + 3.4f, 8 + Math.min(d[1], (t - 1.95f) * 14), 1.7f, 1.7f, fill);
        }

        @Override void move(Cast.Pose p, float t) { if (t > 1.95f && t < 2.15f) p.moveY = 12; }
    }

    /** With the minutes of the real ones. */
    private static final class FiveGoals extends Stunts {
        private static final int[] MINUTES = {50, 51, 52, 55, 57, 60};

        @Override void front(Canvas c, float t) {
            int goals = 0;
            for (int i = 0; i < 5; i++) {
                float v = (t - 0.6f - i * 0.42f) / 0.42f;
                if (v >= 1) goals++;
                if (v <= 0 || v >= 1) continue;
                float size = 1.4f * (1.25f - 0.35f * v);
                c.save();
                c.translate(60 + 430 * v, 500 - 660 * v * (1 - v) - 150 * v);
                c.rotate(v * 700);
                put(c, "balon", -24 * size, -24 * size, 0, size);
                c.restore();
            }
            c.save();
            c.translate(150, 372);
            if (hit(t) < 0.25f) c.scale(1.12f, 1.12f);
            fill.setColor(0xFF101418);
            c.drawRoundRect(-112, -44, 112, 44, 18, 18, fill);
            line.setColor(0xFFFFD95C);
            line.setStrokeWidth(5);
            c.drawRoundRect(-112, -44, 112, 44, 18, 18, line);
            words(c, "" + goals, -44, 22, 64, 0xFFFFD95C);
            words(c, "MIN", 52, -6, 18, 0x99FFFFFF);
            words(c, MINUTES[goals] + "'", 52, 27, 32, 0xFFFFFFFF);
            c.restore();
        }

        /** How long ago one hit, 1 being the next; 9 if none. */
        private static float hit(float t) { return t > 1.02f && t < 2.95f ? (t - 0.6f) / 0.42f % 1 : 9; }

        @Override void move(Cast.Pose p, float t) {
            if (hit(t) > 0.3f) return;
            p.moveX = 12;
            p.moveTurn = 7;
        }
    }

    private static final class Var extends Stunts {
        @Override void front(Canvas c, float t) {
            if (t < 0.8f) return;
            float top = 330, v = ease(part((t - 0.8f) / 0.3f)), f = part((t - 1.5f) / 0.5f);
            line.setColor(alpha(0xFFFFFF, v));
            line.setStrokeWidth(7);
            c.drawRect(16, top, w - 16, h - 16, line);
            fill.setColor(alpha(0xFFFFFF, v));
            c.drawRect(16, top, 166, top + 42, fill);
            words(c, "VAR", 91, top + 32, 30, alpha(0x12653A, v));
            line.setStrokeWidth(5);
            if (f > 0) {
                line.setColor(0xFFFF3B3B);
                c.drawLine(330, top, 330, top + (h - 16 - top) * f, line);
                line.setColor(0xFF3B8BFF);
                c.drawLine(322, top, 322, top + (h - 16 - top) * f, line);
            }
            if ((int) (t * 3) % 2 == 1) words(c, "REVISANDO…", 150, h - 32, 24, 0xFFFFFFFF);
            if (t < 2.7f) return;
            c.save();
            c.translate(170, 432);
            c.rotate(-9);
            fill.setColor(0xFFFF3B3B);
            c.drawRoundRect(-122, -34, 122, 34, 8, 8, fill);
            words(c, "POR 1 UÑA", 0, 14, 36, 0xFFFFFFFF);
            c.restore();
        }
    }

    private static final class Balloons extends Stunts {
        private static final int[] COLORS = {0xFFFF5A6E, 0xFFFFD23F, 0xFF4FB3FF, 0xFF5FD38A, 0xFFB98CFF, 0xFFFF9AD2, 0xFFFF9A3C};

        private static float gone(float t) { return part((t - 1.1f) / 2.3f); }

        @Override void move(Cast.Pose p, float t) {
            float v = gone(t);
            p.moveX = -40 * v + 10 * sin(t * 3) * v;
            p.moveY = -300 * v * v;
            p.moveTurn = 6 * sin(t * 3) * part(t);
        }

        @Override void back(Canvas c, float t) {
            float a = ease(part((t - 0.5f) / 0.6f)), v = gone(t);
            if (a == 0) return;
            float x = X - 40 * v + 10 * sin(t * 3) * v, y = Y - 300 * v * v;
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(2.5f);
            for (int i = 0; i < 7; i++) {
                float bx = x + (i - 3) * 46 * a, by = y - 98 - (170 + i % 2 * 46 - Math.abs(i - 3) * 10) * a + 5 * sin(t * 4 + i);
                c.drawLine(x, y - 108, bx, by + 36, line);
                oval(c, bx, by, 31 * a, 38 * a, COLORS[i]);
                oval(c, bx - 10, by - 13, 6, 10, 0x8CFFFFFF);
            }
        }
    }

    private static final class Furby extends Stunts {
        @Override void front(Canvas c, float t) {
            if (t < 1.5f || t < 1.9f && (int) (t * 20) % 2 == 1) return;
            float open = (int) (t * 5) % 9 == 0 ? 0.1f : 1;
            cover(c, 0, 0.96f);
            for (int i = 0; i < 2; i++) {
                oval(c, 120 + 70 * i, 390, 27, 30 * open, 0xFFFFE14A);
                oval(c, 128 + 70 * i, 390, 10, 10 * open, 0xFF000000);
                oval(c, 428 + 102 * i, 352 - 13 * i, 26, 30, 0xFFFFFFFF);
                oval(c, 416 + 102 * i, 355 - 13 * i, 8, 8, 0xFF000000);
            }
            path.rewind();
            path.moveTo(145, 426);
            path.lineTo(155, 440);
            path.lineTo(165, 426);
            path.close();
            fill.setColor(0xFFFF9A3C);
            c.drawPath(path, fill);
            if (t > 2.2f) words(c, "me… hambre…", 155, 500, 28, 0xFFFFE14A);
        }
    }

    private static final class Stamp extends Stunts {
        @Override void top(Canvas c, float t) {
            if (t < 1.6f) return;
            float v = part((t - 1.6f) / 0.25f), size = 3 - 2 * v * v;
            c.save();
            c.translate(190 + (v == 1 && t < 2.05f ? 6 * sin(t * 90) : 0), 370);
            c.rotate(-13);
            c.scale(size, size);
            fill.setColor(alpha(0xFFFFFF, 0.9f * v));
            c.drawRoundRect(-158, -46, 158, 46, 12, 12, fill);
            line.setColor(alpha(0xD8262F, v));
            line.setStrokeWidth(9);
            c.drawRoundRect(-158, -46, 158, 46, 12, 12, line);
            words(c, "ARCHIVADO", 0, 16, 45, alpha(0xD8262F, v));
            c.restore();
        }

        @Override void move(Cast.Pose p, float t) { if (t > 1.85f && t < 2) p.moveY = 14; }
    }

    private static final class Tape extends Stunts {
        @Override void front(Canvas c, float t) {
            float v = ease(part((t - 1) / 0.4f));
            if (v == 0) return;
            float x = 160 - 330 * (1 - v), y = 425;
            put(c, "casete", x, y, 0, 1);
            words(c, "Shrek 2 (¿?)", x, y - 37, 21, 0xFF15161C);
            put(c, "carrete", x - 60, y + 24, -t * 520 % 360, 1);
            put(c, "carrete", x + 60, y + 24, -t * 520 % 360, 1);
        }

        @Override void top(Canvas c, float t) {
            if (t < 1) return;
            fill.setColor(0x33FFFFFF);
            for (int i = 0; i < 5; i++) {
                float y = (1 - (t * 1.3f + i * 0.21f) % 1) * (h + 20);
                c.drawRect(0, y, w, y + 8 + i * 3, fill);
            }
            path.rewind();
            for (int i = 0; i < 2; i++) {
                path.moveTo(400 + i * 24, 120);
                path.rLineTo(23, -14);
                path.rLineTo(0, 28);
                path.close();
            }
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);
            words(c, "REW", 500, 134, 38, 0xFFFFFFFF);
        }
    }

    private static final class Ufo extends Stunts {
        @Override void back(Canvas c, float t) {
            float v = part((t - 1.1f) / 0.4f);
            if (v == 0) return;
            path.rewind();
            path.moveTo(430, 120);
            path.lineTo(540, 120);
            path.lineTo(650, h);
            path.lineTo(320, h);
            path.close();
            fill.setColor(alpha(0xD8FF7A, 0.55f * v + 0.1f * sin(t * 20)));
            c.drawPath(path, fill);
        }

        @Override void move(Cast.Pose p, float t) {
            float v = part((t - 1.5f) / 1.7f);
            p.moveX = 6 * v;
            p.moveY = -265 * v * v;
            p.moveTurn = 12 * sin(t * 5) * v;
            p.size = 1 - 0.62f * v * v;
        }

        @Override void front(Canvas c, float t) {
            float v = ease(part((t - 0.5f) / 0.6f));
            if (v == 0) return;
            float y = -60 + 165 * v + 4 * sin(t * 5);
            put(c, "ovni", 484, y, 0, 1);
            for (int i = 0; i < 5; i++) oval(c, 400 + 42 * i, y + 1, 8, 8, ((int) (t * 8) + i) % 2 == 1 ? 0xFFFFE14A : 0xFFFF5A6E);
        }
    }

    private static final class Slaps extends Stunts {
        private static final float[] AT = {1.3f, 1.9f, 2.5f};

        @Override void move(Cast.Pose p, float t) {
            for (float a : AT) if (t >= a && t < a + 0.17f) {
                p.moveX = 22;
                p.moveTurn = 10;
                return;
            }
            if (t < AT[2]) p.moveX = 4 * sin(t * 80);
        }

        @Override void front(Canvas c, float t) {
            for (float a : AT) {
                float u = Math.abs(t - a) / 0.3f;
                if (u >= 1) continue;
                put(c, "pulgar", 318 - 110 * u, 430, -34 * u, 2.1f);
                if (u < 0.4f) words(c, "¡PAF!", 360, 345, 54, 0xFFFFE14A);
                return;
            }
        }

        @Override void top(Canvas c, float t) {
            if (t >= AT[2] + 0.06f) return;
            int k = (int) (t * 20);
            float a = Math.min(t, 0.5f);
            for (int i = 0; i < 200; i++) {
                float x = any(i + k * 7) * (w + 20) - 20, y = any(i * 3 + k * 5) * h;
                fill.setColor(alpha(i % 2 == 0 ? 0 : 0xFFFFFF, a));
                c.drawRect(x, y, x + 20 + any(i + 2) * 60, y + 4, fill);
            }
        }
    }
}
