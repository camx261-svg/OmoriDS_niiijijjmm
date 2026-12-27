package com.thor.noirpanel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** What a section has to offer: posters side by side, channels in two columns, or a keyboard to search. */
@SuppressLint("ViewConstructor")
final class ShelfPage extends LinearLayout {
    interface Listener {
        void card(Shelf.Card card);

        void category(String name);

        /** The user is getting to the end of the cards. */
        void more();

        /** The section is to be loaded again. */
        void reload();

        void start();

        void typed(String text, boolean search);
    }

    private static final int CHANNEL = 76, GAP = 8;

    final Section section;
    private final Listener listener;
    private final Pictures pictures;
    private final float dp = getResources().getDisplayMetrics().density;
    private final TextView query, note;
    private final LinearLayout tabs;
    private final HorizontalScrollView tabScroll, across;
    private final ScrollView down;
    private final FrameLayout body, board; // the board holds the cards
    private final LinearLayout film;
    private CardView filmCard;
    private final TextView startButton;
    private final KeysView keys;

    private Shelf shelf;
    private boolean posters = true;
    private boolean typing;
    private boolean moved; // the user has scrolled
    private int boardWidth, boardHeight; // the room the cards were laid out for
    private String text = "";
    private String waiting;

    ShelfPage(Context c, Section section, Pictures pictures, Listener listener) {
        super(c);
        this.pictures = pictures;
        this.section = section;
        this.listener = listener;
        typing = section == Section.SEARCH;
        setOrientation(VERTICAL);

        query = pill("", false);
        query.setGravity(Gravity.CENTER_VERTICAL);
        query.setTextSize(18);
        query.setSingleLine();
        query.setEllipsize(TextUtils.TruncateAt.START);
        query.setContentDescription("Texto que se busca");
        query.setOnClickListener(v -> {
            typing = true;
            arrange();
        });
        LayoutParams q = new LayoutParams(-1, px(46));
        q.setMargins(px(10), 0, px(10), px(6));
        addView(query, q);

        tabs = new LinearLayout(c);
        tabs.setPadding(px(10), 0, px(2), 0);
        tabScroll = new HorizontalScrollView(c);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.addView(tabs);
        addView(tabScroll, new LayoutParams(-1, px(46)));

        body = new FrameLayout(c);
        board = new FrameLayout(c);
        across = new HorizontalScrollView(c);
        across.setHorizontalScrollBarEnabled(false);
        down = new ScrollView(c);
        down.setVerticalScrollBarEnabled(false);
        for (FrameLayout s : new FrameLayout[]{across, down}) {
            s.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
                moved = true;
                checkEnd();
            });
            body.addView(s, new FrameLayout.LayoutParams(-1, -1));
        }
        across.addView(board);
        note = new TextView(c);
        note.setTextColor(0xE6FFFFFF);
        note.setTextSize(16);
        note.setGravity(Gravity.CENTER);
        body.addView(note, new FrameLayout.LayoutParams(-1, -1));

        film = new LinearLayout(c);
        film.setGravity(Gravity.CENTER);
        startButton = pill("", true);
        startButton.setTextSize(20);
        startButton.setMaxLines(2);
        startButton.setOnClickListener(v -> listener.start());
        LayoutParams b = new LayoutParams(px(200), px(76));
        b.setMargins(px(24), 0, 0, 0);
        film.addView(startButton, b);
        body.addView(film, new FrameLayout.LayoutParams(-1, -1));

        keys = new KeysView(c, section.main, this::key);
        FrameLayout.LayoutParams k = new FrameLayout.LayoutParams(-1, -1);
        k.setMargins(px(8), px(2), px(8), px(8));
        body.addView(keys, k);
        body.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, ob) -> {
            if (r - l != boardWidth || bottom - t != boardHeight) post(this::lay);
        });
        addView(body, new LayoutParams(-1, 0, 1));
    }

    private int px(float v) { return Math.round(v * dp); }

    void update(Shelf next) {
        Shelf before = shelf;
        shelf = next;
        if (before == null || !before.tabs.equals(next.tabs) || !before.tab.equals(next.tab)) showTabs();
        // On the page of a film the cards stay as they were, for when the user comes back.
        if (next.start.isEmpty()) showCards();
        else showFilm();
        arrange();
        post(this::checkEnd);
    }

    /** Marks what the user chose while NoirTV gets to it; null for nothing. */
    void waitFor(String key) {
        waiting = key;
        for (int i = 0; i < board.getChildCount(); i++) {
            CardView v = (CardView) board.getChildAt(i);
            v.setWaiting(v.card().key().equals(key));
        }
    }

    /** Another category is on its way: the old cards make room. */
    void clear() {
        board.removeAllViews();
        moved = false;
        across.scrollTo(0, 0);
        down.scrollTo(0, 0);
        note.setText("Cargando…");
        note.setVisibility(VISIBLE);
    }

    private void arrange() {
        boolean search = section == Section.SEARCH, onFilm = shelf != null && !shelf.start.isEmpty();
        boolean write = typing && !onFilm, cards = !write && !onFilm;
        query.setVisibility(search && !onFilm ? VISIBLE : GONE);
        query.setText(text.isEmpty() ? "¿Qué quieres ver?" : typing ? text + "|" : text);
        keys.setVisibility(write ? VISIBLE : GONE);
        film.setVisibility(onFilm ? VISIBLE : GONE);
        tabScroll.setVisibility(cards && shelf != null && (!search || !shelf.tabs.isEmpty()) ? VISIBLE : GONE);
        across.setVisibility(cards && posters ? VISIBLE : GONE);
        down.setVisibility(cards && !posters ? VISIBLE : GONE);
        note.setVisibility(cards && board.getChildCount() == 0 ? VISIBLE : GONE);
        if (note.getText().length() == 0) note.setText("Cargando…");
    }

    // ---- Cards

    private void showCards() {
        int tall = 0;
        for (Shelf.Card c : shelf.cards) if (c.tall) tall++;
        boolean nowPosters = shelf.cards.isEmpty() ? posters : tall * 2 >= shelf.cards.size();
        if (nowPosters != posters) {
            posters = nowPosters;
            board.removeAllViews();
            ((ViewGroup) board.getParent()).removeView(board);
            (posters ? across : down).addView(board);
        }
        int same = 0;
        List<Shelf.Card> cards = shelf.cards;
        while (same < cards.size() && same < board.getChildCount()
                && ((CardView) board.getChildAt(same)).card().key().equals(cards.get(same).key())) same++;
        if (same == 0) {
            moved = false;
            across.scrollTo(0, 0);
            down.scrollTo(0, 0);
        }
        if (same < board.getChildCount()) board.removeViews(same, board.getChildCount() - same);
        for (int i = same; i < cards.size(); i++) {
            CardView v = new CardView(getContext(), section, cards.get(i), posters, i - same, pictures);
            v.setOnClickListener(x -> listener.card(v.card()));
            v.setWaiting(cards.get(i).key().equals(waiting));
            board.addView(v);
        }
        for (int i = 0; i < cards.size(); i++) {
            ((CardView) board.getChildAt(i)).set(cards.get(i));
        }
        lay();
    }

    private void lay() {
        int w = boardWidth = body.getWidth(), h = boardHeight = body.getHeight();
        if (w == 0 || h == 0) return;
        int gap = px(GAP), side = px(10), n = board.getChildCount();
        int cw = posters ? Math.min(Math.round((h - px(58)) * 0.68f), w * 2 / 5) : (w - 2 * side - gap) / 2;
        int ch = posters ? Math.min(h - px(8), Math.round(cw / 0.68f) + px(50)) : px(CHANNEL);
        for (int i = 0; i < n; i++) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(cw, ch);
            p.leftMargin = side + (posters ? i : i % 2) * (cw + gap);
            p.topMargin = posters ? (h - ch) / 2 : i / 2 * (ch + gap);
            board.getChildAt(i).setLayoutParams(p);
        }
        board.setPadding(0, 0, posters ? side : 0, posters ? 0 : side);
    }

    private void checkEnd() {
        if (shelf == null || !shelf.more || shelf.cards.isEmpty() || !shelf.start.isEmpty() || typing) return;
        int left = posters ? board.getWidth() - across.getWidth() - across.getScrollX()
                : board.getHeight() - down.getHeight() - down.getScrollY();
        // Without the user having asked for more, NoirTV is not to be moved.
        if (moved && left < (posters ? across.getWidth() : down.getHeight())) listener.more();
    }

    private void showFilm() {
        startButton.setText(shelf.start);
        Shelf.Card c = shelf.opened;
        CardView had = filmCard;
        if (had != null && (c == null || !had.card().key().equals(c.key()))) {
            film.removeView(had);
            filmCard = had = null;
        }
        if (c == null) return;
        if (had == null) {
            filmCard = had = new CardView(getContext(), section, c, true, 0, pictures);
            had.setClickable(false);
            film.addView(had, 0, new LayoutParams(px(180), px(300)));
        }
        had.set(c);
    }

    // ---- Categories

    private void showTabs() {
        tabs.removeAllViews();
        for (String name : shelf.tabs) {
            boolean on = name.equals(shelf.tab);
            TextView t = pill(name, on);
            t.setOnClickListener(v -> listener.category(name));
            LayoutParams p = new LayoutParams(-2, px(38));
            p.setMargins(0, 0, px(7), 0);
            tabs.addView(t, p);
            if (on) t.post(() -> tabScroll.scrollTo(Math.max(0, t.getLeft() - px(60)), 0));
        }
        if (section != Section.SEARCH) addReload();
    }

    private void addReload() {
        TextView t = pill("↻", false);
        t.setTextSize(19);
        t.setContentDescription("Volver a cargar esta sección");
        t.setOnClickListener(v -> listener.reload());
        LayoutParams p = new LayoutParams(-2, px(38));
        p.setMargins(0, 0, px(7), 0);
        tabs.addView(t, p);
    }

    private TextView pill(String name, boolean on) {
        TextView t = new TextView(getContext());
        t.setText(name);
        t.setTextSize(15);
        t.setTextColor(on ? section.main : Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(16), 0, px(16), 0);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(on ? 0xFFFFFFFF : 0x66000000);
        shape.setStroke(px(1.2f), 0x50FFFFFF);
        shape.setCornerRadius(px(38));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55888888), shape, null));
        return t;
    }

    // ---- Writing

    private void key(String key) {
        if (key.equals(KeysView.SEARCH)) {
            if (text.trim().isEmpty()) return;
            typing = false;
            clear();
            note.setText("Buscando…");
            listener.typed(text.trim(), true);
        } else {
            if (key.equals(KeysView.DELETE)) {
                if (text.isEmpty()) return;
                text = text.substring(0, text.length() - 1);
            } else if (text.length() < 60) text += key;
            listener.typed(text, false);
        }
        arrange();
    }
}
