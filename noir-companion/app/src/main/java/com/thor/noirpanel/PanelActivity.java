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
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

/** The bottom screen: NoirTV's sections and player controls as large buttons. */
public final class PanelActivity extends Activity {
    private static final int RED = 0xFFE50914, CARD = 0xFF1C1C22, DARK = 0xFF2A2A32, GREY = 0xFFB4B4BE;

    private static PanelActivity current;

    private TextView status;
    private FrameLayout root;

    private interface Request { void send(NoirService s, Consumer<String> done); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // On its own screen the panel never takes focus, so the gamepad keeps driving NoirTV.
        if (onBottomScreen()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        show();
    }

    @Override protected void onResume() {
        super.onResume();
        show();
    }

    @Override protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    static void serviceChanged() {
        if (current != null) current.show();
    }

    private boolean onBottomScreen() {
        return getWindowManager().getDefaultDisplay().getDisplayId() != Display.DEFAULT_DISPLAY;
    }

    private void show() {
        root.removeAllViews();
        root.addView(NoirService.instance == null ? setup() : panel());
    }

    private View panel() {
        LinearLayout page = column();
        status = label("Listo", 14, GREY);
        status.setGravity(Gravity.CENTER);
        status.setSingleLine();

        page.addView(row(
                section("Inicio"), section("En Vivo"), section("Películas"), section("Series")), weight(1));
        page.addView(row(
                sheet("Deportes"), sheet("Anime"), sheet("Infantil"),
                button("Biblioteca", CARD, 15, ask(NoirService::library)),
                button("Buscar", CARD, 15, ask(NoirService::search))), weight(0.8f));
        page.addView(status, new LinearLayout.LayoutParams(-1, dp(28)));
        page.addView(row(
                player("-10s", "-10s", 22),
                button("⏯", RED, 34, ask(NoirService::playPause)),
                player("+10s", "+10s", 22)), weight(1.5f));
        page.addView(row(
                player("Ant", "◀ Anterior", 16), player("Sig", "Siguiente ▶", 16)), weight(0.9f));
        page.addView(row(
                player("Canales", "Canales", 14), player("Episodios", "Episodios", 14),
                player("Audio", "Audio", 14), player("Subtítulos", "Subtítulos", 14),
                player("Calidad", "Calidad", 14)), weight(0.75f));
        page.addView(row(
                button("↩ Volver", DARK, 15, ask(NoirService::back)),
                button("Vol −", DARK, 15, v -> volume(AudioManager.ADJUST_LOWER)),
                button("Vol +", DARK, 15, v -> volume(AudioManager.ADJUST_RAISE)),
                button("Abrir Noir", DARK, 15, v -> openNoir()),
                button("Diagnóstico", DARK, 13, ask(NoirService::diagnose, this::report))), weight(0.75f));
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
        root.removeAllViews();
        root.addView(page);
    }

    // ---- Actions

    private Button section(String name) {
        return button(name, CARD, 17, ask((s, done) -> s.section(name, done)));
    }

    private Button sheet(String name) {
        return button(name, CARD, 15, ask((s, done) -> s.sheetSection(name, done)));
    }

    private Button player(String noirLabel, String name, int sp) {
        return button(name, DARK, sp, ask((s, done) -> s.playerButton(noirLabel, name, done)));
    }

    private View.OnClickListener ask(Request request) {
        return ask(request, text -> status.setText(text));
    }

    private View.OnClickListener ask(Request request, Consumer<String> done) {
        return v -> {
            NoirService s = NoirService.instance;
            if (s == null) {
                show();
                return;
            }
            status.setText("…");
            request.send(s, text -> {
                if (current == this) done.accept(text);
            });
        };
    }

    private void volume(int direction) {
        AudioManager am = getSystemService(AudioManager.class);
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0);
        status.setText("Volumen " + am.getStreamVolume(AudioManager.STREAM_MUSIC)
                + " / " + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
    }

    private void openNoir() {
        status.setText(NoirService.openNoir(this, false) ? "Abriendo NoirTV…" : "NoirTV no está instalada");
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
            p.setMargins(dp(3), dp(3), dp(3), dp(3));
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
        shape.setColor(color);
        shape.setCornerRadius(dp(14));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), shape, null));
        b.setOnClickListener(action);
        return b;
    }
}
