package com.gathin.tvhome;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Items from the public Cinemeta (Stremio) top catalogs — no API key. */
final class TrendingModels {

    enum Kind { MOVIE, SERIES }

    static final class Item {
        String id = "";
        Kind kind = Kind.MOVIE;
        String title = "";
        String overview = "";
        String posterUrl = "";
        /** Landscape Metahub/Cinemeta art for the hero cards (falls back to poster). */
        String backdropUrl = "";
        double voteAverage;
        /** ISO date YYYY-MM-DD when known. */
        String releaseDate = "";
        String year = "";
        List<String> genres = Collections.emptyList();
    }

    private TrendingModels() {}

    static List<Item> parseCatalog(String json, Kind kind) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray metas = root.optJSONArray("metas");
        if (metas == null) return Collections.emptyList();
        List<Item> out = new ArrayList<>(metas.length());
        for (int i = 0; i < metas.length(); i++) {
            JSONObject m = metas.optJSONObject(i);
            if (m == null) continue;
            Item item = new Item();
            item.kind = kind;
            item.id = m.optString("imdb_id", m.optString("id", "i" + i));
            item.title = m.optString("name", "").trim();
            if (item.title.isEmpty()) continue;
            item.overview = m.optString("description", "").trim();
            item.posterUrl = m.optString("poster", "").trim();
            item.backdropUrl = m.optString("background", "").trim();
            if (item.backdropUrl.isEmpty()) {
                item.backdropUrl = metahubBackground(item.id);
            }
            item.year = m.optString("year", "").replaceAll("[^0-9].*", "");
            String rating = m.optString("imdbRating", "").trim();
            if (!rating.isEmpty()) {
                try {
                    item.voteAverage = Double.parseDouble(rating);
                } catch (NumberFormatException ignored) {
                }
            }
            item.releaseDate = isoDay(m.optString("released", ""));
            if (item.releaseDate.isEmpty() && item.year.length() == 4) {
                item.releaseDate = item.year + "-01-01";
            }
            JSONArray genres = m.optJSONArray("genre");
            if (genres != null && genres.length() > 0) {
                List<String> names = new ArrayList<>(genres.length());
                for (int g = 0; g < genres.length(); g++) {
                    String name = genres.optString(g, "").trim();
                    if (!name.isEmpty()) names.add(name);
                }
                item.genres = names;
            }
            out.add(item);
        }
        return out;
    }

    /** True when release/premiere is within {@code withinDays} of {@code nowMs}. */
    static boolean isPremiere(Item item, long nowMs, int withinDays) {
        long day = parseDayMs(item.releaseDate);
        if (day <= 0) return false;
        long window = withinDays * 24L * 60L * 60L * 1000L;
        long delta = nowMs - day;
        return delta >= -2L * 24 * 60 * 60 * 1000 && delta <= window;
    }

    static String clipboardTitle(Item item) {
        if (item.year != null && item.year.length() == 4) {
            return item.title + " (" + item.year + ")";
        }
        if (item.releaseDate != null && item.releaseDate.length() >= 4) {
            return item.title + " (" + item.releaseDate.substring(0, 4) + ")";
        }
        return item.title;
    }

    private static String isoDay(String released) {
        if (released == null || released.length() < 10) return "";
        String day = released.substring(0, 10);
        return day.matches("\\d{4}-\\d{2}-\\d{2}") ? day : "";
    }

    private static long parseDayMs(String ymd) {
        if (ymd == null || ymd.length() < 10) return -1;
        try {
            int y = Integer.parseInt(ymd.substring(0, 4));
            int mo = Integer.parseInt(ymd.substring(5, 7));
            int d = Integer.parseInt(ymd.substring(8, 10));
            java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
            c.clear();
            c.set(y, mo - 1, d);
            return c.getTimeInMillis();
        } catch (Exception e) {
            return -1;
        }
    }

    static String genresLine(Item item) {
        if (item.genres == null || item.genres.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int n = Math.min(3, item.genres.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(genreEs(item.genres.get(i)));
        }
        return sb.toString();
    }

    static String primaryGenreEs(Item item) {
        if (item.genres == null || item.genres.isEmpty()) return "";
        return genreEs(item.genres.get(0));
    }

    /** Cinemeta genres → Spanish labels for the shelf. */
    static String genreEs(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String k = raw.trim().toLowerCase(Locale.US);
        switch (k) {
            case "action": return "Acción";
            case "adventure": return "Aventura";
            case "animation": return "Animación";
            case "biography": return "Biografía";
            case "comedy": return "Comedia";
            case "crime": return "Crimen";
            case "documentary": return "Documental";
            case "drama": return "Drama";
            case "family": return "Familiar";
            case "fantasy": return "Fantasía";
            case "history": return "Historia";
            case "horror": return "Terror";
            case "music": return "Música";
            case "musical": return "Musical";
            case "mystery": return "Misterio";
            case "romance": return "Romance";
            case "sci-fi":
            case "science fiction":
            case "science-fiction": return "Ciencia ficción";
            case "short": return "Cortometraje";
            case "sport":
            case "sports": return "Deporte";
            case "thriller": return "Suspenso";
            case "war": return "Guerra";
            case "western": return "Western";
            case "reality":
            case "reality-tv": return "Reality";
            case "talk":
            case "talk-show": return "Talk";
            case "soap": return "Telenovela";
            default:
                if (raw.length() > 0) {
                    return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
                }
                return raw;
        }
    }

    static String ratingLabel(Item item) {
        if (item.voteAverage <= 0) return "";
        return String.format(Locale.US, "%.1f", item.voteAverage);
    }

    /** Public Metahub landscape still — no API key. */
    static String metahubBackground(String imdbId) {
        String id = imdbId == null ? "" : imdbId.trim();
        if (id.startsWith("tt") && id.length() > 2) {
            return "https://images.metahub.space/background/medium/" + id + "/img";
        }
        return "";
    }

    /** Prefer landscape backdrop; otherwise the portrait poster. */
    static String artUrl(Item item) {
        if (item.backdropUrl != null && !item.backdropUrl.isEmpty()) return item.backdropUrl;
        if (item.posterUrl != null && !item.posterUrl.isEmpty()) return item.posterUrl;
        return metahubBackground(item.id);
    }
}
