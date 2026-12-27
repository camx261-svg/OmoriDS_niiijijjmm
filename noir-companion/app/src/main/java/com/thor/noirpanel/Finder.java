package com.thor.noirpanel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds NoirTV's buttons among its on-screen elements. Labels are those of NoirTV 1.9.9 to 2.1.0. */
final class Finder {
    static final String[] NAV = {"Inicio", "En Vivo", "Películas", "Series", "Más"};
    static final String MORE = "Más";
    static final String SHEET_TITLE = "Explorar secciones";
    static final String LIBRARY = "Mi Perfil (Historial y Marcadores)";
    static final String BACK = "Volver";
    static final String CLOSE = "Cerrar";
    static final String LOCKED = "Pantalla bloqueada";

    /** Extra buttons of the player, in the order the panel shows them. */
    static final String[] OPTIONS = {"Canales", "Episodios", "Audio", "Subtítulos", "Calidad"};
    /** Headings of a film's or series' own page; up to 1.9.9 they were all in capitals. */
    private static final String[] INFO = {
            "Sinopsis", "Temporadas y episodios", "Títulos relacionados", "Ficha técnica"};

    /** The large button on that page: "REPRODUCIR", "CONTINUAR · 12:34", "CONTINUAR T1 E2", "VER T1 E1". */
    private static final Pattern START = Pattern.compile("REPRODUCIR|CONTINUAR (· |T\\d).*|VER T\\d.*");

    private Finder() {}

    static UiNode byLabel(List<UiNode> nodes, String label) {
        for (UiNode n : nodes) if (n.visible() && n.is(label)) return n.target();
        return null;
    }

    /**
     * A button of the main navigation bar. "Películas" or "Series" are also headings elsewhere,
     * so it only counts when other sections are lined up with it.
     */
    static UiNode nav(List<UiNode> nodes, String label) {
        for (UiNode n : nodes) {
            if (!n.visible() || !n.is(label)) continue;
            UiNode t = n.target();
            if (t.clickable && alignedSections(nodes, t) >= 3) return t;
        }
        return null;
    }

    static boolean browsing(List<UiNode> nodes) { return nav(nodes, NAV[0]) != null; }

    private static int alignedSections(List<UiNode> nodes, UiNode with) {
        int tolerance = Math.max(8, (with.bottom - with.top) / 2);
        Set<String> found = new HashSet<>();
        for (UiNode n : nodes) {
            if (!n.visible()) continue;
            for (String s : NAV) {
                if (n.is(s) && Math.abs(n.target().cy() - with.cy()) <= tolerance) found.add(s);
            }
        }
        return found.size();
    }

    /** An entry of the "Más" sheet: the first one with that name below the sheet's title. */
    static UiNode inSheet(List<UiNode> nodes, String label) {
        UiNode title = null;
        for (UiNode n : nodes) if (n.visible() && n.is(SHEET_TITLE)) title = n;
        if (title == null) return null;
        UiNode best = null;
        for (UiNode n : nodes) {
            if (!n.visible() || !n.is(label) || n.top < title.bottom) continue;
            UiNode t = n.target();
            if (t.clickable && (best == null || t.top < best.top)) best = t;
        }
        return best;
    }

    /** Play/pause has no label: it is the button halfway between the ones at its sides. */
    static UiNode playPause(List<UiNode> nodes) {
        UiNode found = between(nodes, "-10s", "+10s");
        return found != null ? found : between(nodes, "Ant", "Sig");
    }

    private static UiNode between(List<UiNode> nodes, String leftLabel, String rightLabel) {
        UiNode l = byLabel(nodes, leftLabel), r = byLabel(nodes, rightLabel);
        if (l == null || r == null) return null;
        int x = (l.cx() + r.cx()) / 2, y = (l.cy() + r.cy()) / 2;
        UiNode best = null;
        for (UiNode n : nodes) {
            if (!n.clickable || !n.visible() || n == l || n == r) continue;
            if (n.left < l.right - 4 || n.right > r.left + 4) continue; // skips the full-screen layer
            if (x < n.left || x > n.right || y < n.top || y > n.bottom) continue;
            if (best == null || n.area() < best.area()) best = n;
        }
        return best;
    }

    /** The player's progress bar. It counts milliseconds, which tells it from any other slider. */
    static UiNode timeline(List<UiNode> nodes) {
        UiNode best = null;
        for (UiNode n : nodes) {
            if (!n.visible() || n.max < 10_000) continue;
            if (best == null || n.right - n.left > best.right - best.left) best = n;
        }
        return best;
    }

