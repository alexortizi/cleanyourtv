package com.gathin.tvhome;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Public Cinemeta top catalogs (Stremio) — no API key. */
final class TrendingClient {

    private static final String MOVIES =
            "https://cinemeta-catalogs.strem.io/top/catalog/movie/top.json";
    private static final String SERIES =
            "https://cinemeta-catalogs.strem.io/top/catalog/series/top.json";

    private TrendingClient() {}

    static List<TrendingModels.Item> fetch(TrendingModels.Kind kind) throws IOException {
        String url = kind == TrendingModels.Kind.MOVIE ? MOVIES : SERIES;
        String body = get(url);
        try {
            return TrendingModels.parseCatalog(body, kind);
        } catch (Exception e) {
            throw new IOException("bad catalog json", e);
        }
    }

    static byte[] downloadBytes(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(30_000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "CleanYourTV/TrendingShelf");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    private static String get(String url) throws IOException {
        return new String(downloadBytes(url), StandardCharsets.UTF_8);
    }
}
