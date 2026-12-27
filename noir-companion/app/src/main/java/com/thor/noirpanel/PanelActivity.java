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
import android.media.AudioManager;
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
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.Consumer;

/** The bottom screen: NoirTV's sections and player controls as large buttons. */
public final class PanelActivity extends Activity {
    private static final int RED = Art.RED, CARD = 0xFF1C1C22, DARK = 0xFF2A2A32, GREY = 0xFFB4B4BE;
    /** Over a picture: see-through buttons and lighter small print. */
    private static final int GLASS = 0x26FFFFFF, PALE = 0xFFE4E4EA;

    private static PanelActivity current;

    private TextView status;
    private String message = "Listo";
    private boolean menu; // sections shown over the controls of what is playing
    private boolean started;
    private boolean covered; // a page the user opened is on top: do not replace it by surprise
    private FrameLayout root;
    private ImageView[] pictures; // the one showing and the one fading in or out
    private Art art; // what the page was built with

    private static final long TICK_MS = 500;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private SeekBar bar; // null when the page has none
    private TextView elapsed, remaining;
    private boolean dragging, seeking; // the bar shows what the user chose, not the video
    private long chosen;
    private boolean stale; // the page should change, but not under the user's finger

    private interface Request { void send(NoirService s, Consumer<String> done); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // On its own screen the panel never takes focus, so the gamepad keeps driving NoirTV.
        if (onBottomScreen()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        root = new FrameLayout(this);
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.BLACK);
        pictures = new ImageView[]{new ImageView(this), new ImageView(this)};
        for (ImageView p : pictures) {
            p.setScaleType(ImageView.ScaleType.CENTER_CROP);
            p.setAlpha(0f);
            screen.addView(p, new FrameLayout.LayoutParams(-1, -1));
        }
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
        if (NoirService.instance != null) NoirService.instance.watch(false);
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
        else if (!current.covered) current.show();
    }

    private boolean onBottomScreen() {
        return getWindowManager().getDefaultDisplay().getDisplayId() != Display.DEFAULT_DISPLAY;
    }

    private void show() {
        NoirService s = NoirService.instance;
        bar = null;
        paint(s == null ? null : s.art);
        open(s == null ? setup() : panel(s.showing));
        covered = false;
        showTime();
    }

    /** Changes the background, fading from the previous one. */
    private void paint(Art next) {
        if (next == art) return;
        art = next;
        ImageView old = pictures[0], now = pictures[1];
        pictures = new ImageView[]{now, old};
        old.animate().alpha(0).setDuration(600);
        now.animate().cancel();
        now.setAlpha(0f);
        now.setImageBitmap(next == null ? null : next.picture);
        if (next != null) now.animate().alpha(1).setDuration(600);
    }

    private int accent() { return art == null ? RED : art.accent; }

    private void open(View page) {
        covered = true;
        dragging = false;
        stale = false;
        root.removeAllViews();
        root.addView(page);
    }

    private void say(String text) {
        message = text;
        if (status != null) status.setText(text);
    }

    /** Sections while browsing; only the controls that make sense while something plays. */
    private View panel(Showing showing) {
        boolean browsing = showing.mode == Showing.Mode.BROWSING;
        LinearLayout page = column();
        page.addView(header(showing), new LinearLayout.LayoutParams(-1, dp(52)));
        if (browsing || menu) {
            page.addView(row(section("Inicio"), section("En Vivo"), section("Películas")), weight(1));
            page.addView(row(section("Series"), sheet("Deportes"), sheet("Anime")), weight(1));
            page.addView(row(sheet("Infantil"),
                    button("Biblioteca", CARD, 17, ask(NoirService::library)),
                    button("Buscar", CARD, 17, ask(NoirService::search))), weight(1));
        } else {
            Button play = button("⏯", accent(), 40, ask(NoirService::playPause));
            page.addView(showing.mode == Showing.Mode.LIVE
                    ? row(player("Ant", "◀ Canal", 20), play, player("Sig", "Canal ▶", 20))
                    : row(player("-10s", "-10s", 24), play, player("+10s", "+10s", 24)), weight(2));
            if (showing.mode == Showing.Mode.MOVIE || showing.mode == Showing.Mode.SERIES) {
                page.addView(progress(), weight(0.9f));
            }
            if (!showing.options.isEmpty()) {
                View[] options = new View[showing.options.size()];
                for (int i = 0; i < options.length; i++) {
                    options[i] = player(showing.options.get(i), showing.options.get(i), 16);
                }
                page.addView(row(options), weight(1));
            }
        }
        page.addView(row(
                button("Volver", DARK, 16, ask(NoirService::back)),
                button("Vol −", DARK, 16, v -> volume(AudioManager.ADJUST_LOWER)),
                button("Vol +", DARK, 16, v -> volume(AudioManager.ADJUST_RAISE)),
                browsing
                        ? button("Más…", DARK, 16, v -> open(tools()))
                        : button(menu ? "Mando" : "Menú", DARK, 16, v -> {
                            menu = !menu;
                            show();
                        })), weight(0.8f));
        return page;
    }

