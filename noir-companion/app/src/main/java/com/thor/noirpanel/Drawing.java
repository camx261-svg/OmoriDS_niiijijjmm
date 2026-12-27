package com.thor.noirpanel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A picture made of shapes, read from assets/dibujos.txt. */
final class Drawing {
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z]|[-+]?(?:\\d*\\.\\d+|\\d+)");

    private static final class Shape { char kind; char ink; int color, alpha = 255; float width, x, y; String text; Path path; }

    private final List<Shape> shapes = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Drawing() {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    static Map<String, Drawing> read(Iterable<String> lines) {
        Map<String, Drawing> all = new HashMap<>();
        Drawing now = null;
        for (String line : lines) {
            if (line.isEmpty() || line.charAt(0) == '#') continue;
            if (line.charAt(0) == '@') all.put(line.substring(1), now = new Drawing());
            else if (now != null) now.shapes.add(shape(line));
        }
        return all;
    }

    private static Shape shape(String line) {
        Shape s = new Shape();
        s.kind = line.charAt(0);
        String rest = line.substring(2);
        if (s.kind != 'c') {
            String[] parts = rest.split(" ", 2);
            String[] color = parts[0].split("/");
            s.ink = color[0].charAt(0);
            if (s.ink == '#') s.color = Integer.parseInt(color[0].substring(1), 16);
            if (color.length > 1) s.alpha = Integer.parseInt(color[1], 16);
            rest = parts[1];
        }
        if (s.kind == 's') {
            String[] parts = rest.split(" ", 2);
            s.width = Float.parseFloat(parts[0]);
            rest = parts[1];
        }
        if (s.kind == 't') {
            String[] parts = rest.split(" ", 4);
            s.width = Float.parseFloat(parts[0]);
            s.x = Float.parseFloat(parts[1]);
            s.y = Float.parseFloat(parts[2]);
            s.text = parts[3];
        } else s.path = path(rest);
        return s;
    }

    /** Only with the commands M, L, H, V, Q, C and Z. */
    private static Path path(String d) {
        Path p = new Path();
        Matcher m = TOKEN.matcher(d);
        List<String> t = new ArrayList<>();
        while (m.find()) t.add(m.group());
        char command = 'M';
        float x = 0, y = 0;
        float[] v = new float[6];
        for (int i = 0; i < t.size(); ) {
            if (Character.isLetter(t.get(i).charAt(0))) command = t.get(i++).charAt(0);
            int n = command == 'C' ? 6 : command == 'Q' ? 4 : command == 'M' || command == 'L' ? 2 : command == 'Z' ? 0 : 1;
            for (int k = 0; k < n; k++) v[k] = Float.parseFloat(t.get(i++));
            switch (command) {
                case 'M': p.moveTo(v[0], v[1]); break;
                case 'L': p.lineTo(v[0], v[1]); break;
                case 'H': p.lineTo(v[0], y); break;
                case 'V': p.lineTo(x, v[0]); break;
                case 'Q': p.quadTo(v[0], v[1], v[2], v[3]); break;
                case 'C': p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
                case 'Z': p.close(); break;
                default: throw new IllegalArgumentException(d);
            }
            if (command == 'H') x = v[0];
            else if (command == 'V') y = v[0];
            else if (n > 1) {
                x = v[n - 2];
                y = v[n - 1];
            }
            if (command == 'M') command = 'L'; // for what follows without a command
        }
        return p;
    }

    /** @param paper the colour of what is cut out; 0 to leave a hole, on a layer of its own */
    void draw(Canvas c, int ink, int paper) {
        int saved = c.save();
        for (Shape s : shapes) {
            if (s.kind == 'c') {
                c.clipPath(s.path);
                continue;
            }
            int color = s.ink == 'F' ? ink : s.ink == 'K' ? paper : 0xFF000000 | s.color;
            boolean hole = s.ink == 'K' && paper == 0;
            paint.setColor(hole ? 0xFF000000 : color);
            paint.setAlpha(paint.getAlpha() * s.alpha / 255);
            paint.setXfermode(hole ? new PorterDuffXfermode(PorterDuff.Mode.DST_OUT) : null);
            paint.setStyle(s.kind == 's' ? Paint.Style.STROKE : Paint.Style.FILL);
            if (s.kind == 't') {
                paint.setTextSize(s.width);
                c.drawText(s.text, s.x, s.y, paint);
            } else {
                paint.setStrokeWidth(s.width);
                c.drawPath(s.path, paint);
            }
        }
        c.restoreToCount(saved);
    }
}
