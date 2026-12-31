package io.github.caranguejonabarra.tocando;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.ValueCallback;
import android.widget.Toast;

/** Mostra a página do app, inclusive por cima da tela de bloqueio. */
public class Tela extends Activity {
    private static int visiveis; // quantas telas do app estão à mostra
    private static long saiuEm = -10000;
    private boolean cheia, espiando;

    /** Ao apagar a tela, o Android pode esconder o app pouco antes de avisar; por isso a folga. */
    static boolean naFrente(boolean apagou) { return visiveis > 0 || (apagou && SystemClock.elapsedRealtime() - saiuEm < 1500); }

    private final BroadcastReceiver tela = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) { if (visiveis > 0) Pagina.revela(); return; }
            espiando = false;
            mostraNoBloqueio();
            espera.removeCallbacks(confere);
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { Pagina.apagou = true; Pagina.troca(true); }
            else { Pagina.apagou = false; if (!Pagina.trancado(c)) destrancou(); }
        }
    };

    private final Handler espera = new Handler(Looper.getMainLooper());
    /** Ao acender, o Android pode levar um instante para dizer que está bloqueado; só acredita depois de esperar. */
    private final Runnable confere = () -> {
        if (!Pagina.acesa(this) || Pagina.trancado(this)) return;
        Pagina.apagou = false;
        destrancou();
    };
    boolean soBloqueio() { return false; }
    void destrancou() { if (visiveis > 0) Pagina.bloqueio(false); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        mostraNoBloqueio();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(tela, f);
        Pagina.pega(this);
        if (b == null) login(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); login(i); }
    @Override protected void onStart() {
        super.onStart();
        visiveis++;
        Pagina.prende(this);
        Pagina.acorda(true);
        Pagina.troca(soBloqueio() || Pagina.apagou || Pagina.trancado(this) || !Pagina.acesa(this));
    }
    @Override protected void onResume() {
        super.onResume();
        espera.removeCallbacks(confere);
        espera.postDelayed(confere, 1200);
        Pagina.revela();
        Vigia.acerta(this);
    }
    @Override protected void onPause() { if (!Pagina.acesa(this)) Pagina.troca(true); super.onPause(); }
    @Override protected void onStop() {
        visiveis--;
        if (!isFinishing()) saiuEm = SystemClock.elapsedRealtime();
        if (visiveis == 0) Pagina.acorda(!Pagina.acesa(this) && Vigia.ligado(this) && Vigia.temMusica(this));
        super.onStop();
    }
    @Override protected void onDestroy() { entrega(null); espera.removeCallbacks(confere); unregisterReceiver(tela); Pagina.solta(this); super.onDestroy(); }
    @Override public void onWindowFocusChanged(boolean v) { super.onWindowFocusChanged(v); if (v) { barras(); Pagina.revela(); } }

    @Override public void onBackPressed() {
        Pagina.pega(this).evaluateJavascript("!!(window.tocando&&tocando.volta())", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    /** O navegador devolve só o código do Spotify; a chave que o valida nunca saiu deste app. */
    private void login(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null || !"tocando".equals(u.getScheme()) || !"login".equals(u.getHost())) return;
        Uri.Builder d = Uri.parse(Pagina.BASE).buildUpon();
        for (String k : new String[]{"code", "state", "error", "id"}) {
            String v = u.getQueryParameter(k);
            if (v != null) d.appendQueryParameter(k, v);
        }
        Pagina.abre(d.build().toString());
    }

    void abreFora(Uri u) {
        if (!"https".equals(u.getScheme())) return;
        Runnable abre = () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)); }
            catch (ActivityNotFoundException e) { Toast.makeText(this, "Nenhum navegador encontrado", Toast.LENGTH_LONG).show(); }
        };
        if (!Pagina.trancado(this)) { abre.run(); return; }
        getSystemService(KeyguardManager.class).requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { abre.run(); }
        });
    }
    private ValueCallback<Uri[]> arquivo; // quem espera o vídeo escolhido
    private void entrega(Uri u) {
        ValueCallback<Uri[]> a = arquivo;
        arquivo = null;
        if (a != null) a.onReceiveValue(u == null ? null : new Uri[]{u});
    }
    void escolhe(ValueCallback<Uri[]> volta) {
        entrega(null);
        arquivo = volta;
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"), 7); }
        catch (ActivityNotFoundException e) { entrega(null); }
    }
    @Override protected void onActivityResult(int q, int r, Intent d) {
        super.onActivityResult(q, r, d);
        if (q == 7) entrega(r == RESULT_OK && d != null ? d.getData() : null);
    }
    void mostraNoBloqueio() { setShowWhenLocked(Vigia.querBloqueio(this) && !espiando); }
    void espia() { if (Pagina.trancado(this)) { espiando = true; mostraNoBloqueio(); } }
    void desbloqueia() { if (Pagina.trancado(this)) getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null); }
    void mantemAcesa(boolean v) {
        if (v) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    void telaCheia(boolean v) { cheia = v; barras(); }

    private void barras() {
        View d = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = d.getWindowInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (cheia) c.hide(WindowInsets.Type.systemBars()); else c.show(WindowInsets.Type.systemBars());
        } else d.setSystemUiVisibility(cheia ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }
}
