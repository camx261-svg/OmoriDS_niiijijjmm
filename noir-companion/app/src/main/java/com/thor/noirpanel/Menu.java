package com.thor.noirpanel;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A list NoirTV has open over the video, as the panel shows it. Immutable. */
final class Menu {
    enum Kind {
        AUDIO("Audio"), SUBTITLES("Subtítulos"), QUALITY("Calidad"), EPISODES("Episodios"),
        /** NoirTV's question about going on where the user left. */
        RESUME("¿Continuar viendo?");

        final String title;

        Kind(String title) { this.title = title; }

        /** All but the episodes come in a window of their own, which hides the player from the panel. */
        boolean ownWindow() { return this != EPISODES; }
    }

    static final class Item {
        /** Tells it from the others of its list. */
        final String key;
        final String label, detail;
        /** Of an episode; 0 for everything else. */
        final int number;
        final boolean selected;

        Item(String key, String label, String detail, int number, boolean selected) {
            this.key = key;
            this.label = label;
            this.detail = detail;
            this.number = number;
            this.selected = selected;
        }

        Item unselected() { return new Item(key, label, detail, number, false); }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Item)) return false;
            Item i = (Item) o;
            return key.equals(i.key) && label.equals(i.label) && detail.equals(i.detail) && selected == i.selected;
        }

        @Override public int hashCode() { return Objects.hash(key, label, detail, selected); }
    }

    final Kind kind;
    /** The seasons, when there are several; the one in view may be unknown (empty). */
    final List<String> tabs;
    final String tab;
    final List<Item> items;

    Menu(Kind kind, List<String> tabs, String tab, List<Item> items) {
        this.kind = kind;
        this.tabs = Collections.unmodifiableList(tabs);
        this.tab = tab;
        this.items = Collections.unmodifiableList(items);
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Menu)) return false;
        Menu m = (Menu) o;
        return kind == m.kind && tabs.equals(m.tabs) && tab.equals(m.tab) && items.equals(m.items);
    }

    @Override public int hashCode() { return Objects.hash(kind, tabs, tab, items); }
}
