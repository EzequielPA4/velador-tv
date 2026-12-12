package io.github.ezequielpa4.ambienttv;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Salvapantallas "Galería": obras de arte y paisajes a pantalla completa, con fundido suave,
 * un zoom lento y discreto, la ficha de la obra y la hora y el clima.
 * Una sola imagen nueva en memoria a la vez (≈8 MB), pensado para 1 GB de RAM.
 */
public class ArtDream extends DreamService {

    private static final long SHOW_MS = 40_000L;
    private static final long FADE_MS = 2_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ImageView[] views;
    private int front;
    private TextView title, meta, weather;
    private View caption, clockBox, scrim;
    private List<Gallery.Item> items;
    private int index;
    private android.content.SharedPreferences prefs;
    private boolean running;

    private final Runnable next = this::showNext;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        setContentView(R.layout.dream_art);
        views = new ImageView[]{findViewById(R.id.artA), findViewById(R.id.artB)};
        title = findViewById(R.id.artTitle);
        meta = findViewById(R.id.artMeta);
        caption = findViewById(R.id.artCaption);
        weather = findViewById(R.id.artWeather);
        clockBox = findViewById(R.id.artClockBox);
        scrim = findViewById(R.id.artScrim);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        running = true;
        // Retomar donde quedó (sobrevive a apagar/prender): semilla del ciclo + posición, en preferencias.
        prefs = getSharedPreferences("playlist", MODE_PRIVATE);
        long seed = prefs.getLong("seed", 0);
        if (seed == 0) prefs.edit().putLong("seed", seed = System.currentTimeMillis()).apply();
        items = Gallery.playlist(this, seed);
        index = prefs.getInt("pos", 0);
        if (prefs.getInt("count", -1) != items.size()) {
            // La galería cambió (se copiaron imágenes nuevas): ciclo nuevo desde el principio.
            prefs.edit().putInt("count", items.size()).putInt("pos", 0).apply();
            index = 0;
        }
        if (items.isEmpty()) {
            title.setText(R.string.gallery_empty);
            meta.setText("");
            caption.setAlpha(1f);
        }
        updateWeather();
        showNext();
    }

    @Override
    public void onDreamingStopped() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        io.shutdownNow();
        for (ImageView v : views) v.setImageDrawable(null);
        super.onDetachedFromWindow();
    }

    private void updateWeather() {
        String w = Weather.get(this, text -> weather.setText(text));
        weather.setText(w == null ? "" : w);
    }

    private void showNext() {
        if (!running || items == null || items.isEmpty() || prefs == null) return;
        if (index >= items.size()) {
            // Se mostraron TODAS: ciclo nuevo, con otro orden.
            long seed = System.currentTimeMillis();
            prefs.edit().putLong("seed", seed).putInt("pos", 0).apply();
            items = Gallery.playlist(this, seed);
            index = 0;
        }
        final Gallery.Item item = items.get(index);
        index++;
        prefs.edit().putInt("pos", index).apply();
        final int w = Math.max(1, getResources().getDisplayMetrics().widthPixels);
        final int h = Math.max(1, getResources().getDisplayMetrics().heightPixels);
        io.execute(() -> {
            Bitmap bmp;
            try {
                bmp = Gallery.decodeForScreen(item.file, w, h);
            } catch (Throwable t) {
                bmp = null;
            }
            final Bitmap b = bmp;
            handler.post(() -> {
                if (!running) return;
                if (b == null) {
                    handler.postDelayed(next, 500);
                    return;
                }
                crossfade(b, item);
                if (index % 10 == 0) updateWeather();
                handler.postDelayed(next, SHOW_MS);
            });
        });
    }

    private void crossfade(Bitmap b, Gallery.Item item) {
        ImageView in = views[1 - front], out = views[front];
        in.animate().cancel();
        in.setImageBitmap(b);
        in.setAlpha(0f);
        in.setScaleX(1f);
        in.setScaleY(1f);
        in.bringToFront();
        // Las dos imágenes se alternan delante: el velo, la ficha y el reloj vuelven siempre por encima.
        scrim.bringToFront();
        caption.bringToFront();
        clockBox.bringToFront();
        in.animate().alpha(1f).setDuration(FADE_MS).withEndAction(() -> out.setImageDrawable(null)).start();
        // Zoom lento y apenas perceptible (Ken Burns), lineal para que no "respire".
        // Animador aparte: con in.animate() el zoom pisaba la duración del fundido.
        android.animation.ObjectAnimator zoom = android.animation.ObjectAnimator.ofPropertyValuesHolder(in,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f));
        zoom.setDuration(SHOW_MS + FADE_MS);
        zoom.setInterpolator(new LinearInterpolator());
        zoom.start();
        front = 1 - front;

        caption.animate().alpha(0f).setStartDelay(0).setDuration(600).withEndAction(() -> {
            title.setText(TextUtils.isEmpty(item.title) ? "" : item.title);
            StringBuilder sb = new StringBuilder();
            if (!TextUtils.isEmpty(item.artist)) sb.append(item.artist);
            if (!TextUtils.isEmpty(item.year)) sb.append(sb.length() > 0 ? " · " : "").append(item.year);
            if (!TextUtils.isEmpty(item.source) && !item.artist.startsWith(item.source)) sb.append(sb.length() > 0 ? "\n" : "").append(item.source);
            meta.setText(sb);
            caption.animate().alpha(1f).setStartDelay(1200).setDuration(1200).start();
        }).start();
    }
}
