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

    private Backdrop.Shot film(boolean clear, long t) {
        return b.next(on(Showing.Mode.MOVIE, "x"), false, false, clear, t);
    }

    @Test public void theCoverGivesWayToAFrameOfTheVideo() {
        assertEquals(COVER, page(0));
        b.took(COVER, "a medias");
        assertEquals(NONE, page(500));
        assertEquals(COVER, page(1600));
        b.took(COVER, "carátula");
        assertNull(b.shown());
        assertEquals(NONE, b.next(Showing.BROWSING, false, false, true, 2000)); // loading
        assertEquals(NONE, film(true, 3000));
        assertEquals("carátula", b.shown());
        assertEquals(FRAME, film(true, 5000));
        b.took(FRAME, "uno");
        assertEquals("uno", b.shown());
        for (long t = 6500; t < 65_000; t += 1500) assertEquals(NONE, film(true, t));
        assertEquals(FRAME, film(true, 65_500));
        b.took(FRAME, null); // a dark scene: the last one stays
        assertEquals("uno", b.shown());
        assertEquals(COVER, page(70_000));
        assertNull(b.shown());
    }

    @Test public void leavingThePageForgetsItsCover() {
        page(0);
        b.took(COVER, "otra");
        page(1600);
        sections(2000);
        b.took(COVER, "llega tarde");
        film(true, 3000);
        assertNull(b.shown());
    }

    @Test public void framesNeverShowTheControls() {
        for (long t = 0; t < 30_000; t += 1500) assertEquals(NONE, film(false, t));
        assertEquals(NONE, film(true, 30_000)); // still fading out
        assertEquals(FRAME, film(true, 31_000));
    }

    @Test public void givesUpOnVideoThatIsAlwaysBlack() {
        int taken = 0;
        for (long t = 0; t < 200_000; t += 1500) {
            if (film(true, t) == FRAME) taken++;
            b.took(FRAME, null);
        }
        assertEquals(10, taken);
    }

    @Test public void anotherChannelGetsItsOwnFrame() {
        b.next(on(Showing.Mode.LIVE, "Uno"), false, false, true, 0);
        assertEquals(FRAME, b.next(on(Showing.Mode.LIVE, "Uno"), false, false, true, 3000));
        b.took(FRAME, "uno");
        assertEquals(NONE, b.next(on(Showing.Mode.LIVE, "Dos"), false, false, false, 20_000));
        assertEquals("uno", b.shown());
        assertEquals(NONE, b.next(on(Showing.Mode.LIVE, "Dos"), false, false, true, 22_000));
        assertEquals(FRAME, b.next(on(Showing.Mode.LIVE, "Dos"), false, false, true, 23_000));
        b.took(FRAME, "dos");
        assertEquals("dos", b.shown());
    }
}
