package io.github.caranguejonabarra.tocando;

import android.app.KeyguardManager;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;

/** A página do app, uma só, que continua carregada mesmo sem nenhuma tela aberta. */
final class Pagina {
    static final String BASE = "https://caranguejonabarra.github.io/tocando-agora/";
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static WebView web;
    private static MutableContextWrapper base;
    private static Context app;
    private static Tela tela; // a tela que está mostrando a página, se houver
    private static boolean falhou;
    private static volatile boolean modoBloqueio; // a página está (ou vai abrir) no jeito do bloqueio
    static boolean apagou; // a tela apagou e ainda não se sabe de desbloqueio
    private static String ultima = BASE; // o que não abriu, para tentar de novo
    private static long pausa = 2000;
    private static final Runnable DE_NOVO = Pagina::tenta;

    static WebView pega(Context c) {
        if (web != null) return web;
        app = c.getApplicationContext();
        base = new MutableContextWrapper(app);
        web = new WebView(base);
        web.setBackgroundColor(app.getColor(R.color.fundo));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Ponte(), "Nativo");
        // só com a marca do teste automático, que só se põe por cabo
        if (Settings.Global.getInt(app.getContentResolver(), "tocando_teste", 0) == 1) WebView.setWebContentsDebuggingEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> volta, FileChooserParams p) {
                if (tela == null) return false;
                tela.escolhe(volta);
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (r.getUrl().toString().startsWith(BASE)) return false;
                if (tela != null) tela.abreFora(r.getUrl()); // qualquer outro site vai para o navegador
                return true;
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap i) {
                if (u.startsWith(BASE)) { falhou = false; UI.removeCallbacks(DE_NOVO); }
                if (modoBloqueio) esconde();
            }
            @Override public void onPageFinished(WebView v, String u) {
                if (u.startsWith(BASE) && !falhou) { pausa = 2000; Log.i("Tocando", "pagina pronta"); }
                bloqueio(modoBloqueio);
                revela();
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (!r.isForMainFrame()) return;
                Log.w("Tocando", "pagina falhou: " + e.getErrorCode() + " " + e.getDescription());
                falhou = true;
                ultima = r.getUrl().toString();
                UI.removeCallbacks(DE_NOVO);
                UI.postDelayed(DE_NOVO, pausa);
                pausa = Math.min(pausa * 2, 60000);
                v.loadDataWithBaseURL(null, "<meta name=viewport content='width=device-width'><body style='margin:0;height:100vh;display:grid;place-content:center;text-align:center;background:#1c1420;color:#fff;font:18px sans-serif'><p>Sem internet agora.</p><a style='color:#ffc629;font-weight:bold;padding:16px' href='" + BASE + "'>Tentar de novo</a>", "text/html", "utf-8", null);
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                // o Android fechou a página para liberar memória: começa outra
                if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
                v.destroy();
                if (v == web) web = null;
                if (tela != null) tela.recreate();
                return true;
            }
        });
        abre(BASE);
        return web;
    }

    static void abre(String u) { web.loadUrl(u); }
    /** Se a página não abriu, por falta de internet, tenta outra vez. */
    static void tenta() { if (web != null && falhou) { falhou = false; UI.removeCallbacks(DE_NOVO); abre(ultima); } }
    static void prende(Tela t) {
        WebView w = pega(t);
        if (tela == t && w.getParent() != null) return;
        if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w);
        esconde();
        tela = t;
        base.setBaseContext(t);
        t.setContentView(w);
    }
    static void solta(Tela t) {
        if (tela != t) return;
        tela = null;
        if (web == null) return;
        if (web.getParent() != null) ((ViewGroup) web.getParent()).removeView(web);
        base.setBaseContext(app);
    }

    static boolean trancado(Context c) { return c.getSystemService(KeyguardManager.class).isKeyguardLocked(); }
    static boolean acesa(Context c) { return c.getSystemService(PowerManager.class).isInteractive(); }
    static void bloqueio(boolean v) { modoBloqueio = v; roda("window.tocando&&tocando.bloq(" + v + ")"); }
    static void roda(String js) { if (web != null) web.evaluateJavascript(js, null); }
    /** Ao apagar, esconde o desenho antigo, para ele não piscar quando a tela acender. */
    static void esconde() { if (web != null) { web.animate().cancel(); web.setAlpha(.01f); } }
    /** Troca de jeito sem deixar ver a troca. */
    static void troca(boolean v) { if (v != modoBloqueio) esconde(); bloqueio(v); }
    /** Mostra a página assim que o desenho novo estiver pronto. */
    static void revela() {
        final WebView w = web;
        if (w == null || w.getAlpha() == 1) return;
        final long t = SystemClock.elapsedRealtime();
        final Runnable mostra = () -> {
            if (w.getAlpha() > .02f) return;
            Log.i("Tocando", "mostrou em " + (SystemClock.elapsedRealtime() - t) + " ms");
            w.animate().alpha(1).setDuration(120);
        };
        w.evaluateJavascript("1", r -> { if (w == web) w.postVisualStateCallback(1, new WebView.VisualStateCallback() { @Override public void onComplete(long id) { mostra.run(); } }); });
        if (acesa(app)) UI.postDelayed(mostra, 700); // garantia, se o aviso não vier
    }
    /** A página só dorme quando ninguém está vendo e não há música para o bloqueio. */
    static void acorda(boolean v) { if (web != null) { if (v) { web.onResume(); tenta(); } else web.onPause(); } }

    /** Funções que a página pode chamar. */
    private static class Ponte {
        private void naTela(java.util.function.Consumer<Tela> f) { UI.post(() -> { if (tela != null) f.accept(tela); }); }
        @JavascriptInterface public void acesa(boolean v) { naTela(t -> t.mantemAcesa(v)); }
        @JavascriptInterface public void cheia(boolean v) { naTela(t -> t.telaCheia(v)); }
        @JavascriptInterface public void abre(String u) { naTela(t -> t.abreFora(Uri.parse(u))); }
        @JavascriptInterface public void procuraVersao() { Atualiza.procura(app); }
        @JavascriptInterface public void atualiza() { naTela(Atualiza::instala); }
        @JavascriptInterface public boolean podeInstalar() { return app.getPackageManager().canRequestPackageInstalls(); }
        /** A página pode pedir um vídeo guardado no celular. */
        @JavascriptInterface public boolean podeArquivo() { return true; }
        @JavascriptInterface public boolean bloqueado() { return modoBloqueio; }
        /** Liga ou desliga aparecer por cima da tela de bloqueio. */
        @JavascriptInterface public void noBloqueio(boolean v) {
            UI.post(() -> {
                Vigia.opcoes(app).edit().putBoolean("noBloqueio", v).apply();
                if (tela != null) { tela.mostraNoBloqueio(); Vigia.acerta(tela); }
            });
        }
        /** Diz se o app já pode aparecer no bloqueio quando outro app está aberto. */
        @JavascriptInterface public boolean podeSobrepor() { return Settings.canDrawOverlays(app); }
        @JavascriptInterface public void pedeSobrepor() { naTela(t -> t.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pacote()))); }
        @JavascriptInterface public boolean semLimite() { return app.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(app.getPackageName()); }
        @JavascriptInterface public void pedeBateria() {
            naTela(t -> {
                try { t.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pacote())); }
                catch (ActivityNotFoundException e) { t.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacote())); }
            });
        }
        private Uri pacote() { return Uri.parse("package:" + app.getPackageName()); }
        /** Sai da frente e deixa ver o bloqueio normal, até a tela apagar de novo. */
        @JavascriptInterface public void espia() { naTela(Tela::espia); }
        @JavascriptInterface public void desbloqueia() { naTela(Tela::desbloqueia); }
        /** Salva o cartão na galeria e abre a lista de compartilhar. */
        @JavascriptInterface public void cartao(String b64) {
            try {
                byte[] b = Base64.decode(b64, Base64.DEFAULT);
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, "tocando-" + System.currentTimeMillis() + ".jpg");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Tocando agora");
                Uri u = app.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                try (OutputStream o = app.getContentResolver().openOutputStream(u)) { o.write(b); }
                Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri("", u));
                naTela(t -> t.startActivity(Intent.createChooser(i, null)));
            } catch (Exception e) {
                UI.post(() -> Toast.makeText(app, "Não deu para salvar a imagem", Toast.LENGTH_LONG).show());
            }
        }
    }
}
