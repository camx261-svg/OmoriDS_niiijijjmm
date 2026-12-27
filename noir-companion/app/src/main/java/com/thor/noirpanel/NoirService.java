package com.thor.noirpanel;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Presses NoirTV's own buttons on request. Only ever reads windows that belong to NoirTV. */
public final class NoirService extends AccessibilityService {
    static final String NOIR = "com.noir.tv";
    private static final int MAX_NODES = 4000;
    private static final long SETTLE_MS = 250, POLL_MS = 1500;
    private static final int LOOK_SOON = 1;
    private static final long SHOT_EVERY = 1100;

    /** Non-null while the user has the service switched on. Main thread only. */
    static NoirService instance;

    /** What NoirTV is showing. Main thread only. */
    Showing showing = Showing.BROWSING;

    /** Where the film or episode is; null when unknown or live. Main thread only. */
    Timeline timeline;

    /** What goes behind the controls; null for the plain background. Main thread only. */
    Art art;

    /** The list NoirTV has open; null if there is none. Main thread only. */
    Menu menu;

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private boolean busy; // main thread only
    private boolean watching; // main thread only
    private final Detector detector = new Detector(); // worker thread only
    private Timeline time; // worker thread only
    private final Backdrop<Art> backdrop = new Backdrop<>(); // worker thread only
    /** What the section the user is in has to offer; null when there is none. Main thread only. */
    Shelf shelf;
    Pictures pictures;
    /** What was loaded of NoirTV's sections. Main thread only, like the next one. */
    Catalog catalog = Catalog.EMPTY;
    /** How far the loading has got; null when there is none. */
    Scan scan;
    private volatile boolean stopScan;
    private Section at; // the section NoirTV was last taken to; worker thread only
    private final Legs legs = new Legs();
    private final Scout scout = new Scout(legs);

    private boolean searching; // main thread only
    private Section following; // worker thread only, like the rest of these
    private final Stock stock = new Stock();
    private final Map<String, Float> shares = new HashMap<>(); // how much of each card its picture shows
    private final Map<String, Integer> shots = new HashMap<>();
    private Shelf.Card opened;
    private Shelf current;
    private long followedAt, lastShot;
    private int changes;

    private final Roll roll = new Roll(); // worker thread only
    private final StringBuilder trace = new StringBuilder(); // worker thread only
    private final Runnable look = this::look;

    /** What NoirTV is showing right now. */
    private static final class Screen {
        final List<UiNode> nodes = new ArrayList<>();
        final Rect bounds = new Rect();
        int displayId = Display.DEFAULT_DISPLAY;
        boolean present;
        int windows;
        /** NoirTV has a menu in a window of its own, and that window is the one that gets "back". */
        boolean menuWindow;
        /** The part in view of the list NoirTV has open, or null. */
        Menu menu;

        long area() { return (long) bounds.width() * bounds.height(); }
    }

    @Override protected void onServiceConnected() {
        thread = new HandlerThread("noir-panel");
        thread.start();
        worker = new Handler(thread.getLooper(), m -> {
            look();
            return true;
        });
        pictures = new Pictures(new File(getFilesDir(), "caratulas"));
        worker.post(() -> {
            Catalog saved = Catalog.load(catalogFile());
            main.post(() -> {
                if (instance != this) return;
                catalog = saved;
                PanelActivity.showingChanged();
            });
        });
        instance = this;
        PanelActivity.serviceChanged();
    }

