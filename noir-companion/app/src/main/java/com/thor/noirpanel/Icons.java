package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The sections' icons, drawn on a 48 × 48 grid. Each has a trick of its own to do. */
final class Icons {
    private static final float TURN = (float) (2 * Math.PI);

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path house = poly(24, 7.5f, 6, 23.5f, 11.5f, 23.5f, 11.5f, 40.5f, 36.5f, 40.5f, 36.5f, 23.5f, 42, 23.5f);
    private final Path pentagon = poly(24, 15.5f, 32, 21.3f, 29, 30.7f, 19, 30.7f, 16, 21.3f);
    private final Path stripes = poly(12, 9, 17, 18, 22, 18, 17, 9);
    private final Path ribbon = poly(10, 6, 38, 6, 38, 41.5f, 24, 31.5f, 10, 41.5f);
    private final Path diamond = poly(24, 12, 26.5f, 17, 24, 21, 21.5f, 17), nose = poly(24, 33, 21.5f, 31, 26.5f, 31);
    private final Path heart = new Path(), cat = new Path(), eye = new Path(), star = new Path();

    Icons() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        stripes.addPath(stripes, 12, 0);
        heart.moveTo(24, 36);
        heart.cubicTo(17, 31, 16, 28, 16, 25.5f);
        heart.cubicTo(16, 20.5f, 22.5f, 19.5f, 24, 23.7f);
        heart.cubicTo(25.5f, 19.5f, 32, 20.5f, 32, 25.5f);
        heart.cubicTo(32, 28, 31, 31, 24, 36);
        cat.moveTo(5, 5);
        cat.cubicTo(10, 6, 14, 9, 17, 12);
        cat.cubicTo(21.5f, 10.6f, 26.5f, 10.6f, 31, 12);
        cat.cubicTo(34, 9, 38, 6, 43, 5);
        cat.cubicTo(44, 12, 43, 18, 41, 22);
        cat.cubicTo(42, 31, 34, 43, 24, 43);
        cat.cubicTo(14, 43, 6, 31, 7, 22);
        cat.cubicTo(5, 18, 4, 12, 5, 5);
        eye.moveTo(12, 23);
        eye.cubicTo(16, 22, 19, 24, 20, 27);
        eye.cubicTo(16, 28, 13, 26, 12, 23);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5, r = i % 2 == 0 ? 7.5 : 3.2;
            float x = 24 + (float) (r * Math.sin(a)), y = 18 - (float) (r * Math.cos(a));
            if (i == 0) star.moveTo(x, y);
            else star.lineTo(x, y);
        }
        star.close();
    }

    private static Path poly(float... p) {
        Path path = new Path();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        return path;
    }

    /**
     * @param size  of the whole grid, around x, y
     * @param ink   the icon's colour
     * @param paper the colour of what is cut out of it
     * @param trick how far into its trick it is, from 0 to 1; both ends look the same
     */
    void draw(Canvas c, Section which, float x, float y, float size, int ink, int paper, float trick) {
        float hop = (float) Math.sin(Math.PI * trick), wag = (float) Math.sin(TURN * trick);
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 48, size / 48);
        fill.setColor(ink);
        switch (which) {
            case HOME:
                c.drawPath(house, fill);
                outline(c, house, ink, 3);
                fill.setColor(paper);
                scaled(c, heart, 24, 28, 1 + 0.25f * Math.abs(wag), 1 + 0.25f * Math.abs(wag));
                break;
            case LIVE:
                stroke(ink, 3.5f);
                c.save();
                c.rotate(10 * wag, 24, 13);
                c.drawLine(16, 5, 24, 13, line);
                c.drawLine(24, 13, 32, 5, line);
                c.restore();
                c.drawRoundRect(4, 13, 44, 41, 7, 7, fill);
                fill.setColor(paper);
                c.drawCircle(24, 27, 4, fill);
                stroke(paper, 3);
                float r = 10 + 2.5f * hop;
                c.drawArc(24 - r, 27 - r, 24 + r, 27 + r, -44, 88, false, line);
                c.drawArc(24 - r, 27 - r, 24 + r, 27 + r, 136, 88, false, line);
                break;
            case MOVIES:
                c.drawRoundRect(5, 20, 43, 43, 4, 4, fill);
                c.save();
                // Opens wide and snaps shut.
                c.rotate(trick < 0.6f ? -13 - 20 * (float) Math.sin(Math.PI / 2 * trick / 0.6f)
                        : trick < 0.75f ? -33 + 33 * (trick - 0.6f) / 0.15f : -13 * (trick - 0.75f) / 0.25f, 6, 19);
                c.drawRoundRect(5, 9, 43, 18, 2.5f, 2.5f, fill);
                fill.setColor(paper);
                c.drawPath(stripes, fill);
                c.restore();
                triangle(c, paper, 20, 26, 11);
                break;
            case SERIES:
                int alpha = ink >>> 24;
                fill.setAlpha(alpha / 2);
                c.drawRoundRect(13, 5 - 3 * hop, 35, 9 - 3 * hop, 2, 2, fill);
                fill.setAlpha(alpha * 3 / 4);
                c.drawRoundRect(9, 11 - 1.5f * hop, 39, 15.5f - 1.5f * hop, 2.2f, 2.2f, fill);
                fill.setAlpha(alpha);
                c.drawRoundRect(4, 18, 44, 43, 5, 5, fill);
                triangle(c, paper, 20, 24, 13);
                break;
            case SPORTS:
                c.translate(0, -5 * hop);
                c.rotate(360 * trick * trick * (3 - 2 * trick), 24, 24);
                c.drawCircle(24, 24, 19, fill);
                fill.setColor(paper);
                c.drawPath(pentagon, fill);
                stroke(paper, 2.8f);
                line.setStrokeCap(Paint.Cap.BUTT);
                for (int i = 0; i < 5; i++) {
                    c.drawLine(24, 16, 24, 6, line);
                    c.rotate(72, 24, 24);
                }
                line.setStrokeCap(Paint.Cap.ROUND);
                break;
            case ANIME:
                c.rotate(9 * wag, 24, 40);
                c.drawPath(cat, fill);
                fill.setColor(paper);
                stroke(paper, 1.8f);
                c.drawPath(diamond, fill);
                c.drawPath(nose, fill);
                for (int side = 0; side < 2; side++) {
                    scaled(c, eye, 16, 25, 1, blink(trick));
                    c.drawLine(8, 31, 15, 31.5f, line);
                    c.drawLine(10, 35, 16, 34, line);
                    c.scale(-1, 1, 24, 24);
                }
                break;
            case KIDS:
                c.rotate(10 * wag, 24, 42);
                c.drawCircle(11, 12, 7, fill);
                c.drawCircle(37, 12, 7, fill);
                c.drawCircle(24, 26, 17.5f, fill);
                fill.setColor(paper);
                float open = 2.4f * blink(trick);
                c.drawOval(15.1f, 23 - open, 19.9f, 23 + open, fill);
                c.drawOval(28.1f, 23 - open, 32.9f, 23 + open, fill);
                c.drawOval(17, 26.5f, 31, 37.5f, fill);
                fill.setColor(ink);
                c.drawOval(21.4f, 28.4f, 26.6f, 32.2f, fill);
                break;
            case LIBRARY:
                c.drawPath(ribbon, fill);
                outline(c, ribbon, ink, 4);
                fill.setColor(paper);
                c.rotate(72 * trick, 24, 18);
                scaled(c, star, 24, 18, 1 + 0.3f * hop, 1 + 0.3f * hop);
                break;
            default:
                c.translate(4 * wag, 4 * ((float) Math.cos(TURN * trick) - 1));
                stroke(ink, 5.5f);
                c.drawCircle(20, 20, 13, line);
                stroke(ink, 7);
                c.drawLine(31, 31, 41, 41, line);
                stroke(ink, 2.5f);
                c.drawArc(12.5f, 12.5f, 27.5f, 27.5f, 185, 75, false, line);
                break;
        }
        c.restore();
    }

    /** Open, and shut twice along the trick. */
    private static float blink(float trick) {
        return 1 - 0.9f * (float) Math.pow(Math.abs(Math.sin(TURN * trick)), 6);
    }

    private void stroke(int color, float width) {
        line.setColor(color);
        line.setStrokeWidth(width);
    }

    /** Rounds the corners. */
    private void outline(Canvas c, Path p, int color, float width) {
        stroke(color, width);
        c.drawPath(p, line);
    }

    private void triangle(Canvas c, int color, float x, float y, float h) {
        fill.setColor(color);
        c.drawPath(poly(x, y, x + h * 0.88f, y + h / 2, x, y + h), fill);
    }

    private void scaled(Canvas c, Path p, float x, float y, float sx, float sy) {
        c.save();
        c.scale(sx, sy, x, y);
        c.drawPath(p, fill);
        c.restore();
    }
}
