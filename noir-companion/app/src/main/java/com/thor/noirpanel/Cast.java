package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Map;

/** The section's icon as a character: a head in two halves, on a 48 × 48 grid, with its own way to move and look. */
final class Cast {
    /** Where everything is at one moment. */
    static final class Pose {
        float up, tilt; // how the upper half opens
        float x, y, turn; // in the grid's units and degrees
        float moveX, moveY, moveTurn, size, wide, tall; // added by a stunt, in the units of Act
        Look look; // null: its own
        float gazeX, gazeY; // where it looks at, from -1 to 1
        float lids; // for Look.LIDS, from 0, open
        boolean bare; // without its glasses
        int tint;
        float tinted; // how much of the tint its face has

        void rest() {
            up = tilt = x = y = turn = moveX = moveY = moveTurn = 0;
            size = wide = tall = 1;
            look = null;
            gazeX = gazeY = lids = tinted = 0;
            bare = false;
        }
    }

    interface Hat { void draw(Canvas c); }

    enum Mood { PLAIN, ASLEEP, STARTLED, BROKEN, HAPPY, WIDE, LOST }

    /** Faces for special occasions. */
    enum Look { SHUT, HAPPY, BIG, CRY, ANGRY, DIZZY, SAD, LIDS, OPEN, NONE }

    private static final int INK = 0xFF0A0A0A;

    final Section section;
    private final Drawing body;
    private final float cut, eyeY, leftX, rightX; // where the head comes apart, and its eyes
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    final Pose pose = new Pose();
    private int face = 0xFFFFFFFF;
    float heat; // how red Golazo is, from 0 to 1

    Cast(Map<String, Drawing> drawings, String name, Section section) {
        this.section = section;
        body = drawings.get("cuerpo." + name);
        float[] p;
        switch (section) {
            case ANIME: p = new float[]{30, 23, 17, 31}; break;
            case MOVIES: p = new float[]{34, 27, 18, 30}; break;
            case SERIES: p = new float[]{33, 26, 18, 30}; break;
            case SPORTS: p = new float[]{29, 21, 18.5f, 29.5f}; break;
            case KIDS: p = new float[]{32, 22, 17.5f, 30.5f}; break;
            case LIBRARY: p = new float[]{26, 18, 18.5f, 29.5f}; break;
            default: p = new float[]{32, 25, 18, 30}; break;
        }
        cut = p[0];
        eyeY = p[1];
        leftX = p[2];
        rightX = p[3];
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        pose.rest();
    }

    private static float sin(double x) { return (float) Math.sin(x); }

    private static float hop(double x) { return Math.abs(sin(x)); }

    /** How it feels about what it is saying: the script marks it with dots and signs. */
    static Mood mood(Section s, String text, int at) {
        String said = text.substring(0, Math.min(at, text.length()));
        switch (s) {
            case SERIES: // falls asleep, and wakes up shouting
                int z = said.lastIndexOf("zzz"); // three: there are pizzas
                if (z >= 0) return said.indexOf('¡', z) >= 0 ? Mood.STARTLED : Mood.ASLEEP;
                return said.lastIndexOf('¡') > said.lastIndexOf('!') ? Mood.STARTLED : Mood.PLAIN;
            case KIDS: // happy up to the dots
                return said.indexOf('…') >= 0 ? Mood.BROKEN : Mood.HAPPY;
            case LIVE:
                int channel = 0;
                for (int i = said.indexOf('/'); i >= 0; i = said.indexOf('/', i + 1)) channel++;
                int near = text.indexOf('/', Math.max(0, at - 2));
                if (near >= 0 && near - at < 2) return Mood.LOST;
                return channel % 3 == 0 ? Mood.PLAIN : channel % 3 == 1 ? Mood.HAPPY : Mood.WIDE;
            default: return Mood.PLAIN;
        }
    }

