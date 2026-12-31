package io.github.caranguejonabarra.ilha;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.*;
import android.view.animation.DecelerateInterpolator;

/** As páginas da ilha aberta, uma do lado da outra. A altura é a da página atual; a ilha cresce e encolhe junto. */
public class Paginas extends ViewGroup {
    private int atual;
    private float pos, x0, y0, pos0;
    private boolean leva;
    private VelocityTracker v;
    private ValueAnimator anima;
    private final float dp = getResources().getDisplayMetrics().density;
    Runnable mudou = () -> {};

    public Paginas(Context c, AttributeSet a) { super(c, a); setClipChildren(false); }
    int atual() { return atual; }
    float pos() { return pos; }

    void vai(int i, boolean anda) {
        i = Math.max(0, Math.min(getChildCount() - 1, i));
        if (anima != null) anima.cancel();
        if (i != atual) { atual = i; requestLayout(); }
        if (anda && ValueAnimator.areAnimatorsEnabled()) {
            anima = ValueAnimator.ofFloat(pos, i).setDuration(280);
            anima.setInterpolator(new DecelerateInterpolator(2));
            anima.addUpdateListener(a -> poe((float) a.getAnimatedValue()));
            anima.start();
        } else poe(i);
    }
    private void poe(float p) {
        pos = p;
        for (int i = 0; i < getChildCount(); i++) {
            View f = getChildAt(i);
            f.setTranslationX((i - p) * passo());
            f.setAlpha(Math.max(0, 1 - Math.abs(i - p) * 1.3f));
            f.setVisibility(Math.abs(i - p) < 1 ? VISIBLE : INVISIBLE);
        }
        mudou.run();
    }
    private float passo() { return getWidth() + 36 * dp; }

    @Override protected void onMeasure(int a, int b) {
        int w = MeasureSpec.getSize(a);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        setMeasuredDimension(w, getChildCount() == 0 ? 0 : getChildAt(atual).getMeasuredHeight());
    }
    @Override protected void onLayout(boolean m, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) { View f = getChildAt(i); f.layout(0, 0, f.getMeasuredWidth(), f.getMeasuredHeight()); }
        poe(pos);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getRawX(); y0 = e.getRawY(); pos0 = pos; leva = false; if (v != null) v.recycle(); v = VelocityTracker.obtain(); }
        if (v != null) v.addMovement(e);
        float dx = Math.abs(e.getRawX() - x0), dy = Math.abs(e.getRawY() - y0);
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE && dx > 10 * dp && dx > dy) return leva = true;
        // com o celular engasgado o dedo pode subir sem nenhum movimento no meio; o arrasto vale mesmo assim
        if (e.getActionMasked() == MotionEvent.ACTION_UP && dx > getWidth() * .3f && dx > dy) { solta(e); return true; }
        return false;
    }
    private void solta(MotionEvent e) {
        float dx = e.getRawX() - x0, rapidez = 0;
        leva = false;
        if (v != null) { v.computeCurrentVelocity(1000); rapidez = v.getXVelocity(); }
        int i = Math.round(pos0);
        if (e.getActionMasked() == MotionEvent.ACTION_UP && (Math.abs(dx) > getWidth() * .3f || (Math.abs(rapidez) > 350 * dp && rapidez * dx > 0))) i += dx < 0 ? 1 : -1;
        vai(i, true);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (v != null) v.addMovement(e);
        float dx = e.getRawX() - x0;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE -> {
                if (!leva && Math.abs(dx) > 10 * dp && Math.abs(dx) > Math.abs(e.getRawY() - y0)) leva = true;
                if (!leva) break;
                if (anima != null) anima.cancel();
                float p = pos0 - dx / passo(), fim = getChildCount() - 1;
                poe(p < 0 ? p / 3 : p > fim ? fim + (p - fim) / 3 : p); // resiste nas pontas
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (leva || (Math.abs(dx) > getWidth() * .3f && Math.abs(dx) > Math.abs(e.getRawY() - y0))) solta(e);
            }
        }
        return true;
    }
}
