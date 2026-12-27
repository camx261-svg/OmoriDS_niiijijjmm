package com.thor.noirpanel;

import java.util.List;

/** How far the loading of NoirTV's sections has got. */
final class Scan {
    final List<Section> all;
    final int index;
    /** Found so far in the section being read. */
    final int cards;

    Scan(List<Section> all, int index, int cards) {
        this.all = all;
        this.index = index;
        this.cards = cards;
    }

    Section now() { return all.get(index); }
}