    /** @param t seconds, for the movement */
    void move(float t, boolean talks, Mood mood) {
        pose.rest();
        float k = talks ? 1 : 0;
        switch (section) {
            case ANIME: // all over the place
                pose.up = k * (4 + 6 * hop(t * 21));
                pose.tilt = k * 13 * sin(t * 13);
                pose.x = k * 1.3f * sin(t * 15);
                pose.y = talks ? -3.2f * hop(t * 7.5) : -0.6f * hop(t * 2.5);
                pose.turn = talks ? 4 * sin(t * 7.5) : 2 * sin(t * 1.6);
                break;
            case MOVIES: // hardly bothers to open its mouth
                pose.up = k * 3 * Math.max(0, sin(t * 7));
                pose.tilt = k * (-3 + 3 * sin(t * 2.2));
                pose.y = 0.3f * sin(t * 1.5);
                pose.turn = 3 * sin(t * 0.9);
                break;
            case SERIES:
                if (mood == Mood.ASLEEP) {
                    pose.up = 0.7f + 0.7f * sin(t * 3);
                    pose.tilt = 4;
                    pose.y = 2.5f + sin(t * 3);
                    pose.turn = 9;
                } else if (mood == Mood.STARTLED) {
                    pose.up = k * (6 + 4 * hop(t * 20));
                    pose.tilt = k * (-8 + 4 * sin(t * 22));
                    pose.y = -2.5f;
                    pose.turn = -4;
                } else {
                    pose.up = k * 3.5f * Math.max(0, sin(t * 8));
                    pose.tilt = k * 4 * sin(t * 2);
                    pose.turn = 2 * sin(t * 1.3);
                }
                break;
            case SPORTS: // trembles
                pose.up = k * (3 + 8 * hop(t * 17));
                pose.tilt = k * 9 * sin(t * 11);
                pose.x = k * 0.9f * sin(t * 60);
                pose.y = k * 0.7f * sin(t * 47) + 0.4f * sin(t * 2.2);
                pose.turn = -4 + (talks ? 5 * sin(t * 5.5) : 1.5f * sin(t * 1.3));
                break;
            case KIDS:
                if (mood == Mood.BROKEN) {
                    pose.up = k * 1.8f * Math.max(0, sin(t * 6));
                    pose.x = 0.25f * sin(t * 50);
                    pose.y = 1;
                } else {
                    pose.up = k * 5.5f * hop(t * 9);
                    pose.tilt = k * 7 * sin(t * 4.5);
                    pose.y = -1.3f * hop(t * 3);
                    pose.turn = 5 * sin(t * 3);
                }
                break;
            case LIBRARY: // still
                pose.up = k * 2.2f * Math.max(0, sin(t * 8));
                pose.turn = -3 + 4 * sin(t * 1.1);
                break;
            default:
                if (mood == Mood.LOST) pose.x = 2.5f * sin(t * 90);
                else if (mood == Mood.HAPPY) {
                    pose.up = k * 4 * hop(t * 8);
                    pose.tilt = k * 8 * sin(t * 4);
                    pose.turn = 5 * sin(t * 4);
                } else if (mood == Mood.WIDE) {
                    pose.up = k * 9;
                    pose.tilt = k * 10 * sin(t * 16);
                    pose.y = -2 * hop(t * 10);
                } else {
                    pose.up = k * 2.6f * hop(t * 12);
                    pose.turn = 1.5f * sin(t * 1.4);
                }
                break;
        }
    }

    /**
     * @param x    its middle, in the units of the canvas
     * @param size of the whole grid
     * @param eyes from 0, none yet, to 1
     */
    void draw(Canvas c, float x, float y, float size, float t, Mood mood, float eyes, Hat hat) {
        float s = size / 48 * pose.size;
        face = blend(0xFF000000 | 255 << 16 | (int) (255 - 82 * heat) << 8 | (int) (255 - 91 * heat), pose.tint, pose.tinted);
        c.save();
        c.translate(x + pose.x * s + pose.moveX, y + pose.y * s + pose.moveY);
        c.rotate(-6 * eyes + pose.turn + pose.moveTurn);
        c.scale(s * pose.wide, s * pose.tall);
        c.translate(-24, -24);
        if (pose.up < 0.05f && Math.abs(pose.tilt) < 0.1f) {
            body.draw(c, face, section.main);
            look(c, t, mood, eyes);
            if (hat != null) hat.draw(c);
        } else {
            c.save();
            c.clipRect(-20, cut, 70, 80);
            body.draw(c, face, section.main);
            c.restore();
            c.translate(0, -pose.up);
            c.rotate(pose.tilt, 24, cut);
            c.save();
            c.clipRect(-20, -30, 70, cut + 0.05f);
            body.draw(c, face, section.main);
            look(c, t, mood, eyes);
            c.restore();
            if (hat != null) hat.draw(c);
        }
        c.restore();
    }

    private static int blend(int a, int b, float k) {
        int out = 0xFF000000;
        for (int i = 0; i <= 16; i += 8) out |= (int) ((a >> i & 255) * (1 - k) + (b >> i & 255) * k) << i;
        return out;
    }

