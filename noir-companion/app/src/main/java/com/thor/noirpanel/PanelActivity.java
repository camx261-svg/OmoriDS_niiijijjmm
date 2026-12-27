package com.thor.noirpanel;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The bottom screen: NoirTV's sections and player controls as large buttons. */
public final class PanelActivity extends Activity {
    private static final int RED = Art.RED, DARK = 0xFF2A2A32, GREY = 0xFFB4B4BE;
    /** Over a picture: see-through buttons and lighter small print. */
    private static final int GLASS = 0x99000000, PALE = 0xFFE4E4EA;

    private static PanelActivity current;

    private TextView status;
    private String message = "Listo";
    private boolean menu; // sections shown over the controls of what is playing
    private boolean started;
    private boolean covered; // a page the user opened is on top: do not replace it by surprise
    private FrameLayout root;
    private ArtView picture;
    private StageView stage; // kept from page to page, so that it never misses a beat
    private GardenView garden;
    private Art art; // what the page was built with

    private static final long TICK_MS = 500;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private boolean dragging, seeking; // the ring shows what the user chose, not the video
    private long chosen;
    private int skips; // ten-second skips asked for and not yet sent
    private boolean playingGuess = true; // for videos that do not tell
    private Showing built; // what the page on screen was made for
    private ListPage list; // on screen while NoirTV has a list open
    private boolean reading; // NoirTV's list is being scrolled to read the rest of it
    private Runnable afterReading; // what the user pressed meanwhile
    private FrameLayout front; // of the page with the garden
    private View load; // loads all sections; only with the whole garden
    private Button loadThis; // for a section of which nothing is known
    private LoadingView loading; // on screen while NoirTV is being gone through
    private long takenAt; // when the user chose the section
    private final Map<Section, String> tabs = new EnumMap<>(Section.class); // the row open in each
    private View corner; // the button that shares its corner with the chosen section's icon
    private ShelfPage shelfPage; // kept while the user looks at something from it
    private boolean stale; // the page should change, but not under the user's finger

    private interface Request { boolean send(NoirService s, Consumer<String> done); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // On its own screen the panel never takes focus, so the gamepad keeps driving NoirTV.
        if (onBottomScreen()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        root = new FrameLayout(this);
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.BLACK);
        picture = new ArtView(this);
        screen.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        stage = new StageView(this, new Controls());
        garden = new GardenView(this, this::go);
        // The colour of a chosen section reaches the very edges.
        screen.setClipChildren(false);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        screen.addView(root, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(screen);
        show();
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        if (NoirService.instance != null) NoirService.instance.watch(true);
        tick();
    }

