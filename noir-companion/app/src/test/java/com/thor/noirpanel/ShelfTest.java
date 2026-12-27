package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class ShelfTest {
    private static final int W = 1920, H = 1080;
    private final List<UiNode> nodes = new ArrayList<>();
    private final UiNode page = add(null, "", "", false, 0, 0, W, H);

    {
        page.scrollable = page.vertical = true;
    }

    private UiNode add(UiNode parent, String text, String desc, boolean click, int l, int t, int r, int b) {
        UiNode n = new UiNode(parent, text, desc, click, l, t, r, b, null);
        nodes.add(n);
        return n;
    }

    /** As NoirTV draws them: the picture fills the card and the texts lie over it. */
    private UiNode poster(String title, int l, int t, int b) {
        UiNode box = add(page, "", "", true, l, t, l + 240, b);
        add(box, "", title, false, l, t, l + 240, b);
        add(box, "7.8", "", false, l + 10, b - 60, l + 50, b - 40);
        add(box, "·", "", false, l + 52, b - 60, l + 56, b - 40);
        add(box, "2024", "", false, l + 60, b - 60, l + 110, b - 40);
        add(box, title, "", false, l + 10, b - 38, l + 230, b - 8);
        return box;
    }

    private UiNode channel(String number, String name, int l, int t) {
        UiNode box = add(page, "", "", true, l, t, l + 260, t + 200);
        add(box, "", name, false, l + 40, t + 30, l + 220, t + 170);
        add(box, number, "", false, l + 10, t + 8, l + 60, t + 30);
        add(box, name, "", false, l + 10, t + 170, l + 250, t + 195);
        return box;
    }

    private static List<String> titles(List<Finder.Spot> spots) {
        List<String> out = new ArrayList<>();
        for (Finder.Spot s : spots) out.add(s.card.title);
        return out;
    }

    @Test public void postersInView() {
        UiNode a = poster("El último clan", 40, 300, 660);
        poster("Costa Norte", 300, 300, 660);
        poster("Fuego lento", 40, 700, 1080); // about whole
        poster("Casi nada", 300, 1000, 1080); // only its upper edge
        add(page, "", "Portada", true, 0, 0, W, 700); // the banner on top is no card
        add(page, "", "Atrás", true, 20, 20, 80, 80);
        List<Finder.Spot> spots = Finder.cards(nodes, W, H);
        assertEquals("El último clan", spots.get(0).card.title);
        assertSame(a, spots.get(0).node);
        assertEquals("7.8 · 2024", spots.get(0).card.detail);
        assertEquals("", spots.get(0).card.number);
        assertTrue(spots.get(0).card.tall);
        assertEquals(1, spots.get(0).share, 0.06f);
        assertFalse(titles(spots).contains("Portada"));
        assertFalse(titles(spots).contains("Atrás"));
        for (Finder.Spot s : spots) if (s.card.title.equals("Casi nada")) assertTrue(s.share < 0.3f);
        assertSame(page, spots.get(0).node.page());
    }

    @Test public void channelsHaveTheirNumber() {
        channel("102", "Noticias 24", 40, 300);
        Shelf.Card c = Finder.cards(nodes, W, H).get(0).card;
        assertEquals("Noticias 24", c.title);
        assertEquals("102", c.number);
        assertFalse(c.tall);
    }

    @Test public void categoriesAreARowOfNames() {
        UiNode row = add(page, "", "", false, 0, 100, W, 160);
        row.scrollable = true;
        String[] names = {"Tendencias", "Acción", "Romance", "Comedia"};
        for (int i = 0; i < names.length; i++) {
            UiNode chip = add(row, "", "", true, 40 + i * 200, 105, 220 + i * 200, 155);
            add(chip, names[i], "", false, 60 + i * 200, 115, 200 + i * 200, 145);
        }
        poster("El último clan", 40, 300, 660);
        List<UiNode> found = Finder.categories(nodes, H);
        assertEquals(4, found.size());
        assertEquals("Acción", found.get(1).text);
        assertEquals(1, Finder.cards(nodes, W, H).size());
    }

    @Test public void searchBox() {
        assertNull(Finder.field(nodes));
        add(page, "Buscar películas y series...", "", true, 100, 40, 1500, 110).editable = true;
        assertNotNull(Finder.field(nodes));
    }

    // ---- What was gathered

    private static List<Shelf.Card> cards(String... titles) {
        List<Shelf.Card> out = new ArrayList<>();
        for (String t : titles) out.add(new Shelf.Card(t, "", "", true));
        return out;
    }

    private static String names(Stock s) {
        StringBuilder b = new StringBuilder();
        for (Shelf.Card c : s.cards()) b.append(c.title);
        return b.toString();
    }

    @Test public void growsAsNoirScrolls() {
        Stock s = new Stock();
        s.look(cards("A", "B", "C"), false);
        s.below(cards("C", "D", "E"));
        assertEquals("ABCDE", names(s));
        s.look(cards("D", "E", "F"), false);
        s.look(cards("B", "x", "C"), false);
        assertEquals("ABxCDEF", names(s));
        assertTrue(s.above("|A", cards("D", "E")));
        assertFalse(s.above("|F", cards("B", "C")));
    }

    @Test public void anotherPageStartsAfresh() {
        Stock s = new Stock();
        s.look(cards("A", "B"), false);
        s.look(cards("X", "Y"), false);
        assertEquals("XY", names(s));
        // While the section changes, half of the old one may still be there.
        s.look(cards("Y", "Z"), true);
        assertEquals("YZ", names(s));
        s.look(cards(), false);
        assertEquals("YZ", names(s));
    }

    @Test public void picturesThatHaveNotLoaded() {
        int[] grey = new int[50];
        java.util.Arrays.fill(grey, 0xFF1A1A1E);
        assertTrue(Tint.flat(grey));
        grey[7] = 0xFFCC8822;
        assertFalse(Tint.flat(grey));
    }
}