    /** The video's own progress bar: drag it, or touch any point, and the video goes there. */
    private View progress() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        elapsed = label("--:--", 18, Color.WHITE);
        remaining = label("--:--", 18, small());
        for (TextView t : new TextView[]{elapsed, remaining}) {
            t.setSingleLine();
            t.setGravity(Gravity.CENTER);
            t.setMinWidth(dp(84));
        }
        bar = new SeekBar(this);
        bar.setEnabled(false);
        bar.setProgressTintList(ColorStateList.valueOf(accent()));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(GREY));
        bar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        bar.setMinimumHeight(dp(48));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int seconds, boolean fromUser) {
                if (!fromUser) return;
                showClocks(seconds * 1000L, b.getMax() * 1000L);
                say("Soltar en " + Timeline.clock(seconds * 1000L));
            }

            @Override public void onStartTrackingTouch(SeekBar b) { dragging = true; }

            @Override public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                seek(b.getProgress() * 1000L);
                if (stale) show();
            }
        });
        l.addView(elapsed);
        l.addView(bar, new LinearLayout.LayoutParams(0, -1, 1));
        l.addView(remaining);
        return l;
    }

    private void seek(long target) {
        NoirService s = NoirService.instance;
        if (s == null || s.timeline == null) return;
        seeking = true;
        chosen = target;
        say("Saltando a " + Timeline.clock(target) + "…");
        boolean accepted = s.seek(target, s.timeline.duration, text -> {
            seeking = false;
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
        ticker.removeCallbacksAndMessages(null);
        showTime();
        ticker.postDelayed(this::tick, TICK_MS);
    }

    private void showTime() {
        if (bar == null || dragging) return;
        Timeline t = NoirService.instance == null ? null : NoirService.instance.timeline;
        bar.setEnabled(t != null);
        if (t == null) return;
        long now = seeking ? chosen : t.positionAt(SystemClock.uptimeMillis());
        bar.setMax((int) (t.duration / 1000));
        bar.setProgress((int) (now / 1000));
        showClocks(now, t.duration);
    }

    private void showClocks(long position, long duration) {
        elapsed.setText(Timeline.clock(position));
        remaining.setText("-" + Timeline.clock(duration - position));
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

    private Button section(String name) {
        return button(name, CARD, 17, ask((s, done) -> s.section(name, done)));
    }

    private Button sheet(String name) {
        return button(name, CARD, 17, ask((s, done) -> s.sheetSection(name, done)));
    }

    private Button player(String noirLabel, String name, int sp) {
        return button(name, DARK, sp, ask((s, done) -> s.playerButton(noirLabel, name, done)));
    }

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

    private void volume(int direction) {
        AudioManager am = getSystemService(AudioManager.class);
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0);
        say("Volumen " + am.getStreamVolume(AudioManager.STREAM_MUSIC)
                + " / " + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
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
        shape.setColor(art != null && (color == DARK || color == CARD) ? GLASS : color);
        shape.setCornerRadius(dp(14));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape, null));
        b.setOnClickListener(action);
        return b;
    }
}
