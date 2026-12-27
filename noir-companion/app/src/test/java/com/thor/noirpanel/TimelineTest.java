package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TimelineTest {
    private static final long HOUR = 3_600_000;

    @Test public void keepsCountingWhileTheControlsAreHidden() {
        Timeline t = Timeline.read(null, 60_000, HOUR, 0);
        assertEquals(90_000, t.positionAt(30_000));
        assertEquals(HOUR, t.positionAt(2 * HOUR));
    }

    @Test public void noticesPauseAndResume() {
        Timeline t = Timeline.read(null, 60_000, HOUR, 0);
        t = Timeline.read(t, 60_000, HOUR, 500);
        assertTrue(t.playing); // too soon to tell
        t = Timeline.read(t, 60_000, HOUR, 1600);
        assertFalse(t.playing);
        assertEquals(60_000, t.positionAt(100_000));
        t = Timeline.read(t, 61_000, HOUR, 102_600); // long gap: position taken, state kept
        assertFalse(t.playing);
        t = Timeline.read(t, 62_700, HOUR, 104_300);
        assertTrue(t.playing);
    }

    @Test public void jumpsDoNotLookLikePauses() {
        Timeline t = Timeline.read(null, 600_000, HOUR, 0);
        t = Timeline.read(t, 590_000, HOUR, 2000);
        assertTrue(t.playing);
        assertEquals(590_000, t.positionAt(2000));
        t = Timeline.read(t, 1_200_000, HOUR, 4000);
        assertTrue(t.playing);
    }

    @Test public void pressesInThePanelCountAtOnce() {
        Timeline t = Timeline.read(null, 60_000, HOUR, 0).toggled(1000);
        assertFalse(t.playing);
        assertEquals(61_000, t.positionAt(9000));
        assertEquals(HOUR, t.movedTo(2 * HOUR, 9000).positionAt(9000));
    }

    @Test public void anotherVideoStartsAfresh() {
        Timeline t = Timeline.read(null, 60_000, HOUR, 0).toggled(0);
        t = Timeline.read(t, 1000, 2 * HOUR, 500);
        assertTrue(t.playing);
        assertEquals(2 * HOUR, t.duration);
    }

    @Test public void clock() {
        assertEquals("00:00", Timeline.clock(-5));
        assertEquals("09:05", Timeline.clock(545_900));
        assertEquals("1:02:03", Timeline.clock(3_723_000));
    }
}
