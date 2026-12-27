package com.thor.noirpanel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Against a NoirTV of paper: rows that slide sideways on a page that slides down, or categories. */
public class ScoutTest {
    private static final int W = 1920, H = 1080, TOP = 90, BAR = 960;
    private static final int CARD = 300, TALL = 440, GAP = 35, NAME = 70, HERO = 620;

    private static final class Paper implements Scout.Noir {
        final int[] sizes; // cards in each row
        final boolean rails;
        final int[] along;
        final Set<String> photos = new HashSet<>();
        int down, tab, slip = 25, moves, stopAfter = Integer.MAX_VALUE;

        Paper(boolean rails, int... sizes) {
            this.rails = rails;
            this.sizes = sizes;
            along = new int[sizes.length];
        }

        private UiNode add(List<UiNode> to, UiNode in, String text, String desc, boolean click, int l, int t, int r, int b) {
            int top = in == null ? 0 : in.top, bottom = in == null ? H : in.bottom;
            int left = in == null ? 0 : in.left, right = in == null ? W : in.right;
            // As Android gives them: cut off at the edges of their list, or not there at all.
            if (r <= left || l >= right || b <= top || t >= bottom) return null;
            UiNode n = new UiNode(in, text, desc, click, Math.max(l, left), Math.max(t, top), Math.min(r, right),
                    Math.min(b, bottom), null);
            to.add(n);
            return n;
        }

        private void card(List<UiNode> to, UiNode in, String name, int l, int t) {
            UiNode box = add(to, in, "", "", true, l, t, l + CARD, t + TALL);
            if (box == null) return;
            add(to, box, "", name, false, l, t, l + CARD, t + TALL);
            add(to, box, name, "", false, l + 10, t + TALL - 50, l + CARD - 10, t + TALL - 10);
        }

        private int length() {
            return rails ? HERO + sizes.length * (NAME + TALL + GAP) + 80 : 80 + (sizes[tab] + 5) / 6 * (TALL + GAP);
        }

        @Override public Scout.Page look() {
            List<UiNode> n = new ArrayList<>();
            UiNode root = add(n, null, "", "", false, 0, 0, W, H);
            UiNode body = add(n, root, "", "", false, 0, TOP, W, H);
            body.scrollable = body.vertical = true;
            int y = TOP - down;
            if (rails) {
                add(n, body, "", "Portada", true, 0, y, W, y + HERO);
                y += HERO;
                for (int i = 0; i < sizes.length; i++, y += NAME + TALL + GAP) {
                    add(n, body, "Fila " + i, "", false, 30, y + 10, 400, y + 50);
                    UiNode all = add(n, body, "", "", true, 1700, y + 5, 1880, y + 55);
                    if (all != null) add(n, all, "Ver todo", "", false, 1720, y + 12, 1840, y + 48);
                    UiNode list = add(n, body, "", "", false, 0, y + NAME, W, y + NAME + TALL);
                    if (list == null) continue;
                    list.scrollable = sizes[i] > 5;
                    for (int k = 0; k < sizes[i]; k++) card(n, list, i + "/" + k, 30 + k * (CARD + GAP) - along[i], y + NAME);
                }
            } else {
                UiNode chips = add(n, body, "", "", false, 0, y, W, y + 70);
                if (chips != null) {
                    chips.scrollable = true;
                    for (int i = 0; i < sizes.length; i++) {
                        UiNode c = add(n, chips, "", "", true, 20 + i * 250, y + 5, 250 + i * 250, y + 65);
                        if (c == null) continue;
                        c.selected = i == tab;
                        add(n, c, "Grupo " + i, "", false, 40 + i * 250, y + 15, 230 + i * 250, y + 55);
                    }
                }
                for (int k = 0; k < sizes[tab]; k++) card(n, body, tab + "/" + k, 20 + k % 6 * (CARD + 15), y + 80 + k / 6 * (TALL + GAP));
            }
            String[] bar = {"Inicio", "En Vivo", "Películas", "Series", "Más"};
            for (int i = 0; i < bar.length; i++) {
                UiNode b = add(n, root, "", "", true, 100 + i * 340, BAR, 300 + i * 340, H);
                add(n, b, bar[i], "", false, 150 + i * 340, BAR + 60, 250 + i * 340, BAR + 90);
            }
            return new Scout.Page(n, W, H);
        }

        @Override public boolean enter(Section section) {
            down = tab = 0;
            return true;
        }

        @Override public boolean press(UiNode node) {
            tab = Integer.parseInt(textIn(node).substring(6));
            down = 0;
            return true;
        }

        private String textIn(UiNode box) {
            for (UiNode n : look().nodes) if (!n.text.isEmpty() && n.parent.left == box.left && n.parent.top == box.top) return n.text;
            throw new AssertionError();
        }

