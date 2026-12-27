package com.thor.noirpanel;

/** Turns a small picture into a background that white text can sit on. Pixels are 0xAARRGGBB. */
final class Tint {
    private static final int BRIGHTEST = 85, GLINT = 110, TOO_DARK = 10;
    private static final int HUES = 24;

    private Tint() {}

    /** Nothing worth showing: a black screen, protected video or a picture yet to load. */
    static boolean blank(int[] px) {
        long sum = 0;
        for (int p : px) sum += luma(p);
        return px.length == 0 || sum / px.length < TOO_DARK;
    }

    /** Blurs and dims in place. */
    static void soften(int[] px, int w, int h, int radius) {
        int[] tmp = new int[px.length];
        for (int pass = 0; pass < 3; pass++) {
            blur(px, tmp, w, h, radius); // rows, written out as columns
            blur(tmp, px, h, w, radius);
        }
        // Dimmed by its bright areas; a few brighter spots are held back on their own.
        float all = Math.min(0.75f, (float) BRIGHTEST / bright(px));
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float k = Math.min(all, (float) GLINT / Math.max(1, luma(p)));
            px[i] = rgb((int) (r(p) * k), (int) (g(p) * k), (int) (b(p) * k));
        }
    }

    /** All of about the same colour: a picture that has not loaded. */
    static boolean flat(int[] px) {
        int low = 255, high = 0;
        for (int p : px) {
            low = Math.min(low, luma(p));
            high = Math.max(high, luma(p));
        }
        return high - low < 12;
    }

    /** What only one pixel in twenty is brighter than. */
    private static int bright(int[] px) {
        int[] count = new int[256];
        for (int p : px) count[luma(p)]++;
        int bright = 255;
        for (int left = px.length / 20; bright > 1 && left >= count[bright]; bright--) left -= count[bright];
        return bright;
    }

    /** How much light a sharp picture may keep. More than a blurred one: its controls bring their own shade. */
    static float dim(int[] px) { return Math.max(0.45f, Math.min(0.92f, 165f / bright(px))); }

    /** The picture inside the black bars, as {left, top, right, bottom}. */
    static int[] withoutBars(int[] px, int w, int h) {
        int top = 0, bottom = h, left = 0, right = w;
        while (top < h / 4 && dark(px, top * w, 1, w)) top++;
        while (bottom > h * 3 / 4 && dark(px, (bottom - 1) * w, 1, w)) bottom--;
        while (left < w / 4 && dark(px, left, w, h)) left++;
        while (right > w * 3 / 4 && dark(px, right - 1, w, h)) right--;
        // One more on each side with a bar: that row mixes both.
        if (top > 0) top++;
        if (bottom < h) bottom--;
        if (left > 0) left++;
        if (right < w) right--;
        return new int[] {left, top, right, bottom};
    }

    private static boolean dark(int[] px, int from, int step, int n) {
        for (int i = 0; i < n; i++) if (luma(px[from + i * step]) > 8) return false;
        return true;
    }

    private static void blur(int[] in, int[] out, int w, int h, int radius) {
        int size = 2 * radius + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w, sr = 0, sg = 0, sb = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = in[row + clamp(i, w)];
                sr += r(p); sg += g(p); sb += b(p);
            }
            for (int x = 0; x < w; x++) {
                out[x * h + y] = rgb(sr / size, sg / size, sb / size);
                int add = in[row + clamp(x + radius + 1, w)], sub = in[row + clamp(x - radius, w)];
                sr += r(add) - r(sub); sg += g(add) - g(sub); sb += b(add) - b(sub);
            }
        }
    }

    private static int clamp(int i, int n) { return i < 0 ? 0 : Math.min(i, n - 1); }

    /**
     * The colour that stands out most, adjusted so that white can be read on it and it can be seen
     * on a dark background. {@code fallback} when the picture has hardly any colour.
     */
    static int accent(int[] px, int fallback) {
        double[] weight = new double[HUES], x = new double[HUES], y = new double[HUES], s = new double[HUES];
        for (int p : px) {
            float[] c = hsv(p);
            if (c[2] < 0.15f || c[1] < 0.2f) continue;
            double k = c[1] * c[1] * c[2];
            int i = Math.min(HUES - 1, (int) (c[0] * HUES));
            weight[i] += k;
            x[i] += k * Math.cos(c[0] * 2 * Math.PI);
            y[i] += k * Math.sin(c[0] * 2 * Math.PI);
            s[i] += k * c[1];
        }
        int best = 0;
        double top = -1;
        for (int i = 0; i < HUES; i++) {
            // Neighbouring hues count too, so that a colour split between two is not overlooked.
            double sum = weight[i] + (weight[(i + 1) % HUES] + weight[(i + HUES - 1) % HUES]) / 2;
            if (weight[i] > 0 && sum > top) {
                top = sum;
                best = i;
            }
        }
        if (top < px.length * 0.01) return fallback;
        double hue = Math.atan2(y[best], x[best]) / (2 * Math.PI);
        if (hue < 0) hue += 1;
        double sat = Math.max(0.5, Math.min(0.88, s[best] / weight[best])), value = 0.8;
        while (light(fromHsv(hue, sat, value)) > 0.26) value -= 0.02;
        while (light(fromHsv(hue, sat, value)) < 0.15) {
            if (value < 0.98) value += 0.02;
            else sat -= 0.02;
        }
        return fromHsv(hue, sat, value);
    }

    /** Relative luminance as defined for text contrast, 0 to 1. */
    static double light(int p) { return 0.2126 * linear(r(p)) + 0.7152 * linear(g(p)) + 0.0722 * linear(b(p)); }

    private static double linear(int c) {
        double v = c / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    static float[] hsv(int p) {
        float r = r(p) / 255f, g = g(p) / 255f, b = b(p) / 255f;
        float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b)), h = 0;
        if (d > 0) {
            if (max == r) h = (g - b) / d;
            else if (max == g) h = 2 + (b - r) / d;
            else h = 4 + (r - g) / d;
            h /= 6;
            if (h < 0) h += 1;
        }
        return new float[] {h, max == 0 ? 0 : d / max, max};
    }

    private static int fromHsv(double h, double s, double v) {
        return rgb(channel(5, h, s, v), channel(3, h, s, v), channel(1, h, s, v));
    }

    private static int channel(int n, double h, double s, double v) {
        double k = (n + h * 6) % 6;
        return (int) Math.round(255 * (v - v * s * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
    }

    static int luma(int p) { return (r(p) * 54 + g(p) * 183 + b(p) * 19) >> 8; }

    private static int r(int p) { return p >> 16 & 255; }
    private static int g(int p) { return p >> 8 & 255; }
    private static int b(int p) { return p & 255; }
    private static int rgb(int r, int g, int b) { return 0xFF000000 | r << 16 | g << 8 | b; }
}
