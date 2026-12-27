package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/** The bubble where a line gets written, letter by letter. Measured in the units of {@link Act}. */
final class Speech {
    private static final float LEFT = 24, TOP = 90, WIDTH = 280, INSIDE = 238, START_S = 0.3f;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Section section;
    private final Spring size = new Spring(0, 260, 0.35f);

    private Script.Line line;
    private List<String> rows = new ArrayList<>();
    private float age, letter;
    private int length;

    Speech(Section section) {
        this.section = section;
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setColor(0xFF1C1C22);
    }

    void say(Script.Line line) {
        this.line = line;
        age = 0;
        size.value = 0;
        size.target = 1;
        // As big as it fits.
        for (letter = section == Section.SPORTS ? 27 : 25; letter > 17; letter -= 1) {
            text.setTextSize(letter);
            rows = wrap(line.text);
            boolean fits = rows.size() <= 6;
            for (String r : rows) fits &= text.measureText(r) <= INSIDE;
            if (fits) break;
        }
        length = 0;
        for (String r : rows) length += r.length();
    }

    /** Changes of channel, marked with a bar, begin a row. */
    private List<String> wrap(String s) {
        List<String> out = new ArrayList<>();
        for (String part : s.split(" / ")) {
            String row = "";
            for (String word : part.split(" ")) {
                String longer = row.isEmpty() ? word : row + " " + word;
                if (!row.isEmpty() && text.measureText(longer) > INSIDE) {
                    out.add(row);
                    row = word;
                } else row = longer;
            }
            out.add(row);
        }
        return out;
    }

    void hush() { size.target = 0; }

    /** Without animations: all said at once. */
    void settle(float dt) {
        size.settle();
        if (line != null) age = Math.max(age, START_S + length / pace() + dt);
    }

    Script.Line line() { return line; }

    boolean silent() { return line == null; }

    /** Letters per second. */
    private float pace() {
        switch (section) {
            case ANIME: return 24;
            case SPORTS: return 21;
            case LIVE: return 18;
            case KIDS: return 15;
            case SERIES: return 14;
            case LIBRARY: return 13;
            default: return 12;
        }
    }

    /** From 0 to 1, how much of it is said. */
    float said() { return line == null ? 1 : Math.max(0, Math.min(1, (age - START_S) * pace() / Math.max(1, length))); }

    boolean talking() { return line != null && age > START_S && said() < 1; }

    /** Seconds since the last letter. */
    float after() { return Math.max(0, age - START_S - length / pace()); }

    /** Enough to read it again without hurry. */
    float stays() { return 2.8f + length * 0.045f; }

    /** What comes out of the mouth right now, to know how to say it. */
    int at() { return line == null ? 0 : Math.round(said() * line.text.length()); }

    boolean step(float dt) {
        if (line == null) return false;
        age += dt;
        boolean moving = size.step(dt);
        if (size.target == 0 && size.value < 0.03f) line = null;
        return moving || talking();
    }

    /** Where the middle of the bubble is, to turn it. */
    float x() { return LEFT + WIDTH / 2; }

    float y() { return TOP + 17 + rows.size() * letter * 0.62f; }

    void draw(Canvas c, float seconds, float alpha) {
        if (line == null || size.value <= 0) return;
        float h = 34 + rows.size() * letter * 1.24f;
        float grown = Math.max(0, size.value) * alpha;
        c.save();
        c.scale(grown, grown, LEFT + WIDTH, TOP + h + 34); // out of the mouth
        if (section == Section.SPORTS && talking()) c.translate(2.5f * (float) Math.sin(seconds * 55), 0);
        path.rewind();
        path.addRoundRect(LEFT, TOP, LEFT + WIDTH, TOP + h, 26, 26, Path.Direction.CW);
        Path tail = new Path();
        tail.moveTo(LEFT + 226, TOP + h - 4);
        tail.lineTo(LEFT + 270, TOP + h + 34);
        tail.lineTo(LEFT + 176, TOP + h - 4);
        tail.close();
        path.op(tail, Path.Op.UNION);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeJoin(Paint.Join.ROUND);
        fill.setStrokeWidth(7);
        fill.setColor(section.main);
        c.drawPath(path, fill);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFFFFFFF);
        c.drawPath(path, fill);
        text.setTextSize(letter);
        int left = Math.round(said() * length);
        float y = TOP + 16 + letter;
        for (String r : rows) {
            if (left <= 0) break;
            c.drawText(r, 0, Math.min(left, r.length()), LEFT + 22, y, text);
            left -= r.length();
            y += letter * 1.24f;
        }
        c.restore();
    }
}
