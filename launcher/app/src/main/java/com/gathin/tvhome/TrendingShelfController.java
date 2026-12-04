package com.gathin.tvhome;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One tall Prime-style slide on the right (movies + series interleaved).
 * Hides when the app grid scrolls down; quiet daily catalog refresh.
 */
final class TrendingShelfController {

    private static final String TAG = "TvHome.Trending";
    private static final long TTL_MS = 24L * 60 * 60 * 1000;
    private static final long SLIDE_MS = 14_000;
    private static final long RESUME_AFTER_IDLE_MS = 20_000;
    private static final int MAX_EACH = 12;
    private static final int HIDE_SCROLL_PX = 24;
    private static final String FLUJO = "com.android.mgandroid";

    private final Activity activity;
    private final View shelf;
    private final TrendingCache cache;
    private final View card;
    private final View art;
    private final ImageView poster;
    private final TextView chip;
    private final TextView title;
    private final TextView meta;
    private final List<TrendingModels.Item> items = new ArrayList<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    private View detail;
    private boolean started;
    private boolean slideshowPaused;
    private boolean hiddenByScroll;
    private int index;
    private final Runnable slideTick = this::advanceSlide;
    private final Runnable resumeSlideshow = () -> {
        slideshowPaused = false;
        scheduleSlide();
    };