    @Override protected void onStop() {
        started = false;
        ticker.removeCallbacksAndMessages(null);
        skips = 0;
        seeking = false;
        if (wanted != null) { // a retry may have been waiting
            wanted = null;
            going = false;
            garden.reset();
        }
        if (NoirService.instance != null) {
            NoirService.instance.stopLoading();
            NoirService.instance.watch(false);
        }
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    static void serviceChanged() {
        if (current == null) return;
        if (NoirService.instance != null) NoirService.instance.watch(current.started);
        current.show();
    }

    static void showingChanged() {
        if (current == null || NoirService.instance == null) return;
        if (NoirService.instance.showing.mode == Showing.Mode.BROWSING) current.menu = false;
        if (current.dragging) current.stale = true;
        else if (!current.covered) current.refresh();
    }

    private boolean onBottomScreen() {
        return getWindowManager().getDefaultDisplay().getDisplayId() != Display.DEFAULT_DISPLAY;
    }

    /** Like {@link #show}, but leaves the page alone when only the picture is new. */
    private void refresh() {
        NoirService s = NoirService.instance;
        if (s.scan != null && loading != null) {
            loading.set(s.scan);
            return;
        }
        if (s.scan != null || loading != null) {
            show();
            return;
        }
        if (list != null && wantsList(s) && list.kind == s.menu.kind) {
            paint(s.art);
            list.update(s.menu, accent());
            readOn();
        } else if (list == null && !wantsList(s) && s.showing.equals(built) && (art == null) == (s.art == null)) {
            paint(s.art);
            arrange();
        }
        else show();
    }

    private void show() {
        NoirService s = NoirService.instance;
        paint(s == null ? null : s.art);
        loading = null;
        open(s == null ? setup() : s.scan != null ? loading(s) : wantsList(s) ? list(s) : panel(s.showing));
        built = s == null ? null : s.showing;
        covered = false;
        showTime();
        readOn();
    }

    /** Whether NoirTV's open list goes on screen: not while the user is looking at the sections. */
    private boolean wantsList(NoirService s) { return s.menu != null && !menu; }

    private void paint(Art next) {
        art = next;
        picture.show(next);
        stage.setAccent(accent());
    }

    private int accent() { return art == null ? RED : art.accent; }

    private void open(View page) {
        if (list != null && list.getParent() != page) list = null;
        covered = true;
        dragging = false;
        stale = false;
        built = null;
        root.removeAllViews();
        root.addView(page);
    }

    private void say(String text) {
        message = text;
        if (status != null) status.setText(text);
        else if (!text.startsWith("✓") && !text.equals("…")) garden.notice(text);
    }

    /** Sections while browsing; only the controls that make sense while something plays. */
    private View panel(Showing showing) {
        boolean browsing = showing.mode == Showing.Mode.BROWSING;
        return browsing || menu ? sections(browsing) : remote(column(), showing);
    }

    private View sections(boolean browsing) {
        status = null;
        FrameLayout page = new FrameLayout(this);
        page.setClipChildren(false);
        ViewGroup before = (ViewGroup) garden.getParent();
        if (before != null) before.removeView(garden);
        else garden.enter();
        garden.setOverPicture(!browsing);
        page.addView(garden, new FrameLayout.LayoutParams(-1, -1));
        View back = chip(R.drawable.ic_back, "", "Volver", -1, false, v -> {
            say("…");
            insist(NoirService::back, this::say);
        });
        View other = browsing
                ? chip(R.drawable.ic_more, "", "Más", -1, false, v -> open(tools()))
                : chip(R.drawable.ic_player, "", "Mando", -1, false, v -> {
                    menu = false;
                    show();
                });
        FrameLayout.LayoutParams left = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.START);
        FrameLayout.LayoutParams right = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.END);
        left.setMargins(dp(6), dp(6), 0, 0);
        right.setMargins(0, dp(6), dp(6), 0);
        page.addView(back, left);
        page.addView(other, right);
        load = chip(R.drawable.ic_load, "Cargar", "Cargar todas las secciones", 1, false, v -> load(LOADABLE));
        FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(dp(64), dp(76), Gravity.BOTTOM | Gravity.END);
        low.setMargins(0, 0, dp(4), dp(4));
        page.addView(load, low);
        loadThis = button("Cargar", 0xFFFFFFFF, 18, v -> {
            if (garden.taken() != null) load(Collections.singletonList(garden.taken()));
        });
        loadThis.setTextColor(0xFF1C1C22);
        FrameLayout.LayoutParams middle = new FrameLayout.LayoutParams(dp(190), dp(60), Gravity.TOP | Gravity.START);
        middle.setMargins(dp(26), dp(178), 0, 0);
        page.addView(loadThis, middle);
        front = page;
        corner = other;
        arrange();
        return page;
    }

    /** Puts what the chosen section offers in front of its colour, as soon as there is something. */
    private void arrange() {
        NoirService s = NoirService.instance;
        if (s == null || front == null || garden.getParent() != front) return;
        Section section = garden.taken();
        boolean browsing = s.showing.mode == Showing.Mode.BROWSING;
        load.setVisibility(browsing && section == null ? View.VISIBLE : View.GONE);
        Shelf shelf = browsing && section != null ? offer(s, section) : null;
        boolean known = shelf != null && shelfPage != null && shelfPage.section == section;
        // Once there, the page stays while NoirTV loads something else.
        boolean fits = shelf != null && (known || !shelf.empty());
        loadThis.setVisibility(browsing && !fits && section != null && section != Section.SEARCH ? View.VISIBLE : View.GONE);
        if (section != null) loadThis.setText("Cargar " + section.label);
        long rest = takenAt + 700 - SystemClock.uptimeMillis();
        if (fits && !known && rest > 0) { // the big icon has its moment first
            ticker.removeCallbacks(arrange);
            ticker.postDelayed(arrange, rest);
            loadThis.setVisibility(View.GONE);
            fits = false;
        }
        garden.setAside(fits);
        corner.setVisibility(fits ? View.GONE : View.VISIBLE);
        if (!fits) {
            if (shelfPage != null && shelfPage.getParent() == front) front.removeView(shelfPage);
            return;
        }
        if (!known) {
            if (shelfPage != null) front.removeView(shelfPage);
            shelfPage = new ShelfPage(this, section, s.pictures, new Browsing());
            // It waits for the big icon to be on its way to the corner.
            shelfPage.setAlpha(0);
            shelfPage.animate().alpha(1).setStartDelay(220).setDuration(250);
        }
        if (shelfPage.getParent() != front) {
            if (shelfPage.getParent() != null) ((ViewGroup) shelfPage.getParent()).removeView(shelfPage);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
            p.topMargin = dp(68);
            front.addView(shelfPage, p);
        }
        shelfPage.update(shelf);
    }

