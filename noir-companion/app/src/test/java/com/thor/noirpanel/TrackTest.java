package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TrackTest {
    private static final Track.Marks MARKS = (kind, which) -> (kind == 'c' ? 10 : 20) + which;

    private static float at(String s, float t) { return Track.of(s, MARKS, 1).at(t); }

    @Test public void staysAndMoves() {
        assertEquals(5, at("5", 3), 0.001f);
        assertEquals(0, at("1:0,2:80", 0.5f), 0.001f);
        assertEquals(40, at("1:0,2:80", 1.5f), 0.001f);
        assertEquals(80, at("1:0,2:80", 9), 0.001f);
    }

    @Test public void swingsAndTurns() {
        assertEquals(13, at("10~3/1", 0.25f), 0.001f);
        assertEquals(7, at("10~3/1/.5", 0.25f), 0.001f);
        assertEquals(0, at("0^90", 0.5f), 0.001f);
        assertEquals(180, at("0^90", 3), 0.001f);
    }

    @Test public void marksAreTimes() {
        assertEquals(1, at("c1:1,p2+.5:3", 11), 0.001f);
        assertEquals(3, at("c1:1,p2+.5:3", 22.5f), 0.001f);
        assertEquals(10.5f, Track.time("c1-.5", MARKS), 0.001f);
    }

    /** Each one belongs to a phrase, and all its numbers can be read. */
    @Test public void theToldOnesAreWellWritten() throws Exception {
        Set<String> said = new HashSet<>();
        for (String l : Files.readAllLines(Paths.get("src/main/assets/frases.txt"), StandardCharsets.UTF_8)) {
            String[] f = l.split("\\|", 3);
            if (f.length > 2) said.add(f[1]);
        }
        Map<String, List<String>> told = Show.read(Files.readAllLines(Paths.get("src/main/assets/animaciones.txt"), StandardCharsets.UTF_8));
        assertEquals(162, told.size());
        for (String name : told.keySet()) {
            assertTrue(name, said.contains(name));
            for (String l : told.get(name)) for (String w : l.split(" "))
                if (w.matches("(x|y|r|s|a|w|h|sx|sy|up|gx|gy|mouth|tilt|lids)=.*")) Track.of(w.substring(w.indexOf('=') + 1), MARKS, 0);
        }
    }
}
