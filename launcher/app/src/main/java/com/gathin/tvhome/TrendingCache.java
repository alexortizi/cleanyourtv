package com.gathin.tvhome;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Disk cache for Cinemeta lists + backdrop/poster images. */
final class TrendingCache {

    private static final long DEFAULT_TTL_MS = 24L * 60 * 60 * 1000;
    private final File dir;
    private final File art;

    TrendingCache(Context ctx) {
        this(new File(ctx.getFilesDir(), "trending"));
    }

    /** Package-visible for JVM tests. */
    TrendingCache(File dir) {
        this.dir = dir;
        this.art = new File(dir, "art");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        //noinspection ResultOfMethodCallIgnored
        art.mkdirs();
        // Migrate old poster cache folder name if present
        File legacy = new File(dir, "posters");
        if (legacy.isDirectory() && (art.list() == null || art.list().length == 0)) {
            File[] old = legacy.listFiles();
            if (old != null) {
                for (File f : old) {
                    //noinspection ResultOfMethodCallIgnored
                    f.renameTo(new File(art, f.getName()));
                }
            }
        }
    }

    boolean isFresh(TrendingModels.Kind kind, long ttlMs) {
        File f = listFile(kind);
        if (!f.isFile() || f.length() < 20) return false;
        long ttl = ttlMs > 0 ? ttlMs : DEFAULT_TTL_MS;
        return System.currentTimeMillis() - f.lastModified() < ttl;
    }

    void saveList(TrendingModels.Kind kind, List<TrendingModels.Item> items) throws Exception {
        JSONArray arr = new JSONArray();
        for (TrendingModels.Item item : items) {
            JSONObject o = new JSONObject();
            o.put("id", item.id);
            o.put("title", item.title);
            o.put("overview", item.overview);
            o.put("posterUrl", item.posterUrl);
            o.put("backdropUrl", item.backdropUrl);
            o.put("voteAverage", item.voteAverage);
            o.put("releaseDate", item.releaseDate);
            o.put("year", item.year);
            JSONArray g = new JSONArray();
            for (String name : item.genres) g.put(name);
            o.put("genres", g);
            arr.put(o);
        }
        JSONObject root = new JSONObject();
        root.put("items", arr);
        writeText(listFile(kind), root.toString());
    }

    List<TrendingModels.Item> loadList(TrendingModels.Kind kind) {
        File f = listFile(kind);
        if (!f.isFile()) return Collections.emptyList();
        try {
            JSONObject root = new JSONObject(readText(f));
            JSONArray arr = root.optJSONArray("items");
            if (arr == null) return Collections.emptyList();
            List<TrendingModels.Item> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                TrendingModels.Item item = new TrendingModels.Item();
                item.kind = kind;
                item.id = o.optString("id", "");
                item.title = o.optString("title", "");
                item.overview = o.optString("overview", "");
                item.posterUrl = o.optString("posterUrl", "");
                item.backdropUrl = o.optString("backdropUrl", "");
                if (item.backdropUrl.isEmpty()) {
                    item.backdropUrl = TrendingModels.metahubBackground(item.id);
                }
                item.voteAverage = o.optDouble("voteAverage", 0);
                item.releaseDate = o.optString("releaseDate", "");
                item.year = o.optString("year", "");
                JSONArray g = o.optJSONArray("genres");
                if (g != null) {
                    List<String> names = new ArrayList<>(g.length());
                    for (int j = 0; j < g.length(); j++) {
                        String n = g.optString(j, "").trim();
                        if (!n.isEmpty()) names.add(n);
                    }
                    item.genres = names;
                }
                if (!item.title.isEmpty()) out.add(item);
            }
            return out;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    File posterFile(TrendingModels.Item item) {
        String safe = item.id.replaceAll("[^A-Za-z0-9_.-]", "_");
        if (safe.isEmpty()) safe = "unknown";
        return new File(art, safe + "-bg.jpg");
    }

    /** Download landscape backdrop (preferred) or portrait poster. */
    boolean ensurePoster(TrendingModels.Item item) throws IOException {
        File dest = posterFile(item);
        if (dest.isFile() && dest.length() > 2000) return true;
        String url = TrendingModels.artUrl(item);
        if (url == null || url.isEmpty()) return false;
        byte[] bytes;
        try {
            bytes = TrendingClient.downloadBytes(url);
        } catch (IOException e) {
            if (item.posterUrl != null && !item.posterUrl.isEmpty() && !item.posterUrl.equals(url)) {
                bytes = TrendingClient.downloadBytes(item.posterUrl);
            } else {
                throw e;
            }
        }
        if (bytes.length < 2000) return false;
        File tmp = new File(dest.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(bytes);
        }
        if (dest.exists() && !dest.delete()) {
            // keep going
        }
        if (!tmp.renameTo(dest)) {
            try (FileInputStream in = new FileInputStream(tmp); FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        pruneArt(80);
        return dest.isFile();
    }

    private void pruneArt(int keep) {
        File[] files = art.listFiles();
        if (files == null || files.length <= keep) return;
        java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = keep; i < files.length; i++) {
            //noinspection ResultOfMethodCallIgnored
            files[i].delete();
        }
    }

    private File listFile(TrendingModels.Kind kind) {
        // v3: ≥10 each (20+ slides) with Metahub backdrops
        return new File(dir, kind == TrendingModels.Kind.MOVIE ? "movies-v3.json" : "series-v3.json");
    }

    private static void writeText(File file, String text) throws IOException {
        File tmp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
        if (file.exists() && !file.delete()) {
            // ignore
        }
        if (!tmp.renameTo(file)) {
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }

    private static String readText(File file) throws IOException {
        byte[] buf = new byte[(int) file.length()];
        try (FileInputStream in = new FileInputStream(file)) {
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
        }
        return new String(buf, StandardCharsets.UTF_8);
    }
}
