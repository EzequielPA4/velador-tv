package io.github.ezequielpa4.ambienttv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** LinearLayout con fondo de vidrio esmerilado (ver {@link Frost}). */
public class FrostLayout extends LinearLayout {

    private final RectF rect = new RectF();
    private final float radius;

    public FrostLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        radius = 22f * getResources().getDisplayMetrics().density;
        Frost.register(this);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        rect.set(0, 0, getWidth(), getHeight());
        Frost.draw(canvas, this, rect, radius, "solid".equals(getTag()) ? -1 : 0x2E);
        super.onDraw(canvas);
    }
}