    private final Runnable arrange = this::arrange;

    /** What the panel has to show for a section; null for nothing. */
    private Shelf offer(NoirService s, Section section) {
        boolean live = s.shelf != null && s.shelf.section == section;
        // Searches and the page of a film come straight from NoirTV.
        if (live && (section == Section.SEARCH || !s.shelf.start.isEmpty())) return s.shelf;
        return s.catalog.shelf(section, tabs.get(section));
    }

    private static final List<Section> LOADABLE = Arrays.asList(Section.MOVIES, Section.SERIES, Section.ANIME,
            Section.KIDS, Section.LIVE, Section.SPORTS, Section.LIBRARY);

    private void load(List<Section> which) {
        insist((s, done) -> s.load(which, done), garden::notice);
    }

    /** While NoirTV is being gone through. */
    private View loading(NoirService s) {
        LinearLayout page = column();
        loading = new LoadingView(this);
        loading.set(s.scan);
        page.addView(loading, weight(1));
        page.addView(button("Detener", DARK, 16, v -> {
            s.stopLoading();
            ((Button) v).setText("Deteniendo…");
        }), size(52));
        return page;
    }

    private final class Browsing implements ShelfPage.Listener {
        private boolean fetching;

        @Override public void card(Shelf.Card card) {
            ShelfPage from = shelfPage;
            from.waitFor(card.key());
            Section section = from.section;
            insist((s, done) -> {
                List<Row> rows = s.catalog.of(section);
                return section == Section.SEARCH || rows.isEmpty() ? s.openCard(card, done)
                        : s.openFrom(section, rows, Catalog.row(rows, tabs.get(section)), card, done);
            }, text -> {
                from.waitFor(null);
                tell(text);
            });
        }

        @Override public void category(String name) {
            shelfPage.clear();
            if (shelfPage.section != Section.SEARCH) { // it is all here already
                tabs.put(shelfPage.section, name);
                arrange();
                return;
            }
            insist((s, done) -> s.openCategory(name, done), this::tell);
        }

        @Override public void more() {
            NoirService s = NoirService.instance;
            if (fetching || !started || s == null) return;
            ShelfPage from = shelfPage;
            // A pause leaves room for what the user asks for in between.
            fetching = s.moreCards(text -> ticker.postDelayed(() -> {
                fetching = false;
                if (current == PanelActivity.this && from == shelfPage && from.getParent() == front) arrange();
            }, 300));
            if (!fetching) {
                fetching = true;
                ticker.postDelayed(() -> {
                    fetching = false;
                    if (from == shelfPage && from.getParent() == front) arrange();
                }, 500);
            }
        }

        @Override public void reload() { load(Collections.singletonList(shelfPage.section)); }

        @Override public void start() { insist(NoirService::startFilm, this::tell); }

        @Override public void typed(String text, boolean search) {
            ticker.removeCallbacks(typing);
            typing = () -> insist((s, done) -> s.write(text, search, done), this::tell);
            // NoirTV gets the letters in groups, as fast as it can take them.
            if (search) typing.run();
            else ticker.postDelayed(typing, 350);
        }

        /** Only what went wrong; what went well can be seen. */
        private void tell(String text) {
            if (!text.startsWith("✓")) garden.notice(text);
        }
    }

    private Runnable typing = () -> { };
    private int insisting; // tells the latest request from those it replaces

    /** Repeats a request until NoirTV is free for it, unless the user asks for something else first. */
    private void insist(Request request, Consumer<String> done) { insist(request, done, ++insisting, 0); }

    private void insist(Request request, Consumer<String> done, int turn, int tries) {
        NoirService s = NoirService.instance;
        if (s == null || turn != insisting) {
            done.accept("✓");
            return;
        }
        boolean accepted = request.send(s, text -> {
            if (current == this) done.accept(text);
        });
        if (accepted) return;
        if (tries > 60) done.accept("NoirTV tarda en responder");
        else ticker.postDelayed(() -> insist(request, done, turn, tries + 1), 100);
    }