    /** Another one like it, around 0, 0: as big as itself and at rest. */
    void copy(Canvas c, float t) {
        Look look = pose.look;
        pose.rest();
        pose.look = look;
        draw(c, 0, 0, Act.SIZE, t, Mood.PLAIN, 1, null);
    }

    // ---- Eyes

    private void look(Canvas c, float t, Mood mood, float eyes) {
        if (eyes <= 0) return;
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? leftX : rightX;
            int out = side == 0 ? -1 : 1; // away from the nose
            c.save();
            c.scale(eyes, eyes, x, eyeY);
            eye(c, x, eyeY, out, side, t, mood);
            c.restore();
        }
        if (pose.look == Look.CRY) for (int side = 0; side < 2; side++) tears(c, side == 0 ? leftX : rightX, t);
        if (section == Section.LIBRARY && !pose.bare) stroke(c, leftX + 4.5f, eyeY, rightX - 4.5f, eyeY, 1.1f);
    }

    private void eye(Canvas c, float x, float y, int out, int side, float t, Mood mood) {
        if (pose.look != null) {
            special(c, x, y, out, t);
            if (section == Section.LIBRARY && !pose.bare) ring(c, x, y + 0.4f, 4.5f);
            return;
        }
        if (section != Section.LIBRARY) {
            x += pose.gazeX * 1.6f;
            y += pose.gazeY * 1.2f;
        }
        boolean blink = t % 2.7f < 0.1f && mood == Mood.PLAIN || t % 5.4f > 5.2f;
        switch (section) {
            case ANIME:
                if (blink) {
                    stroke(c, x - 2.7f, y, x + 2.7f, y, 1.6f);
                    break;
                }
                oval(c, x, y, 3.3f, 4.1f, INK);
                oval(c, x - 1.1f, y - 1.6f, 1.35f, 1.35f, 0xFFFFFFFF);
                oval(c, x + 1.2f, y + 1.5f, 0.7f, 0.7f, 0xFFFFFFFF);
                break;
            case MOVIES:
                lid(c, x, y, blink ? 0.9f : side == 0 ? 0.5f : 0.36f, -0.6f);
                if (side == 0) stroke(c, x - 3.5f, y - 4.5f, x + 3.5f, y - 4.5f, 1.7f);
                else curve(c, x - 3.5f, y - 5.5f, 3.5f, -3, 7, 1.7f, INK);
                break;
            case SERIES:
                if (mood == Mood.ASLEEP) curve(c, x - 3, y, 3, 2.6f, 6, 1.5f, INK);
                else if (mood == Mood.STARTLED) oval(c, x, y, side == 0 ? 2 : 2.9f, side == 0 ? 2 : 3.6f, INK);
                else lid(c, x, y, blink ? 0.9f : side == 0 ? 0.5f : 0.44f, 0);
                curve(c, x - 3, y + 4.3f, 3, 1.7f, 6, 1.1f, 0xFF9A80C8);
                break;
            case SPORTS:
                oval(c, x - 0.4f * out, y + 0.5f, 2.3f, 2.7f, INK);
                stroke(c, x + 4 * out, y - 5.5f, x - 3.7f * out, y - 1.5f, 2.6f);
                break;
            case KIDS:
                if (mood == Mood.BROKEN) {
                    oval(c, x, y, 2, side == 1 && (int) (t * 12) % 3 == 0 ? 0.7f : 2, INK);
                    stroke(c, x + 3 * out, y - 4.6f, x - 3 * out, y - 5.9f, 1.4f);
                } else happy(c, x, y);
                break;
            case LIBRARY:
                lid(c, x, y, blink ? 0.9f : 0.42f, pose.gazeX != 0 ? 1.7f * pose.gazeX : 1.5f * sin(t * 1.1 + 1));
                if (!pose.bare) ring(c, x, y + 0.4f, 4.5f);
                stroke(c, x + 3.5f * out, y - 6.5f, x - 3 * out, y - 5.6f, 1.5f);
                break;
            default:
                if (mood == Mood.LOST) {
                    stroke(c, x - 2.5f, y - 2.5f, x + 2.5f, y + 2.5f, 1.8f);
                    stroke(c, x + 2.5f, y - 2.5f, x - 2.5f, y + 2.5f, 1.8f);
                } else if (mood == Mood.HAPPY) happy(c, x, y);
                else if (mood == Mood.WIDE) oval(c, x, y, 3.2f, 3.9f, INK);
                else {
                    oval(c, x, y, 2.4f, blink ? 0.4f : 3, INK);
                    stroke(c, x - 3, y - 5.5f, x + 3, y - 5.5f, 1.8f);
                }
                break;
        }
    }

    private void special(Canvas c, float x, float y, int out, float t) {
        float gx = pose.gazeX * 1.6f, gy = pose.gazeY * 1.2f;
        switch (pose.look) {
            case SHUT: curve(c, x - 3, y, 3, 2.6f, 6, 1.6f, INK); break;
            case HAPPY: happy(c, x, y); break;
            case BIG:
                oval(c, x, y, 4.6f, 5.4f, INK);
                oval(c, x - 1.4f + gx, y - 2 + gy, 1.9f, 1.9f, 0xFFFFFFFF);
                oval(c, x + 1.6f + gx, y + 1.9f + gy, 0.9f, 0.9f, 0xFFFFFFFF);
                break;
            case CRY:
                stroke(c, x + 3 * out, y + 1.4f, x - 3 * out, y - 0.6f, 1.8f);
                stroke(c, x + 3 * out, y - 4, x - 3 * out, y - 6, 1.4f);
                break;
            case ANGRY:
                oval(c, x - 0.4f * out + gx, y + 0.5f + gy, 2.3f, 2.7f, INK);
                stroke(c, x + 4 * out, y - 5.5f, x - 3.7f * out, y - 1.5f, 2.4f);
                break;
            case DIZZY:
                path.rewind();
                for (int i = 0; i <= 26; i++) {
                    float r = 0.16f * i, a = i * 0.5f + t * 9;
                    if (i == 0) path.moveTo(x, y);
                    else path.lineTo(x + r * sin(a), y + r * (float) Math.cos(a));
                }
                line.setStrokeWidth(1.1f);
                line.setColor(INK);
                c.drawPath(path, line);
                break;
            case SAD:
                oval(c, x + gx, y + gy, 2, 2, INK);
                stroke(c, x + 3 * out, y - 4.6f, x - 3 * out, y - 5.9f, 1.4f);
                break;
            case LIDS: lid(c, x, y, pose.lids, gx); break;
            case OPEN: oval(c, x + gx, y + gy, 2.9f, 3.6f, INK); break;
            default: break;
        }
    }

    private void tears(Canvas c, float x, float t) {
        fill.setColor(0xFF6CC5F5);
        c.drawRoundRect(x - 1.7f, eyeY + 1.6f, x + 1.7f, 56, 1.7f, 1.7f, fill);
        fill.setColor(0xFFC4EBFF);
        for (int i = 0; i < 4; i++) {
            float v = (t * 2.2f + i / 4f) % 1;
            c.drawRoundRect(x - 0.8f, eyeY + 3 + v * 30, x + 0.2f, eyeY + 7 + v * 30, 0.5f, 0.5f, fill);
        }
    }

    private void oval(Canvas c, float x, float y, float rx, float ry, int color) {
        fill.setColor(color);
        box.set(x - rx, y - ry, x + rx, y + ry);
        c.drawOval(box, fill);
    }

    private void ring(Canvas c, float x, float y, float r) {
        line.setStrokeWidth(1.1f);
        line.setColor(INK);
        c.drawCircle(x, y, r, line);
    }

    private void stroke(Canvas c, float x1, float y1, float x2, float y2, float width) {
        line.setStrokeWidth(width);
        line.setColor(INK);
        c.drawLine(x1, y1, x2, y2, line);
    }

    /** An arc that ends level with where it starts. */
    private void curve(Canvas c, float x, float y, float midX, float midY, float across, float width, int color) {
        path.rewind();
        path.moveTo(x, y);
        path.rQuadTo(midX, midY, across, 0);
        line.setStrokeWidth(width);
        line.setColor(color);
        c.drawPath(path, line);
    }

    private void happy(Canvas c, float x, float y) { curve(c, x - 3, y + 1, 3, -5, 6, 2, INK); }

    /** Half closed: the lid has the colour of the face. */
    private void lid(Canvas c, float x, float y, float closed, float aside) {
        oval(c, x + aside, y, 2.5f, 3.1f, INK);
        fill.setColor(face);
        c.drawRect(x - 4.2f, y - 4, x + 4.2f, y - 4.4f + 8 * closed, fill);
        stroke(c, x - 3.3f, y - 4 + 8 * closed, x + 3.3f, y - 4 + 8 * closed, 1.3f);
    }
}