    static boolean playerControlsVisible(List<UiNode> nodes) {
        return byLabel(nodes, "-10s") != null || byLabel(nodes, "Ant") != null
                || byLabel(nodes, "Bloquear pantalla") != null;
    }

    static boolean locked(List<UiNode> nodes) {
        for (UiNode n : nodes) if (n.visible() && n.text.startsWith(LOCKED)) return true;
        return false;
    }

    /**
     * Video playing with its controls hidden: almost nothing to press on screen. Only then is it
     * safe to tap the middle of NoirTV; anywhere else that tap could open something.
     */
    static boolean looksLikeHiddenPlayer(List<UiNode> nodes, long screenArea) {
        if (browsing(nodes) || playerControlsVisible(nodes)) return false;
        int small = 0;
        for (UiNode n : nodes) if (n.clickable && n.visible() && n.area() < screenArea / 2) small++;
        return small <= 1;
    }

    /** What has to happen next for one of the player's buttons to be pressed. */
    enum Step { CLOSE_WINDOW, CLOSE_PANEL, PRESS, MISSING, REVEAL, NO_VIDEO, LOCKED, UNKNOWN }

    /**
     * @param menuWindow a menu of NoirTV is open in a window of its own, on top of the video
     * @param inPlayer   a video was playing the last time NoirTV could be read
     */
    static Step next(List<UiNode> nodes, boolean menuWindow, boolean inPlayer, long screenArea,
            Function<List<UiNode>, UiNode> find) {
        if (locked(nodes)) return Step.LOCKED;
        boolean controls = playerControlsVisible(nodes);
        boolean player = controls || inPlayer;
        // An open menu covers the buttons, so it goes first even if they can be read behind it.
        if (player && menuWindow) return Step.CLOSE_WINDOW;
        if (player && byLabel(nodes, CLOSE) != null) return Step.CLOSE_PANEL;
        if (browsing(nodes)) return Step.NO_VIDEO;
        if (find.apply(nodes) != null) return Step.PRESS;
        if (controls) return Step.MISSING;
        if (infoPage(nodes)) return Step.NO_VIDEO;
        return inPlayer || looksLikeHiddenPlayer(nodes, screenArea) ? Step.REVEAL : Step.UNKNOWN;
    }

    /** An episode's row starts with its number: "E12 • Title", or just "E12" beside the title. */
    private static final Pattern EPISODE = Pattern.compile("E(\\d+)(?:\\s*[•·:-]\\s*(.*))?", Pattern.DOTALL);
    private static final Pattern SEASON = Pattern.compile("Temporada \\d+|Especiales");
    private static final String NOW_PLAYING = "REPRODUCIENDO", CHOSEN = "Seleccionado";

    /** The list open over the video, with the part of it that is in view. Null if there is none. */
    static Menu menu(List<UiNode> nodes) {
        UiNode title = heading(nodes);
        if (title != null) {
            List<Menu.Item> items = new ArrayList<>();
            for (Row r : rows(nodes, title)) items.add(r.item);
            return items.isEmpty() ? null : new Menu(kind(title), new ArrayList<>(), "", items);
        }
        if (byLabel(nodes, CLOSE) == null) return null;
        List<Menu.Item> items = new ArrayList<>();
        for (Row r : episodes(nodes)) items.add(r.item);
        if (items.isEmpty()) return null;
        List<String> tabs = new ArrayList<>();
        String tab = "";
        for (UiNode n : nodes) {
            if (!n.visible() || !SEASON.matcher(n.text).matches() || !n.target().clickable || tabs.contains(n.text)) continue;
            tabs.add(n.text);
            if (n.selected || n.target().selected) tab = n.text;
        }
        return new Menu(Menu.Kind.EPISODES, tabs, tab, items);
    }

    /** Where to press for an item of the open list. Null when it is out of view. */
    static UiNode item(List<UiNode> nodes, String key) {
        UiNode title = heading(nodes);
        for (Row r : title != null ? rows(nodes, title) : episodes(nodes)) if (r.item.key.equals(key)) return r.node;
        return null;
    }

    /** NoirTV's own list, to scroll it. Null when all of it fits on screen. */
    static UiNode scroller(List<UiNode> nodes) {
        UiNode title = heading(nodes);
        for (Row r : title != null ? rows(nodes, title) : episodes(nodes)) return r.node.scroller();
        return null;
    }

