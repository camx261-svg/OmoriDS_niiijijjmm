package com.thor.noirpanel;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The cards' pictures: some in memory, those of the catalogue also in the app's own folder. */
final class Pictures {
    private static final int MOST_BYTES = 40 << 20;

    private final File folder;
    private final LruCache<String, Bitmap> near = new LruCache<String, Bitmap>(MOST_BYTES) {
        @Override protected int sizeOf(String key, Bitmap b) { return b.getAllocationByteCount(); }
    };
    private final ExecutorService reader = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    // Main thread only: who waits for each picture. Those without one stay, to be asked for just once.
    private final Map<String, List<Runnable>> waiting = new HashMap<>();

    Pictures(File folder) { this.folder = folder; }

    private File file(String key) {
        return new File(folder, UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)) + ".jpg");
    }

    /** Main thread. @return null when it is not at hand; ready runs if it turns up */
    Bitmap get(String key, Runnable ready) {
        Bitmap b = near.get(key);
        if (b != null) return b;
        List<Runnable> others = waiting.get(key);
        if (others != null) {
            if (!others.contains(ready)) others.add(ready);
            return null;
        }
        List<Runnable> all = new ArrayList<>();
        all.add(ready);
        waiting.put(key, all);
        reader.execute(() -> {
            Bitmap read = BitmapFactory.decodeFile(file(key).getPath());
            if (read != null) main.post(() -> arrived(key, read));
        });
        return null;
    }

    private void arrived(String key, Bitmap b) {
        if (near.get(key) == null) near.put(key, b);
        List<Runnable> all = waiting.remove(key);
        if (all != null) for (Runnable r : all) r.run();
    }

    /** From any thread. @param keep whether it belongs to the catalogue */
    void put(String key, Bitmap b, boolean keep) {
        near.put(key, b);
        main.post(() -> arrived(key, b));
        if (!keep) return;
        folder.mkdirs();
        try (OutputStream out = new FileOutputStream(file(key))) {
            b.compress(Bitmap.CompressFormat.JPEG, 88, out);
        } catch (IOException e) {
            file(key).delete(); // no room: it is only missing after a restart
        }
    }

    /** Removes the files that belong to none of these. */
    void keepOnly(Iterable<String> keys) {
        List<String> names = new ArrayList<>();
        for (String k : keys) names.add(file(k).getName());
        java.util.Set<String> wanted = new java.util.HashSet<>(names);
        File[] all = folder.listFiles();
        if (all != null) for (File f : all) if (!wanted.contains(f.getName())) f.delete();
    }
}
