package io.github.caranguejonabarra.tocando;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;

/** Abre o site do app e continua visível por cima da tela de bloqueio. */
public class Tela extends Activity {
    static final String BASE = "https://caranguejonabarra.github.io/tocando-agora/";
    private WebView web;
    private boolean cheia;
    static boolean trazida; // o Vigia abriu o app só por causa do bloqueio
    private static boolean visivel;
    private static long saiuEm = -10000;

    /** Ao apagar a tela, o Android pode esconder o app pouco antes de avisar; por isso a folga. */
    static boolean naFrente(boolean apagou) { return visivel || (apagou && SystemClock.elapsedRealtime() - saiuEm < 1500); }

    private final BroadcastReceiver tela = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            bloqueio(Intent.ACTION_SCREEN_OFF.equals(i.getAction()) || trancado());
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction()) && trazida) { trazida = false; moveTaskToBack(true); } // volta para o app de antes
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(Vigia.querBloqueio(this));
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.fundo));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Ponte(), "Nativo");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (r.getUrl().toString().startsWith(BASE)) return false;
                abreFora(r.getUrl()); // qualquer outro site vai para o navegador
                return true;
            }
            @Override public void onPageFinished(WebView v, String u) { bloqueio(trancado()); }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadDataWithBaseURL(null, "<meta name=viewport content='width=device-width'><body style='margin:0;height:100vh;display:grid;place-content:center;text-align:center;background:#1c1420;color:#fff;font:18px sans-serif'><p>Sem internet agora.</p><a style='color:#ffc629;font-weight:bold;padding:16px' href='" + BASE + "'>Tentar de novo</a>", "text/html", "utf-8", null);
            }
        });
        setContentView(web);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(tela, f);
        if (!login(getIntent())) web.loadUrl(BASE);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); login(i); }
    @Override protected void onStart() { super.onStart(); visivel = true; web.onResume(); }
    @Override protected void onResume() { super.onResume(); if (!trancado() && getSystemService(PowerManager.class).isInteractive()) trazida = false; bloqueio(trancado()); Vigia.acerta(this); }
    @Override protected void onStop() { visivel = false; saiuEm = SystemClock.elapsedRealtime(); web.onPause(); super.onStop(); }
    @Override protected void onDestroy() { unregisterReceiver(tela); web.destroy(); super.onDestroy(); }
    @Override public void onWindowFocusChanged(boolean v) { super.onWindowFocusChanged(v); if (v) barras(); }

    @Override public void onBackPressed() {
        web.evaluateJavascript("!!(window.tocando&&tocando.volta())", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    /** O navegador devolve só o código do Spotify; a chave que o valida nunca saiu deste app. */
    private boolean login(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null || !"tocando".equals(u.getScheme()) || !"login".equals(u.getHost())) return false;
        Uri.Builder d = Uri.parse(BASE).buildUpon();
        for (String k : new String[]{"code", "state", "error", "id"}) {
            String v = u.getQueryParameter(k);
            if (v != null) d.appendQueryParameter(k, v);
        }
        web.loadUrl(d.build().toString());
        return true;
    }

    private boolean trancado() { return getSystemService(KeyguardManager.class).isKeyguardLocked(); }
    private void bloqueio(boolean v) { web.evaluateJavascript("window.tocando&&tocando.bloq(" + v + ")", null); }

    private void abreFora(Uri u) {
        if (!"https".equals(u.getScheme())) return;
        Runnable abre = () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)); }
            catch (ActivityNotFoundException e) { Toast.makeText(this, "Nenhum navegador encontrado", Toast.LENGTH_LONG).show(); }
        };
        if (!trancado()) { abre.run(); return; }
        getSystemService(KeyguardManager.class).requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { abre.run(); }
        });
    }

    private void barras() {
        View d = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = d.getWindowInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (cheia) c.hide(WindowInsets.Type.systemBars()); else c.show(WindowInsets.Type.systemBars());
        } else d.setSystemUiVisibility(cheia ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    /** Funções que a página pode chamar. */
    private class Ponte {
        @JavascriptInterface public void acesa(boolean v) {
            runOnUiThread(() -> { if (v) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); });
        }
        /** Liga ou desliga aparecer por cima da tela de bloqueio. */
        @JavascriptInterface public void noBloqueio(boolean v) {
            runOnUiThread(() -> { setShowWhenLocked(v); Vigia.opcoes(Tela.this).edit().putBoolean("noBloqueio", v).apply(); Vigia.acerta(Tela.this); });
        }
        /** Diz se o app já pode aparecer no bloqueio quando outro app está aberto. */
        @JavascriptInterface public boolean podeSobrepor() { return Settings.canDrawOverlays(Tela.this); }
        @JavascriptInterface public void pedeSobrepor() {
            runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        }
        @JavascriptInterface public void desbloqueia() {
            runOnUiThread(() -> { if (trancado()) getSystemService(KeyguardManager.class).requestDismissKeyguard(Tela.this, null); });
        }
        @JavascriptInterface public void cheia(boolean v) { runOnUiThread(() -> { cheia = v; barras(); }); }
        @JavascriptInterface public void abre(String u) { runOnUiThread(() -> abreFora(Uri.parse(u))); }
        /** Salva o cartão na galeria e abre a lista de compartilhar. */
        @JavascriptInterface public void cartao(String b64) {
            try {
                byte[] b = Base64.decode(b64, Base64.DEFAULT);
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, "tocando-" + System.currentTimeMillis() + ".jpg");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Tocando agora");
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(b); }
                Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri("", u));
                runOnUiThread(() -> startActivity(Intent.createChooser(i, null)));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(Tela.this, "Não deu para salvar a imagem", Toast.LENGTH_LONG).show());
            }
        }
    }
}
