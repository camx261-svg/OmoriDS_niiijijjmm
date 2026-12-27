package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Goes through NoirTV's sections, to write down all they offer and to find it again. */
final class Scout {
    /** NoirTV's screen, and what can be done with it. */
    interface Noir {
        Page look();

        /** @return false when NoirTV could not get there */
        boolean enter(Section section);

        boolean press(UiNode node);

        /** Drags the page and waits for it to stand still. */
        void drag(int x, int y, int toX, int toY);

        /** Moves a list by all that is in view of it, and waits. */
        void turn(UiNode list, boolean forward);

        /** Keeps the pictures of these cards; whether they were all there yet does not matter. */
        void photograph(List<Finder.Spot> spots);

        void sleep(long millis);

        boolean stopped();

        void found(int cards);
    }

    /** What is on NoirTV's screen. */
    static final class Page {
        final List<UiNode> nodes;
        final int width, height;
        final List<Finder.Spot> spots;
        final List<UiNode> headers, tabs;

        Page(List<UiNode> nodes, int width, int height) {
            this.nodes = nodes;
            this.width = width;
            this.height = height;
            spots = Finder.cards(nodes, width, height);
            headers = Finder.headers(nodes);
            tabs = Finder.categories(nodes, height);
        }

        /** The list that moves the page up and down, or null. */
        UiNode body() {
            for (Finder.Spot s : spots) if (s.node.page() != null) return s.node.page();
            for (UiNode h : headers) if (h.page() != null) return h.page();
            return null;
        }

        int top() { return body() == null ? 0 : Math.max(0, body().top); }

        int bottom() {
            int b = Finder.barTop(nodes, height);
            return body() == null ? b : Math.min(b, body().bottom);
        }

        UiNode header(String name) {
            for (UiNode h : headers) if (h.text.equals(name)) return h;
            return null;
        }

        List<Finder.Spot> rail(UiNode header) { return Finder.rail(spots, headers, header); }

        /** Changes whenever anything of it moves. */
        String state() {
            StringBuilder b = new StringBuilder();
            for (Finder.Spot s : spots) b.append(s.card.key()).append(s.node.left).append(',').append(s.node.top).append(' ');
            for (UiNode h : headers) b.append(h.text).append(h.top).append(' ');
            for (UiNode t : tabs) b.append(t.text).append(t.left).append(' ');
            return b.toString();
        }
    }

    private static final int MOST_ROWS = 12, MOST_IN_RAIL = 24, MOST_IN_PAGE = 60;
    private static final float WHOLE = 0.9f;

    private final Noir noir;
    private int count;

    Scout(Noir noir) { this.noir = noir; }

    // ---- Writing down

    /** @return the section's rows; empty when it could not be read. Fewer of them after being stopped. */
    List<Row> scan(Section section) {
        count = 0;
        if (!noir.enter(section)) return new ArrayList<>();
        settled();
        Page p = noir.look();
        // NoirTV may have remembered where it was.
        for (int i = 0; i < 15 && p.body() != null && !noir.stopped(); i++) {
            String before = p.state();
            noir.turn(p.body(), false);
            p = noir.look();
            if (p.state().equals(before)) break;
        }
        if (!p.headers.isEmpty()) return rails();
        return p.tabs.isEmpty() ? single() : categories();
    }

    /** Waits for the page to load. */
    private Page settled() {
        Page p = noir.look();
        String before = "";
        for (int i = 0; i < 24 && !noir.stopped(); i++) {
            String now = p.state();
            if (!p.spots.isEmpty() && now.equals(before)) break;
            before = now;
            noir.sleep(300);
            p = noir.look();
        }
        return p;
    }

    private List<Row> rails() {
        List<Row> rows = new ArrayList<>();
        Set<String> done = new HashSet<>();
        int stuck = 0, tries = 0;
        for (int step = 0; step < 80 && rows.size() < MOST_ROWS && stuck < 2 && !noir.stopped(); step++) {
            Page p = noir.look();
            UiNode next = null;
            for (UiNode h : p.headers) if (next == null && !done.contains(h.text)) next = h;
            int room = p.bottom() - p.top();
            if (next == null) {
                stuck = down(p, room / 2) ? 0 : stuck + 1;
                continue;
            }
            // With its name near the top, the whole row is in view.
            int off = next.top - p.top() - room / 20;
            if (Math.abs(off) > room / 8 && tries < 3) {
                tries++;
                if (down(p, off)) continue;
            }
            tries = 0;
            done.add(next.text);
            List<Shelf.Card> cards = along(next.text);
            if (!cards.isEmpty()) rows.add(new Row(next.text, true, cards));
        }
        return rows;
    }

