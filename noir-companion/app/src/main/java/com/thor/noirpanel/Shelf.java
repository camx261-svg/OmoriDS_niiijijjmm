package com.thor.noirpanel;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** What the open section of NoirTV has to offer, as the panel shows it. Immutable. */
final class Shelf {
    static final class Card {
        final String title, detail;
        /** Of a channel; empty for everything else. */
        final String number;
        /** Whether its picture is a poster, taller than it is wide. */
        final boolean tall;

        Card(String title, String detail, String number, boolean tall) {
            this.title = title;
            this.detail = detail;
            this.number = number;
            this.tall = tall;
        }

        /** Tells it from the others. */
        String key() { return number + "|" + title; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Card)) return false;
            Card c = (Card) o;
            return title.equals(c.title) && detail.equals(c.detail) && number.equals(c.number) && tall == c.tall;
        }

        @Override public int hashCode() { return Objects.hash(title, detail, number, tall); }
    }

    final Section section;
    final List<Card> cards;
    /** Its categories, as far as they are in view, and the one that is open (may be empty). */
    final List<String> tabs;
    final String tab;
    /** Whether NoirTV may have more below. */
    final boolean more;
    /** NoirTV has a place to write in. */
    final boolean field;
    /** What the button that starts a film says, while the page of one is open; otherwise empty. */
    final String start;
    /** The card that page belongs to; null when unknown. */
    final Card opened;
    /** Changes whenever a picture does. */
    final int pictures;

    Shelf(Section section, List<Card> cards, List<String> tabs, String tab, boolean more, boolean field,
            String start, Card opened, int pictures) {
        this.section = section;
        this.cards = Collections.unmodifiableList(cards);
        this.tabs = Collections.unmodifiableList(tabs);
        this.tab = tab;
        this.more = more;
        this.field = field;
        this.start = start;
        this.opened = opened;
        this.pictures = pictures;
    }

    boolean empty() { return cards.isEmpty() && start.isEmpty() && !field; }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Shelf)) return false;
        Shelf s = (Shelf) o;
        return section == s.section && cards.equals(s.cards) && tabs.equals(s.tabs) && tab.equals(s.tab)
                && more == s.more && field == s.field && start.equals(s.start)
                && Objects.equals(opened, s.opened) && pictures == s.pictures;
    }

    @Override public int hashCode() { return Objects.hash(section, cards, tabs, tab, more, field, start, pictures); }
}
