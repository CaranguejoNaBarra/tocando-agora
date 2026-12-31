package io.github.caranguejonabarra.ilha;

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

/** Procura versão nova, baixa e instala por cima, sem perder as permissões. O Android só aceita se a assinatura for a mesma. */
public class Atualiza extends BroadcastReceiver {
    static final int PARADO = 0, PROCURANDO = 1, TEM = 2, BAIXANDO = 3, CONFIRMA = 4, FALHOU = 5, EM_DIA = 6, SEM_REDE = 7;
    static int estado, nova, porcento;
    private static long olhou = -1;

    /** O endereço só pode ser trocado por cabo, no teste automático. */
    private static String casa(Context c) {
        String t = Settings.Global.getString(c.getContentResolver(), "ilha_casa");
        return t != null && t.startsWith("http://10.0.2.2") ? t : "https://github.com/caranguejonabarra/tocando-agora/releases/download/ilha/";
    }
    static int atual(Context c) {
        try { return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return Integer.MAX_VALUE; }
    }
    private static HttpURLConnection liga(String u) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setUseCaches(false);
        h.setRequestProperty("User-Agent", "Ilha");
        if (h.getResponseCode() != 200) throw new IOException("resposta " + h.getResponseCode());
        return h;
    }
    private static void muda(int e) {
        estado = e;
        new Handler(Looper.getMainLooper()).post(() -> { if (Servico.eu != null) Servico.eu.atualiza(); });
    }

    /** Sozinha, olha no máximo uma vez por dia; com o botão, na hora. */
    static void procura(Context x, boolean pediu) {
        if (estado == PROCURANDO || estado == BAIXANDO || estado == CONFIRMA) return;
        if (!pediu && olhou >= 0 && SystemClock.elapsedRealtime() - olhou < 86400000L) return;
        olhou = SystemClock.elapsedRealtime();
        Context c = x.getApplicationContext();
        if (pediu) estado = PROCURANDO;
        new Thread(() -> {
            try (InputStream i = liga(casa(c) + "versao.txt").getInputStream()) {
                String t = new String(i.readNBytes(20), "UTF-8").trim();
                nova = t.matches("\\d{1,8}") ? Integer.parseInt(t) : 0;
                muda(nova > atual(c) ? TEM : EM_DIA);
            } catch (Exception e) { Log.i("Ilha", "procura: " + e); olhou = -1; muda(pediu ? SEM_REDE : PARADO); }
        }).start();
    }

    static void instala(Tela t) {
        if (nova <= atual(t) || estado == BAIXANDO) return;
        if (!t.getPackageManager().canRequestPackageInstalls()) {
            t.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + t.getPackageName())));
            return;
        }
        porcento = 0;
        estado = BAIXANDO;
        Context c = t.getApplicationContext();
        new Thread(() -> {
            try {
                HttpURLConnection h = liga(casa(c) + "ilha.apk");
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                for (PackageInstaller.SessionInfo s : pi.getMySessions()) try { pi.abandonSession(s.getSessionId()); } catch (RuntimeException e) { /* já acabou */ }
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(c.getPackageName());
                p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                try (PackageInstaller.Session s = pi.openSession(pi.createSession(p))) {
                    long total = h.getContentLengthLong(), veio = 0;
                    try (InputStream i = h.getInputStream(); OutputStream o = s.openWrite("apk", 0, total)) {
                        byte[] b = new byte[16384];
                        for (int k; (k = i.read(b)) > 0; ) { o.write(b, 0, k); veio += k; if (total > 0) porcento = (int) (veio * 100 / total); }
                        s.fsync(o);
                    }
                    if (total > 0 && veio != total) throw new IOException("baixou incompleto");
                    s.commit(PendingIntent.getBroadcast(c, 3, new Intent(c, Atualiza.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
                }
            } catch (Exception e) { Log.w("Ilha", "atualiza: " + e); muda(FALHOU); }
        }).start();
    }

    @Override public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent p = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            muda(CONFIRMA);
            if (p != null) try { c.startActivity(p.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { Log.w("Ilha", "confirma: " + e); muda(FALHOU); }
        } else if (s == PackageInstaller.STATUS_FAILURE_ABORTED) muda(TEM); // a pessoa cancelou
        else if (s != PackageInstaller.STATUS_SUCCESS) { Log.w("Ilha", "atualiza: " + s + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); muda(FALHOU); }
    }
}
