package io.github.ezequielpa4.ambienttv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Arco del Sol o de la Luna (estilo MSN): la curva sobre el horizonte en degradé, la parte de debajo tenue,
 * los puntos de salida y puesta, y un marcador en la posición actual.
 * progress: 0 = salida, 1 = puesta; fuera de 0..1 el astro está bajo el horizonte.
 */
public class ArcView extends View {

    private final Paint faint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float d;
    private double progress = -1;
    private int c1 = 0xFFE0524A, c2 = 0xFF7B3FC4;

    public ArcView(Context context, AttributeSet attrs) {
        super(context, attrs);
        d = getResources().getDisplayMetrics().density;
        for (Paint p : new Paint[]{faint, arc}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        faint.setColor(0x30FFFFFF);
        line.setColor(0x33FFFFFF);
        line.setStrokeWidth(d);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f * d);
        ring.setColor(0xFFFFFFFF);
    }

    void set(double progress, int startColor, int endColor) {
        this.progress = progress;
        c1 = startColor;
        c2 = endColor;
        invalidate();
    }

    private float x(double u, float x1, float x2) {
        return (float) (x1 + u * (x2 - x1));
    }

    private float y(double u, float base, float amp) {
        return (float) (base - amp * Math.sin(Math.PI * u));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float x1 = w * 0.14f, x2 = w * 0.86f, base = h * 0.68f, amp = h * 0.56f;
        c.drawLine(0, base, w, base, line);

        path.reset();
        for (int i = 0; i <= 60; i++) {
            double u = -0.17 + 1.34 * i / 60.0;
            if (i == 0) path.moveTo(x(u, x1, x2), y(u, base, amp));
            else path.lineTo(x(u, x1, x2), y(u, base, amp));
        }
        c.drawPath(path, faint);

        path.reset();
        for (int i = 0; i <= 40; i++) {
            double u = i / 40.0;
            if (i == 0) path.moveTo(x(u, x1, x2), y(u, base, amp));
            else path.lineTo(x(u, x1, x2), y(u, base, amp));
        }
        arc.setShader(new LinearGradient(x1, 0, x2, 0, c1, c2, Shader.TileMode.CLAMP));
        c.drawPath(path, arc);

        dot.setColor(0xFF2A3346);
        for (double u : new double[]{0, 1}) {
            c.drawCircle(x(u, x1, x2), base, 4f * d, dot);
            c.drawCircle(x(u, x1, x2), base, 4f * d, ring);
        }

        double u = Math.max(-0.11, Math.min(1.11, progress));
        float mx = x(u, x1, x2), my = y(u, base, amp);
        boolean up = progress >= 0 && progress <= 1;
        dot.setColor(up ? 0x55FFFFFF : 0x22FFFFFF);
        c.drawCircle(mx, my, 9f * d, dot);
        dot.setColor(up ? 0xFFFFFFFF : 0xFFB8C0D0);
        c.drawCircle(mx, my, 5.5f * d, dot);
    }
}
