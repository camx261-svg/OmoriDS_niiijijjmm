package com.thor.noirpanel;

/**
 * A number that changes with time: "5", "0:10,1.5:80" (in seconds, softly from one to the next), and after that
 * "~3/2" to swing 3 up and down twice a second, or "^90" to add 90 each second.
 */
final class Track {
    private float[] times, values;
    private float swing, pace, phase, rate, since;

    /**
     * @param marks how to read the times that are not a number, such as "c1" or "p1+.3"
     * @param since when the rate begins to count
     */
    static Track of(String s, Marks marks, float since) {
        Track k = new Track();
        k.since = since;
        int up = s.indexOf('^');
        if (up >= 0) {
            k.rate = Float.parseFloat(s.substring(up + 1));
            s = s.substring(0, up);
        }
        int wave = s.indexOf('~');
        if (wave >= 0) {
            String[] w = s.substring(wave + 1).split("/");
            k.swing = Float.parseFloat(w[0]);
            k.pace = Float.parseFloat(w[1]);
            if (w.length > 2) k.phase = Float.parseFloat(w[2]);
            s = s.substring(0, wave);
        }
        String[] keys = s.isEmpty() ? new String[]{"0"} : s.split(",");
        k.times = new float[keys.length];
        k.values = new float[keys.length];
        for (int i = 0; i < keys.length; i++) {
            int colon = keys[i].indexOf(':');
            if (colon >= 0) k.times[i] = time(keys[i].substring(0, colon), marks);
            k.values[i] = Float.parseFloat(keys[i].substring(colon + 1));
        }
        return k;
    }

    interface Marks { float at(char kind, int which); }

    static float time(String s, Marks marks) {
        if (!Character.isLetter(s.charAt(0))) return Float.parseFloat(s);
        float at = marks.at(s.charAt(0), s.charAt(1) - '0');
        return s.length() > 2 ? at + Float.parseFloat(s.substring(2)) : at;
    }

    float at(float t) {
        float v = values[0];
        for (int i = 1; i < times.length; i++) {
            if (t <= times[i - 1]) break;
            float p = times[i] <= times[i - 1] ? 1 : Math.min(1, (t - times[i - 1]) / (times[i] - times[i - 1]));
            v = values[i - 1] + (values[i] - values[i - 1]) * p * p * (3 - 2 * p);
        }
        if (swing != 0) v += swing * (float) Math.sin(2 * Math.PI * (pace * t + phase));
        return v + rate * Math.max(0, t - since);
    }
}
