package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class FinderTest {
    private static final long SCREEN = 1920L * 1080;
    private final List<UiNode> nodes = new ArrayList<>();
    private final UiNode root = add(null, "", "", false, 0, 0, 1920, 1080);

    private UiNode add(UiNode parent, String text, String desc, boolean click, int l, int t, int r, int b) {
        UiNode n = new UiNode(parent, text, desc, click, l, t, r, b, null);
        nodes.add(n);
        return n;
    }

    /** Compose style: an unlabelled clickable box holding an icon with the description. */
    private UiNode iconButton(String desc, int l, int t, int r, int b) {
        UiNode box = add(root, "", "", true, l, t, r, b);
        add(box, "", desc, false, l + 10, t + 10, r - 10, b - 10);
        return box;
    }

    private UiNode[] navBar() {
        UiNode[] out = new UiNode[Finder.NAV.length];
        for (int i = 0; i < out.length; i++) out[i] = iconButton(Finder.NAV[i], 400 + i * 200, 980, 580 + i * 200, 1060);
        return out;
    }

    @Test public void navIgnoresHeadingsWithTheSameName() {
        UiNode heading = add(root, "Series", "", true, 40, 300, 300, 360);
        UiNode[] bar = navBar();
        assertSame(bar[3], Finder.nav(nodes, "Series"));
        assertSame(heading, Finder.byLabel(nodes, "Series"));
        assertTrue(Finder.browsing(nodes));
    }

    @Test public void headingAloneIsNotNavigation() {
        add(root, "Series", "", true, 40, 300, 300, 360);
        assertNull(Finder.nav(nodes, "Series"));
        assertFalse(Finder.browsing(nodes));
    }

    @Test public void sheetEntryIsTheOneBelowTheTitle() {
        add(root, "Deportes", "", true, 40, 100, 300, 160);
        assertNull(Finder.inSheet(nodes, "Deportes"));
        add(root, "Explorar secciones", "", false, 40, 600, 500, 640);
        UiNode card = add(root, "", "", true, 40, 660, 900, 800);
        add(card, "Deportes", "", false, 100, 700, 300, 740);
        assertSame(card, Finder.inSheet(nodes, "Deportes"));
        assertNull(Finder.inSheet(nodes, "Anime"));
    }

    @Test public void playIsBetweenSeekButtons() {
        add(root, "", "", true, 0, 0, 1920, 1080); // tap layer over the whole video
        iconButton("-10s", 700, 500, 800, 600);
        UiNode play = iconButton("", 900, 480, 1020, 620);
        iconButton("+10s", 1120, 500, 1220, 600);
        assertSame(play, Finder.playPause(nodes));
    }

    @Test public void playIsBetweenChannelButtonsWhenLive() {
        iconButton("Ant", 700, 500, 800, 600);
        UiNode play = iconButton("", 900, 480, 1020, 620);
        iconButton("Sig", 1120, 500, 1220, 600);
        assertSame(play, Finder.playPause(nodes));
    }

    @Test public void playIsNotGuessedWhenItIsMissing() {
        add(root, "", "", true, 0, 0, 1920, 1080);
        iconButton("-10s", 700, 500, 800, 600);
        iconButton("+10s", 1120, 500, 1220, 600);
        assertNull(Finder.playPause(nodes));
    }

    @Test public void onlyABareScreenCountsAsHiddenPlayer() {
        add(root, "", "", true, 0, 0, 1920, 1080);
        assertTrue(Finder.looksLikeHiddenPlayer(nodes, SCREEN));
        iconButton("Reproducir", 100, 700, 400, 780);
        iconButton("Mi colección", 420, 700, 700, 780);
        assertFalse(Finder.looksLikeHiddenPlayer(nodes, SCREEN));
    }

    @Test public void visibleControlsAreNotTappedAway() {
        iconButton("Bloquear pantalla", 1700, 40, 1780, 120);
        assertFalse(Finder.looksLikeHiddenPlayer(nodes, SCREEN));
    }

    @Test public void lockedScreenIsRecognised() {
        assertFalse(Finder.locked(nodes));
        add(root, "Pantalla bloqueada • Toca para desbloquear", "", false, 600, 900, 1300, 960);
        assertTrue(Finder.locked(nodes));
    }

    @Test public void labelledIconResolvesToItsButton() {
        UiNode audio = iconButton("Audio", 200, 950, 340, 1030);
        assertEquals(audio, Finder.byLabel(nodes, "Audio"));
    }

    private Finder.Step next(boolean menuWindow, boolean inPlayer, String label) {
        return Finder.next(nodes, menuWindow, inPlayer, SCREEN, n -> Finder.byLabel(n, label));
    }

    @Test public void openMenuIsClosedBeforePressingAnotherOption() {
        iconButton("Audio", 200, 950, 340, 1030); // still readable behind the menu
        assertEquals(Finder.Step.CLOSE_WINDOW, next(true, true, "Audio"));
        iconButton("Cerrar", 1800, 40, 1860, 100);
        assertEquals(Finder.Step.CLOSE_PANEL, next(false, true, "Audio"));
    }

    @Test public void visibleButtonIsPressedAndAbsentOneIsMissing() {
        iconButton("-10s", 700, 500, 800, 600);
        iconButton("Audio", 200, 950, 340, 1030);
        assertEquals(Finder.Step.PRESS, next(false, true, "Audio"));
        assertEquals(Finder.Step.MISSING, next(false, true, "Calidad"));
    }

    @Test public void hiddenControlsAreRevealedEvenWithOtherButtonsOverTheVideo() {
        iconButton("Reproducir ahora", 1500, 800, 1800, 860);
        iconButton("Cancelar", 1500, 880, 1800, 940);
        assertEquals(Finder.Step.REVEAL, next(false, true, "Audio"));
        assertEquals(Finder.Step.UNKNOWN, next(false, false, "Audio"));
    }

    @Test public void nothingIsTappedOutsideTheVideo() {
        navBar();
        assertEquals(Finder.Step.NO_VIDEO, next(false, true, "Audio"));
        nodes.clear();
        iconButton("Volver", 20, 20, 100, 100);
        assertEquals(Finder.Step.NO_VIDEO, next(false, true, "Audio"));
        add(root, "Pantalla bloqueada", "", false, 800, 500, 1100, 560);
        assertEquals(Finder.Step.LOCKED, next(false, true, "Audio"));
    }

    @Test public void infoPageIsRecognisedInEitherCapitalisation() {
        UiNode old = add(root, "FICHA TÉCNICA", "", false, 100, 600, 400, 640);
        assertTrue(Finder.infoPage(nodes));
        nodes.remove(old);
        assertFalse(Finder.infoPage(nodes));
        add(root, "Temporadas y episodios", "", false, 100, 600, 400, 640);
        assertTrue(Finder.infoPage(nodes));
        iconButton("-10s", 700, 500, 800, 600);
        assertFalse(Finder.infoPage(nodes));
    }

    @Test public void timelineIsTheSliderThatCountsMilliseconds() {
        UiNode volume = add(root, "", "", false, 100, 800, 1800, 840);
        volume.max = 1;
        assertNull(Finder.timeline(nodes));
        UiNode bar = add(root, "", "", false, 100, 900, 1800, 940);
        bar.max = 5_400_000;
        assertSame(bar, Finder.timeline(nodes));
    }

    @Test public void startButtonMarksThePageOfAFilmOrSeries() {
        add(root, "CONTINUAR VIENDO", "", false, 100, 100, 600, 140); // a heading of the home page
        add(root, "Reproducir", "", true, 100, 200, 400, 260);
        assertNull(Finder.startButton(nodes));
        for (String s : new String[]{"REPRODUCIR", "CONTINUAR · 12:34", "CONTINUAR T2 E10", "VER T1 E1"}) {
            UiNode button = add(root, "", "", true, 100, 600, 700, 680);
            UiNode text = add(button, s, "", false, 200, 620, 600, 660);
            assertSame(button, Finder.startButton(nodes));
            nodes.remove(text);
        }
    }

    @Test public void tapAvoidsButtonsAndChangesPlaceOnRetry() {
        add(root, "", "", true, 0, 0, 1920, 1080); // the video's own layer does not count
        assertEquals(540, Finder.emptySpot(nodes, 0, 0, 1920, 1080, 0)[1]);
        assertEquals(378, Finder.emptySpot(nodes, 0, 0, 1920, 1080, 1)[1]);
        iconButton("Reintentar", 860, 480, 1060, 600);
        assertEquals(378, Finder.emptySpot(nodes, 0, 0, 1920, 1080, 0)[1]);
    }
}
