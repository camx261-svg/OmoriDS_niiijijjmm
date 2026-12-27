package com.thor.noirpanel;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class TintTest {
    private static final int RED = Art.RED;

    private static int[] fill(int n, int color) {
        int[] px = new int[n];
        Arrays.fill(px, color);
        return px;
    }

    @Test public void blackPicturesAreDiscarded() {
        assertTrue(Tint.blank(fill(100, 0xFF030303)));
        assertFalse(Tint.blank(fill(100, 0xFF303030)));
    }

    @Test public void backgroundIsNeverTooBrightForWhiteText() {
        int[] px = fill(40 * 30, 0xFFFFFFFF);
        Tint.soften(px, 40, 30, 5);
        for (int p : px) assertTrue(1.05 / (Tint.light(p) + 0.05) > 7);
    }

    @Test public void aBrightSpotDoesNotDarkenEverythingElse() {
        int[] px = fill(100 * 100, 0xFF606060);
        for (int y = 40; y < 55; y++) Arrays.fill(px, y * 100 + 40, y * 100 + 55, 0xFFFFFFFF);
        Tint.soften(px, 100, 100, 1);
        assertTrue(Tint.luma(px[0]) > 60);
        for (int p : px) assertTrue(1.05 / (Tint.light(p) + 0.05) > 4.5);
    }

    @Test public void blurKeepsPlaceAndSpreadsEdges() {
        int[] px = new int[40 * 20];
        for (int i = 0; i < px.length; i++) px[i] = i % 40 < 20 ? 0xFF000000 : 0xFF808080;
        Tint.soften(px, 40, 20, 2);
        assertEquals(0, Tint.luma(px[10 * 40]));
        int middle = Tint.luma(px[10 * 40 + 20]), right = Tint.luma(px[10 * 40 + 39]);
        assertTrue(middle > 10 && middle < right);
    }

    @Test public void greyPicturesKeepTheUsualRed() {
        assertEquals(RED, Tint.accent(fill(100, 0xFF808080), RED));
    }

    @Test public void accentFollowsThePictureAndStaysReadable() {
        int[] colors = {0xFF0000FF, 0xFF00FF00, 0xFFFFFF00, 0xFFFF0000, 0xFF7F00FF, 0xFF00FFFF, 0xFF203060, 0xFFFFE0A0};
        for (int c : colors) {
            int[] px = fill(100, 0xFF202020);
            Arrays.fill(px, 0, 30, c);
            int a = Tint.accent(px, RED);
            float apart = Math.abs(Tint.hsv(a)[0] - Tint.hsv(c)[0]);
            assertTrue(Integer.toHexString(c) + " -> " + Integer.toHexString(a), Math.min(apart, 1 - apart) < 0.03);
            assertTrue(1.05 / (Tint.light(a) + 0.05) > 3.2);
            assertTrue(Tint.light(a) >= 0.149);
        }
    }

    @Test public void blackBarsAreLeftOut() {
        int[] px = fill(32 * 20, 0xFF000000);
        for (int y = 3; y < 17; y++) Arrays.fill(px, y * 32, y * 32 + 32, 0xFF707070);
        assertArrayEquals(new int[] {0, 4, 32, 16}, Tint.withoutBars(px, 32, 20));
        assertArrayEquals(new int[] {0, 0, 32, 20}, Tint.withoutBars(fill(32 * 20, 0xFF707070), 32, 20));
    }
}
