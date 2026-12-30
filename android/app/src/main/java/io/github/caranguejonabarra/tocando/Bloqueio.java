package io.github.caranguejonabarra.tocando;

import android.os.*;
import android.view.WindowManager;

/** A tela que o Vigia põe por cima do bloqueio. É transparente e some no instante em que o celular desbloqueia, sem mexer no app que estava aberto. */
public class Bloqueio extends Tela {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final long nasceu = SystemClock.elapsedRealtime();
    private boolean viuTrancado, naTela, pediuSenha, saindo;
    private final Runnable olha = new Runnable() {
        @Override public void run() {
            if (Pagina.trancado(Bloqueio.this)) viuTrancado = true;
            else if (viuTrancado && Pagina.acesa(Bloqueio.this)) { destrancou(); return; }
            if (naTela || SystemClock.elapsedRealtime() - nasceu < 3000) h.postDelayed(this, 40);
        }
    };

    @Override boolean soBloqueio() { return true; }
    /** Desbloqueou direto (digital): some aos poucos, enquanto o app de antes aparece atrás. */
    @Override void destrancou() {
        if (saindo) return;
        saindo = true;
        h.removeCallbacksAndMessages(null);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        getWindow().getDecorView().animate().alpha(0).setStartDelay(80).setDuration(200);
        h.postDelayed(this::sai, 300);
    }
    /** Puxou para cima: assim que a senha cobre a tela, sai de trás dela e o Android desbloqueia como sempre. */
    @Override void desbloqueia() { pediuSenha = true; super.desbloqueia(); }
    @Override public void onWindowFocusChanged(boolean v) {
        super.onWindowFocusChanged(v);
        if (!v && pediuSenha && Pagina.trancado(this)) h.postDelayed(() -> { if (!hasWindowFocus()) sai(); else pediuSenha = false; }, 450);
    }
    @Override void espia() { sai(); }
    @Override public void onBackPressed() { sai(); }
    @Override protected void onStart() { super.onStart(); naTela = true; h.removeCallbacks(olha); h.post(olha); }
    @Override protected void onStop() { naTela = false; super.onStop(); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }

    private void sai() {
        if (isFinishing()) return;
        h.removeCallbacksAndMessages(null);
        getWindow().getDecorView().setAlpha(0); // já deixa ver o que está atrás
        finish();
        overridePendingTransition(0, 0);
        Pagina.roda("window.tocando&&tocando.dorme&&tocando.dorme()");
    }
}
