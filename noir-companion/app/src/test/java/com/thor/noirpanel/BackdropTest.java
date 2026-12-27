package com.thor.noirpanel;

import static com.thor.noirpanel.Backdrop.Shot.COVER;
import static com.thor.noirpanel.Backdrop.Shot.FRAME;
import static com.thor.noirpanel.Backdrop.Shot.NONE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Collections;

public class BackdropTest {
    private final Backdrop<String> b = new Backdrop<>();

    private static Showing on(Showing.Mode mode, String title) {
        return new Showing(mode, title, Collections.emptyList());
    }

    private Backdrop.Shot page(long t) { return b.next(Showing.BROWSING, false, true, true, t); }

    private Backdrop.Shot sections(long t) { return b.next(Showing.BROWSING, true, false, true, t); }

    @Test public void coverOfThePageStaysWhilePlaying() {
        assertEquals(COVER, page(0));
        b.took(COVER, "a medias");
        assertEquals(NONE, page(500));
        assertEquals(COVER, page(1600));
        b.took(COVER, "carátula");
        assertNull(b.shown());
        assertEquals(NONE, b.next(Showing.BROWSING, false, false, true, 2000)); // loading
        for (long t = 3000; t < 30_000; t += 1500) {
            assertEquals(NONE, b.next(on(Showing.Mode.SERIES, "T1:E" + t), false, false, true, t));
            assertEquals("carátula", b.shown());
        }
        assertEquals(COVER, page(31_000));
        assertNull(b.shown());
    }

    @Test public void leavingThePageForgetsItsCover() {
        page(0);
        b.took(COVER, "otra");
        page(1600);
        sections(2000);
        b.took(COVER, "llega tarde");
        b.next(on(Showing.Mode.MOVIE, "x"), false, false, true, 3000);
        assertNull(b.shown());
    }

    @Test public void withoutCoverAFrameIsTakenOnceItIsClear() {
        Showing film = on(Showing.Mode.MOVIE, "x");
        assertEquals(NONE, b.next(film, false, false, false, 0));
        assertEquals(NONE, b.next(film, false, false, false, 4000));
        assertEquals(FRAME, b.next(film, false, false, true, 5000));
        b.took(FRAME, null); // black
        assertEquals(NONE, b.next(film, false, false, true, 6000));
        assertEquals(FRAME, b.next(film, false, false, false, 9500)); // waited long enough
        b.took(FRAME, "fotograma");
        assertEquals("fotograma", b.shown());
        assertEquals(NONE, b.next(film, false, false, true, 60_000));
    }

    @Test public void givesUpOnVideoThatIsAlwaysBlack() {
        int taken = 0;
        for (long t = 0; t < 200_000; t += 1500) {
            if (b.next(Showing.PLAYER, false, false, true, t) == FRAME) taken++;
            b.took(FRAME, null);
        }
        assertEquals(10, taken);
    }

    @Test public void anotherChannelGetsItsOwnFrame() {
        b.next(on(Showing.Mode.LIVE, "Uno"), false, false, true, 0);
        assertEquals(FRAME, b.next(on(Showing.Mode.LIVE, "Uno"), false, false, true, 3000));
        b.took(FRAME, "uno");
        assertEquals(NONE, b.next(on(Showing.Mode.LIVE, "Dos"), false, false, true, 20_000));
        assertEquals("uno", b.shown());
        assertEquals(FRAME, b.next(on(Showing.Mode.LIVE, "Dos"), false, false, true, 23_000));
        b.took(FRAME, "dos");
        assertEquals("dos", b.shown());
    }
}