    TrendingShelfController(Activity activity, View shelf) {
        this.activity = activity;
        this.shelf = shelf;
        this.cache = new TrendingCache(activity);
        this.card = shelf.findViewById(R.id.slideCard);
        this.art = shelf.findViewById(R.id.slideArt);
        this.poster = shelf.findViewById(R.id.slidePoster);
        this.chip = shelf.findViewById(R.id.slideChip);
        this.title = shelf.findViewById(R.id.slideTitle);
        this.meta = shelf.findViewById(R.id.slideMeta);
        roundClip(art);
        card.setOnClickListener(v -> {
            TrendingModels.Item item = current();
            if (item != null) showDetail(item);
        });
        card.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                pauseSlideshow();
                v.animate().cancel();
                v.animate().scaleX(1.04f).scaleY(1.04f).setDuration(160).start();
            } else {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                scheduleResume();
            }
        });
        card.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || items.isEmpty()) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                pauseSlideshow();
                showAt(index - 1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                pauseSlideshow();
                showAt(index + 1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                pauseSlideshow();
            }
            return false;
        });
    }

    private void roundClip(View v) {
        final float radius = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 10f, activity.getResources().getDisplayMetrics());
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        v.setClipToOutline(true);
        v.addOnLayoutChangeListener((view, a, b, c, d, e, f, g, h) -> view.invalidateOutline());
    }

    void start() {
        if (started) return;
        started = true;
        setItems(merge(
                cache.loadList(TrendingModels.Kind.MOVIE),
                cache.loadList(TrendingModels.Kind.SERIES)));
        boolean stale = !cache.isFresh(TrendingModels.Kind.MOVIE, TTL_MS)
                || !cache.isFresh(TrendingModels.Kind.SERIES, TTL_MS)
                || items.isEmpty();
        if (stale) refreshDaily();
        else scheduleSlide();
    }

    void stop() {
        main.removeCallbacks(slideTick);
        main.removeCallbacks(resumeSlideshow);
    }

    /** Hide while the dock/grid scrolls down; show again at the top. */
    void onGridScrollOffset(int offsetPx) {
        boolean hide = offsetPx > HIDE_SCROLL_PX;
        if (hide == hiddenByScroll) return;
        hiddenByScroll = hide;
        shelf.animate().cancel();
        if (hide) {
            if (card.hasFocus()) {
                View grid = activity.findViewById(R.id.grid);
                if (grid != null) grid.requestFocus();
            }
            shelf.animate().alpha(0f).setDuration(180).withEndAction(() -> {
                if (hiddenByScroll) shelf.setVisibility(View.GONE);
            }).start();
            pauseSlideshow();
        } else {
            shelf.setVisibility(View.VISIBLE);
            shelf.animate().alpha(1f).setDuration(180).start();
            scheduleResume();
        }
    }

    boolean onBackPressed() {
        if (detail != null && detail.getVisibility() == View.VISIBLE) {
            hideDetail();
            return true;
        }
        return false;
    }

    private void refreshDaily() {
        if (!refreshing.compareAndSet(false, true)) return;
        io.execute(() -> {
            try {
                List<TrendingModels.Item> m = TrendingClient.fetch(TrendingModels.Kind.MOVIE);
                List<TrendingModels.Item> s = TrendingClient.fetch(TrendingModels.Kind.SERIES);
                if (m.size() > MAX_EACH) m = m.subList(0, MAX_EACH);
                if (s.size() > MAX_EACH) s = s.subList(0, MAX_EACH);
                cache.saveList(TrendingModels.Kind.MOVIE, m);
                cache.saveList(TrendingModels.Kind.SERIES, s);
                for (TrendingModels.Item item : m) {
                    try {
                        cache.ensurePoster(item);
                    } catch (Exception ignored) {
                    }
                }
                for (TrendingModels.Item item : s) {
                    try {
                        cache.ensurePoster(item);
                    } catch (Exception ignored) {
                    }
                }
                List<TrendingModels.Item> merged = merge(m, s);
                main.post(() -> {
                    setItems(merged);
                    if (!hiddenByScroll) shelf.setVisibility(View.VISIBLE);
                    scheduleSlide();
                });
            } catch (Exception e) {
                Log.w(TAG, "daily refresh failed", e);
            }
            main.post(() -> refreshing.set(false));
        });
    }

    private static List<TrendingModels.Item> merge(
            List<TrendingModels.Item> movies, List<TrendingModels.Item> series) {
        List<TrendingModels.Item> out = new ArrayList<>();
        int n = Math.max(movies == null ? 0 : movies.size(), series == null ? 0 : series.size());
        for (int i = 0; i < n; i++) {
            if (movies != null && i < movies.size()) out.add(movies.get(i));
            if (series != null && i < series.size()) out.add(series.get(i));
        }
        return out;
    }

    private void setItems(List<TrendingModels.Item> next) {
        items.clear();
        if (next != null) items.addAll(next);
        index = 0;
        showAt(0);
    }

    private TrendingModels.Item current() {
        if (items.isEmpty() || index < 0 || index >= items.size()) return null;
        return items.get(index);
    }

    private void showAt(int i) {
        if (items.isEmpty()) {
            title.setText("");
            meta.setText("");
            chip.setText("");
            poster.setImageDrawable(null);
            return;
        }
        index = ((i % items.size()) + items.size()) % items.size();
        TrendingModels.Item item = items.get(index);
        boolean premiere = TrendingModels.isPremiere(item, System.currentTimeMillis(), 45);
        String section = activity.getString(item.kind == TrendingModels.Kind.SERIES
                ? R.string.trending_series : R.string.trending_movies);
        chip.setText(premiere
                ? activity.getString(R.string.trending_premiere) + "  ·  " + section
                : section);
        title.setText(item.title);
        StringBuilder m = new StringBuilder();
        String rating = TrendingModels.ratingLabel(item);
        if (!rating.isEmpty()) m.append("★ ").append(rating);
        String genre = TrendingModels.primaryGenreEs(item);
        if (!genre.isEmpty()) {
            if (m.length() > 0) m.append("  ·  ");
            m.append(genre);
        }
        if (item.year != null && item.year.length() == 4) {
            if (m.length() > 0) m.append("  ·  ");
            m.append(item.year);
        }
        meta.setText(m.toString());
        File f = cache.posterFile(item);
        if (f.isFile() && f.length() > 2000) {
            poster.setImageBitmap(BitmapFactory.decodeFile(f.getPath(), artOpts()));
        } else {
            poster.setImageDrawable(null);
            final TrendingModels.Item load = item;
            io.execute(() -> {
                try {
                    cache.ensurePoster(load);
                    File got = cache.posterFile(load);
                    if (got.isFile()) {
                        main.post(() -> {
                            if (current() == load) {
                                poster.setImageBitmap(
                                        BitmapFactory.decodeFile(got.getPath(), artOpts()));
                            }
                        });
                    }
                } catch (Exception ignored) {
                }
            });
        }
        card.setContentDescription(item.title + ", " + section);
        poster.animate().cancel();
        poster.setAlpha(0.35f);
        poster.animate().alpha(1f).setDuration(420).start();
    }

    private void pauseSlideshow() {
        slideshowPaused = true;
        main.removeCallbacks(slideTick);
        main.removeCallbacks(resumeSlideshow);
        scheduleResume();
    }

    private void scheduleResume() {
        main.removeCallbacks(resumeSlideshow);
        if (card.hasFocus() || detailVisible() || hiddenByScroll) return;
        main.postDelayed(resumeSlideshow, RESUME_AFTER_IDLE_MS);
    }

    private void scheduleSlide() {
        main.removeCallbacks(slideTick);
        if (slideshowPaused || hiddenByScroll || items.size() < 2) return;
        main.postDelayed(slideTick, SLIDE_MS);
    }

    private void advanceSlide() {
        if (slideshowPaused || hiddenByScroll || items.size() < 2) return;
        if (card.hasFocus() || detailVisible()) {
            scheduleSlide();
            return;
        }
        showAt(index + 1);
        scheduleSlide();
    }

    private boolean detailVisible() {
        return detail != null && detail.getVisibility() == View.VISIBLE;
    }

    private void showDetail(TrendingModels.Item item) {
        pauseSlideshow();
        ensureDetail();
        ImageView detailPoster = detail.findViewById(R.id.detailPoster);
        TextView detailTitle = detail.findViewById(R.id.detailTitle);
        TextView detailMeta = detail.findViewById(R.id.detailMeta);
        TextView overview = detail.findViewById(R.id.detailOverview);
        TextView open = detail.findViewById(R.id.detailOpenFlujo);
        detailTitle.setText(item.title);
        StringBuilder metaLine = new StringBuilder();
        metaLine.append(activity.getString(item.kind == TrendingModels.Kind.SERIES
                ? R.string.trending_series_kind : R.string.trending_movie_kind));
        String rating = TrendingModels.ratingLabel(item);
        if (!rating.isEmpty()) metaLine.append("  ·  ★ ").append(rating);
        String genres = TrendingModels.genresLine(item);
        if (!genres.isEmpty()) metaLine.append("  ·  ").append(genres);
        if (item.releaseDate != null && item.releaseDate.length() >= 4) {
            metaLine.append("  ·  ").append(item.releaseDate.substring(0, 4));
        }
        if (TrendingModels.isPremiere(item, System.currentTimeMillis(), 45)) {
            metaLine.append("  ·  ").append(activity.getString(R.string.trending_premiere));
        }
        detailMeta.setText(metaLine.toString());
        overview.setText(item.overview);
        File f = cache.posterFile(item);
        if (f.isFile()) {
            detailPoster.setImageBitmap(BitmapFactory.decodeFile(f.getPath()));
        } else {
            detailPoster.setImageDrawable(null);
        }
        open.setOnClickListener(v -> openFlujo(item));
        detail.setVisibility(View.VISIBLE);
        open.requestFocus();
        detail.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_BACK) {
                hideDetail();
                return true;
            }
            return false;
        });
    }

    private void hideDetail() {
        if (detail != null) detail.setVisibility(View.GONE);
        scheduleResume();
    }

    private void ensureDetail() {
        if (detail != null) return;
        ViewGroup root = activity.findViewById(R.id.root);
        detail = LayoutInflater.from(activity).inflate(R.layout.trending_detail, root, false);
        root.addView(detail, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void openFlujo(TrendingModels.Item item) {
        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("title", TrendingModels.clipboardTitle(item)));
        }
        Intent launch = activity.getPackageManager().getLeanbackLaunchIntentForPackage(FLUJO);
        if (launch == null) launch = activity.getPackageManager().getLaunchIntentForPackage(FLUJO);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                activity.startActivity(launch);
            } catch (Exception e) {
                Log.w(TAG, "flujo launch failed", e);
            }
        }
        Toast.makeText(activity, R.string.trending_copied, Toast.LENGTH_SHORT).show();
        hideDetail();
    }

    private static BitmapFactory.Options artOpts() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        o.inSampleSize = 1;
        return o;
    }
}
