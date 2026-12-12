package io.github.ezequielpa4.ambienttv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.LayoutAnimationController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * tvOS style home: black, a pinned dock row, an app grid, and one glass highlight that springs between tiles.
 */
public class MainActivity extends Activity implements AppAdapter.TileListener {

    /** Tiles per row and dock slots (res/values/config.xml, columns). Set in onCreate. */
    static int COLUMNS = 4;
    private static final long MINUTE_MS = 60_000L;
    private String liveTvPkg;

    private AppAdapter adapter;
    private RecyclerView grid;
    private FrameLayout root;
    private GlassView glass;
    private View ambient;
    private TextView heroName;
    private GradientDrawable ambientGlow;
    private int ambientColor;
    private boolean heroShown;
    private TextView greeting;
    private TextView btnWifi;
    private View weatherCard;
    private TextView btnStreaming;
    private TextView artCredit;
    private TextView moveHint;
    private ImageView backdrop;
    private final java.util.concurrent.ExecutorService bgLoader = java.util.concurrent.Executors.newSingleThreadExecutor();

    /** Apps que se pueden pausar/activar desde el botón Streaming. */
    private long backdropHour = -1;
    private SpringAnimation springX, springY;
    private float glassTargetX, glassTargetY;
    private boolean glassShown;
    // Static so they survive the activity being destroyed while another app is open (low-memory TVs,
    // or Developer options → "Don't keep activities"); they only reset when the process dies.
    private static int lastFocused = 0;
    /** App of the last focused tile, so focus follows it when the app list changes. */
    private static String lastFocusedKey;
    private float density;

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** Refreshes the network pill when the connection changes: at boot Wi-Fi often connects after Home is shown. */
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }

        @Override
        public void onLost(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }
    };
    private final Runnable minuteTick = new Runnable() {
        @Override
        public void run() {
            updateGreeting();
            updateWifiLabel();
            updateWeather();
            handler.postDelayed(this, MINUTE_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Weather.configure(this);
        setContentView(R.layout.activity_main);
        density = getResources().getDisplayMetrics().density;
        COLUMNS = Math.max(1, getResources().getInteger(R.integer.columns));
        liveTvPkg = getString(R.string.live_tv_package).trim();

        root = findViewById(R.id.root);
        glass = findViewById(R.id.glass);
        ambient = findViewById(R.id.ambient);
        heroName = findViewById(R.id.heroName);
        ambientGlow = new GradientDrawable();
        ambientGlow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        ambientGlow.setGradientCenter(0.32f, 0.42f);
        ambient.setBackground(ambientGlow);
        ambient.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                ambientGlow.setGradientRadius((r - l) * 0.62f));
        greeting = findViewById(R.id.greeting);
        btnWifi = findViewById(R.id.btnWifi);
        weatherCard = findViewById(R.id.weatherCard);
        btnStreaming = findViewById(R.id.btnStreaming);
        artCredit = findViewById(R.id.artCredit);
        moveHint = findViewById(R.id.moveHint);
        backdrop = findViewById(R.id.backdrop);

        grid = findViewById(R.id.grid);
        Frost.register(grid);   // la banda de vidrio del dock se dibuja en la grilla
        grid.setLayoutManager(new GridLayoutManager(this, COLUMNS));
        grid.setHasFixedSize(true);
        grid.setItemAnimator(null);
        grid.addItemDecoration(new DockDecoration(COLUMNS, density));
        grid.setLayoutAnimation(new LayoutAnimationController(
                AnimationUtils.loadAnimation(this, R.anim.tile_enter), 0.06f));
        adapter = new AppAdapter(this, this, COLUMNS);
        grid.setAdapter(adapter);

        // tvOS layout: push the dock row to the bottom of the screen; the grid hides below until you press Down.
        grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int h = b - t;
            int dockRow = (int) ((126 + 6 + 12) * density);   // item height plus DockDecoration offsets
            int want = Math.max(0, h - dockRow - (int) (30 * density));
            if (grid.getPaddingTop() != want) {
                grid.setPadding(grid.getPaddingLeft(), want, grid.getPaddingRight(), grid.getPaddingBottom());
            }
        });

        // Keep the glass glued to its tile while the grid scrolls.
        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (!glassShown) return;
                glassTargetY -= dy;
                if (springY.isRunning()) springY.animateToFinalPosition(glassTargetY);
                else glass.setTranslationY(glassTargetY);
            }
        });

        // Liquid feel: soft springs on the highlight's position.
        springX = new SpringAnimation(glass, DynamicAnimation.TRANSLATION_X);
        springY = new SpringAnimation(glass, DynamicAnimation.TRANSLATION_Y);
        for (SpringAnimation s : new SpringAnimation[]{springX, springY}) {
            s.setSpring(new SpringForce().setStiffness(260f).setDampingRatio(0.58f));
        }

        View btnInputs = findViewById(R.id.btnInputs);
        View btnSettings = findViewById(R.id.btnSettings);
        btnInputs.setOnClickListener(v -> showInputs());
        btnWifi.setOnClickListener(v -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        btnSettings.setOnClickListener(v -> open(new Intent(Settings.ACTION_SETTINGS)));
        View btnGallery = findViewById(R.id.btnGallery);
        btnGallery.setOnClickListener(v -> startScreensaver());
        btnStreaming.setOnClickListener(v -> showStreaming());
        View btnArrange = findViewById(R.id.btnArrange);
        btnArrange.setOnClickListener(v -> startArrange());
        btnArrange.setOnKeyListener((v, keyCode, event) -> event.getAction() == KeyEvent.ACTION_DOWN
                && keyCode == KeyEvent.KEYCODE_DPAD_UP);

        // Keep focus on the top bar at its ends and at the top: Android's focus finder would otherwise
        // jump to a tile far below when there is nothing in that direction.
        View.OnKeyListener pillKeys = (v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) return true;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && v.getId() == R.id.btnGallery) return true;
            return keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && v.getId() == R.id.btnSettings;
        };
        btnInputs.setOnKeyListener(pillKeys);
        btnWifi.setOnKeyListener(pillKeys);
        btnSettings.setOnKeyListener(pillKeys);
        btnGallery.setOnKeyListener(pillKeys);
        btnStreaming.setOnKeyListener(pillKeys);

        // Hide the glass when focus leaves the tiles.
        getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((oldF, newF) -> {
            boolean onTile = newF != null && newF.getId() == R.id.card;
            if (!onTile) {
                hideGlass();
                endArrange();
            }
        });

        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm != null) cm.registerDefaultNetworkCallback(networkCallback);
    }

    @Override
    protected void onResume() {
        super.onResume();
        glassShown = false;
        glass.setAlpha(0f);
        heroShown = false;
        heroName.setAlpha(0f);
        ambient.setAlpha(0f);
        // Read these before reload(): rebinding can move focus to the first tile and overwrite them.
        final String returnKey = lastFocusedKey;
        final int returnSlot = lastFocused;
        adapter.reload();
        grid.scheduleLayoutAnimation();
        updateGreeting();
        updateWifiLabel();
        updateWeather();
        handler.postDelayed(minuteTick, MINUTE_MS);

        // Return to the app we left from, or the same slot if that app is gone. Always refocus: after
        // reload() the view that holds focus may no longer show the app it had.
        grid.post(() -> {
            int pos = adapter.positionOf(returnKey);
            focusTile(pos >= 0 ? pos : returnSlot);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (moveMode) setMoveMode(false, 0);
        endArrange();
        handler.removeCallbacks(minuteTick);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Con otra app abierta y poca RAM: soltar la obra de fondo (4 MB); se vuelve a cargar al volver.
        if (level >= TRIM_MEMORY_BACKGROUND) {
            backdrop.setImageDrawable(null);
            backdrop.setAlpha(0f);
            Frost.setBackdrop(null);
            backdropHour = -1;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm != null) cm.unregisterNetworkCallback(networkCallback);
    }

    @Override
    public void onBackPressed() {
        // Home screen: Back goes nowhere.
    }

    // ---- glass highlight -------------------------------------------------------------------------

    @Override
    public void onTileFocused(int position, View card) {
        lastFocused = position;
        lastFocusedKey = adapter.keyAt(position);
        // Tile rect in root coordinates, using layout positions (ignores the scale animation).
        Rect r = new Rect(0, 0, card.getWidth(), card.getHeight());
        root.offsetDescendantRectToMyCoords(card, r);
        float pad = 6f * density;        // matches GlassView's glow inset
        float w = card.getWidth() * AppAdapter.FOCUS_SCALE + 2 * pad;
        float h = card.getHeight() * AppAdapter.FOCUS_SCALE + 2 * pad;
        float x = r.exactCenterX() - w / 2f;
        float y = r.exactCenterY() - h / 2f;

        ViewGroup.LayoutParams lp = glass.getLayoutParams();
        if (lp.width != (int) w || lp.height != (int) h) {
            lp.width = (int) w;
            lp.height = (int) h;
            glass.setLayoutParams(lp);
            glass.setRadius(13f * density * AppAdapter.FOCUS_SCALE + pad);
        }
        glassTargetX = x;
        glassTargetY = y;
        if (!glassShown) {
            springX.cancel();
            springY.cancel();
            glass.setTranslationX(x);
            glass.setTranslationY(y);
            glass.animate().alpha(1f).setDuration(180).start();
            glassShown = true;
        } else {
            springX.animateToFinalPosition(x);
            springY.animateToFinalPosition(y);
        }
        View item = (View) card.getParent();
        if (position < COLUMNS) {
            // Dock: park it at the bottom of the screen and show the top shelf for this app.
            int decoratedTop = item.getTop() - (int) (6 * density);
            int dy = decoratedTop - grid.getPaddingTop();
            if (Math.abs(dy) > 1) grid.smoothScrollBy(0, dy);
            showHero(position, r.top - dy);
            weatherCard.animate().alpha(1f).setDuration(250).start();
        } else {
            hideHero();
            // En la grilla de todas las apps la tarjeta de clima taparía mosaicos.
            weatherCard.animate().alpha(0f).setDuration(200).start();
            // Scroll just enough so the whole glass (not only the tile) is visible.
            Rect want = new Rect(0, -(int) pad * 2, item.getWidth(), item.getHeight() + (int) pad);
            grid.requestChildRectangleOnScreen(item, want, false);
        }
    }

    // ---- top shelf -------------------------------------------------------------------------------

    private void showHero(int position, float dockTopInRoot) {
        String label = adapter.labelAt(position);
        int color = adapter.ambientColorAt(position);
        float y = dockTopInRoot - 14 * density - 26 * density - heroName.getHeight();
        boolean changed = !label.contentEquals(heroName.getText());

        if (!heroShown) {
            heroName.setText(label);
            heroName.setY(y);
            heroName.setTranslationX(0f);
            heroName.animate().alpha(1f).setDuration(260).start();
            setAmbient(color);
            ambient.animate().alpha(1f).setDuration(600).start();
            heroShown = true;
        } else if (changed) {
            heroName.animate().alpha(0f).translationX(-12 * density).setDuration(120).withEndAction(() -> {
                heroName.setText(label);
                heroName.setY(y);
                heroName.setTranslationX(12 * density);
                heroName.animate().alpha(1f).translationX(0f).setDuration(200).start();
            }).start();
            if (color != ambientColor) {
                ambient.animate().alpha(0.35f).setDuration(200).withEndAction(() -> {
                    setAmbient(color);
                    ambient.animate().alpha(1f).setDuration(500).start();
                }).start();
            }
        } else {
            heroName.setY(y);
        }
    }

    private void setAmbient(int color) {
        ambientColor = color;
        int c = color & 0x00FFFFFF;
        // Fondo del color de la app enfocada (cada app tiene el suyo, ver AppAdapter.assignDistinctColors).
        ambientGlow.setColors(new int[]{0x5C000000 | c, 0x24000000 | c, 0x00000000 | c});
    }

    // ---- fondo y clima ---------------------------------------------------------------------------

    private void updateWeather() {
        Weather.get(this, text -> renderWeather());
        renderWeather();
    }

    /** Widget del clima: ahora · detalles (2×4) · Sol (arco) · Luna (fase, salida y puesta). */
    private void renderWeather() {
        Weather.Data d = Weather.data(this);
        if (d == null) {
            weatherCard.setVisibility(View.GONE);
            return;
        }
        long now = System.currentTimeMillis();
        java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("H:mm", java.util.Locale.getDefault());
        ((TextView) findViewById(R.id.wIcon)).setText(d.icon);
        ((TextView) findViewById(R.id.wTemp)).setText(d.temp + "°");
        ((TextView) findViewById(R.id.wCond)).setText(d.condition);
        ((TextView) findViewById(R.id.wRange)).setText(Weather.city() + " · " + d.max + "° / " + d.min + "°");

        // Detalles
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        String[] from = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};
        int toIdx = (int) Math.round(((d.windDir + 180) % 360) / 45.0) % 8;
        int fromIdx = (int) Math.round(d.windDir / 45.0) % 8;
        String uvTxt = d.uv <= 2 ? "Bajo" : d.uv <= 5 ? "Moderado" : d.uv <= 7 ? "Alto" : d.uv <= 10 ? "Muy alto" : "Extremo";
        String[][] cells = {
                {"Viento " + from[fromIdx], d.wind + " km/h " + arrows[toIdx]},
                {"Humedad", d.humidity + " %"},
                {"Sensación", d.feels + "°"},
                {"Visibilidad", d.visibilityKm >= 10 ? "+10 km" : String.format(java.util.Locale.getDefault(), "%.0f km", d.visibilityKm)},
                {"Índice UV", d.uv + " · " + uvTxt},
                {"Presión", d.pressure + " hPa"},
                {"Rocío", d.dew + "°"},
                {"Lluvia hoy", d.rainToday + " %"},
        };
        LinearLayout grid = findViewById(R.id.wGrid);
        grid.removeAllViews();
        for (int row = 0; row < 2; row++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                String[] cell = cells[row * 4 + col];
                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(0, 0, (int) (8 * density), 0);
                TextView label = small(cell[0], 11, 0x8CFFFFFF);
                label.setGravity(Gravity.START);
                label.setSingleLine(true);
                TextView value = small(cell[1], 14, 0xFFFFFFFF);
                value.setGravity(Gravity.START);
                value.setSingleLine(true);
                box.addView(label);
                box.addView(value);
                r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, col == 0 ? 1.1f : 1f));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (row == 1) lp.topMargin = (int) (8 * density);
            grid.addView(r, lp);
        }

        // Sol
        if (d.sunrise > 0 && d.sunset > d.sunrise) {
            long hrs = d.daylightSec / 3600, min = (d.daylightSec % 3600) / 60;
            ((TextView) findViewById(R.id.wSunTitle)).setText("Sol · " + hrs + " h " + min + " min");
            ((TextView) findViewById(R.id.wSunrise)).setText("↑ " + hm.format(new java.util.Date(d.sunrise)));
            ((TextView) findViewById(R.id.wSunset)).setText(hm.format(new java.util.Date(d.sunset)) + " ↓");
            ((ArcView) findViewById(R.id.wSunArc)).set((now - d.sunrise) / (double) (d.sunset - d.sunrise),
                    0xFFE0524A, 0xFF7B3FC4);
        }

        // Luna (calculada en el dispositivo, ver Astro)
        Astro.Moon m = Astro.moon(now);
        ((MoonView) findViewById(R.id.wMoon)).set(m.illumination, m.waxing, Astro.southern());
        ((TextView) findViewById(R.id.wMoonPct)).setText(Math.round(m.illumination * 100) + " % · " + m.phaseName);
        String full = new java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(new java.util.Date(m.nextFull)).replace(".", "");
        ((TextView) findViewById(R.id.wMoonFull)).setText("Iluminada · llena el " + full);
        String rise = m.rise > 0 ? hm.format(new java.util.Date(m.rise)) : "—";
        String set = m.set > 0 ? hm.format(new java.util.Date(m.set)) : "—";
        ((TextView) findViewById(R.id.wMoonTimes)).setText("↑ " + rise + "   ↓ " + set);

        if (weatherCard.getVisibility() != View.VISIBLE) {
            weatherCard.setAlpha(0f);
            weatherCard.setVisibility(View.VISIBLE);
            weatherCard.animate().alpha(1f).setDuration(400).start();
        }
    }

    /** Color de temperatura: ≤8° azul, 15° turquesa, 20° verde, 25° amarillo, 30° naranja, ≥35° rojo. */
    private static int tempColor(int t) {
        int[] stops = {8, 15, 20, 25, 30, 35};
        int[] cols = {0xFF4FA3F7, 0xFF3DD6C6, 0xFF6BD46B, 0xFFE8D44D, 0xFFF59A3C, 0xFFEE5A4F};
        if (t <= stops[0]) return cols[0];
        for (int i = 1; i < stops.length; i++) {
            if (t <= stops[i]) {
                float f = (t - stops[i - 1]) / (float) (stops[i] - stops[i - 1]);
                return (Integer) new android.animation.ArgbEvaluator().evaluate(f, cols[i - 1], cols[i]);
            }
        }
        return cols[cols.length - 1];
    }

    private TextView small(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(getResources().getFont(R.font.inter));
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        return t;
    }

    /** Fondo: una obra de la galería, nítida; cambia cada hora con un fundido. Se decodifica fuera del hilo principal. */
    private void updateBackdrop() {
        long hour = System.currentTimeMillis() / 3_600_000L;
        if (hour == backdropHour) return;
        backdropHour = hour;
        final int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        bgLoader.execute(() -> {
            Gallery.Item item = null;
            android.graphics.Bitmap bmp = null;
            try {
                item = Gallery.backdropItemForNow(this);
                if (item != null) bmp = Gallery.decodeBackdrop(item.file, w, h);
            } catch (Throwable ignored) {
            }
            if (bmp == null) return;
            Frost.setBackdrop(bmp);
            final android.graphics.Bitmap b = bmp;
            final String credit = credit(item);
            handler.post(() -> showBackdrop(b, credit));
        });
    }

    private void showBackdrop(android.graphics.Bitmap bmp, String credit) {
        artCredit.setText(credit);
        if (backdrop.getAlpha() == 0f) {
            backdrop.setImageBitmap(bmp);
            backdrop.animate().alpha(1f).setDuration(900).start();
        } else {
            backdrop.animate().alpha(0f).setDuration(500).withEndAction(() -> {
                backdrop.setImageBitmap(bmp);
                backdrop.animate().alpha(1f).setDuration(900).start();
            }).start();
        }
    }

    private String credit(Gallery.Item it) {
        StringBuilder sb = new StringBuilder();
        if (it.artist != null && !it.artist.isEmpty()) sb.append(it.artist);
        if (it.title != null && !it.title.isEmpty()) sb.append(sb.length() > 0 ? " · " : "").append(it.title);
        if (it.year != null && !it.year.isEmpty()) sb.append(", ").append(it.year);
        return sb.length() == 0 ? "" : getString(R.string.art_credit, sb.toString());
    }

    // ---- salvapantallas y streaming ---------------------------------------------------------------

    /** Arranca ya el salvapantallas elegido (Galería) mediante el lanzador del sistema. */
    private void startScreensaver() {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .setClassName("com.android.systemui", "com.android.systemui.Somnambulator")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Menú Streaming: Netflix y Prime Video con su estado. Una app normal no puede activar/desactivar
     * otras (lo impide Android), así que cada fila abre directo su pantalla de Ajustes → Activar/Desactivar.
     */
    private void showStreaming() {
        View panel = getLayoutInflater().inflate(R.layout.popup_menu, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        ((TextView) panel.findViewById(R.id.menuTitle)).setText(R.string.streaming);
        ((TextView) panel.findViewById(R.id.menuHint)).setText(R.string.streaming_hint);
        final PopupWindow popup = new PopupWindow(panel, (int) (300 * density), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(0);
        android.content.pm.PackageManager pm = getPackageManager();
        for (String pkg : getResources().getStringArray(R.array.streaming_apps)) {
            ApplicationInfo ai;
            try {
                ai = pm.getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
            } catch (Exception e) {
                continue;   // no instalada
            }
            boolean on = ai.enabled;
            View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
            ImageView icon = row.findViewById(R.id.icon);
            icon.setImageTintList(null);
            icon.setImageDrawable(pm.getApplicationIcon(ai));
            icon.setAlpha(on ? 1f : 0.45f);
            ((TextView) row.findViewById(R.id.title)).setText(pm.getApplicationLabel(ai));
            ((TextView) row.findViewById(R.id.status)).setText(on ? R.string.app_on : R.string.app_off);
            row.findViewById(R.id.dot).setVisibility(on ? View.VISIBLE : View.GONE);
            row.setOnClickListener(v -> {
                popup.dismiss();
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", pkg, null)));
            });
            rows.addView(row);
        }
        if (rows.getChildCount() == 0) {
            Toast.makeText(this, R.string.streaming_none, Toast.LENGTH_SHORT).show();
            return;
        }
        panel.setAlpha(0f);
        panel.setPivotY(0f);
        panel.setScaleY(0.92f);
        // Alineado al borde derecho de la barra de botones: así no se sale de la pantalla.
        popup.showAsDropDown(findViewById(R.id.topButtons), 0, (int) (10 * density), Gravity.END);
        panel.animate().alpha(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        rows.getChildAt(0).requestFocus();
    }

    private void hideHero() {
        if (!heroShown) return;
        heroShown = false;
        heroName.animate().alpha(0f).setDuration(160).start();
        ambient.animate().alpha(0f).setDuration(300).start();
    }

    private void hideGlass() {
        if (!glassShown) return;
        glassShown = false;
        glass.animate().alpha(0f).setDuration(160).start();
    }

    // ---- navigation ------------------------------------------------------------------------------

    // ---- modo mover (reordenar apps con el control) -----------------------------------------------

    private boolean moveMode;

    @Override
    public void onTileLongPress(int position) {
        setMoveMode(true, position);
    }

    /** "Ordenar apps": elegir con las flechas la app a mover y apretar OK. */
    private boolean arrangeMode;
    /** El OK mantenido ya activó el modo mover: tragarse su "soltar" para que no abra la app. */
    private boolean longConsumed;

    private static boolean isConfirm(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private void unpress() {
        View f = getCurrentFocus();
        if (f != null) f.setPressed(false);
    }

    private void startArrange() {
        arrangeMode = true;
        moveHint.setText(R.string.arrange_hint);
        moveHint.setVisibility(View.VISIBLE);
        moveHint.setAlpha(0f);
        moveHint.animate().alpha(1f).setDuration(200).start();
        focusTile(Math.max(0, Math.min(lastFocused, adapter.getItemCount() - 1)));
    }

    private void endArrange() {
        if (!arrangeMode) return;
        arrangeMode = false;
        if (!moveMode) moveHint.animate().alpha(0f).setDuration(200).withEndAction(() -> moveHint.setVisibility(View.GONE)).start();
    }

    @Override
    public boolean onTileKey(int position, KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (isConfirm(keyCode)) {
                if (longConsumed) {
                    longConsumed = false;
                    unpress();
                    return true;
                }
                // Controles que no repiten la tecla: medir cuánto estuvo apretado OK.
                if (!moveMode && !arrangeMode && event.getEventTime() - event.getDownTime() >= 600) {
                    unpress();
                    setMoveMode(true, position);
                    return true;
                }
            }
            return false;
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;

        if (moveMode) {
            int count = adapter.getItemCount(), target = position;
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT: target = position - 1; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: target = position + 1; break;
                case KeyEvent.KEYCODE_DPAD_UP: target = position - COLUMNS; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: target = position + COLUMNS; break;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                case KeyEvent.KEYCODE_BACK:
                case KeyEvent.KEYCODE_MENU:
                    if (event.getRepeatCount() > 0) return true;   // OK todavía mantenido
                    setMoveMode(false, position);
                    return true;
                default:
                    return true;
            }
            target = Math.max(0, Math.min(count - 1, target));
            if (target != position) {
                adapter.move(position, target);
                final int t = target;
                grid.post(() -> {
                    focusTile(t);
                    liftFocused(true);
                    moveHint.setText(getString(R.string.move_hint, adapter.labelAt(t)));
                });
            }
            return true;
        }
        if (arrangeMode) {
            if (isConfirm(keyCode)) {
                arrangeMode = false;
                longConsumed = true;   // que el "soltar" de este OK no abra la app
                setMoveMode(true, position);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                endArrange();
                return true;
            }
        }
        if (isConfirm(keyCode) && event.getRepeatCount() > 0) {
            // OK mantenido (el control repite la tecla): modo mover.
            if (!longConsumed) {
                longConsumed = true;
                unpress();
                setMoveMode(true, position);
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            setMoveMode(true, position);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            return onTileVerticalKey(position, keyCode);
        }
        return false;
    }

    private void setMoveMode(boolean on, int position) {
        moveMode = on;
        liftFocused(on);
        if (on) {
            moveHint.setText(getString(R.string.move_hint, adapter.labelAt(position)));
            moveHint.setVisibility(View.VISIBLE);
            moveHint.setAlpha(0f);
            moveHint.animate().alpha(1f).setDuration(200).start();
        } else {
            moveHint.animate().alpha(0f).setDuration(200).withEndAction(() -> moveHint.setVisibility(View.GONE)).start();
        }
    }

    /** La app que se está moviendo queda "levantada": más grande y algo translúcida. */
    private void liftFocused(boolean lifted) {
        View f = getCurrentFocus();
        if (f == null || f.getId() != R.id.card) return;
        float s = lifted ? AppAdapter.FOCUS_SCALE * 1.08f : AppAdapter.FOCUS_SCALE;
        f.animate().scaleX(s).scaleY(s).alpha(lifted ? 0.85f : 1f).setDuration(160).start();
        glass.animate().alpha(lifted ? 0f : 1f).setDuration(160).start();
    }

    private boolean onTileVerticalKey(int position, int keyCode) {
        int count = adapter.getItemCount();
        int target;
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (position < COLUMNS) return false;          // dock row: let focus move to the top bar
            target = position - COLUMNS;
        } else {
            int lastRowStart = ((count - 1) / COLUMNS) * COLUMNS;
            if (position >= lastRowStart) return true;     // already on the last row: stay put
            target = Math.min(position + COLUMNS, count - 1);
        }
        focusTile(target);
        return true;
    }

    private void focusTile(int position) {
        if (adapter.getItemCount() == 0) return;
        final int pos = Math.max(0, Math.min(position, adapter.getItemCount() - 1));
        RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(pos);
        if (vh != null) {
            View card = vh.itemView.findViewById(R.id.card);
            // Already focused (e.g. back from an app): no focus change fires, so restore the glass by hand.
            if (card.isFocused()) onTileFocused(pos, card);
            else card.requestFocus();
            return;
        }
        // Not laid out yet: scroll there, then focus once the scroll settles.
        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return;
                rv.removeOnScrollListener(this);
                RecyclerView.ViewHolder h = rv.findViewHolderForAdapterPosition(pos);
                View target = h != null ? h.itemView.findViewById(R.id.card) : rv.getChildAt(0);
                if (target != null) target.requestFocus();
            }
        });
        grid.smoothScrollToPosition(pos);
    }

    // ---- top bar ---------------------------------------------------------------------------------

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int res;
        if (hour < 5) res = R.string.good_night;
        else if (hour < 12) res = R.string.good_morning;
        else if (hour < 17) res = R.string.good_afternoon;
        else if (hour < 22) res = R.string.good_evening;
        else res = R.string.good_night;
        greeting.setText(res);
    }

    /** Shows the Wi-Fi network name on the button when we can read it, otherwise the connection type. */
    private void updateWifiLabel() {
        String text = getString(R.string.wifi);
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network net = cm != null ? cm.getActiveNetwork() : null;
            NetworkCapabilities caps = net != null ? cm.getNetworkCapabilities(net) : null;
            if (caps == null) {
                text = getString(R.string.offline);
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                text = getString(R.string.ethernet);
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo info = wm != null ? wm.getConnectionInfo() : null;
                String ssid = info != null ? info.getSSID() : null;
                if (ssid != null) {
                    ssid = ssid.replace("\"", "").trim();
                    if (!ssid.isEmpty() && !ssid.contains("unknown") && !ssid.equals("0x")) text = ssid;
                }
            }
        } catch (Exception ignored) {
        }
        // Solo icono: el nombre de la red queda como descripción accesible.
        btnWifi.setText("");
        btnWifi.setContentDescription(text);
        btnWifi.setAlpha(getString(R.string.offline).equals(text) ? 0.45f : 1f);
    }

    private void open(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
    }

    /** Dropdown menu under the Inputs pill: HDMI ports (with connection state), AV and Live TV. */
    private void showInputs() {
        View anchor = findViewById(R.id.btnInputs);
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);

        // Compact: as wide as the Inputs pill (a touch wider so "HDMI 1" fits), hanging right below it.
        int width = Math.max(anchor.getWidth(), (int) (150 * density));
        final PopupWindow popup = new PopupWindow(panel, width, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));   // needed for Back to dismiss
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(0);
        popup.setElevation(0f);

        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        boolean sawNonHdmi = false;
        String tunerId = null;
        if (tim != null) {
            List<TvInputInfo> inputs = new ArrayList<>(tim.getTvInputList());
            // HDMI ports first in port order, then AV and the rest.
            Collections.sort(inputs, (a, b) -> {
                boolean ha = a.getType() == TvInputInfo.TYPE_HDMI, hb = b.getType() == TvInputInfo.TYPE_HDMI;
                if (ha != hb) return ha ? -1 : 1;
                return String.valueOf(a.loadLabel(this)).compareToIgnoreCase(String.valueOf(b.loadLabel(this)));
            });
            // Some TVs (Sony) report every HDMI port as connected whether or not anything is plugged in,
            // so drop the HDMI status then. A TV with every port really in use loses it too.
            int hdmiPorts = 0, hdmiConnected = 0;
            for (TvInputInfo info : inputs) {
                if (!info.isPassthroughInput() || info.getType() != TvInputInfo.TYPE_HDMI) continue;
                hdmiPorts++;
                if (tim.getInputState(info.getId()) == TvInputManager.INPUT_STATE_CONNECTED) hdmiConnected++;
            }
            boolean hdmiStateBogus = hdmiPorts > 1 && hdmiConnected == hdmiPorts;
            for (TvInputInfo info : inputs) {
                if (info.getType() == TvInputInfo.TYPE_TUNER
                        && (info.getServiceInfo().applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        && (tunerId == null || info.getId().compareTo(tunerId) < 0)) {
                    tunerId = info.getId();
                }
                if (!info.isPassthroughInput()) continue;
                CharSequence l = info.loadLabel(this);
                String label = l == null ? info.getId() : l.toString();
                boolean hdmi = info.getType() == TvInputInfo.TYPE_HDMI;
                if (hdmi && !label.toUpperCase().contains("HDMI")) label = "HDMI " + label;
                final String id = info.getId();
                int state = hdmi && hdmiStateBogus ? -1 : tim.getInputState(id);
                if (!hdmi && rows.getChildCount() > 0 && !sawNonHdmi) addSeparator(rows);
                if (!hdmi) sawNonHdmi = true;
                addInputRow(rows, popup, hdmi ? R.drawable.ic_input : R.drawable.ic_av, label, state,
                        () -> open(new Intent(Intent.ACTION_VIEW).setDataAndType(
                                TvContract.buildChannelUriForPassthroughInput(id), "vnd.android.cursor.item/channel")));
            }
        }
        Intent liveTv = liveTvPkg.isEmpty() ? null : getPackageManager().getLeanbackLaunchIntentForPackage(liveTvPkg);
        if (liveTv != null && tunerId != null) {
            liveTv = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(TvContract.buildChannelUriForPassthroughInput(tunerId), "vnd.android.cursor.item/channel")
                    .setPackage(liveTvPkg);
        }
        if (liveTv != null) {
            if (rows.getChildCount() > 0) addSeparator(rows);
            final Intent liveTvIntent = liveTv;
            addInputRow(rows, popup, R.drawable.ic_livetv, getString(R.string.live_tv), -1, () -> open(liveTvIntent));
        }
        if (rows.getChildCount() == 0) {
            Toast.makeText(this, R.string.no_inputs, Toast.LENGTH_SHORT).show();
            return;
        }

        // Fit the widest row: TVs that report a status on every port (Sony) would otherwise squeeze the names out.
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        popup.setWidth(Math.max(width, panel.getMeasuredWidth()));

        // Drop in: fade and unfold from the top edge.
        panel.setAlpha(0f);
        panel.setPivotY(0f);
        panel.setScaleY(0.92f);
        panel.setTranslationY(-8 * density);
        popup.showAsDropDown(anchor, 0, (int) (10 * density), Gravity.START);
        panel.animate().alpha(1f).scaleY(1f).translationY(0f).setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        rows.getChildAt(0).requestFocus();
    }

    private void addSeparator(LinearLayout rows) {
        View line = new View(this);
        line.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) density);
        int m = (int) (6 * density), h = (int) (12 * density);
        lp.setMargins(h, m, h, m);
        rows.addView(line, lp);
    }

    private void addInputRow(LinearLayout rows, PopupWindow popup, int iconRes, String title, int state, Runnable action) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(iconRes);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        TextView status = row.findViewById(R.id.status);
        View dot = row.findViewById(R.id.dot);
        // This TV reports "standby" for every port whether or not something is plugged in, so only
        // definite states are shown.
        if (state == TvInputManager.INPUT_STATE_CONNECTED) {
            status.setText(R.string.connected);
            dot.setVisibility(View.VISIBLE);
        } else if (state == TvInputManager.INPUT_STATE_DISCONNECTED) {
            status.setText(R.string.not_connected);
            dot.setVisibility(View.GONE);
        } else {
            status.setVisibility(View.GONE);
            dot.setVisibility(View.GONE);
        }
        row.setOnClickListener(v -> {
            popup.dismiss();
            action.run();
        });
        rows.addView(row);
    }
}