        @Override public void drag(int x, int y, int toX, int toY) {
            moves++;
            assertTrue(y > TOP && y < BAR && toY >= 0 && toY <= H && toX >= 0);
            int by = y != toY ? y - toY : x - toX;
            by -= Integer.signum(by) * slip; // it never lands quite where it was meant to
            if (y != toY) down = clamp(down + by, length() - (BAR - TOP));
            else {
                int i = (y - TOP + down - HERO) / (NAME + TALL + GAP);
                along[i] = clamp(along[i] + by, 60 + sizes[i] * (CARD + GAP) - W);
            }
        }

        @Override public void turn(UiNode list, boolean forward) {
            moves++;
            if (list.vertical) down = clamp(down + (forward ? 1 : -1) * (H - TOP), length() - (BAR - TOP));
            else if (rails) {
                int i = (list.cy() - TOP + down - HERO) / (NAME + TALL + GAP);
                along[i] = clamp(along[i] + (forward ? W : -W), 60 + sizes[i] * (CARD + GAP) - W);
            }
        }

        private static int clamp(int v, int most) { return Math.max(0, Math.min(v, Math.max(0, most))); }

        @Override public void photograph(List<Finder.Spot> spots) {
            for (Finder.Spot s : spots) {
                assertTrue(s.picture.right - s.picture.left > CARD * 8 / 10 && s.bottom - s.top > TALL * 8 / 10);
                photos.add(s.card.title);
            }
        }

        @Override public void sleep(long millis) { }

        @Override public boolean stopped() { return moves >= stopAfter; }

        @Override public void found(int cards) { }
    }

    private static void check(List<Row> rows, int row, String name, int cards) {
        assertEquals(name, rows.get(row).name);
        assertEquals(name, cards, rows.get(row).cards.size());
        String first = rows.get(row).cards.get(0).title;
        String of = first.substring(0, first.indexOf('/'));
        for (int i = 0; i < cards; i++) assertEquals(of + "/" + i, rows.get(row).cards.get(i).title);
    }

    @Test public void readsEveryRowInOrder() {
        for (int slip : new int[]{0, 25, -60, 90}) {
            Paper noir = new Paper(true, 14, 3, 20, 6, 9, 17);
            noir.slip = slip;
            List<Row> rows = new Scout(noir).scan(Section.ANIME);
            assertEquals("con error " + slip, 6, rows.size());
            int[] sizes = noir.sizes;
            int all = 0;
            for (int i = 0; i < 6; i++) {
                check(rows, i, "Fila " + i, sizes[i]);
                all += sizes[i];
            }
            assertEquals("una foto entera de cada una", all, noir.photos.size());
        }
    }

    @Test public void findsAnyOfThemAgain() {
        Paper noir = new Paper(true, 14, 3, 20, 6, 9, 17);
        Scout scout = new Scout(noir);
        List<Row> rows = scout.scan(Section.ANIME);
        // From wherever the last one left NoirTV.
        for (int[] at : new int[][]{{0, 0}, {5, 16}, {2, 10}, {2, 0}, {1, 2}, {4, 8}, {0, 13}, {3, 5}, {5, 0}}) {
            Row row = rows.get(at[0]);
            UiNode n = scout.find(rows, row, row.cards.get(at[1]));
            assertNotNull(row.name + " " + at[1], n);
            assertEquals(at[0] + "/" + at[1], name(noir, n));
        }
        assertNull(scout.find(rows, rows.get(1), new Shelf.Card("Ya no está", "", "", true)));
    }

    private static String name(Paper noir, UiNode box) {
        for (Finder.Spot s : noir.look().spots) if (s.node.left == box.left && s.node.top == box.top) return s.card.title;
        return "";
    }

    @Test public void readsCategories() {
        Paper noir = new Paper(false, 40, 7, 0, 13);
        Scout scout = new Scout(noir);
        List<Row> rows = scout.scan(Section.LIVE);
        assertEquals(3, rows.size());
        check(rows, 0, "Grupo 0", 40);
        check(rows, 1, "Grupo 1", 7);
        check(rows, 2, "Grupo 3", 13);
        for (int[] at : new int[][]{{2, 12}, {0, 35}, {0, 1}, {1, 6}}) {
            UiNode n = scout.find(rows, rows.get(at[0]), rows.get(at[0]).cards.get(at[1]));
            assertNotNull(n);
            assertEquals(rows.get(at[0]).cards.get(at[1]).title, name(noir, n));
        }
    }

    @Test public void stopsWhenAsked() {
        Paper noir = new Paper(true, 14, 14, 14, 14, 14, 14);
        noir.stopAfter = 9;
        List<Row> rows = new Scout(noir).scan(Section.ANIME);
        assertTrue("" + rows.size(), rows.size() < 5);
        assertTrue("" + noir.moves, noir.moves < 14);
    }
}
