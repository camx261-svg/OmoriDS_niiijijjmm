package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class ScriptTest {
    private static final Path LINES = Paths.get("src/main/assets/frases.txt");

    private static List<String> lines() throws Exception { return Files.readAllLines(LINES, StandardCharsets.UTF_8); }

    private static Script script() throws Exception { return new Script(lines(), new Random(7)); }

    @Test public void everySectionButHomeAndSearchSpeaks() throws Exception {
        Script s = script();
        for (Section x : Section.values()) assertEquals(x != Section.HOME && x != Section.SEARCH, s.speaks(x));
    }

    @Test public void nothingRepeatsUntilAllIsSaid() throws Exception {
        Script s = script();
        Set<String> seen = new HashSet<>();
        String last = "";
        int plain = 0;
        while (true) {
            Script.Line l = s.next(Section.SPORTS, false, false);
            assertFalse(l.text.equals(last));
            last = l.text;
            if (!l.stunt.isEmpty()) continue;
            if (!seen.add(l.text)) break;
            plain++;
        }
        // All by day without a stunt, straight from the file.
        int expected = 0;
        boolean here = false;
        for (String l : lines()) {
            if (l.startsWith("@")) here = l.equals("@SPORTS");
            else if (here && l.startsWith("d||")) expected++;
        }
        assertTrue(expected > 30);
        assertEquals(expected, plain);
    }

    @Test public void stuntsAreRare() throws Exception {
        Script s = script();
        int stunts = 0;
        for (int i = 0; i < 8000; i++) if (!s.next(Section.ANIME, false, false).stunt.isEmpty()) stunts++;
        assertEquals(1000, stunts, 120);
    }

    @Test public void nightAndBoredomHaveTheirOwn() throws Exception {
        Script s = script();
        int night = 0;
        for (int i = 0; i < 400; i++) {
            assertEquals('d', s.next(Section.KIDS, false, false).when);
            if (s.next(Section.KIDS, true, false).when == 'n') night++;
        }
        assertTrue("" + night, night > 60 && night < 140);
        assertEquals('z', s.next(Section.KIDS, false, true).when);
        assertTrue(Script.isNight(3));
        assertFalse(Script.isNight(5));
        assertFalse(Script.isNight(23));
    }

    @Test public void moodsFollowTheWords() {
        String s = "Yo controlo. Uno más y ya… zzz… ¡¿QUIÉN MURIÓ?!";
        assertEquals(Cast.Mood.PLAIN, Cast.mood(Section.SERIES, s, 10));
        assertEquals(Cast.Mood.ASLEEP, Cast.mood(Section.SERIES, s, 30));
        assertEquals(Cast.Mood.STARTLED, Cast.mood(Section.SERIES, s, s.length()));
        assertEquals(Cast.Mood.PLAIN, Cast.mood(Section.SERIES, "Aventó la pizza", 15));
        assertEquals(Cast.Mood.HAPPY, Cast.mood(Section.KIDS, "¡Hola! …Ayuda.", 6));
        assertEquals(Cast.Mood.BROKEN, Cast.mood(Section.KIDS, "¡Hola! …Ayuda.", 9));
        String z = "Uno / dos / tres";
        assertEquals(Cast.Mood.PLAIN, Cast.mood(Section.LIVE, z, 1));
        assertEquals(Cast.Mood.LOST, Cast.mood(Section.LIVE, z, 4));
        assertEquals(Cast.Mood.HAPPY, Cast.mood(Section.LIVE, z, 8));
        assertEquals(Cast.Mood.WIDE, Cast.mood(Section.LIVE, z, z.length()));
    }
}