    static UiNode season(List<UiNode> nodes, String name) {
        for (UiNode n : nodes) {
            if (n.visible() && (name == null ? SEASON.matcher(n.text).matches() : n.text.equals(name))
                    && n.target().clickable) return n.target();
        }
        return null;
    }

    private static final class Row {
        final UiNode node;
        final Menu.Item item;

        Row(UiNode node, Menu.Item item) {
            this.node = node;
            this.item = item;
        }
    }

    private static Menu.Kind kind(UiNode heading) {
        String t = heading.text;
        if (t.equalsIgnoreCase("Idioma y Audio")) return Menu.Kind.AUDIO;
        if (t.equalsIgnoreCase("Calidad de Video")) return Menu.Kind.QUALITY;
        if (t.equalsIgnoreCase("Subtítulos")) return Menu.Kind.SUBTITLES;
        return t.equalsIgnoreCase("¿Continuar viendo?") ? Menu.Kind.RESUME : null;
    }

    private static UiNode heading(List<UiNode> nodes) {
        // "Subtítulos" is also one of the player's buttons, but those can be pressed.
        for (UiNode n : nodes) if (n.visible() && kind(n) != null && !n.target().clickable) return n;
        return null;
    }

    /** Everything to press below the heading, in its own window. */
    private static List<Row> rows(List<UiNode> nodes, UiNode heading) {
        List<Row> out = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        UiNode root = heading.root();
        for (UiNode row : nodes) {
            if (!row.clickable || !row.visible() || row.top < heading.bottom - 4 || row.root() != root) continue;
            List<String> texts = new ArrayList<>();
            boolean chosen = texts(nodes, row, texts);
            if (texts.isEmpty() || texts.contains(CLOSE)) continue;
            String key = texts.get(0);
            for (int i = 2; !keys.add(key); i++) key = texts.get(0) + "#" + i;
            out.add(new Row(row, new Menu.Item(key, texts.get(0), texts.size() > 1 ? texts.get(1) : "", 0, chosen)));
        }
        return out;
    }

    private static List<Row> episodes(List<UiNode> nodes) {
        List<Row> out = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (UiNode row : nodes) {
            if (!row.clickable || !row.visible()) continue;
            List<String> texts = new ArrayList<>();
            boolean chosen = texts(nodes, row, texts);
            int number = 0;
            String title = "", detail = "";
            for (String t : texts) {
                Matcher m = EPISODE.matcher(t);
                if (number == 0 && m.matches()) {
                    number = m.group(1).length() > 6 ? 0 : Integer.parseInt(m.group(1));
                    if (m.group(2) != null) title = m.group(2).trim();
                } else if (t.equals(NOW_PLAYING)) {
                    chosen = true;
                } else if (number > 0 && title.isEmpty()) {
                    title = t;
                } else if (detail.isEmpty()) {
                    detail = t;
                }
            }
            if (number == 0 || !keys.add("E" + number)) continue;
            out.add(new Row(row, new Menu.Item("E" + number, title.isEmpty() ? "Episodio " + number : title,
                    chosen ? "Reproduciendo" : detail, number, chosen)));
        }
        return out;
    }

    /** What is written in a row. Returns whether it is marked as the chosen one. */
    private static boolean texts(List<UiNode> nodes, UiNode row, List<String> out) {
        boolean chosen = row.selected;
        String only = "";
        for (UiNode n : nodes) {
            if (n.target() != row) continue;
            chosen |= n.selected || n.desc.equals(CHOSEN);
            if (!n.text.isEmpty() && !out.contains(n.text)) out.add(n.text);
            if (only.isEmpty() && !n.desc.equals(CHOSEN)) only = n.desc;
        }
        if (out.isEmpty() && !only.isEmpty()) out.add(only);
        return chosen;
    }

    // ---- What a section offers

    static final String RUN_SEARCH = "Ejecutar búsqueda";

    /** A card on NoirTV's screen. */
    static final class Spot {
        final UiNode node, picture;
        Shelf.Card card;
        /** The part of the picture in view, and how much of it that is. */
        int top, bottom;
        float share = 1;

        Spot(UiNode node, UiNode picture, Shelf.Card card) {
            this.node = node;
            this.picture = picture;
            this.card = card;
            top = picture.top;
            bottom = picture.bottom;
        }
    }

    /** The upper edge of the bar along the bottom, which lies over the page; the screen's end without one. */
    static int barTop(List<UiNode> nodes, int height) {
        UiNode home = nav(nodes, NAV[0]);
        int top = home == null ? height : home.target().top;
        return top > height * 3 / 4 ? Math.min(top, height) : height;
    }

