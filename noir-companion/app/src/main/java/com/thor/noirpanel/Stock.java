package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.List;

/** Gathers a section's cards from what NoirTV shows of them, screen by screen. */
final class Stock {
    private static final int MOST = 240;

    private final List<Shelf.Card> cards = new ArrayList<>();
    boolean bottom;

    List<Shelf.Card> cards() { return new ArrayList<>(cards); }

    void clear() {
        cards.clear();
        bottom = false;
    }

    /**
     * What is in view without the panel having scrolled. When none of it is known, the user has gone
     * elsewhere in NoirTV, and what was gathered no longer applies.
     *
     * @param settling NoirTV is still changing to this section, so earlier cards may be another's
     */
    void look(List<Shelf.Card> seen, boolean settling) {
        if (seen.isEmpty()) return;
        boolean known = false, news = false;
        for (Shelf.Card c : seen) {
            if (indexOf(c.key()) >= 0) known = true;
            else news = true;
        }
        if (!known || (settling && news)) clear();
        int after = -1;
        for (Shelf.Card c : seen) {
            int at = indexOf(c.key());
            if (at >= 0) cards.set(at, c);
            else if (cards.size() < MOST) cards.add(at = after >= 0 ? after + 1 : 0, c);
            else return;
            after = at;
        }
    }

    /** What came into view after scrolling down: it goes at the end, wherever its neighbours are. */
    void below(List<Shelf.Card> seen) {
        for (Shelf.Card c : seen) if (indexOf(c.key()) < 0 && cards.size() < MOST) cards.add(c);
        if (cards.size() >= MOST) bottom = true;
    }

    /** Whether the wanted card comes before the ones in view. */
    boolean above(String key, List<Shelf.Card> seen) {
        int first = Integer.MAX_VALUE;
        // A title can be in several rows of NoirTV and counts for the first one only.
        for (Shelf.Card c : seen) if (indexOf(c.key()) >= 0) first = Math.min(first, indexOf(c.key()));
        return indexOf(key) < first;
    }

    private int indexOf(String key) {
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).key().equals(key)) return i;
        return -1;
    }
}
