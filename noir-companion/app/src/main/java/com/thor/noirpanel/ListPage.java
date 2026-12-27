package com.thor.noirpanel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The list NoirTV has open, in large. It grows as more of it gets read, without moving under the finger. */
@SuppressLint("ViewConstructor")
final class ListPage extends LinearLayout {
    interface Listener {
        void item(Menu.Item item);

        void season(String name);
    }

    private static final int ROW = 72, GAP = 8;

    final Menu.Kind kind;
    private final Listener listener;
    private final float dp = getResources().getDisplayMetrics().density;
    private final LinearLayout seasons, rows;
    private final HorizontalScrollView seasonScroll;
    private final ScrollView scroll;
    private Menu menu;
    private int accent;
    private boolean found; // the chosen item has been brought into view

    ListPage(Context c, Menu.Kind kind, Listener listener) {
        super(c);
        this.kind = kind;
        this.listener = listener;
        setOrientation(VERTICAL);
        seasons = new LinearLayout(c);
        seasonScroll = new HorizontalScrollView(c);
        seasonScroll.setHorizontalScrollBarEnabled(false);
        seasonScroll.addView(seasons);
        addView(seasonScroll, new LayoutParams(-1, px(50)));
        rows = new LinearLayout(c);
        rows.setOrientation(VERTICAL);
        rows.setPadding(0, px(4), 0, px(12));
        scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        if (kind != Menu.Kind.EPISODES) rows.setGravity(Gravity.CENTER_VERTICAL);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(18));
        scroll.addView(rows, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, 0, 1));
    }

    private int px(float v) { return Math.round(v * dp); }

    void update(Menu next, int color) {
        boolean another = menu == null || !menu.tab.equals(next.tab);
        if (menu == null || another || color != accent || !menu.tabs.equals(next.tabs)) showSeasons(next, color);
        accent = color;
        menu = next;
        if (another) {
            rows.removeAllViews();
            found = false;
            scroll.scrollTo(0, 0);
        }
        int above = 0, chosen = -1;
        for (int i = 0; i < next.items.size(); i++) {
            Menu.Item item = next.items.get(i);
            if (item.selected) chosen = i;
            RowView there = i < rows.getChildCount() ? (RowView) rows.getChildAt(i) : null;
            if (there != null && there.item().key.equals(item.key)) {
                there.set(item, color);
                continue;
            }
            int old = find(item.key);
            if (old > i) { // what stood between is gone
                rows.removeViews(i, old - i);
                ((RowView) rows.getChildAt(i)).set(item, color);
                continue;
            }
            RowView row = new RowView(getContext(), item, color, i);
            row.setOnClickListener(v -> listener.item(row.item()));
            LayoutParams p = new LayoutParams(-1, px(ROW));
            p.setMargins(0, 0, 0, px(GAP));
            if (there != null && there.getTop() - scroll.getScrollY() < px(ROW)) above++;
            rows.addView(row, i, p);
        }
        while (rows.getChildCount() > next.items.size()) rows.removeViewAt(rows.getChildCount() - 1);
        if (!found && chosen >= 0) {
            found = true;
            int y = Math.max(0, chosen * px(ROW + GAP) - px(ROW / 2f));
            scroll.post(() -> scroll.scrollTo(0, y));
        } else if (above > 0 && scroll.getScrollY() > 0) {
            int by = above * (px(ROW) + px(GAP));
            scroll.post(() -> scroll.scrollBy(0, by));
        }
    }

    /** Marks what the user chose while NoirTV gets to it; null for nothing. */
    void waitFor(String key) {
        for (int i = 0; i < rows.getChildCount(); i++) {
            RowView r = (RowView) rows.getChildAt(i);
            r.setWaiting(r.item().key.equals(key));
        }
    }

    private int find(String key) {
        for (int i = 0; i < rows.getChildCount(); i++) {
            if (((RowView) rows.getChildAt(i)).item().key.equals(key)) return i;
        }
        return -1;
    }

    private void showSeasons(Menu next, int color) {
        seasonScroll.setVisibility(next.tabs.size() > 1 ? VISIBLE : GONE);
        seasons.removeAllViews();
        List<View> chosen = new ArrayList<>();
        for (String name : next.tabs) {
            boolean on = name.equals(next.tab);
            TextView t = new TextView(getContext());
            t.setText(name);
            t.setTextSize(15);
            t.setTextColor(Color.WHITE);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(18), 0, px(18), 0);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(on ? color : 0x99000000);
            shape.setStroke(px(1.5f), on ? 0xCCFFFFFF : 0x40FFFFFF);
            shape.setCornerRadius(px(22));
            t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape, null));
            t.setOnClickListener(v -> listener.season(name));
            LayoutParams p = new LayoutParams(-2, px(42));
            p.setMargins(0, 0, px(8), 0);
            seasons.addView(t, p);
            if (on) chosen.add(t);
        }
        for (View v : chosen) seasonScroll.post(() -> seasonScroll.scrollTo(Math.max(0, v.getLeft() - px(60)), 0));
    }
}
