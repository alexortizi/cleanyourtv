package com.gathin.tvhome;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One Bing picture at a time from the public HPImageArchive API.
 * Each tick downloads a random recent day (idx 0..7), replaces the single cached file, and drops the previous.
 */
final class BingWallpaper {

    interface Listener {
        void onReady(File file);
    }

    private static final String TAG = "TvHome.Bing";
    private static final int MAX_IDX = 7;
    private static final String API =
            "https://www.bing.com/HPImageArchive.aspx?format=js&idx=%d&n=1&mkt=es-ES";
    private static final String FILE_NAME = "bing_current.jpg";
    private static final String TMP_NAME = "bing_current.tmp";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Random RANDOM = new Random();

    /** Set from Config.load when the theme JSON has bing_wallpaper: true. */
    static volatile boolean themeEnabled;

    private final Context app;
    private final long intervalMs;
    private final Listener listener;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Runnable tick = this::tick;

    BingWallpaper(Context ctx, int intervalMinutes, Listener listener) {
        this.app = ctx.getApplicationContext();
        this.intervalMs = Math.max(1, intervalMinutes) * 60_000L;
        this.listener = listener;
    }

    static boolean enabledInTheme(Context ctx) {
        if (themeEnabled) return true;
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) return false;
        File file = new File(dir, "config.json");
        if (!file.isFile()) return false;
        try (InputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 200_000)];
            int n = in.read(buf);
            if (n <= 0) return false;
            JSONObject json = new JSONObject(new String(buf, 0, n, StandardCharsets.UTF_8));
            return json.optBoolean("bing_wallpaper", false);
        } catch (Exception e) {
            Log.e(TAG, "theme bing flag unreadable", e);
            return false;
        }
    }

    static File file(Context ctx) {
        return new File(ctx.getApplicationContext().getFilesDir(), FILE_NAME);
    }

    void start() {
        if (!running.compareAndSet(false, true)) return;
        File cached = file(app);
        boolean haveCache = cached.isFile() && cached.length() > 10_000;
        if (haveCache) MAIN.post(() -> listener.onReady(cached));
        long age = haveCache ? System.currentTimeMillis() - cached.lastModified() : Long.MAX_VALUE;
        if (age >= intervalMs) {
            IO.execute(this::fetchAndNotify);
            MAIN.postDelayed(tick, intervalMs);
        } else {
            MAIN.postDelayed(tick, intervalMs - age);
        }
    }

    void stop() {
        running.set(false);
        MAIN.removeCallbacks(tick);
    }

    /** Force a new random Bing picture now (top-bar refresh). Always notifies on success. */
    void forceRefresh(ResultCallback cb) {
        IO.execute(() -> {
            boolean ok = false;
            File dest = file(app);
            try {
                ok = download(dest, RANDOM.nextInt(MAX_IDX + 1));
            } catch (Exception e) {
                Log.w(TAG, "Bing force refresh failed", e);
            }
            boolean success = ok && dest.isFile() && dest.length() > 10_000;
            MAIN.post(() -> {
                if (success) listener.onReady(dest);
                if (cb != null) cb.onResult(dest, success);
            });
        });
    }

    interface ResultCallback {
        void onResult(File file, boolean ok);
    }

    private void tick() {
        if (!running.get()) return;
        IO.execute(this::fetchAndNotify);
        MAIN.postDelayed(tick, intervalMs);
    }

    private void fetchAndNotify() {
        try {
            File dest = file(app);
            if (download(dest, RANDOM.nextInt(MAX_IDX + 1))) {
                MAIN.post(() -> {
                    if (running.get()) listener.onReady(dest);
                });
            }
        } catch (Exception e) {
            Log.w(TAG, "Bing fetch failed", e);
        }
    }

    /** Writes a new image to dest, replacing any previous file. */
    private static boolean download(File dest, int idx) throws Exception {
        HttpURLConnection api = (HttpURLConnection) new URL(String.format(API, idx)).openConnection();
        api.setConnectTimeout(8_000);
        api.setReadTimeout(12_000);
        api.setRequestProperty("User-Agent", "CleanYourTV/BingWallpaper");
        String body;
        try (InputStream in = api.getInputStream()) {
            body = readAll(in);
        } finally {
            api.disconnect();
        }
        JSONObject img = new JSONObject(body).getJSONArray("images").getJSONObject(0);
        String path = img.getString("url");
        if (!path.startsWith("http")) path = "https://www.bing.com" + path;
        if (!path.contains("1920x1080") && path.contains("_")) {
            path = path.replaceAll("\\d+x\\d+", "1920x1080");
        }

        HttpURLConnection pic = (HttpURLConnection) new URL(path).openConnection();
        pic.setConnectTimeout(8_000);
        pic.setReadTimeout(30_000);
        pic.setRequestProperty("User-Agent", "CleanYourTV/BingWallpaper");
        File tmp = new File(dest.getParentFile(), TMP_NAME);
        try (InputStream in = pic.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
            out.flush();
        } finally {
            pic.disconnect();
        }
        if (tmp.length() < 10_000) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return false;
        }
        // Replace previous: delete dest, then rename tmp into place (one file kept).
        if (dest.exists() && !dest.delete()) {
            Log.w(TAG, "could not delete previous Bing wallpaper");
        }
        if (!tmp.renameTo(dest)) {
            // Fallback copy if rename across volumes fails.
            try (InputStream in = new FileInputStream(tmp); FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        return dest.isFile() && dest.length() > 10_000;
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) >= 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        return sb.toString();
    }
}
