package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** What the characters say, from assets/frases.txt. None repeats until all of its kind have been said. */
final class Script {
    static final class Line {
        final String text, stunt; // the stunt is "" for the ordinary ones
        final char when; // d: any time, n: late at night, z: nobody has touched anything for long

        Line(char when, String stunt, String text) {
            this.when = when;
            this.stunt = stunt;
            this.text = text;
        }
    }

    /** One in this many has a stunt: rare enough to be a surprise. */
    static final int STUNT_EVERY = 8;
    private static final int NIGHT_EVERY = 4;

    private static final class Deck {
        final List<Line> all = new ArrayList<>();
        private final List<Line> left = new ArrayList<>();
        private Line last;

        Line deal(Random random) {
            if (left.isEmpty()) {
                left.addAll(all);
                Collections.shuffle(left, random);
                // Not the same one twice in a row, either.
                if (left.size() > 1 && left.get(left.size() - 1) == last) Collections.swap(left, 0, left.size() - 1);
            }
            return last = left.remove(left.size() - 1);
        }
    }

    private static final class Part { final Deck plain = new Deck(), stunts = new Deck(), night = new Deck(), bored = new Deck(); }

    private final Map<Section, Part> parts = new EnumMap<>(Section.class);
    private final Random random;

    Script(Iterable<String> lines, Random random) {
        this.random = random;
        Part part = null;
        for (String line : lines) {
            if (line.isEmpty() || line.charAt(0) == '#') continue;
            if (line.charAt(0) == '@') {
                parts.put(Section.valueOf(line.substring(1)), part = new Part());
                continue;
            }
            String[] f = line.split("\\|", 3);
            if (part == null || f.length < 3) throw new IllegalArgumentException(line);
            Line l = new Line(f[0].charAt(0), f[1], f[2]);
            (l.when == 'n' ? part.night : l.when == 'z' ? part.bored : l.stunt.isEmpty() ? part.plain : part.stunts).all.add(l);
        }
    }

    boolean speaks(Section section) { return parts.containsKey(section); }

    /** @param bored nobody has touched anything for long */
    Line next(Section section, boolean night, boolean bored) {
        Part p = parts.get(section);
        if (bored && !p.bored.all.isEmpty()) return p.bored.deal(random);
        if (night && !p.night.all.isEmpty() && random.nextInt(NIGHT_EVERY) == 0) return p.night.deal(random);
        boolean stunt = !p.stunts.all.isEmpty() && random.nextInt(STUNT_EVERY) == 0;
        return (stunt ? p.stunts : p.plain).deal(random);
    }

    static boolean isNight(int hour) { return hour < 5; }
}
