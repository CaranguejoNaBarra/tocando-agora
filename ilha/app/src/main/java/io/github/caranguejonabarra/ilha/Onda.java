package io.github.caranguejonabarra.ilha;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.SeekBar;

/** A barra da música: a parte tocada é água correndo para a direita, com outra onda mais apagada e mais lenta atrás. */
public class Onda extends SeekBar {
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();
    private int cor = Color.WHITE;
    private boolean corre;
    private float forca, fase; // forca: 0 parada e lisa, 1 correndo
    private long antes;

    public Onda(Context c, AttributeSet a) { super(c, a); setMax(1000); }
    void mostra(int cor, boolean corre) {
        if (this.cor == cor && this.corre == corre) return;
        this.cor = cor;
        this.corre = corre;
        antes = 0;
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        // arrastar aqui é mexer na música, não trocar de página
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas c) {
        float dp = getResources().getDisplayMetrics().density;
        long agora = SystemClock.uptimeMillis();
        float s = antes == 0 ? 0 : Math.min(.05f, (agora - antes) / 1000f);
        antes = agora;
        forca = corre ? Math.min(1, forca + s * 2.5f) : Math.max(0, forca - s * 2.5f);
        fase += s;
        float x0 = getPaddingLeft(), x1 = getWidth() - getPaddingRight(), base = getHeight() / 2f + 7 * dp, topo = base - 7 * dp, x = x0 + (x1 - x0) * getProgress() / getMax();
        t.setColor(0xff3a3a40);
        r.set(x0, topo, x1, base);
        c.drawRoundRect(r, 3.5f * dp, 3.5f * dp, t);
        c.save();
        p.rewind();
        p.addRoundRect(x0, 0, x + 3 * dp, base, new float[]{3.5f * dp, 3.5f * dp, 0, 0, 0, 0, 3.5f * dp, 3.5f * dp}, Path.Direction.CW);
        c.clipPath(p);
        agua(c, x0, x, topo, base, 13 * dp, 74 * dp, 26 * dp, 1.7f, 0x66, dp); // atrás: maior, mais lenta, mais apagada
        agua(c, x0, x, topo, base, 8 * dp, 52 * dp, 58 * dp, 0, 0xff, dp);
        c.restore();
        t.setColor(cor);
        c.drawCircle(x, (topo + base) / 2, isPressed() ? 9 * dp : 7 * dp, t);
        if ((corre || forca > 0) && isShown()) postInvalidateOnAnimation();
    }
    /** alto: altura da crista; largo: distância entre cristas; anda: velocidade em pixels por segundo. */
    private void agua(Canvas c, float x0, float x, float topo, float base, float alto, float largo, float anda, float atraso, int alfa, float dp) {
        p.rewind();
        p.moveTo(x0, base);
        for (float i = x0; ; i = Math.min(x, i + 3 * dp)) {
            // nasce e morre baixinha, para não formar degrau nas pontas
            float ponta = Math.min(1, Math.min(i - x0, x - i) / (22 * dp));
            double o = .5 + .5 * Math.sin((i - fase * anda) / largo * 2 * Math.PI + atraso);
            p.lineTo(i, topo - (float) (alto * o * Math.max(0, ponta) * forca));
            if (i >= x) break;
        }
        p.lineTo(x, base);
        p.close();
        t.setColor(cor);
        t.setAlpha(alfa);
        c.drawPath(p, t);
        t.setAlpha(255);
    }
}
