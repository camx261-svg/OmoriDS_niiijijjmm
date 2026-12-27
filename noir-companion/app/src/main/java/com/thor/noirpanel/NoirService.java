package com.thor.noirpanel;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Presses NoirTV's own buttons on request. Only ever reads windows that belong to NoirTV. */
public final class NoirService extends AccessibilityService {
    static final String NOIR = "com.noir.tv";
    private static final int MAX_NODES = 4000;
    private static final long SETTLE_MS = 250, POLL_MS = 1500;
    private static final int LOOK_SOON = 1;

    /** Non-null while the user has the service switched on. Main thread only. */
    static NoirService instance;

    /** What NoirTV is showing. Main thread only. */
    Showing showing = Showing.BROWSING;

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private boolean busy; // main thread only
    private boolean watching; // main thread only
    private final Detector detector = new Detector(); // worker thread only
    private final Runnable look = this::look;

    /** What NoirTV is showing right now. */
    private static final class Screen {
        final List<UiNode> nodes = new ArrayList<>();
        final Rect bounds = new Rect();
        int displayId = Display.DEFAULT_DISPLAY;
        boolean present;
    }

    @Override protected void onServiceConnected() {
        thread = new HandlerThread("noir-panel");
        thread.start();
        worker = new Handler(thread.getLooper(), m -> {
            look();
            return true;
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
        if (worker == null) return;
        worker.removeCallbacks(look);
        if (on) worker.post(look);
    }

    private void lookIn(long millis) {
        if (!watching || worker == null || worker.hasMessages(LOOK_SOON)) return;
        worker.sendEmptyMessageDelayed(LOOK_SOON, millis);
    }

    private void look() {
        Screen s = read();
        Showing seen = detector.observe(s.nodes, s.present, (long) s.bounds.width() * s.bounds.height());
        main.post(() -> {
            if (instance != this) return;
            // NoirTV going away sends no event, hence the slow repeat.
            if (watching && worker != null) {
                worker.removeCallbacks(look);
                worker.postDelayed(look, POLL_MS);
            }
            if (seen.equals(showing)) return;
            showing = seen;
            PanelActivity.showingChanged();
        });
    }

    // ---- Requests from the panel (main thread). The result is a line of text for the user.

    void section(String label, Consumer<String> done) { run(() -> openSection(label), done); }

    void library(Consumer<String> done) { run(() -> openHeader(Finder.LIBRARY, "Biblioteca"), done); }

    void search(Consumer<String> done) { run(() -> openHeader("Buscar", "Buscar"), done); }

    void sheetSection(String label, Consumer<String> done) { run(() -> openSheetSection(label), done); }

    void playPause(Consumer<String> done) {
        run(() -> player("Pausa / Reproducir", Finder::playPause), done);
    }

    void playerButton(String label, String name, Consumer<String> done) {
        run(() -> player(name, nodes -> Finder.byLabel(nodes, label)), done);
    }

    void back(Consumer<String> done) {
        run(() -> {
            Screen s = read();
            if (!s.present) return notOpen();
            UiNode b = Finder.back(s.nodes);
            if (b == null && revealControls(s)) b = waitFor(Finder::back, 1500);
            return b == null ? "Aquí no hay botón Volver" : press(b, s.displayId, "Volver");
        }, done);
    }

    void diagnose(Consumer<String> done) { run(this::describe, done); }

    private interface Job { String run(); }

    private void run(Job job, Consumer<String> done) {
        if (busy) return; // a press is still being carried out; repeating it would double it
        busy = true;
        worker.post(() -> {
            String result;
            try {
                result = job.run();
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
    }

    // ---- Jobs (worker thread)

    private String openSection(String label) {
        String problem = reachMenu();
        if (problem != null) return problem;
        Screen s = read();
        UiNode n = Finder.nav(s.nodes, label);
        return n == null ? notFound(label) : press(n, s.displayId, label);
    }

    private String openHeader(String label, String name) {
        String problem = reachMenu();
        if (problem != null) return problem;
        Screen s = read();
        UiNode n = Finder.byLabel(s.nodes, label);
        return n == null ? notFound(name) : press(n, s.displayId, name);
    }

    private String openSheetSection(String label) {
        if (Finder.inSheet(read().nodes, label) == null) {
            String r = openSection(Finder.MORE);
            if (!r.startsWith("✓")) return r;
        }
        UiNode n = waitFor(nodes -> Finder.inSheet(nodes, label), 2500);
        if (n == null) return notFound(label);
        SystemClock.sleep(350); // let the sheet finish sliding in
        Screen s = read();
        n = Finder.inSheet(s.nodes, label);
        return n == null ? notFound(label) : press(n, s.displayId, label);
    }

    private String player(String name, Function<List<UiNode>, UiNode> find) {
        Screen s = read();
        if (!s.present) return notOpen();
        if (Finder.locked(s.nodes)) return "NoirTV tiene la pantalla bloqueada";
        UiNode n = find.apply(s.nodes);
        if (n == null) {
            if (Finder.browsing(s.nodes)) return "Primero abre un vídeo o un canal";
            if (!revealControls(s)) return notFound(name);
            n = waitFor(find, 1500);
        }
        return n == null ? notFound(name) : press(n, s.displayId, name);
    }

    /** Leaves the player or an info page until the section bar is on screen. Null when it is. */
    private String reachMenu() {
        boolean triedHome = false;
        for (int step = 0; step < 6; step++) {
            Screen s = read();
            if (!s.present) return notOpen();
            if (Finder.browsing(s.nodes)) return null;
            if (Finder.locked(s.nodes)) return "NoirTV tiene la pantalla bloqueada";
            UiNode back = Finder.back(s.nodes);
            if (back != null) {
                press(back, s.displayId, Finder.BACK);
            } else if (!revealControls(s) && !triedHome) {
                triedHome = true;
                openNoir(this, true);
            }
            long until = SystemClock.uptimeMillis() + 900;
            while (SystemClock.uptimeMillis() < until) {
                SystemClock.sleep(150);
                List<UiNode> nodes = read().nodes;
                if (Finder.browsing(nodes)) return null;
                if (back == null && Finder.back(nodes) != null) break;
            }
        }
        return "No pude llegar al menú de NoirTV";
    }

    /** Taps the video once so NoirTV shows its controls. False when it does not look like a video. */
    private boolean revealControls(Screen s) {
        long area = (long) s.bounds.width() * s.bounds.height();
        if (!Finder.looksLikeHiddenPlayer(s.nodes, area)) return false;
        tap(s.bounds.centerX(), s.bounds.centerY(), s.displayId);
        return true;
    }

    private UiNode waitFor(Function<List<UiNode>, UiNode> find, long millis) {
        long until = SystemClock.uptimeMillis() + millis;
        do {
            SystemClock.sleep(100);
            UiNode n = find.apply(read().nodes);
            if (n != null) return n;
        } while (SystemClock.uptimeMillis() < until);
        return null;
    }

    private String press(UiNode n, int displayId, String name) {
        AccessibilityNodeInfo info = (AccessibilityNodeInfo) n.source;
        boolean ok = n.clickable && info.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (!ok) ok = tap(n.cx(), n.cy(), displayId);
        return ok ? "✓ " + name : "NoirTV no aceptó: " + name;
    }

    private boolean tap(int x, int y, int displayId) {
        Path p = new Path();
        p.moveTo(x, y);
        return dispatchGesture(new GestureDescription.Builder()
                .setDisplayId(displayId)
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 50))
                .build(), null, null);
    }

    private Screen read() {
        Screen s = new Screen();
        SparseArray<List<AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
        for (int i = 0; i < all.size(); i++) {
            for (AccessibilityWindowInfo w : all.valueAt(i)) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo root = w.getRoot();
                if (root == null || !NOIR.contentEquals(String.valueOf(root.getPackageName()))) continue;
                Rect r = new Rect();
                w.getBoundsInScreen(r);
                if (!s.present || (long) r.width() * r.height() > (long) s.bounds.width() * s.bounds.height()) {
                    s.bounds.set(r);
                    s.displayId = all.keyAt(i);
                }
                s.present = true;
                collect(root, null, s.nodes);
            }
        }
        return s;
    }

    private static void collect(AccessibilityNodeInfo info, UiNode parent, List<UiNode> out) {
        if (out.size() >= MAX_NODES || !info.isVisibleToUser()) return;
        Rect r = new Rect();
        info.getBoundsInScreen(r);
        UiNode n = new UiNode(parent, info.getText(), info.getContentDescription(),
                info.isClickable(), r.left, r.top, r.right, r.bottom, info);
        out.add(n);
        for (int i = 0; i < info.getChildCount(); i++) {
            AccessibilityNodeInfo c = info.getChild(i);
            if (c != null) collect(c, n, out);
        }
    }

    private String describe() {
        Screen s = read();
        if (!s.present) return notOpen();
        StringBuilder b = new StringBuilder("Pantalla ").append(s.displayId).append(' ')
                .append(s.bounds.toShortString())
                .append("\npanel=").append(detector.observe(s.nodes, true,
                        (long) s.bounds.width() * s.bounds.height()).mode)
                .append(" título=").append(Finder.title(s.nodes))
                .append("\nmenú=").append(Finder.browsing(s.nodes))
                .append(" controles=").append(Finder.playerControlsVisible(s.nodes))
                .append(" pausa=").append(Finder.playPause(s.nodes) != null)
                .append(" elementos=").append(s.nodes.size()).append('\n');
        for (UiNode n : s.nodes) {
            if (!n.clickable && n.text.isEmpty() && n.desc.isEmpty()) continue;
            b.append(n.clickable ? "[●] " : "[ ] ");
            if (!n.text.isEmpty()) b.append('"').append(n.text).append("\" ");
            if (!n.desc.isEmpty()) b.append('<').append(n.desc).append("> ");
            b.append(n.left).append(',').append(n.top).append(' ')
                    .append(n.right).append(',').append(n.bottom).append('\n');
        }
        return b.toString();
    }

    private static String notOpen() { return "NoirTV no está abierta en pantalla"; }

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
