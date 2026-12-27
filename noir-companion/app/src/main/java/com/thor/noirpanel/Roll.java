package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts a long list together from the pieces NoirTV shows as it scrolls: only what is in view can be
 * read. Remembers one list at a time.
 */
final class Roll {
    private Menu.Kind kind;
    private String video = "", tab = "";
    private final List<String> tabs = new ArrayList<>();
    private final List<Menu.Item> items = new ArrayList<>();
    /** Whether each end of the list has been reached. */
    boolean top, bottom, allTabs;

    /** Adds what is in view now. */
    Menu add(Menu seen, String video) {
        if (seen.kind != kind || !video.equals(this.video)) {
            clear();
            tabs.clear();
            tab = "";
            allTabs = false;
            kind = seen.kind;
            this.video = video;
        }
        // The season in view can be missing: its name scrolls out of sight too.
        if (!seen.tab.isEmpty() && !seen.tab.equals(tab)) {
            clear();
            tab = seen.tab;
        }
        for (Menu.Item i : seen.items) {
            int at = indexOf(i.key);
            if (at >= 0 && !items.get(at).label.equals(i.label)) {
                clear(); // another list, whatever it is called
                break;
            }
        }
        int after = -1;
        for (String t : seen.tabs) {
            int at = tabs.indexOf(t);
            if (at < 0) tabs.add(at = after >= 0 ? after + 1 : before(seen.tabs), t);
            after = at;
        }
        merge(seen.items);
        if (kind != Menu.Kind.EPISODES) top = true; // these open at their beginning
        else if (!items.isEmpty() && items.get(0).number <= 1) top = true;
        return new Menu(kind, new ArrayList<>(tabs), tab, new ArrayList<>(items));
    }

    /** The user chose another season: what is known belongs to the previous one. */
    void expectTab(String name) {
        clear();
        tab = name;
    }

    /** Whether the wanted item comes before the ones in view. */
    boolean above(String key, Menu seen) {
        return !seen.items.isEmpty() && indexOf(key) < indexOf(seen.items.get(0).key);
    }

    private void clear() {
        items.clear();
        top = bottom = false;
    }

    private int before(List<String> seen) {
        for (String t : seen) if (tabs.contains(t)) return tabs.indexOf(t);
        return tabs.size();
    }

    private void merge(List<Menu.Item> seen) {
        boolean selection = false;
        for (Menu.Item i : seen) selection |= i.selected;
        if (selection) items.replaceAll(i -> i.selected ? i.unselected() : i);
        int after = -1;
        for (Menu.Item i : seen) {
            int at = indexOf(i.key);
            if (at >= 0) {
                items.set(at, i);
            } else {
                at = i.number > 0 ? place(i.number) : after >= 0 ? after + 1 : items.size();
                items.add(at, i);
            }
            after = at;
        }
    }

    private int place(int number) {
        int at = 0;
        while (at < items.size() && items.get(at).number < number) at++;
        return at;
    }

    private int indexOf(String key) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).key.equals(key)) return i;
        return -1;
    }
}
