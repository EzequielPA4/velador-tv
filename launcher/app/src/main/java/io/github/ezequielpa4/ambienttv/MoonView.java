package io.github.ezequielpa4.ambienttv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Disco lunar con la parte iluminada. En el hemisferio sur la creciente se ilumina por la IZQUIERDA; en el norte, por la derecha.
 */
public class MoonView extends View {

    private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path half = new Path(), ell = new Path(), out = new Path();
    private final RectF r = new RectF();
    private double k = 0;          // fracción iluminada 0..1
    private boolean waxing = true;
    private boolean southern = true;

    public MoonView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dark.setColor(0xFF3A4560);
        lit.setColor(0xFFF2C14E);
    }

    void set(double illumination, boolean waxing, boolean southern) {
        this.southern = southern;
        k = illumination;
        this.waxing = waxing;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float rad = Math.min(getWidth(), getHeight()) / 2f - 1;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        c.drawCircle(cx, cy, rad, dark);
        r.set(cx - rad, cy - rad, cx + rad, cy + rad);
        boolean litLeft = waxing == southern;   // en el sur la creciente se ilumina por la izquierda
        half.reset();
        half.arcTo(r, litLeft ? 90 : -90, 180, true);
        half.close();
        float ex = (float) (rad * Math.abs(1 - 2 * k));
        ell.reset();
        ell.addOval(cx - ex, cy - rad, cx + ex, cy + rad, Path.Direction.CW);
        out.reset();
        out.op(half, ell, k < 0.5 ? Path.Op.DIFFERENCE : Path.Op.UNION);
        c.drawPath(out, lit);
    }
}
