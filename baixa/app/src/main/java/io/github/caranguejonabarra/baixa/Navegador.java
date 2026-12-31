package io.github.caranguejonabarra.baixa;

import android.content.Context;
import android.os.*;
import android.util.Log;
import android.webkit.*;
import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.concurrent.*;
import org.json.JSONTokener;

/**
 * Empresta ao yt-dlp o motor de JavaScript do WebView, que é muito mais rápido que o QuickJS.
 * O yt-dlp roda em outro processo, então conversam por uma porta que só existe dentro do celular, com senha.
 * O pedido é "senha tamanho\n" e o código; a resposta é o que o código imprimiu.
 */
class Navegador {
    private static ServerSocket porta;
    private static String senha;

    /** O que vai em --extractor-args. */
    static synchronized String argumentos(Context c) throws IOException {
        if (porta == null) {
            byte[] b = new byte[16];
            new SecureRandom().nextBytes(b);
            StringBuilder s = new StringBuilder();
            for (byte x : b) s.append(String.format("%02x", x));
            senha = s.toString();
            ServerSocket p = porta = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            Thread t = new Thread(() -> { while (true) try { Socket k = p.accept(); new Thread(() -> atende(c, k)).start(); } catch (IOException e) { Log.w("BaixaVideo", "navegador: " + e); return; } });
            t.setDaemon(true);
            t.start();
        }
        return "youtubejsc-navegador:porta=" + porta.getLocalPort() + ";senha=" + senha;
    }
    private static void atende(Context c, Socket k) {
        try (Socket s = k) {
            s.setSoTimeout(15000);
            DataInputStream i = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            StringBuilder l = new StringBuilder();
            for (int b; (b = i.read()) > 0 && b != '\n' && l.length() < 60; ) l.append((char) b);
            String[] p = l.toString().split(" ");
            int n = p.length == 2 && p[0].equals(senha) && p[1].matches("\\d{1,8}") ? Integer.parseInt(p[1]) : 0;
            if (n == 0 || n > 20_000_000) return;
            byte[] js = new byte[n];
            i.readFully(js);
            long t = SystemClock.elapsedRealtime();
            String r = roda(c, new String(js, "UTF-8"));
            Log.i("BaixaVideo", "navegador: " + (SystemClock.elapsedRealtime() - t) + " ms" + (r.startsWith("{") ? "" : ", " + r.substring(0, Math.min(200, r.length()))));
            s.getOutputStream().write(r.getBytes("UTF-8"));
        } catch (Exception e) { Log.w("BaixaVideo", "navegador: " + e); }
    }
    private static String roda(Context c, String js) throws Exception {
        String tudo = "(function(){var o=[],console={log:function(x){o.push(x)}};try{" + js + "\n}catch(e){return 'erro '+e}return o.join('\\n')})()";
        CompletableFuture<String> volta = new CompletableFuture<>();
        Handler h = new Handler(Looper.getMainLooper());
        WebView[] w = {null};
        h.post(() -> {
            try {
                w[0] = new WebView(c);
                w[0].getSettings().setJavaScriptEnabled(true);
                w[0].getSettings().setBlockNetworkLoads(true); // o código do site só faz a conta, sem acesso a nada
                w[0].getSettings().setAllowFileAccess(false);
                w[0].getSettings().setAllowContentAccess(false);
                w[0].setWebViewClient(new WebViewClient() {
                    @Override public void onPageFinished(WebView v, String u) { v.evaluateJavascript(tudo, volta::complete); }
                    @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { volta.complete(null); return true; }
                });
                w[0].loadUrl("about:blank");
            } catch (Throwable e) { volta.completeExceptionally(e); } // celular sem WebView
        });
        try {
            Object r = new JSONTokener(String.valueOf(volta.get(45, TimeUnit.SECONDS))).nextValue();
            return r instanceof String ? (String) r : "sem resposta";
        } finally { h.post(() -> { if (w[0] != null) w[0].destroy(); }); }
    }
}