    @Override public boolean onUnbind(Intent intent) {
        shutdown();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    private void shutdown() {
        if (instance == this) {
            instance = null;
            PanelActivity.serviceChanged();
        }
        if (worker != null) worker.removeCallbacksAndMessages(null);
        if (thread != null) thread.quitSafely();
        thread = null;
        worker = null;
    }

    /** NoirTV changed something on screen: read it once things settle, without falling behind. */
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { lookIn(SETTLE_MS); }

    @Override public void onInterrupt() {}

    // ---- Following what NoirTV shows

    /** Only while the panel is on screen; the rest of the time NoirTV is not read at all. */
    void watch(boolean on) {
        watching = on;
        keyboard();
        if (worker == null) return;
        worker.removeCallbacks(look);
        if (on) worker.post(look);
    }

    private void lookIn(long millis) {
        if (!watching || worker == null || worker.hasMessages(LOOK_SOON)) return;
        worker.sendEmptyMessageDelayed(LOOK_SOON, millis);
    }

    private void look() {
        Screen s = detector.inPlayer() ? fresh() : read();
        Showing seen = detector.observe(s.nodes, s.present, s.area());
        UiNode bar = Finder.timeline(s.nodes);
        if (seen.mode != Showing.Mode.MOVIE && seen.mode != Showing.Mode.SERIES) {
            time = null;
        } else if (bar != null) {
            time = Timeline.read(time, (long) bar.value, (long) bar.max, SystemClock.uptimeMillis());
        }
        publishTime();
        Menu list = remember(s);
        if (s.present) illustrate(s, seen);
        stockUp(s);
        Art behind = backdrop.shown();
        main.post(() -> {
            if (instance != this) return;
            // NoirTV going away sends no event, hence the slow repeat.
            if (watching && worker != null) {
                worker.removeCallbacks(look);
                worker.postDelayed(look, POLL_MS);
            }
            if (seen.equals(showing) && behind == art && Objects.equals(list, menu)) return;
            menu = list;
            showing = seen;
            art = behind;
            PanelActivity.showingChanged();
        });
    }

    /** Takes a picture for the background when it is time for one. */
    private void illustrate(Screen s, Showing seen) {
        UiNode start = Finder.startButton(s.nodes);
        // The page's picture fills it from the top down to that button.
        boolean page = start != null && !s.menuWindow && s.menu == null && start.top - s.bounds.top > s.bounds.height() / 4;
        boolean clear = clear(s);
        Backdrop.Shot shot = backdrop.next(seen, Finder.browsing(s.nodes), page, clear, SystemClock.uptimeMillis());
        if (shot == Backdrop.Shot.NONE) return;
        Rect part = new Rect(s.bounds);
        if (shot == Backdrop.Shot.COVER) part.bottom = start.top;
        Handler here = worker;
        if (here == null) return;
        lastShot = SystemClock.uptimeMillis();
        takeScreenshot(s.displayId, here::post, new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult result) {
                Art made = null;
                // Something may have opened just before the picture was taken.
                boolean good = shot == Backdrop.Shot.COVER || clear(fresh());
                try (HardwareBuffer buffer = result.getHardwareBuffer()) {
                    Bitmap screen = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                    if (screen != null && good) {
                        Bitmap copy = screen.copy(Bitmap.Config.ARGB_8888, false);
                        made = shot == Backdrop.Shot.COVER ? Art.ofPage(copy, part) : Art.ofFrame(copy, part);
                    }
                } catch (RuntimeException e) {
                    note("fondo: " + e);
                }
                note("fondo " + shot + ": " + (!good ? "tapado" : made == null ? "vacío" : "listo"));
                backdrop.took(shot, made);
                main.post(() -> lookIn(0));
            }

            @Override public void onFailure(int error) {
                note("fondo " + shot + ": error " + error);
                backdrop.took(shot, null);
            }
        });
    }

    /** Nothing but the video on screen. */
    private boolean clear(Screen s) {
        return s.present && s.windows == 1 && s.menu == null && Finder.byLabel(s.nodes, Finder.CLOSE) == null
                && Finder.looksLikeHiddenPlayer(s.nodes, s.area());
    }

    /** The open list with everything seen of it so far. */
    private Menu remember(Screen s) { return s.menu == null ? null : roll.add(s.menu, detector.title()); }

    private void publishMenu(Menu list) {
        main.post(() -> {
            if (instance != this || Objects.equals(list, menu)) return;
            menu = list;
            PanelActivity.showingChanged();
        });
    }

    private void publishTime() {
        Timeline t = time;
        main.post(() -> timeline = t);
    }

    // ---- What a section offers

    /** The section NoirTV has been taken to, whose cards the panel wants; null for none. */
    void follow(Section section) {
        shelf = null;
        if (worker == null) return;
        searching = section == Section.SEARCH;
        keyboard();
        worker.post(() -> {
            following = section;
            followedAt = SystemClock.uptimeMillis();
            opened = null;
            current = null;
            forgetCards();
        });
        lookIn(SETTLE_MS);
    }

    /** Typing happens on the panel; Android's own keyboard would only cover NoirTV. */
    private void keyboard() {
        getSoftKeyboardController().setShowMode(watching && searching ? SHOW_MODE_HIDDEN : SHOW_MODE_AUTO);
    }

    private void forgetCards() {
        stock.clear();
        shares.clear();
        shots.clear();
    }

    /** Reads what is in view of the section the panel follows. */
    private void stockUp(Screen s) {
        if (following == null || !s.present || detector.inPlayer() || s.menuWindow) return;
        UiNode start = Finder.browsing(s.nodes) ? null : Finder.startButton(s.nodes);
        if (start != null) {
            String says = "";
            for (UiNode n : s.nodes) if (says.isEmpty() && n.target() == start) says = n.text;
            // The user may have opened another one by hand.
            boolean same = false;
            for (UiNode n : s.nodes) same |= opened != null && n.text.equalsIgnoreCase(opened.title);
            publishShelf(new Shelf(following, stock.cards(), new ArrayList<>(), "", false, false, says,
                    same ? opened : null, changes));
            return;
        }
        if (following != Section.SEARCH) { // its cards come from the catalogue
            publishShelf(new Shelf(following, new ArrayList<>(), new ArrayList<>(), "", false, false, "", null, changes));
            return;
        }
        List<Finder.Spot> spots = Finder.cards(s.nodes, s.bounds.width(), s.bounds.height());
        stock.look(cards(spots), SystemClock.uptimeMillis() - followedAt < 2500);
        publishShelf(shelfFrom(s));
        photograph(s, spots, false, false);
        publishShelf(shelfFrom(s));
    }

    private static List<Shelf.Card> cards(List<Finder.Spot> spots) {
        List<Shelf.Card> out = new ArrayList<>();
        for (Finder.Spot p : spots) out.add(p.card);
        return out;
    }

    private Shelf shelfFrom(Screen s) {
        List<String> tabs = new ArrayList<>();
        String tab = "";
        for (UiNode n : Finder.categories(s.nodes, s.bounds.height())) {
            if (!tabs.contains(n.text)) tabs.add(n.text);
            if (n.selected || n.target().selected) tab = n.text;
        }
        // Scrolled out of view, they are still there.
        if (tabs.isEmpty() && current != null && !stock.cards().isEmpty()) {
            tabs = new ArrayList<>(current.tabs);
            tab = current.tab;
        }
        return new Shelf(following, stock.cards(), tabs, tab, !stock.bottom, Finder.field(s.nodes) != null, "", null, changes);
    }

    private void publishShelf(Shelf next) {
        if (next.equals(current)) return;
        current = next;
        main.post(() -> {
            if (instance != this) return;
            shelf = next;
            PanelActivity.showingChanged();
        });
    }

    /**
     * Cuts the cards' pictures out of a screenshot.
     *
     * @param wait whether to wait until Android allows another one; it limits them to about one a second
     */
    private void photograph(Screen s, List<Finder.Spot> spots, boolean wait, boolean keep) {
        List<Finder.Spot> wanted = new ArrayList<>();
        for (Finder.Spot p : spots) {
            String key = p.card.key();
            Float had = shares.get(key);
            // Twice, because the first time it may still have been loading.
            if (p.share >= 0.45f && (had == null || p.share > had + 0.05f || shots.getOrDefault(key, 0) < 2)
                    && shots.getOrDefault(key, 0) < 8) wanted.add(p);
        }
        if (wanted.isEmpty()) return;
        long rest = lastShot + SHOT_EVERY - SystemClock.uptimeMillis();
        if (rest > 0) {
            if (!wait) {
                main.post(() -> lookIn(rest));
                return;
            }
            SystemClock.sleep(rest);
        }
        Bitmap screen = shoot(s.displayId);
        if (screen == null) return;
        // Whatever moved in the meantime is not where its picture was cut from.
        Map<String, Finder.Spot> after = new HashMap<>();
        for (Finder.Spot p : Finder.cards(fresh().nodes, s.bounds.width(), s.bounds.height())) after.put(p.card.key(), p);
        for (Finder.Spot p : wanted) {
            String key = p.card.key();
            shots.merge(key, 1, Integer::sum);
            Finder.Spot now = after.get(key);
            if (now == null || now.picture.top != p.picture.top || now.picture.left != p.picture.left) continue;
            Bitmap b = Art.cut(screen, new Rect(p.picture.left, p.top, p.picture.right, p.bottom));
            if (b == null || shares.getOrDefault(key, 0f) > p.share + 0.05f) continue;
            pictures.put(key, b, keep);
            shares.put(key, p.share);
            changes++;
        }
    }

    /** A picture of NoirTV's screen, or null. Waits for it. */
    private Bitmap shoot(int displayId) {
        lastShot = SystemClock.uptimeMillis();
        CountDownLatch over = new CountDownLatch(1);
        Bitmap[] taken = new Bitmap[1];
        // The answer is handled wherever it arrives: this thread is the one waiting.
        takeScreenshot(displayId, Runnable::run, new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult result) {
                try (HardwareBuffer buffer = result.getHardwareBuffer()) {
                    Bitmap b = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                    if (b != null) taken[0] = b.copy(Bitmap.Config.ARGB_8888, false);
                } finally {
                    over.countDown();
                }
            }

            @Override public void onFailure(int error) { over.countDown(); }
        });
        try {
            return over.await(1500, TimeUnit.MILLISECONDS) ? taken[0] : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** Scrolls NoirTV down for more cards. */
    boolean moreCards(Consumer<String> done) {
        return run(() -> {
            Screen s = fresh();
            List<Finder.Spot> spots = Finder.cards(s.nodes, s.bounds.width(), s.bounds.height());
            if (following == null || spots.isEmpty()) return "";
            photograph(s, spots, true, false); // the last chance to see these
            if (!scroll(spots.get(0).node.page(), true, NoirService::cardsInView)) {
                stock.bottom = true;
            } else {
                SystemClock.sleep(250); // for the pictures to load
                s = fresh();
                spots = Finder.cards(s.nodes, s.bounds.width(), s.bounds.height());
                stock.below(cards(spots));
                publishShelf(shelfFrom(s));
                photograph(s, spots, true, false);
            }
            publishShelf(shelfFrom(s));
            return "";
        }, done);
    }

    private static String cardsInView(Screen s) {
        StringBuilder b = new StringBuilder();
        for (Finder.Spot p : Finder.cards(s.nodes, s.bounds.width(), s.bounds.height())) {
            b.append(p.card.key()).append('@').append(p.node.top).append(' ');
        }
        return b.toString();
    }

    boolean openCard(Shelf.Card card, Consumer<String> done) {
        return run(() -> {
            begin(card.title);
            for (int step = 0; step < 60; step++) {
                Screen s = fresh();
                if (!s.present) return notOpen();
                List<Finder.Spot> spots = Finder.cards(s.nodes, s.bounds.width(), s.bounds.height());
                for (Finder.Spot p : spots) {
                    if (!p.card.key().equals(card.key())) continue;
                    opened = card;
                    return press(p.node, s.displayId, card.title);
                }
                if (spots.isEmpty() || !scroll(spots.get(0).node.page(), !stock.above(card.key(), cards(spots)),
                        NoirService::cardsInView)) break;
            }
            return notFound(card.title);
        }, done);
    }

    boolean openCategory(String name, Consumer<String> done) {
        return run(() -> {
            begin(name);
            for (int step = 0; step < 40; step++) {
                Screen s = fresh();
                for (UiNode n : Finder.categories(s.nodes, s.bounds.height())) {
                    if (!n.text.equals(name)) continue;
                    String r = press(n.target(), s.displayId, name);
                    if (r.startsWith("✓")) {
                        forgetCards();
                        followedAt = SystemClock.uptimeMillis();
                    }
                    return r;
                }
                // They are at the top of the page.
                List<Finder.Spot> spots = Finder.cards(s.nodes, s.bounds.width(), s.bounds.height());
                if (spots.isEmpty() || !scroll(spots.get(0).node.page(), false, NoirService::cardsInView)) break;
            }
            return notFound(name);
        }, done);
    }

    /** Presses the button that starts the film whose page is open. */
    boolean startFilm(Consumer<String> done) {
        return run(() -> {
            begin("Empezar");
            Screen s = fresh();
            UiNode n = Finder.startButton(s.nodes);
            return n == null ? notFound("el botón de reproducir") : press(n, s.displayId, "Reproducir");
        }, done);
    }

    /** Writes in NoirTV's search box, and searches if asked to. */
    boolean write(String text, boolean search, Consumer<String> done) {
        return run(() -> {
            Screen s = fresh();
            UiNode field = Finder.field(s.nodes);
            if (field == null) return "NoirTV no tiene abierto el buscador";
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            AccessibilityNodeInfo info = (AccessibilityNodeInfo) field.source;
            if (!info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                // Some boxes only take text once they have been touched.
                press(field, s.displayId, "campo");
                SystemClock.sleep(200);
                if (!info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return "NoirTV no aceptó el texto";
            }
            if (!search) return "✓";
            begin("Buscar " + text);
            SystemClock.sleep(150);
            s = fresh();
            forgetCards();
            followedAt = SystemClock.uptimeMillis();
            UiNode go = Finder.byLabel(s.nodes, Finder.RUN_SEARCH);
            if (go != null) return press(go, s.displayId, "Buscar");
            boolean ok = info.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
            return ok ? "✓ Buscar" : notFound("el botón de buscar");
        }, done);
    }

    // ---- Loading the sections

    private File catalogFile() { return new File(getFilesDir(), "catalogo.json"); }

    /** Goes through these sections of NoirTV and keeps what they offer. Takes a few minutes. */
    boolean load(List<Section> which, Consumer<String> done) {
        if (busy) return false;
        stopScan = false;
        scan = new Scan(which, 0, 0);
        PanelActivity.showingChanged();
        return run(() -> {
            begin("Cargar secciones");
            List<String> failed = new ArrayList<>();
            int total = 0;
            for (int i = 0; i < which.size() && !stopScan; i++) {
                Section section = which.get(i);
                legs.start(which, i);
                forgetCards();
                long from = SystemClock.uptimeMillis();
                List<Row> rows = new ArrayList<>();
                try {
                    rows = scout.scan(section);
                } catch (RuntimeException e) {
                    note(section + ": " + e);
                }
                int cards = 0;
                for (Row r : rows) cards += r.cards.size();
                note(section + ": " + rows.size() + " filas, " + cards + " títulos, "
                        + (SystemClock.uptimeMillis() - from) / 1000 + " s");
                total += cards;
                if (rows.isEmpty()) {
                    if (!stopScan) failed.add(section.label);
                    continue;
                }
                keep(section, rows);
            }
            forgetCards();
            if (which.size() > 1) enter(Section.HOME);
            String r = stopScan ? "Carga detenida: " + total + " títulos guardados" : "✓ " + total + " títulos cargados";
            return failed.isEmpty() ? r : "No pude leer: " + String.join(", ", failed);
        }, text -> {
            scan = null;
            PanelActivity.showingChanged();
            done.accept(text);
        });
    }

    void stopLoading() { stopScan = true; }

    /** Adds a section to the catalogue; half of one never replaces a whole one. */
    private void keep(Section section, List<Row> rows) {
        boolean half = stopScan;
        CountDownLatch over = new CountDownLatch(1);
        Catalog[] all = new Catalog[1];
        main.post(() -> {
            if (!half || catalog.of(section).isEmpty()) catalog = catalog.with(section, rows);
            all[0] = catalog;
            over.countDown();
        });
        try {
            if (!over.await(2, TimeUnit.SECONDS)) return;
            all[0].save(catalogFile());
            pictures.keepOnly(all[0].keys());
        } catch (IOException e) {
            note("guardar: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Opens something of the catalogue in NoirTV, wherever that is now. */
    boolean openFrom(Section section, List<Row> rows, Row row, Shelf.Card card, Consumer<String> done) {
        return run(() -> {
            begin(card.title);
            stopScan = false;
            legs.start(null, 0);
            Screen s = fresh();
            if (!s.present) return notOpen();
            boolean here = at == section && Finder.browsing(s.nodes) && !s.menuWindow;
            UiNode n = scout.reach(section, rows, row, card, here);
            if (n == null) return "No encontré «" + card.title + "». Prueba a recargar la sección";
            opened = card;
            return press(n, fresh().displayId, card.title);
        }, done);
    }

    /** What {@link Scout} moves NoirTV with. */
    private final class Legs implements Scout.Noir {
        private static final long LONGEST = 150_000;
        private List<Section> which; // null while looking for a single card
        private int index;
        private long until;

        void start(List<Section> which, int index) {
            this.which = which;
            this.index = index;
            until = SystemClock.uptimeMillis() + LONGEST;
            found(0);
        }

        private Scout.Page page(Screen s) { return new Scout.Page(s.nodes, s.bounds.width(), s.bounds.height()); }

        @Override public Scout.Page look() { return page(fresh()); }

        @Override public boolean enter(Section section) {
            String r = NoirService.this.enter(section);
            note(r);
            // Until then the page is still the one before.
            SystemClock.sleep(900);
            return r.startsWith("✓");
        }

        @Override public boolean press(UiNode node) {
            return NoirService.this.press(node, fresh().displayId, "").startsWith("✓");
        }

        @Override public void drag(int x, int y, int toX, int toY) {
            Path p = new Path();
            p.moveTo(x, y);
            p.lineTo(toX, toY);
            // Trembling on the spot at the end takes away the speed, and so the page does not run on.
            boolean sideways = y == toY;
            for (int i = 1; i <= 12; i++) {
                int by = i % 2 == 0 ? 0 : 8;
                p.lineTo(sideways ? toX : toX + by, sideways ? toY + by : toY);
            }
            gesture(p, 450, fresh().displayId);
            still();
        }

        @Override public void turn(UiNode list, boolean forward) {
            if (list == null || !(list.source instanceof AccessibilityNodeInfo)) return;
            ((AccessibilityNodeInfo) list.source).performAction(forward
                    ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
            SystemClock.sleep(120);
            still();
        }

        private void still() {
            String[] last = {""};
            waitUntil(s -> {
                String now = page(s).state();
                boolean same = now.equals(last[0]);
                last[0] = now;
                return same;
            }, 1200);
        }

        @Override public void photograph(List<Finder.Spot> spots) {
            for (int i = 0; i < 2; i++) { // the second time only for those that had not loaded
                List<Finder.Spot> left = new ArrayList<>();
                for (Finder.Spot p : spots) if (!shares.containsKey(p.card.key())) left.add(p);
                if (left.isEmpty() || stopped()) return;
                NoirService.this.photograph(fresh(), left, true, true);
            }
        }

        @Override public void sleep(long millis) { SystemClock.sleep(millis); }

        @Override public boolean stopped() { return stopScan || SystemClock.uptimeMillis() > until; }

        @Override public void found(int cards) {
            if (which == null) return;
            Scan next = new Scan(which, index, cards);
            main.post(() -> {
                if (instance != NoirService.this || scan == null) return;
                scan = next;
                PanelActivity.showingChanged();
            });
        }
    }

    private String enter(Section section) {
        at = null;
        String r;
        switch (section) {
            case LIBRARY: r = openHeader(Finder.LIBRARY, section.label); break;
            case SEARCH: r = openHeader(section.label, section.label); break;
            case SPORTS: case ANIME: case KIDS: r = openSheetSection(section.label); break;
            default: r = openSection(section.label);
        }
        if (r.startsWith("✓")) at = section;
        return r;
    }

    // ---- Requests from the panel (main thread). The result is a line of text for the user.

    /** @return false when another request is still being carried out */
    boolean open(Section section, Consumer<String> done) {
        return run(() -> {
            return enter(section);
        }, done);
    }

    boolean playPause(Consumer<String> done) {
        return run(() -> {
            String r = player("Pausa / Reproducir", Finder::playPause);
            if (r.startsWith("✓") && time != null) {
                time = time.toggled(SystemClock.uptimeMillis());
                publishTime();
            }
            return r;
        }, done);
    }

    /**
     * @return false when another request is still being carried out
     * @param duration of the video the user was looking at, in case NoirTV has moved on to another
     */
    boolean seek(long target, long duration, Consumer<String> done) {
        return run(() -> player("Ir a " + Timeline.clock(target), Finder::timeline,
                (s, bar) -> moveTo(bar, target, duration)), done);
    }

    boolean playerButton(String label, String name, Consumer<String> done) {
        return run(() -> player(name, nodes -> Finder.byLabel(nodes, label)), done);
    }

    /** Scrolls NoirTV's list a little to read more of it. The result is empty once all of it is known. */
    boolean readOn(Consumer<String> done) { return run(this::readMore, done); }

    boolean choose(Menu.Kind kind, Menu.Item item, Consumer<String> done) {
        return run(() -> pick(kind, item), done);
    }

    boolean chooseSeason(String name, Consumer<String> done) { return run(() -> pickSeason(name), done); }

    boolean back(Consumer<String> done) { return run(this::goBack, done); }

    boolean diagnose(Consumer<String> done) {
        return run(() -> {
            String report = describe();
            trace.setLength(0);
            return report;
        }, done);
    }

    private interface Job { String run(); }

    private boolean run(Job job, Consumer<String> done) {
        if (busy) return false; // a press is still being carried out; repeating it would double it
        busy = true;
        worker.post(() -> {
            String result;
            try {
                result = job.run();
                if (!result.isEmpty() && result.indexOf('\n') < 0) note(result); // the diagnosis itself is not a step
            } catch (RuntimeException e) {
                result = "Error: " + e;
            }
            String r = result;
            main.post(() -> {
                busy = false;
                done.accept(r);
                lookIn(SETTLE_MS);
            });
        });
        return true;
    }

    // ---- Jobs (worker thread)

    private String openSection(String label) {
        String problem = reachMenu();
        if (problem != null) return problem;
        Screen s = fresh();
        UiNode n = Finder.nav(s.nodes, label);
        return n == null ? notFound(label) : press(n, s.displayId, label);
    }

    private String openHeader(String label, String name) {
        String problem = reachMenu();
        if (problem != null) return problem;
        Screen s = fresh();
        UiNode n = Finder.byLabel(s.nodes, label);
        return n == null ? notFound(name) : press(n, s.displayId, name);
    }

    private String openSheetSection(String label) {
        if (Finder.inSheet(fresh().nodes, label) == null) {
            String r = openSection(Finder.MORE);
            if (!r.startsWith("✓")) return r;
        }
        UiNode n = waitFor(nodes -> Finder.inSheet(nodes, label), 2500);
        if (n == null) return notFound(label);
        SystemClock.sleep(350); // let the sheet finish sliding in
        Screen s = fresh();
        n = Finder.inSheet(s.nodes, label);
        return n == null ? notFound(label) : press(n, s.displayId, label);
    }

    private String player(String name, Function<List<UiNode>, UiNode> find) {
        return player(name, find, (s, n) -> press(n, s.displayId, name));
    }

    private String player(String name, Function<List<UiNode>, UiNode> find,
            BiFunction<Screen, UiNode, String> action) {
        begin(name);
        boolean inPlayer = detector.inPlayer();
        int taps = 0, missing = 0;
        for (int step = 0; step < 9; step++) {
            Screen s = fresh();
            if (!s.present) return notOpen();
            Finder.Step next = Finder.next(s.nodes, s.menuWindow, inPlayer, s.area(), find);
            if (s.menu != null && s.menu.kind == Menu.Kind.RESUME) return "Primero elige si continuar";
            note(next + " (" + s.nodes.size() + " elementos, " + s.windows + " ventanas)");
            switch (next) {
                case LOCKED:
                    return locked();
                case NO_VIDEO:
                    return "Primero abre un vídeo o un canal";
                case PRESS:
                    return action.apply(s, find.apply(s.nodes));
                case MISSING:
                    // The controls may still be sliding in.
                    if (++missing > 2) return notFound(name);
                    SystemClock.sleep(250);
                    break;
                case REVEAL:
                    if (taps == 3) return "NoirTV no mostró sus controles";
                    reveal(s, taps++);
                    break;
                case CLOSE_WINDOW:
                case CLOSE_PANEL:
                    closeMenu(s);
                    break;
                default:
                    return notFound(name);
            }
        }
        return notFound(name);
    }

    private String readMore() {
        Screen s = fresh();
        if (s.menu == null) return "";
        remember(s);
        if (!roll.allTabs) {
            UiNode tab = Finder.season(s.nodes, null);
            if (tab == null || !scroll(tab.scroller(), true)) roll.allTabs = true;
        } else if (!roll.bottom) {
            if (!scroll(Finder.scroller(s.nodes), true)) roll.bottom = true;
        } else if (!roll.top) {
            if (!scroll(Finder.scroller(s.nodes), false)) roll.top = true;
        } else {
            return "";
        }
        publishMenu(remember(fresh()));
        return "…";
    }

    /** Scrolls a list of NoirTV by about a screenful. False when it was already at the end. */
    private boolean scroll(UiNode list, boolean forward) { return scroll(list, forward, NoirService::inView); }

    private boolean scroll(UiNode list, boolean forward, Function<Screen, String> view) {
        if (list == null) return false;
        AccessibilityNodeInfo info = (AccessibilityNodeInfo) list.source;
        AccessibilityNodeInfo.AccessibilityAction action = forward
                ? AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD;
        if (!info.getActionList().contains(action)) return false;
        String before = view.apply(fresh());
        if (!info.performAction(action.getId())) return false;
        if (!waitUntil(s -> !view.apply(s).equals(before), 900)) return false;
        // Until it stops: a press on something that moves can land on its neighbour.
        String[] last = {""};
        waitUntil(s -> {
            String now = view.apply(s);
            boolean still = now.equals(last[0]);
            last[0] = now;
            return still;
        }, 900);
        return true;
    }

    /** What the open list shows and where, to notice when it moves. */
    private static String inView(Screen s) {
        if (s.menu == null) return "";
        StringBuilder b = new StringBuilder();
        for (Menu.Item i : s.menu.items) {
            UiNode n = Finder.item(s.nodes, i.key);
            b.append(i.key).append('@').append(n == null ? 0 : n.top).append(' ');
        }
        for (String t : s.menu.tabs) {
            UiNode n = Finder.season(s.nodes, t);
            b.append(t).append('@').append(n == null ? 0 : n.left).append(' ');
        }
        return b.toString();
    }

    private String pick(Menu.Kind kind, Menu.Item item) {
        String name = item.number > 0 ? "Episodio " + item.number : item.label;
        begin(name);
        for (int step = 0; step < 80; step++) {
            Screen s = fresh();
            if (s.menu == null || s.menu.kind != kind) return "Esa lista ya no está abierta";
            remember(s);
            UiNode n = Finder.item(s.nodes, item.key);
            if (n == null) {
                if (!scroll(Finder.scroller(s.nodes), !roll.above(item.key, s.menu))) return notFound(name);
                continue;
            }
            String r = press(n, s.displayId, name);
            if (r.startsWith("✓")) tidyUp(kind);
            return r;
        }
        return notFound(name);
    }

    /** NoirTV closes some lists by itself after a choice; the rest are closed here. */
    private void tidyUp(Menu.Kind kind) {
        if (waitUntil(s -> s.menu == null || s.menu.kind != kind, kind == Menu.Kind.EPISODES ? 1500 : 1200)) {
            if (kind != Menu.Kind.RESUME) return;
            SystemClock.sleep(300);
        }
        Screen s = fresh();
        // After the question about resuming, the episodes may still be open behind it.
        if (s.menu != null && s.menu.kind != Menu.Kind.RESUME) closeMenu(s);
    }

    private String pickSeason(String name) {
        begin(name);
        for (int step = 0; step < 30; step++) {
            Screen s = fresh();
            if (s.menu == null || s.menu.kind != Menu.Kind.EPISODES) return "Esa lista ya no está abierta";
            UiNode n = Finder.season(s.nodes, name);
            if (n != null) {
                String before = inView(s);
                String r = press(n, s.displayId, name);
                if (!r.startsWith("✓")) return r;
                waitUntil(w -> w.menu != null && !inView(w).equals(before), 1500);
                SystemClock.sleep(200);
                roll.expectTab(name);
                publishMenu(remember(fresh()));
                return r;
            }
            UiNode any = Finder.season(s.nodes, null);
            if (any == null) return notFound(name);
            Menu known = remember(s);
            boolean forward = known.tabs.indexOf(name) > known.tabs.indexOf(s.menu.tabs.get(0));
            if (!scroll(any.scroller(), forward)) return notFound(name);
        }
        return notFound(name);
    }

    /** Sets NoirTV's own progress bar, and checks that the video followed. */
    private String moveTo(UiNode bar, long target, long duration) {
        if (Math.abs(bar.max - duration) > 2000) return "El vídeo ha cambiado: prueba otra vez";
        long to = Math.max(0, Math.min((long) bar.max, target));
        Bundle args = new Bundle();
        args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, to);
        boolean ok = ((AccessibilityNodeInfo) bar.source).performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(), args);
        note("barra de " + (long) bar.value + " a " + to + " de " + (long) bar.max + ": aceptado=" + ok);
        if (!ok) return "NoirTV no aceptó el salto";
        boolean there = waitUntil(s -> {
            UiNode b = Finder.timeline(s.nodes);
            return b != null && Math.abs(b.value - to) < 10_000;
        }, 1500);
        if (!there) return "NoirTV no confirmó el salto";
        if (time != null) {
            time = time.movedTo(to, SystemClock.uptimeMillis());
            publishTime();
        }
        return "✓ " + Timeline.clock(to);
    }

    private String goBack() {
        begin("Volver");
        boolean inPlayer = detector.inPlayer();
        Screen s = fresh();
        if (!s.present) return notOpen();
        if (Finder.locked(s.nodes)) return locked();
        if (s.menuWindow || (inPlayer && Finder.byLabel(s.nodes, Finder.CLOSE) != null)) {
            closeMenu(s);
            return "✓ Volver";
        }
        UiNode b = Finder.back(s.nodes);
        if (b == null && (inPlayer || Finder.looksLikeHiddenPlayer(s.nodes, s.area()))) {
            reveal(s, 0);
            s = fresh();
            b = Finder.back(s.nodes);
            if (b == null && inPlayer && !Finder.browsing(s.nodes)) {
                return systemBack() ? "✓ Volver" : "NoirTV no aceptó: Volver";
            }
        }
        // Some window without a button of its own to leave it.
        if (b == null && !Finder.browsing(s.nodes)) return systemBack() ? "✓ Volver" : "NoirTV no aceptó: Volver";
        return b == null ? "Aquí no hay botón Volver" : press(b, s.displayId, "Volver");
    }

    /** Leaves the player or an info page until the section bar is on screen. Null when it is. */
    private String reachMenu() {
        begin("Ir al menú");
        boolean inPlayer = detector.inPlayer();
        Screen s = fresh();
        if (!s.present) return notOpen();
        if (Finder.browsing(s.nodes)) {
            if (s.menuWindow) closeMenu(s); // the "Más" sheet, for instance
            return null;
        }
        if (Finder.locked(s.nodes)) return locked();
        // NoirTV's own link to its home page leaves the video in one go, whatever covers it.
        if (inPlayer || Finder.playerControlsVisible(s.nodes)
                || Finder.looksLikeHiddenPlayer(s.nodes, s.area())) {
            if (goHome()) return null;
        }
        for (int step = 0; step < 5; step++) {
            s = fresh();
            if (!s.present) return notOpen();
            if (Finder.browsing(s.nodes)) return null;
            if (Finder.locked(s.nodes)) return locked();
            UiNode back = Finder.back(s.nodes);
            note("volver=" + (back != null) + " (" + s.nodes.size() + " elementos, " + s.windows + " ventanas)");
            if (s.menuWindow) {
                closeMenu(s);
            } else if (back != null) {
                press(back, s.displayId, Finder.BACK);
                if (waitUntil(n -> Finder.browsing(n.nodes), 900)) return null;
            } else if (inPlayer && step < 2) {
                reveal(s, step);
            } else if (goHome()) {
                return null;
            }
        }
        return Finder.browsing(fresh().nodes) ? null : "No pude llegar al menú de NoirTV";
    }

    private boolean goHome() {
        boolean sent = openNoir(this, true);
        boolean arrived = sent && waitUntil(s -> Finder.browsing(s.nodes), 2500);
        note("enlace a inicio: enviado=" + sent + " llegó=" + arrived);
        return arrived;
    }

    /** Closes the menu that is open over the video, the way its kind allows. */
    private void closeMenu(Screen s) {
        if (s.menuWindow) {
            // Safe: "back" goes to the menu's own window, not to the video behind it.
            systemBack();
            waitUntil(n -> !n.menuWindow, 900);
        } else {
            UiNode close = Finder.byLabel(s.nodes, Finder.CLOSE);
            if (close == null) return;
            press(close, s.displayId, Finder.CLOSE);
            waitUntil(n -> Finder.byLabel(n.nodes, Finder.CLOSE) == null, 900);
        }
    }

    private boolean systemBack() {
        boolean ok = performGlobalAction(GLOBAL_ACTION_BACK);
        note("atrás del sistema=" + ok);
        return ok;
    }

    /** Taps the video once so NoirTV shows its controls, and waits for them. */
    private void reveal(Screen s, int attempt) {
        int[] at = Finder.emptySpot(s.nodes, s.bounds.left, s.bounds.top,
                s.bounds.right, s.bounds.bottom, attempt);
        if (at == null) {
            note("sin hueco libre donde tocar");
            return;
        }
        boolean landed = tap(at[0], at[1], s.displayId);
        // NoirTV waits a moment before reacting, in case a second tap follows.
        boolean shown = waitUntil(n -> Finder.playerControlsVisible(n.nodes), 1200);
        note("toque en " + at[0] + "," + at[1] + ": entregado=" + landed + " controles=" + shown);
    }

    private boolean waitUntil(Predicate<Screen> condition, long millis) {
        long until = SystemClock.uptimeMillis() + millis;
        do {
            SystemClock.sleep(100);
            if (condition.test(fresh())) return true;
        } while (SystemClock.uptimeMillis() < until);
        return false;
    }

    private UiNode waitFor(Function<List<UiNode>, UiNode> find, long millis) {
        UiNode[] found = new UiNode[1];
        waitUntil(s -> (found[0] = find.apply(s.nodes)) != null, millis);
        return found[0];
    }

    /** What the last request did, step by step; shown by the diagnosis. */
    private void begin(String name) {
        if (trace.length() > 3000) trace.setLength(0);
        trace.append("— ").append(name).append(" [").append(detector.inPlayer() ? "vídeo" : "menús").append("]\n");
    }

    private void note(String line) {
        if (trace.length() > 6000) trace.setLength(0);
        trace.append("  ").append(line).append('\n');
    }

    private String press(UiNode n, int displayId, String name) {
        AccessibilityNodeInfo info = (AccessibilityNodeInfo) n.source;
        boolean ok = n.clickable && info.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (!ok) ok = tap(n.cx(), n.cy(), displayId);
        return ok ? "✓ " + name : "NoirTV no aceptó: " + name;
    }

    /** Taps and waits for it to land. False when Android refused or interrupted it. */
    private boolean tap(int x, int y, int displayId) {
        Path p = new Path();
        p.moveTo(x, y);
        return gesture(p, 50, displayId);
    }

    private boolean gesture(Path p, long millis, int displayId) {
        CountDownLatch over = new CountDownLatch(1);
        boolean[] landed = new boolean[1];
        // The answer arrives on the main thread; this one is free to wait.
        boolean sent = dispatchGesture(new GestureDescription.Builder()
                .setDisplayId(displayId)
                .addStroke(new GestureDescription.StrokeDescription(p, 0, millis))
                .build(), new GestureResultCallback() {
                    @Override public void onCompleted(GestureDescription g) {
                        landed[0] = true;
                        over.countDown();
                    }

                    @Override public void onCancelled(GestureDescription g) { over.countDown(); }
                }, null);
        if (!sent) return false;
        try {
            return over.await(1000 + millis, TimeUnit.MILLISECONDS) && landed[0];
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Reads NoirTV itself rather than Android's copy, which can lag behind while things move. */
    private Screen fresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) clearCache();
        return read();
    }

    private Screen read() {
        Screen s = new Screen();
        SparseArray<List<AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
        int topLayer = Integer.MIN_VALUE;
        boolean topFocused = false;
        for (int i = 0; i < all.size(); i++) {
            for (AccessibilityWindowInfo w : all.valueAt(i)) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo root = w.getRoot();
                if (root == null || !NOIR.contentEquals(String.valueOf(root.getPackageName()))) continue;
                Rect r = new Rect();
                w.getBoundsInScreen(r);
                if (!s.present || (long) r.width() * r.height() > s.area()) {
                    s.bounds.set(r);
                    s.displayId = all.keyAt(i);
                }
                s.present = true;
                s.windows++;
                if (w.getLayer() > topLayer) {
                    topLayer = w.getLayer();
                    topFocused = w.isFocused();
                }
                collect(root, null, s.nodes);
            }
        }
        s.menuWindow = s.windows > 1 && topFocused;
        Menu m = Finder.menu(s.nodes);
        if (m != null && (m.kind == Menu.Kind.RESUME || detector.inPlayer())) {
            s.menu = m;
            // Android may leave out the windows behind such a list, so counting them is not enough.
            s.menuWindow |= m.kind.ownWindow();
        }
        return s;
    }

    private static void collect(AccessibilityNodeInfo info, UiNode parent, List<UiNode> out) {
        if (out.size() >= MAX_NODES || !info.isVisibleToUser()) return;
        Rect r = new Rect();
        info.getBoundsInScreen(r);
        UiNode n = new UiNode(parent, info.getText(), info.getContentDescription(),
                info.isClickable(), r.left, r.top, r.right, r.bottom, info);
        AccessibilityNodeInfo.RangeInfo range = info.getRangeInfo();
        if (range != null) {
            n.value = range.getCurrent();
            n.max = range.getMax();
        }
        n.selected = info.isSelected() || info.isChecked();
        n.scrollable = info.isScrollable();
        n.editable = info.isEditable();
        if (n.scrollable) {
            // Its class only tells for the plainest of lists.
            List<AccessibilityNodeInfo.AccessibilityAction> can = info.getActionList();
            n.vertical = can.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                    || can.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP);
        }
        out.add(n);
        for (int i = 0; i < info.getChildCount(); i++) {
            AccessibilityNodeInfo c = info.getChild(i);
            if (c != null) collect(c, n, out);
        }
    }

    private String describe() {
        String steps = trace.length() == 0 ? "" : "Últimos botones:\n" + trace + '\n';
        Screen s = fresh();
        if (!s.present) return steps + notOpen();
        StringBuilder b = new StringBuilder(steps).append("Pantalla ").append(s.displayId).append(' ')
                .append(s.bounds.toShortString())
                .append("\npanel=").append(detector.observe(s.nodes, true, s.area()).mode)
                .append(" título=").append(Finder.title(s.nodes))
                .append("\nlista=").append(s.menu == null ? "no" : s.menu.kind + " " + s.menu.items.size() + " " + s.menu.tabs + " " + s.menu.tab)
                .append("\nestante=").append(following).append(" a la vista=")
                .append(Finder.cards(s.nodes, s.bounds.width(), s.bounds.height()).size())
                .append(" total=").append(stock.cards().size()).append(" fotos=").append(shares.size())
                .append(" filas=").append(Finder.headers(s.nodes).size())
                .append(" categorías=").append(Finder.categories(s.nodes, s.bounds.height()).size())
                .append(" campo=").append(Finder.field(s.nodes) != null)
                .append("\nficha=").append(Finder.startButton(s.nodes) != null)
                .append(" menú=").append(Finder.browsing(s.nodes))
                .append(" controles=").append(Finder.playerControlsVisible(s.nodes))
                .append(" pausa=").append(Finder.playPause(s.nodes) != null)
                .append(" ventanas=").append(s.windows).append(s.menuWindow ? " (menú)" : "")
                .append(" elementos=").append(s.nodes.size()).append('\n');
        for (UiNode n : s.nodes) {
            if (!n.clickable && !n.scrollable && n.text.isEmpty() && n.desc.isEmpty() && n.max == 0) continue;
            b.append(n.clickable ? "[●] " : "[ ] ").append(n.selected ? "elegido " : "").append(n.scrollable ? n.vertical ? "lista " : "fila " : "").append(n.editable ? "campo " : "");
            if (!n.text.isEmpty()) b.append('"').append(n.text).append("\" ");
            if (!n.desc.isEmpty()) b.append('<').append(n.desc).append("> ");
            if (n.max != 0) b.append("barra ").append(n.value).append('/').append(n.max).append(' ');
            b.append(n.left).append(',').append(n.top).append(' ')
                    .append(n.right).append(',').append(n.bottom).append('\n');
        }
        return b.toString();
    }

    private static String notOpen() { return "NoirTV no está abierta en pantalla"; }

    private static String locked() { return "NoirTV tiene la pantalla bloqueada"; }

    private static String notFound(String name) { return "No encontré: " + name; }

    /** Opens NoirTV on the top screen. False when it is not installed. */
    static boolean openNoir(Context c, boolean home) {
        Intent i = home
                ? new Intent(Intent.ACTION_VIEW, Uri.parse("noirtv://home")).setPackage(NOIR)
                : c.getPackageManager().getLaunchIntentForPackage(NOIR);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i, ActivityOptions.makeBasic()
                    .setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle());
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
