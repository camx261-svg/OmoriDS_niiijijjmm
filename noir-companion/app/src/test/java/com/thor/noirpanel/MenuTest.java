package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MenuTest {
    private final List<UiNode> nodes = new ArrayList<>();
    private final UiNode root = add(null, "", "", false, 0, 0, 1920, 1080);

    private UiNode add(UiNode parent, String text, String desc, boolean click, int l, int t, int r, int b) {
        UiNode n = new UiNode(parent, text, desc, click, l, t, r, b, null);
        nodes.add(n);
        return n;
    }

    private UiNode row(UiNode in, int top, String... texts) {
        UiNode box = add(in, "", "", true, 300, top, 1600, top + 90);
        for (String t : texts) add(box, t, "", false, 320, top + 10, 900, top + 40);
        return box;
    }

    private void episode(int n, int top, String detail) { row(root, top, "E" + n + " • Black Clover", detail); }

    @Test public void audioSheet() {
        // The player's own buttons, in the window behind.
        row(root, 900, "Audio");
        UiNode sheet = add(null, "", "", false, 200, 300, 1700, 1080);
        add(sheet, "", "Cerrar hoja", true, 0, 0, 1920, 1080);
        add(sheet, "Idioma y Audio", "", false, 320, 380, 700, 420);
        UiNode auto = row(sheet, 460, "Automático (Por defecto)");
        add(auto, "", "Seleccionado", false, 1500, 480, 1530, 510);
        UiNode es = row(sheet, 570, "Español");
        row(sheet, 680, "Japonés");
        Menu m = Finder.menu(nodes);
        assertEquals(Menu.Kind.AUDIO, m.kind);
        assertEquals(3, m.items.size());
        assertEquals("Automático (Por defecto)", m.items.get(0).label);
        assertTrue(m.items.get(0).selected);
        assertFalse(m.items.get(1).selected);
        assertSame(es, Finder.item(nodes, "Español"));
    }

    @Test public void resumeQuestionGoesBeforeTheEpisodesBehindIt() {
        add(root, "", "Cerrar", true, 1800, 20, 1840, 60);
        episode(1, 200, "REPRODUCIENDO");
        UiNode dialog = add(null, "", "", false, 500, 200, 1200, 800);
        add(dialog, "¿Continuar viendo?", "", false, 600, 300, 1000, 340);
        add(dialog, "Ya habías comenzado este contenido.", "", false, 600, 350, 1000, 450);
        UiNode go = row(dialog, 500, "Continuar (01:11)");
        row(dialog, 620, "Iniciar de cero");
        Menu m = Finder.menu(nodes);
        assertEquals(Menu.Kind.RESUME, m.kind);
        assertEquals(2, m.items.size());
        assertSame(go, Finder.item(nodes, "Continuar (01:11)"));
    }

    @Test public void episodesPanel() {
        add(root, "BLACK CLOVER", "", false, 1200, 20, 1500, 60);
        add(root, "", "Cerrar", true, 1800, 20, 1840, 60);
        UiNode one = add(root, "Temporada 1", "", true, 1200, 80, 1400, 130);
        one.selected = true;
        add(root, "Temporada 2", "", true, 1420, 80, 1600, 130);
        UiNode list = add(root, "", "", false, 1200, 150, 1900, 1080);
        list.scrollable = true;
        UiNode first = row(list, 200, "E1 • Black Clover Serie01", "REPRODUCIENDO");
        row(list, 300, "E2 • Black Clover Serie02", "24 min");
        row(list, 400, "E3", "Con el número aparte", "23 min");
        row(list, 500, "E4 • ", "24 min");
        Menu m = Finder.menu(nodes);
        assertEquals(Menu.Kind.EPISODES, m.kind);
        assertEquals(Arrays.asList("Temporada 1", "Temporada 2"), m.tabs);
        assertEquals("Temporada 1", m.tab);
        assertEquals(4, m.items.size());
        assertEquals("Black Clover Serie01", m.items.get(0).label);
        assertEquals("Reproduciendo", m.items.get(0).detail);
        assertTrue(m.items.get(0).selected);
        assertEquals("24 min", m.items.get(1).detail);
        assertEquals("Con el número aparte", m.items.get(2).label);
        assertEquals("23 min", m.items.get(2).detail);
        assertSame(first, Finder.item(nodes, "E1"));
        assertNull(Finder.item(nodes, "E9"));
        assertSame(list, Finder.scroller(nodes));
        assertNotNull(Finder.season(nodes, "Temporada 2"));
        assertNull(Finder.season(nodes, "Temporada 3"));
    }

    @Test public void thePlayerAloneIsNoList() {
        row(root, 900, "Episodios");
        row(root, 1000, "Subtítulos");
        assertNull(Finder.menu(nodes));
    }

    @Test public void episodesOfAnInfoPageAreNotAnOpenList() {
        episode(1, 200, "24 min");
        assertNull(Finder.menu(nodes));
    }

    // ---- Putting long lists together

    private static Menu piece(String tab, int from, int to, int playing) {
        List<Menu.Item> items = new ArrayList<>();
        for (int i = from; i <= to; i++) items.add(new Menu.Item("E" + i, tab + " " + i, "", i, i == playing));
        return new Menu(Menu.Kind.EPISODES, new ArrayList<>(Arrays.asList("T1", "T2")), tab, items);
    }

    private static int[] numbers(Menu m) { return m.items.stream().mapToInt(i -> i.number).toArray(); }

    @Test public void piecesJoinInOrder() {
        Roll r = new Roll();
        r.add(piece("T1", 5, 7, 6), "x");
        assertFalse(r.top);
        r.add(piece("T1", 9, 10, 0), "x");
        assertTrue(r.above("E6", piece("T1", 9, 10, 0)));
        Menu m = r.add(piece("T1", 1, 4, 0), "x");
        org.junit.Assert.assertArrayEquals(new int[] {1, 2, 3, 4, 5, 6, 7, 9, 10}, numbers(m));
        assertTrue(r.top);
        assertTrue(m.items.get(5).selected);
        assertFalse(r.add(piece("T1", 9, 10, 9), "x").items.get(5).selected);
    }

    @Test public void eachSeasonAndVideoStartsAfresh() {
        Roll r = new Roll();
        r.add(piece("T1", 1, 4, 0), "x");
        r.bottom = true;
        assertEquals(2, r.add(piece("T2", 1, 2, 0), "x").items.size());
        assertFalse(r.bottom);
        // The season's name is out of sight: still the same one.
        Menu hidden = piece("T2", 3, 4, 0);
        Menu m = r.add(new Menu(Menu.Kind.EPISODES, Collections.emptyList(), "", hidden.items), "x");
        assertEquals("T2", m.tab);
        assertEquals(4, m.items.size());
        assertEquals(2, m.tabs.size());
        assertEquals(1, r.add(piece("T2", 7, 7, 0), "y").items.size());
    }

    @Test public void otherListsKeepTheirOrder() {
        Roll r = new Roll();
        Menu m = r.add(options("Auto", "Zulú", "Árabe"), "x");
        m = r.add(options("Árabe", "Español", "Checo"), "x");
        assertEquals("[Auto, Zulú, Árabe, Español, Checo]", Arrays.toString(m.items.stream().map(i -> i.label).toArray()));
        assertTrue(r.top);
    }

    private static Menu options(String... names) {
        List<Menu.Item> items = new ArrayList<>();
        for (String n : names) items.add(new Menu.Item(n, n, "", 0, false));
        return new Menu(Menu.Kind.AUDIO, new ArrayList<>(), "", items);
    }

    @Test public void buttonsCoveredForAMomentAreKept() {
        Showing all = new Showing(Showing.Mode.SERIES, "Serie - T1:E1", Arrays.asList("Episodios", "Audio", "Subtítulos"));
        Showing some = new Showing(Showing.Mode.MOVIE, "Serie - T1:E1", Arrays.asList("Audio", "Calidad"));
        Showing now = some.with(all);
        assertEquals(Showing.Mode.SERIES, now.mode);
        assertEquals(Arrays.asList("Episodios", "Audio", "Subtítulos", "Calidad"), now.options);
        Showing other = new Showing(Showing.Mode.MOVIE, "Otra", Collections.singletonList("Audio"));
        assertSame(other, other.with(all));
    }
}
