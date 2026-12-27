package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class DetectorTest {
    private static final long AREA = 1920L * 1080;
    private final Detector detector = new Detector();

    /** Labelled buttons in a line at the given height. */
    private static List<UiNode> buttons(int y, String... labels) {
        List<UiNode> out = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            out.add(new UiNode(null, "", labels[i], true, 100 + i * 200, y, 260 + i * 200, y + 80, null));
        }
        return out;
    }

    private static List<UiNode> menu() { return buttons(980, Finder.NAV); }

    private static List<UiNode> hidden() {
        return Collections.singletonList(new UiNode(null, "", "", true, 0, 0, 1920, 1080, null));
    }

    private static List<UiNode> player(String title, String... labels) {
        List<UiNode> out = buttons(900, labels);
        out.add(new UiNode(null, "", "Volver", true, 40, 40, 120, 120, null));
        out.add(new UiNode(null, title, "", false, 140, 40, 900, 80, null));
        out.add(new UiNode(null, "Segunda línea", "", false, 140, 84, 900, 116, null));
        return out;
    }

    private Showing see(List<UiNode> nodes) { return detector.observe(nodes, true, AREA); }

    @Test public void tellsTheThreeKindsApart() {
        Showing film = see(player("Una película", "-10s", "+10s", "Subtítulos", "Audio"));
        assertEquals(Showing.Mode.MOVIE, film.mode);
        assertEquals("Una película", film.title);
        assertEquals(Arrays.asList("Audio", "Subtítulos"), film.options);
        assertEquals(Showing.Mode.SERIES, see(player("Serie", "-10s", "+10s", "Episodios")).mode);
        assertEquals(Showing.Mode.LIVE, see(player("Canal", "Ant", "Sig", "Canales")).mode);
    }

    @Test public void remembersWhileControlsAreHidden() {
        Showing film = see(player("Una película", "-10s", "+10s"));
        for (int i = 0; i < 5; i++) assertEquals(film, see(hidden()));
    }

    @Test public void playerMenusDoNotChangeAnything() {
        Showing film = see(player("Una película", "-10s", "+10s"));
        assertEquals(film, see(buttons(400, "Español", "English", "Desactivados")));
    }

    @Test public void unknownVideoGetsBasicControlsOnceSettled() {
        see(menu());
        assertEquals(Showing.Mode.BROWSING, see(hidden()).mode);
        assertEquals(Showing.Mode.PLAYER, see(hidden()).mode);
    }

    @Test public void leavingTheVideoForgetsIt() {
        see(player("Una película", "-10s", "+10s"));
        assertEquals(Showing.BROWSING, see(menu()));
        see(player("Una película", "-10s", "+10s"));
        List<UiNode> page = buttons(400, "Reproducir", "Descargar", "Guardar");
        page.add(new UiNode(null, "SINOPSIS", "", false, 100, 600, 400, 640, null));
        assertEquals(Showing.BROWSING, see(page));
    }

    @Test public void closingNoirTvReturnsToSections() {
        Showing film = see(player("Una película", "-10s", "+10s"));
        List<UiNode> none = Collections.emptyList();
        assertEquals(film, detector.observe(none, false, 0));
        assertEquals(Showing.BROWSING, detector.observe(none, false, 0));
    }

    @Test public void episodesOnASeriesPageAreNotAPlayer() {
        List<UiNode> page = buttons(400, "Reproducir", "Episodios", "Volver");
        assertEquals(Showing.BROWSING, see(page));
        assertTrue(Finder.infoPage(page));
    }
}
