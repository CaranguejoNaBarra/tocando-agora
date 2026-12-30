package io.github.caranguejonabarra.tocando;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Procura versão nova nas Releases do GitHub, baixa e instala. O Android só aceita se a assinatura for a mesma. */
public class Atualiza extends BroadcastReceiver {
    private static final String REPO = "caranguejonabarra/tocando-agora/releases/";
    private static final String FEITO = "io.github.caranguejonabarra.tocando.INSTALOU";
    private static int nova;
    private static boolean baixando;

    static long atual(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return Long.MAX_VALUE; }
    }
    private static void diz(String js) { new Handler(Looper.getMainLooper()).post(() -> Pagina.roda("window.tocando&&tocando." + js)); }
    private static HttpURLConnection liga(String u) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setRequestProperty("User-Agent", "TocandoAgora");
        if (h.getResponseCode() != 200) throw new IOException("resposta " + h.getResponseCode());
        return h;
    }

    static void procura(Context c) {
        new Thread(() -> {
            try {
                // o número fixo só pode ser posto por cabo, no teste automático
                int n = Settings.Global.getInt(c.getContentResolver(), "tocando_versao", 0);
                if (n == 0) try (InputStream i = liga("https://api.github.com/repos/" + REPO + "latest").getInputStream()) {
                    String tag = new JSONObject(new String(i.readAllBytes(), "UTF-8")).getString("tag_name");
                    if (tag.matches("apk-\\d{1,8}")) n = Integer.parseInt(tag.substring(4));
                }
                if (n > atual(c)) { nova = n; diz("nova&&tocando.nova(" + n + ")"); }
            } catch (Exception e) { Log.w("Tocando", "procura: " + e); }
        }).start();
    }

    static void instala(Tela t) {
        if (nova == 0 || baixando) return;
        if (!t.getPackageManager().canRequestPackageInstalls()) {
            t.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + t.getPackageName())));
            return;
        }
        baixando = true;
        Context c = t.getApplicationContext();
        int n = nova;
        new Thread(() -> {
            try {
                HttpURLConnection h = liga("https://github.com/" + REPO + "download/apk-" + n + "/tocando-agora.apk");
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                for (PackageInstaller.SessionInfo s : pi.getMySessions()) try { pi.abandonSession(s.getSessionId()); } catch (RuntimeException e) { /* já acabou */ }
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(c.getPackageName());
                if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                try (PackageInstaller.Session s = pi.openSession(pi.createSession(p))) {
                    long total = h.getContentLengthLong(), veio = 0;
                    try (InputStream i = h.getInputStream(); OutputStream o = s.openWrite("apk", 0, total)) {
                        byte[] b = new byte[16384];
                        for (int k; (k = i.read(b)) > 0; veio += k) o.write(b, 0, k);
                        s.fsync(o);
                    }
                    if (total > 0 && veio != total) throw new IOException("baixou incompleto");
                    Vigia.opcoes(c).edit().putLong("reabre", System.currentTimeMillis()).commit();
                    s.commit(PendingIntent.getBroadcast(c, 1, new Intent(FEITO).setClass(c, Atualiza.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
                }
            } catch (Exception e) { falhou(e.toString()); }
        }).start();
    }
    private static void falhou(String m) {
        Log.w("Tocando", "atualiza: " + m);
        baixando = false;
        diz("naoAtualizou()");
    }

    @Override public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            baixando = false;
            diz("confirma()");
            Intent p = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (p != null) try { c.startActivity(p.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { falhou(e.toString()); }
        } else if (s != PackageInstaller.STATUS_SUCCESS) falhou(s + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
    }
}