    /** Films, series and channels in view. NoirTV gives each picture the title as its description. */
    static List<Spot> cards(List<UiNode> nodes, int width, int height) {
        Map<UiNode, List<UiNode>> inside = new LinkedHashMap<>();
        int barTop = barTop(nodes, height);
        for (UiNode n : nodes) {
            if (!n.visible()) continue;
            UiNode t = n.target();
            if (t.clickable) inside.computeIfAbsent(t, k -> new ArrayList<>()).add(n);
        }
        List<Spot> out = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (Map.Entry<UiNode, List<UiNode>> e : inside.entrySet()) {
            UiNode box = e.getKey();
            if (box.area() * 1000 < 6L * width * height || box.area() * 10 > 3L * width * height) continue;
            Spot s = card(box, e.getValue(), width, height);
            if (s != null && s.top < barTop && keys.add(s.card.key())) out.add(s);
        }
        for (Spot s : out) s.bottom = Math.min(s.bottom, barTop);
        for (Spot s : out) measure(s, out);
        return out;
    }

    /** Works out how much of the picture is in view, from the cards that stand with it. */
    private static void measure(Spot s, List<Spot> all) {
        int wide = 0, high = 0;
        for (Spot o : all) if (o.node.scroller() == s.node.scroller()) wide = Math.max(wide, o.picture.right - o.picture.left);
        for (Spot o : all) {
            int w = o.picture.right - o.picture.left;
            if (o == s || Math.abs(w - wide) <= wide / 25) high = Math.max(high, o.picture.bottom - o.picture.top);
        }
        if (wide == 0 || high == 0) {
            s.share = 0;
            return;
        }
        s.share = (float) (s.bottom - s.top) / high * (s.picture.right - s.picture.left) / wide;
        boolean tall = high * 100 > wide * 115;
        if (tall != s.card.tall) s.card = new Shelf.Card(s.card.title, s.card.detail, s.card.number, tall);
    }

    // ---- The rows of a section, each with its name and "Ver todo" above

    private static final String SEE_ALL = "Ver todo";

    /** The names of the rows in view, from the top down. */
    static List<UiNode> headers(List<UiNode> nodes) {
        List<UiNode> out = new ArrayList<>();
        for (UiNode all : nodes) {
            if (!all.visible() || !all.text.equals(SEE_ALL)) continue;
            UiNode name = null;
            for (UiNode n : nodes) {
                if (!n.visible() || n.text.isEmpty() || n.text.equals(SEE_ALL) || n.left >= all.left) continue;
                if (Math.abs(n.cy() - all.cy()) > (all.bottom - all.top) || n.target().clickable) continue;
                if (name == null || n.left < name.left) name = n;
            }
            if (name != null) out.add(name);
        }
        out.sort((a, b) -> a.top - b.top);
        return out;
    }

    /** The cards of the row with that name above, from left to right. */
    static List<Spot> rail(List<Spot> spots, List<UiNode> headers, UiNode header) {
        int next = Integer.MAX_VALUE;
        for (UiNode h : headers) if (h.top > header.bottom) next = Math.min(next, h.top);
        List<Spot> out = new ArrayList<>();
        for (Spot s : spots) if (s.node.cy() > header.bottom && s.node.top < next) out.add(s);
        out.sort((a, b) -> a.node.left - b.node.left);
        return out;
    }

    private static Spot card(UiNode box, List<UiNode> parts, int width, int height) {
        List<String> texts = new ArrayList<>();
        for (UiNode n : parts) if (!n.text.isEmpty()) texts.add(n.text);
        for (UiNode n : parts) {
            if (n.desc.isEmpty() || !n.text.isEmpty() || n == box) continue;
            boolean named = false;
            for (String t : texts) named |= t.contains(n.desc);
            boolean large = n.area() * 100 >= box.area() * 35 && box.bottom - box.top >= height * 12 / 100;
            if (!large && !(named && box.right - box.left >= width * 12 / 100)) continue;
            String number = "";
            StringBuilder detail = new StringBuilder();
            for (String t : texts) {
                if (number.isEmpty() && t.matches("\\d{1,5}")) {
                    // A year is not a channel's number.
                    if (!named || !t.matches("(19|20)\\d\\d")) {
                        number = t;
                        continue;
                    }
                }
                if (t.equals("·") || t.equals("•") || t.contains(n.desc)) continue;
                if (detail.length() > 0) detail.append(" · ");
                detail.append(t);
            }
            boolean tall = (n.bottom - n.top) * 100 > (n.right - n.left) * 115;
            return new Spot(box, n, new Shelf.Card(n.desc, detail.toString(), tall ? "" : number, tall));
        }
        return null;
    }