    /** Everything in a row, from left to right. */
    private List<Shelf.Card> along(String name) {
        Stock stock = new Stock();
        noir.sleep(250); // for the pictures to load
        for (int step = 0; step < 16 && !noir.stopped(); step++) {
            Page p = noir.look();
            UiNode header = p.header(name);
            if (header == null) break;
            List<Finder.Spot> spots = p.rail(header);
            if (spots.isEmpty()) break;
            take(stock, spots);
            UiNode list = spots.get(0).node.scroller();
            if (list == null || list.vertical || stock.cards().size() >= MOST_IN_RAIL) break;
            Finder.Spot last = spots.get(spots.size() - 1);
            int wide = list.right - list.left;
            // The one cut off at the right goes to the left end next.
            int by = last.share < WHOLE && spots.size() > 1 ? last.node.left - list.left - wide / 40 : wide * 7 / 10;
            by = Math.max(wide / 8, Math.min(by, wide * 85 / 100));
            int y = last.node.cy(), from = list.right - wide / 20;
            noir.drag(from, y, from - by, y);
            Page after = noir.look();
            UiNode same = after.header(name);
            if (same != null && places(after.rail(same)).equals(places(spots))) break;
        }
        return stock.cards();
    }

    private static String places(List<Finder.Spot> spots) {
        StringBuilder b = new StringBuilder();
        for (Finder.Spot s : spots) b.append(s.card.key()).append(s.node.left).append(' ');
        return b.toString();
    }

    private void take(Stock stock, List<Finder.Spot> spots) {
        List<Finder.Spot> whole = new ArrayList<>();
        List<Shelf.Card> cards = new ArrayList<>();
        int before = stock.cards().size();
        for (Finder.Spot s : spots) {
            if (s.share >= WHOLE) whole.add(s);
            if (s.share >= 0.3f) cards.add(s.card);
        }
        noir.photograph(whole);
        stock.below(cards);
        count += stock.cards().size() - before;
        noir.found(count);
    }

    private List<Row> single() {
        List<Row> rows = new ArrayList<>();
        List<Shelf.Card> cards = downwards();
        if (!cards.isEmpty()) rows.add(new Row("", false, cards));
        return rows;
    }

    private List<Row> categories() {
        List<Row> rows = new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (int step = 0; step < 40 && done.size() < MOST_ROWS && !noir.stopped(); step++) {
            Page p = noir.look();
            UiNode next = null;
            for (UiNode t : p.tabs) if (next == null && !done.contains(t.text)) next = t;
            if (next == null) {
                if (p.tabs.isEmpty()) break;
                noir.turn(p.tabs.get(0).target().scroller(), true);
                if (noir.look().state().equals(p.state())) break;
                continue;
            }
            done.add(next.text);
            if (!next.selected && !next.target().selected) {
                if (!noir.press(next.target())) continue;
                noir.sleep(600);
                settled();
            }
            List<Shelf.Card> cards = downwards();
            if (!cards.isEmpty()) rows.add(new Row(next.text, false, cards));
            for (int i = 0; i < 12 && noir.look().tabs.isEmpty(); i++) noir.turn(noir.look().body(), false);
        }
        return rows;
    }

    /** Everything on a page, from the top down. */
    private List<Shelf.Card> downwards() {
        Stock stock = new Stock();
        for (int step = 0; step < 20 && !noir.stopped(); step++) {
            noir.sleep(250);
            Page p = noir.look();
            if (p.spots.isEmpty()) break;
            take(stock, p.spots);
            if (stock.cards().size() >= MOST_IN_PAGE) break;
            int room = p.bottom() - p.top(), by = room * 7 / 10, middle = p.top() + room / 2;
            // The line cut off at the bottom goes to the top next.
            for (Finder.Spot s : p.spots) {
                if (s.share < WHOLE && s.node.top > middle) by = Math.min(by, s.node.top - p.top() - room / 30);
            }
            if (!down(p, Math.max(by, room / 5))) break;
        }
        return stock.cards();
    }