    private Section wanted; // the last section asked for; null once NoirTV has it
    private boolean going; // NoirTV is on its way to one

    /** The user chose a section in the garden, or went back home. */
    private void go(Section section) {
        wanted = section;
        takenAt = SystemClock.uptimeMillis();
        ticker.postDelayed(arrange, 750);
        insisting++;
        shelfPage = null;
        if (NoirService.instance != null) NoirService.instance.follow(null);
        garden.setState("Abriendo…");
        if (!going) goOn();
    }

    /** Takes NoirTV to the section wanted last, one request at a time: the user may be quicker than it. */
    private void goOn() {
        NoirService s = NoirService.instance;
        Section to = wanted;
        going = false;
        if (to == null) return;
        if (s == null) {
            wanted = null;
            show();
            return;
        }
        going = true;
        boolean accepted = s.open(to, text -> {
            going = false;
            if (current != this) return;
            if (wanted != to) {
                goOn();
                return;
            }
            wanted = null;
            say(text);
            if (garden.taken() != to) return;
            if (text.startsWith("✓")) {
                garden.setState("Listo, mira arriba");
                s.follow(to);
            }
            else garden.release();
        });
        if (!accepted) ticker.postDelayed(this::goOn, 200); // something else is being carried out
    }

    /** What NoirTV has open: audio, subtitles, episodes… */
    private View list(NoirService s) {
        LinearLayout page = column();
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(chip(R.drawable.ic_back, "", "Volver", -1, false, v -> whenFree(() -> ask(NoirService::back).onClick(v))),
                new LinearLayout.LayoutParams(dp(56), dp(52)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = label(s.menu.kind.title, 22, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.START);
        status = label(s.showing.title, 13, small());
        status.setGravity(Gravity.START);
        for (TextView t : new TextView[]{title, status}) {
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(dp(10), 0, dp(8), 0);
            names.addView(t);
        }
        top.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(top, new LinearLayout.LayoutParams(-1, dp(56)));
        list = new ListPage(this, s.menu.kind, new Choices());
        list.update(s.menu, accent());
        page.addView(list, weight(1));
        return page;
    }

    private final class Choices implements ListPage.Listener {
        @Override public void item(Menu.Item item) {
            ListPage from = list;
            if (from == null) return;
            from.waitFor(item.key);
            whenFree(() -> send(done -> NoirService.instance.choose(from.kind, item, done), text -> {
                from.waitFor(null);
                say(text);
            }));
        }

        @Override public void season(String name) {
            whenFree(() -> send(done -> NoirService.instance.chooseSeason(name, done), text -> {
                say(text);
                readOn();
            }));
        }
    }

    private interface Sending { boolean send(Consumer<String> done); }

    private void send(Sending request, Consumer<String> done) {
        if (NoirService.instance == null) {
            show();
            return;
        }
        say("…");
        boolean accepted = request.send(text -> {
            if (current == this) done.accept(text);
        });
        if (!accepted) done.accept("Espera un momento y repite");
    }

    /** Once the piece of list being read is done; that takes well under two seconds. */
    private void whenFree(Runnable action) {
        if (reading) afterReading = action;
        else action.run();
    }

    /** Reads the rest of the open list, a piece at a time so that the user never waits for long. */
    private void readOn() {
        NoirService s = NoirService.instance;
        if (reading || !started || list == null || s == null || s.menu == null) return;
        if (list.kind == Menu.Kind.RESUME) return;
        ListPage from = list;
        reading = s.readOn(text -> {
            reading = false;
            if (current != this) return;
            Runnable next = afterReading;
            afterReading = null;
            if (next != null) next.run();
            else if (from == list && !text.isEmpty() && !text.startsWith("Error")) readOn();
        });
    }

    /** The page for what is playing: title, stage and options. */
    private View remote(LinearLayout page, Showing showing) {
        boolean starts = built == null || built.mode == Showing.Mode.BROWSING;
        if (built == null || !built.title.equals(showing.title)) playingGuess = true;
        LinearLayout top = new LinearLayout(this);
        View back = chip(R.drawable.ic_back, "", "Volver", -1, false, ask(NoirService::back));
        View sections = chip(R.drawable.ic_menu, "", "Menú", -1, false, v -> {
            menu = true;
            garden.reset();
            if (NoirService.instance != null) NoirService.instance.follow(null);
            show();
        });
        top.addView(back, new LinearLayout.LayoutParams(dp(56), -1));
        top.addView(header(showing), new LinearLayout.LayoutParams(0, -1, 1));
        top.addView(sections, new LinearLayout.LayoutParams(dp(56), -1));
        page.addView(top, new LinearLayout.LayoutParams(-1, dp(52)));

        boolean live = showing.mode == Showing.Mode.LIVE;
        stage.setSides(live ? "◀ Canal" : "−10", live ? "Canal ▶" : "+10");
        stage.setAccent(accent());
        if (stage.getParent() != null) ((ViewGroup) stage.getParent()).removeView(stage);
        if (starts) stage.enter(garden.getParent() == null ? 0 : garden.homeRadius());
        page.addView(stage, weight(1));

        if (!showing.options.isEmpty()) {
            LinearLayout options = new LinearLayout(this);
            for (int i = 0; i < showing.options.size(); i++) {
                String name = showing.options.get(i);
                options.addView(chip(icon(name), name, name, i, starts,
                        ask((s, done) -> s.playerButton(name, name, done))), new LinearLayout.LayoutParams(0, -1, 1));
            }
            page.addView(options, new LinearLayout.LayoutParams(-1, dp(86)));
        }
        return page;
    }

    private View chip(int icon, String name, String description, int order, boolean pops, View.OnClickListener action) {
        ChipView c = new ChipView(this, icon, name, description, order, pops);
        c.setOnClickListener(action);
        return c;
    }

    private static int icon(String option) {
        switch (option) {
            case "Canales": return R.drawable.ic_channels;
            case "Audio": return R.drawable.ic_audio;
            case "Subtítulos": return R.drawable.ic_subtitles;
            case "Calidad": return R.drawable.ic_quality;
            default: return R.drawable.ic_episodes;
        }
    }

    private final class Controls implements StageView.Listener {
        @Override public void play() {
            ask(NoirService::playPause, text -> {
                if (text.startsWith("✓")) playingGuess = !playingGuess;
                say(text);
                showTime();
            }).onClick(stage);
        }

        @Override public void side(int side) {
            NoirService s = NoirService.instance;
            if (s != null && s.showing.mode == Showing.Mode.LIVE) {
                String noirLabel = side < 0 ? "Ant" : "Sig";
                ask((n, done) -> n.playerButton(noirLabel, side < 0 ? "Canal anterior" : "Canal siguiente", done))
                        .onClick(stage);
            } else if (s == null || s.timeline == null) {
                String noirLabel = side < 0 ? "-10s" : "+10s";
                ask((n, done) -> n.playerButton(noirLabel, noirLabel, done)).onClick(stage);
            } else {
                // Several quick touches become a single jump.
                if (skips == 0) chosen = position(s.timeline);
                skips += side;
                chosen = Math.max(0, Math.min(s.timeline.duration, chosen + side * 10_000L));
                say((skips < 0 ? "−" : "+") + Math.abs(skips * 10) + " s");
                seeking = true;
                showTime();
                ticker.removeCallbacks(skip);
                ticker.postDelayed(skip, SKIP_MS);
            }
        }

        @Override public void seek(long position, boolean released) {
            dragging = !released;
            if (!released) {
                say("Soltar en " + Timeline.clock(position));
                return;
            }
            if (position >= 0) PanelActivity.this.seek(position);
            else say("Listo");
            if (stale) show();
        }

        @Override public void frame(float seconds) { picture.drift(seconds); }
    }

    private static final long SKIP_MS = 500;
    private final Runnable skip = () -> {
        skips = 0;
        seek(chosen);
    };

    private long position(Timeline t) { return seeking ? chosen : t.positionAt(SystemClock.uptimeMillis()); }

    private void seek(long target) {
        NoirService s = NoirService.instance;
        if (s == null || s.timeline == null) {
            seeking = false;
            return;
        }
        seeking = true;
        chosen = target;
        say("Saltando a " + Timeline.clock(target) + "…");
        boolean accepted = s.seek(target, s.timeline.duration, text -> {
            seeking = skips != 0; // more touches came in meanwhile
            if (current != this) return;
            say(text);
            showTime();
        });
        if (!accepted) {
            seeking = false;
            say("Espera un momento y repite el salto");
        }
    }

    private void tick() {
        ticker.removeCallbacks(tick);
        showTime();
        ticker.postDelayed(tick, TICK_MS);
    }

    private final Runnable tick = this::tick;

    private void showTime() {
        if (dragging) return;
        Timeline t = NoirService.instance == null ? null : NoirService.instance.timeline;
        if (t == null) stage.setTime(0, 0, playingGuess);
        else stage.setTime(position(t), t.duration, t.playing);
    }

    private View header(Showing showing) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setGravity(Gravity.CENTER);
        TextView title = label(showing.title.isEmpty() ? kind(showing.mode) : showing.title, 17, Color.WHITE);
        status = label(message, 13, small());
        for (TextView t : new TextView[]{title, status}) {
            t.setPadding(dp(8), 0, dp(8), 0);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
            h.addView(t);
        }
        return h;
    }

    private int small() { return art == null ? GREY : PALE; }

    private static String kind(Showing.Mode mode) {
        switch (mode) {
            case MOVIE: return "Película";
            case SERIES: return "Serie";
            case LIVE: return "En vivo";
            case PLAYER: return "Reproduciendo";
            default: return "NoirTV";
        }
    }

    /** Rarely needed, so kept out of the way. */
    private View tools() {
        LinearLayout page = column();
        page.setGravity(Gravity.CENTER);
        page.addView(button("Abrir NoirTV", RED, 18, v -> {
            openNoir();
            show();
        }), size(64));
        page.addView(button("Diagnóstico", DARK, 16, ask(NoirService::diagnose, this::report)), size(60));
        page.addView(button("Cerrar", DARK, 16, v -> show()), size(60));
        return page;
    }

    /** Shown until the user switches the accessibility service on. */
    private View setup() {
        LinearLayout page = column();
        page.setGravity(Gravity.CENTER);
        page.addView(label("Falta un permiso", 24, Color.WHITE));
        page.addView(label("Para pulsar los botones de NoirTV, activa «Panel Noir» en Accesibilidad.\n\n"
                + "Si sale en gris o dice «Ajuste restringido»: abre la información de la app, "
                + "toca ⋮ arriba a la derecha y elige «Permitir ajustes restringidos».", 16, GREY));
        page.addView(button("1. Abrir Accesibilidad", RED, 18,
                v -> settings(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), size(64));
        page.addView(button("2. Información de la app", DARK, 16,
                v -> settings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)))), size(56));
        return page;
    }

    private void report(String text) {
        LinearLayout page = column();
        TextView body = label(text, 11, GREY);
        body.setTypeface(Typeface.MONOSPACE);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        page.addView(scroll, weight(1));
        page.addView(row(
                button("Copiar", RED, 16, v -> {
                    getSystemService(ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText("Panel Noir", text));
                    ((Button) v).setText("Copiado");
                }),
                button("Cerrar", DARK, 16, v -> show())), size(60));
        open(page);
    }

    // ---- Actions

    private View.OnClickListener ask(Request request) {
        return ask(request, this::say);
    }

    private View.OnClickListener ask(Request request, Consumer<String> done) {
        return v -> {
            NoirService s = NoirService.instance;
            if (s == null) {
                show();
                return;
            }
            say("…");
            request.send(s, text -> {
                if (current == this) done.accept(text);
            });
        };
    }

    private void openNoir() {
        say(NoirService.openNoir(this, false) ? "Abriendo NoirTV…" : "NoirTV no está instalada");
    }

    private void settings(Intent i) {
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle());
    }

    // ---- Views

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(6), dp(6), dp(6), dp(6));
        return l;
    }

    private LinearLayout row(View... views) {
        LinearLayout l = new LinearLayout(this);
        for (View v : views) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMargins(dp(6), dp(6), dp(6), dp(6));
            l.addView(v, p);
        }
        return l;
    }

    private static LinearLayout.LayoutParams weight(float w) { return new LinearLayout.LayoutParams(-1, 0, w); }

    private LinearLayout.LayoutParams size(int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(height));
        p.setMargins(dp(3), dp(6), dp(3), dp(6));
        return p;
    }

    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        return t;
    }

    private Button button(String text, int color, int sp, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(sp);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setSingleLine();
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(art != null && color == DARK ? GLASS : color);
        shape.setCornerRadius(dp(14));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape, null));
        b.setOnClickListener(action);
        return b;
    }
}