    /** The section's categories: a row of small buttons with nothing but a name, above the cards. */
    static List<UiNode> categories(List<UiNode> nodes, int height) {
        List<UiNode> best = new ArrayList<>();
        for (UiNode first : nodes) {
            if (!category(first, height)) continue;
            List<UiNode> row = new ArrayList<>();
            for (UiNode n : nodes) {
                if (category(n, height) && n.target().scroller() == first.target().scroller()
                        && Math.abs(n.cy() - first.cy()) < 12) row.add(n);
            }
            if (row.size() >= 3 && (best.isEmpty() || row.get(0).top < best.get(0).top)) best = row;
        }
        return best;
    }

    private static boolean category(UiNode n, int height) {
        if (!n.visible() || n.text.isEmpty() || n.text.length() > 28) return false;
        UiNode t = n.target(), list = t.scroller();
        return t.clickable && list != null && !list.vertical && t.bottom - t.top < height / 9;
    }

    /** Where NoirTV takes writing. */
    static UiNode field(List<UiNode> nodes) {
        for (UiNode n : nodes) if (n.visible() && n.editable) return n;
        return null;
    }

    /** Where to tap the video, as {x, y}: a spot with no button under it. Null if there is none. */
    static int[] emptySpot(List<UiNode> nodes, int left, int top, int right, int bottom, int attempt) {
        long area = (long) (right - left) * (bottom - top);
        int[] heights = {50, 35, 65};
        for (int i = 0; i < heights.length; i++) {
            int x = (left + right) / 2;
            int y = top + (bottom - top) * heights[(i + attempt) % heights.length] / 100;
            boolean free = true;
            for (UiNode n : nodes) {
                if (n.clickable && n.visible() && n.area() < area / 2
                        && x >= n.left && x <= n.right && y >= n.top && y <= n.bottom) free = false;
            }
            if (free) return new int[] {x, y};
        }
        return null;
    }

    /** NoirTV's own back button; most screens call it "Volver", some "Atrás". */
    static UiNode back(List<UiNode> nodes) {
        UiNode n = byLabel(nodes, BACK);
        return n != null ? n : byLabel(nodes, "Atrás");
    }

    /** The page about a film or series, or any other page with a way back that is not the player. */
    static boolean infoPage(List<UiNode> nodes) {
        if (playerControlsVisible(nodes)) return false;
        if (back(nodes) != null) return true;
        for (UiNode n : nodes) {
            if (!n.visible()) continue;
            for (String s : INFO) if (n.text.equalsIgnoreCase(s)) return true;
        }
        return false;
    }

    /** The button that starts the film or series whose page is open; its picture is right above. */
    static UiNode startButton(List<UiNode> nodes) {
        for (UiNode n : nodes) if (n.visible() && START.matcher(n.text).matches()) return n.target();
        return null;
    }

    /** What the player's visible controls say about the video. Null when they are not conclusive. */
    static Showing playing(List<UiNode> nodes) {
        Showing.Mode mode;
        // Skipping ten seconds exists only in recorded video; the channel buttons only in live TV.
        if (byLabel(nodes, "-10s") != null) {
            mode = byLabel(nodes, "Episodios") != null ? Showing.Mode.SERIES : Showing.Mode.MOVIE;
        } else if (byLabel(nodes, "Ant") != null || byLabel(nodes, "Sig") != null
                || byLabel(nodes, "Canales") != null) {
            mode = Showing.Mode.LIVE;
        } else {
            return null;
        }
        List<String> options = new ArrayList<>();
        for (String o : OPTIONS) if (byLabel(nodes, o) != null) options.add(o);
        return new Showing(mode, title(nodes), options);
    }

    /** The title sits to the right of the back button; a second line may follow below it. */
    static String title(List<UiNode> nodes) {
        UiNode back = byLabel(nodes, BACK);
        if (back == null) return "";
        int reach = back.bottom - back.top;
        UiNode best = null;
        for (UiNode n : nodes) {
            if (!n.visible() || n.text.isEmpty() || n.target().clickable) continue;
            if (n.left < back.right || n.cy() < back.top - reach / 2 || n.cy() > back.bottom + reach / 2) continue;
            if (best == null || n.left < best.left || (n.left == best.left && n.top < best.top)) best = n;
        }
        return best == null ? "" : best.text;
    }
}
