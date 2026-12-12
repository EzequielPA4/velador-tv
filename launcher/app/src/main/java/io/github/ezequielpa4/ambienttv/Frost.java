package io.github.ezequielpa4.ambienttv;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.DisplayMetrics;
import android.view.View;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Vidrio esmerilado para Android 9 (sin desenfoque en tiempo real): el fondo es fijo, así que se calcula
 * UNA copia chica y desenfocada cada vez que cambia, y cada panel dibuja el trozo que tiene detrás.
 */
final class Frost {

    /** Fondo desenfocado (≈240×135) o null mientras no haya galería: entonces se usa vidrio oscuro liso. */
    private static Bitmap blur;
    private static final Set<View> VIEWS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Paint BMP = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private static final Paint TINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint SHEEN = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIM = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path CLIP = new Path();
    private static final RectF DST = new RectF();
    private static final int[] LOC = new int[2];

    static {
        RIM.setStyle(Paint.Style.STROKE);
    }

    private Frost() {
    }

    static void register(View v) {
        VIEWS.add(v);
    }

    /** Nuevo fondo: genera la copia desenfocada y repinta todos los paneles. */
    static void setBackdrop(Bitmap sharp) {
        blur = sharp == null ? null : makeBlur(sharp);
        for (View v : VIEWS) if (v != null) v.postInvalidate();
    }

    /**
     * Dibuja un panel de vidrio en {@code r} (coordenadas de {@code v}).
     * @param tint opacidad del velo blanco (0–255): más alto = vidrio más lechoso; -1 = vidrio oscuro de menú.
     */
    static void draw(Canvas c, View v, RectF r, float radius, int tint) {
        float d = v.getResources().getDisplayMetrics().density;
        CLIP.reset();
        CLIP.addRoundRect(r, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(CLIP);
        if (blur != null) {
            DisplayMetrics dm = v.getResources().getDisplayMetrics();
            v.getLocationOnScreen(LOC);
            DST.set(-LOC[0], -LOC[1], dm.widthPixels - LOC[0], dm.heightPixels - LOC[1]);
            c.drawBitmap(blur, null, DST, BMP);
            TINT.setColor(tint << 24 | 0xFFFFFF);
            c.drawRect(r, TINT);
            // Velo oscuro muy leve: mantiene legible el texto blanco sobre cielos claros.
            TINT.setColor(0x26000000);
            c.drawRect(r, TINT);
        } else if (tint < 0) {
            // Menús: vidrio oscuro casi opaco, para que se lean bien.
            TINT.setColor(0xEB1C1C22);
            c.drawRect(r, TINT);
        } else {
            // Sobre el fondo oscuro: vidrio translúcido (deja ver el degradé y el color de la app detrás).
            TINT.setColor(0x14FFFFFF);
            c.drawRect(r, TINT);
        }
        SHEEN.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.5f,
                0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(r, SHEEN);
        c.restore();
        RIM.setStrokeWidth(d);
        RIM.setColor(0x47FFFFFF);
        float h = d / 2f;
        c.drawRoundRect(r.left + h, r.top + h, r.right - h, r.bottom - h, radius, radius, RIM);
    }

    /** Achica a 240 px de ancho y aplica tres pasadas de desenfoque de caja (≈ gaussiano). */
    private static Bitmap makeBlur(Bitmap src) {
        int w = 240, h = Math.max(1, Math.round(240f * src.getHeight() / src.getWidth()));
        Bitmap small = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        int[] tmp = new int[w * h];
        for (int pass = 0; pass < 3; pass++) {
            boxBlur(px, tmp, w, h, 6, true);
            boxBlur(tmp, px, w, h, 6, false);
        }
        small.setPixels(px, 0, w, 0, 0, w, h);
        return small;
    }

    private static void boxBlur(int[] in, int[] out, int w, int h, int r, boolean horizontal) {
        int lines = horizontal ? h : w, len = horizontal ? w : h;
        for (int line = 0; line < lines; line++) {
            int sr = 0, sg = 0, sb = 0;
            int div = 2 * r + 1;
            for (int i = -r; i <= r; i++) {
                int p = in[idx(line, clamp(i, len), w, horizontal)];
                sr += (p >> 16) & 0xFF;
                sg += (p >> 8) & 0xFF;
                sb += p & 0xFF;
            }
            for (int i = 0; i < len; i++) {
                out[idx(line, i, w, horizontal)] = 0xFF000000 | (sr / div) << 16 | (sg / div) << 8 | (sb / div);
                int pOut = in[idx(line, clamp(i - r, len), w, horizontal)];
                int pIn = in[idx(line, clamp(i + r + 1, len), w, horizontal)];
                sr += ((pIn >> 16) & 0xFF) - ((pOut >> 16) & 0xFF);
                sg += ((pIn >> 8) & 0xFF) - ((pOut >> 8) & 0xFF);
                sb += (pIn & 0xFF) - (pOut & 0xFF);
            }
        }
    }

    private static int clamp(int i, int len) {
        return i < 0 ? 0 : (i >= len ? len - 1 : i);
    }

    private static int idx(int line, int i, int w, boolean horizontal) {
        return horizontal ? line * w + i : i * w + line;
    }
}
