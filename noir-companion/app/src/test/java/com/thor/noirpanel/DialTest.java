package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DialTest {
    @Test public void turnsClockwiseFromTheTop() {
        assertEquals(0, Dial.fraction(0, -10), 0.001f);
        assertEquals(0.25f, Dial.fraction(10, 0), 0.001f);
        assertEquals(0.5f, Dial.fraction(0, 10), 0.001f);
        assertEquals(0.75f, Dial.fraction(-10, 0), 0.001f);
    }

    @Test public void draggingStopsAtBothEnds() {
        assertEquals(0.6f, Dial.drag(0.5f, 0.6f), 0);
        assertEquals(1, Dial.drag(0.98f, 0.02f), 0);
        assertEquals(1, Dial.drag(1, 0.05f), 0);
        assertEquals(0.97f, Dial.drag(1, 0.97f), 0);
        assertEquals(0, Dial.drag(0.01f, 0.99f), 0);
    }

    @Test public void everyPlaceHasItsPurpose() {
        assertEquals(Dial.Zone.PLAY, Dial.zone(10, 10, 60, 120, 25, true));
        assertEquals(Dial.Zone.RING, Dial.zone(0, -110, 60, 120, 25, true));
        assertEquals(Dial.Zone.NONE, Dial.zone(0, -110, 60, 120, 25, false));
        assertEquals(Dial.Zone.LEFT, Dial.zone(-180, 40, 60, 120, 25, true));
        assertEquals(Dial.Zone.RIGHT, Dial.zone(180, -90, 60, 120, 25, true));
    }

    @Test public void springsOvershootAndSettle() {
        Spring s = new Spring(0, 200, 0.6f);
        s.target = 1;
        float top = 0;
        int frames = 0;
        while (s.step(0.016f) && frames < 1000) {
            top = Math.max(top, s.value);
            frames++;
        }
        assertTrue(top > 1.05f && top < 1.6f);
        assertTrue(frames < 180);
        assertEquals(1, s.value, 0);
        assertFalse(s.step(0.5f));
    }
}
