package com.thor.noirpanel;

import java.util.Collections;
import java.util.List;

/** One of a section's rows or categories, with all that was found in it. */
final class Row {
    /** Empty when the section has no parts. */
    final String name;
    /** Whether NoirTV shows it as a row that moves sideways; otherwise it is a page of its own. */
    final boolean rail;
    final List<Shelf.Card> cards;

    Row(String name, boolean rail, List<Shelf.Card> cards) {
        this.name = name;
        this.rail = rail;
        this.cards = Collections.unmodifiableList(cards);
    }

    int indexOf(String key) {
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).key().equals(key)) return i;
        return -1;
    }
}
