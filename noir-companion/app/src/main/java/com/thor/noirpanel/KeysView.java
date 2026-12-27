package com.thor.noirpanel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** A keyboard of its own: the panel never takes focus, so Android's cannot write in it. */
@SuppressLint("ViewConstructor")
final class KeysView extends View {
    static final String DELETE = "⌫", SEARCH = "Buscar";
    private static final String DIGITS = "123", LETTERS = "abc", SPACE = "espacio";
    private static final String[][] ABC = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"},
            {"z", "x", "c", "v", "b", "n", "m", DELETE},
            {DIGITS, SPACE, SEARCH}};
    private static final String[][] NUM = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"á", "é", "í", "ó", "ú", "ü", "¿", "?", "¡", "!"},
            {"-", ":", ".", ",", "'", "&", "/", DELETE},
            {LETTERS, SPACE, SEARCH}};

    interface Listener { void key(String key); }

    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Listener listener;
    private final int color;
    private String[][] keys = ABC;
    private int row = -1, column; // under the finger
    private final Runnable again = this::repeat;

    KeysView(Context c, int color, Listener listener) {
        super(c);
        this.color = color;
        this.listener = listener;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        setContentDescription("Teclado");
    }

    private static float weight(String key) {
        return key.equals(DELETE) ? 3 : key.equals(SPACE) ? 5 : key.equals(SEARCH) ? 3 : key.length() == 3 ? 2 : 1;
    }

    private void place(int r, int k) {
        float unit = getWidth() / 10f, x = 0, tall = getHeight() / 4f;
        for (int i = 0; i < k; i++) x += weight(keys[r][i]) * unit;
        box.set(x + 2.5f * dp, r * tall + 3 * dp, x + weight(keys[r][k]) * unit - 2.5f * dp, (r + 1) * tall - 3 * dp);
    }

    @Override protected void onDraw(Canvas c) {
        for (int r = 0; r < 4; r++) {
            for (int k = 0; k < keys[r].length; k++) {
                place(r, k);
                String key = keys[r][k];
                boolean down = r == row && k == column, main = key.equals(SEARCH);
                fill.setColor(main ? 0xFFFFFFFF : down ? 0x80FFFFFF : 0x66000000);
                if (down) box.inset(2 * dp, 2 * dp);
                c.drawRoundRect(box, 14 * dp, 14 * dp, fill);
                text.setColor(main ? color : 0xFFFFFFFF);
                text.setTextSize((key.length() > 1 ? 16 : 21) * dp);
                c.drawText(key, box.centerX(), box.centerY() + text.getTextSize() * 0.35f, text);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility") // there is one action for each key, not one for the view
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        // Typing with two thumbs, the second often lands before the first has left.
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            removeCallbacks(again);
            press(e.getX(e.getActionIndex()), e.getY(e.getActionIndex()));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(again);
            row = -1;
            invalidate();
        }
        return true;
    }

    private void press(float x, float y) {
        row = Math.max(0, Math.min(3, (int) (y * 4 / getHeight())));
        float left = x / (getWidth() / 10f);
        column = 0;
        while (column < keys[row].length - 1 && left >= weight(keys[row][column])) left -= weight(keys[row][column++]);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        invalidate();
        String key = keys[row][column];
        if (key.equals(DIGITS)) keys = NUM;
        else if (key.equals(LETTERS)) keys = ABC;
        else listener.key(key.equals(SPACE) ? " " : key);
        if (key.equals(DELETE)) postDelayed(again, 450);
    }

    private void repeat() {
        if (row < 0) return;
        listener.key(DELETE);
        postDelayed(again, 70);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(again);
        row = -1;
        super.onDetachedFromWindow();
    }
}