    /** Moves the page; up when negative. @return whether anything moved */
    private boolean down(Page p, int by) {
        int room = p.bottom() - p.top(), x = p.width / 2;
        by = Math.max(-room * 3 / 4, Math.min(by, room * 3 / 4));
        // Android takes the first bit of a drag for a touch that has not made up its mind.
        int from = by > 0 ? p.bottom() - room / 10 : p.top() + room / 10;
        noir.drag(x, from, x, from - by);
        return !noir.look().state().equals(p.state());
    }

    // ---- Finding again

    /** Like {@link #find}, wherever NoirTV is. @param here whether it may still be in that section */
    UiNode reach(Section section, List<Row> rows, Row row, Shelf.Card card, boolean here) {
        UiNode n = here ? find(rows, row, card) : null;
        if (n != null || !noir.enter(section)) return n;
        settled();
        return find(rows, row, card);
    }

    /** @return the card on NoirTV's screen, ready to be pressed; null when it is not there any more */
    UiNode find(List<Row> rows, Row row, Shelf.Card card) {
        if (row.rail && !reachRail(rows, row)) return null;
        if (!row.rail && !row.name.isEmpty() && !reachCategory(row)) return null;
        int target = row.indexOf(card.key());
        String before = "";
        for (int step = 0; step < 30; step++) {
            Page p = noir.look();
            UiNode header = row.rail ? p.header(row.name) : null;
            if (row.rail && header == null) return null;
            List<Finder.Spot> spots = row.rail ? p.rail(header) : p.spots;
            int first = Integer.MAX_VALUE;
            for (Finder.Spot s : spots) {
                if (s.card.key().equals(card.key()) && s.share > 0.25f) return s.node;
                int at = row.indexOf(s.card.key());
                if (at >= 0) first = Math.min(first, at);
            }
            String now = places(spots);
            if (spots.isEmpty() || now.equals(before)) return null;
            before = now;
            UiNode list = row.rail ? spots.get(0).node.scroller() : p.body();
            if (list == null) return null;
            noir.turn(list, first == Integer.MAX_VALUE || target > first);
        }
        return null;
    }

    private boolean reachRail(List<Row> rows, Row row) {
        int target = place(rows, row.name), stuck = 0;
        for (int step = 0; step < 40 && stuck < 2; step++) {
            Page p = noir.look();
            int room = p.bottom() - p.top();
            UiNode header = p.header(row.name);
            if (header != null) {
                List<Finder.Spot> spots = p.rail(header);
                for (Finder.Spot s : spots) if (s.share > 0.6f) return true;
                if (!down(p, Math.max(room / 5, header.top - p.top() - room / 20))) return !spots.isEmpty();
                continue;
            }
            int first = -1;
            for (UiNode h : p.headers) if (first < 0) first = place(rows, h.text);
            // No name in view: either above all rows or in the middle of one. Down shows the next name.
            boolean down = first < 0 || first < target;
            int far = first < 0 ? 1 : Math.abs(target - first);
            UiNode body = p.body();
            if (body == null) return false;
            if (far > 2) {
                noir.turn(body, down);
                stuck = noir.look().state().equals(p.state()) ? stuck + 1 : 0;
            } else stuck = down(p, down ? room / 2 : -room / 2) ? 0 : stuck + 1;
        }
        return false;
    }

    private static int place(List<Row> rows, String name) {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).name.equals(name)) return i;
        return -1;
    }

    private boolean reachCategory(Row row) {
        for (int i = 0; i < 12 && noir.look().tabs.isEmpty(); i++) noir.turn(noir.look().body(), false);
        for (boolean forward : new boolean[]{true, false}) {
            String before = "";
            for (int step = 0; step < 12; step++) {
                Page p = noir.look();
                for (UiNode t : p.tabs) {
                    if (!t.text.equals(row.name)) continue;
                    if (t.selected || t.target().selected) return true;
                    if (!noir.press(t.target())) return false;
                    noir.sleep(500);
                    settled();
                    return true;
                }
                if (p.tabs.isEmpty() || p.state().equals(before)) break;
                before = p.state();
                noir.turn(p.tabs.get(0).target().scroller(), forward);
            }
        }
        return false;
    }
}
