package io.github.caranguejonabarra.baixa;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Log;
import android.webkit.MimeTypeMap;
import com.yausername.youtubedl_android.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

/** Baixa um link por vez com o yt-dlp, mesmo com o app fechado, e salva na galeria. */
public class Baixa extends Service {
    static final String PASTA = "Baixa Vídeo";
    private static final String CANAL = "baixando", PROCESSO = "baixa";

    // O que a tela mostra. Só muda na thread principal.
    static String estado;
    static int porcento = -1, salvos;
    static boolean ocupado;
    static Runnable aoMudar;

    private static volatile boolean cancelado;
    private final Handler principal = new Handler(Looper.getMainLooper());
    private final ExecutorService fila = Executors.newSingleThreadExecutor();
    private int pendentes, ultimo;

    static void cancela() {
        cancelado = true;
        new Thread(() -> YoutubeDL.getInstance().destroyProcessById(PROCESSO)).start();
    }
    static Uri colecao(String mime) {
        String v = MediaStore.VOLUME_EXTERNAL_PRIMARY;
        return mime.startsWith("video/") ? MediaStore.Video.Media.getContentUri(v) : mime.startsWith("audio/") ? MediaStore.Audio.Media.getContentUri(v) : MediaStore.Downloads.getContentUri(v);
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() { fila.shutdownNow(); super.onDestroy(); }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANAL, "Downloads", NotificationManager.IMPORTANCE_LOW));
        ultimo = id;
        if (pendentes++ == 0) { ocupado = true; estado = "Começando…"; porcento = -1; }
        startForeground(1, aviso(estado, porcento, true));
        if (aoMudar != null) aoMudar.run();
        fila.execute(() -> {
            cancelado = false;
            diz("Começando…", -1);
            String fim;
            try { fim = baixa(i); }
            catch (Throwable e) { // inclui erro de biblioteca nativa
                Log.w("BaixaVideo", "falhou", e);
                fim = cancelado || e instanceof YoutubeDL.CanceledException ? "Cancelado." : Motor.explica(e) + "\n" + Motor.erro(e);
            }
            String f = fim;
            principal.post(() -> termina(f));
        });
        return START_NOT_STICKY;
    }
    private void termina(String fim) {
        ocupado = --pendentes > 0;
        Log.i("BaixaVideo", fim);
        estado = fim;
        porcento = -1;
        if (!ocupado) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            getSystemService(NotificationManager.class).notify(2, aviso(fim, -1, false));
            stopSelf(ultimo);
        }
        if (aoMudar != null) aoMudar.run();
    }
    private void diz(String t, int p) {
        principal.post(() -> {
            if (!ocupado || t.equals(estado) && p == porcento) return;
            if (p < 0) Log.i("BaixaVideo", t);
            estado = t;
            porcento = p;
            getSystemService(NotificationManager.class).notify(1, aviso(t, p, true));
            if (aoMudar != null) aoMudar.run();
        });
    }
    private Notification aviso(String t, int p, boolean andando) {
        Notification.Builder b = new Notification.Builder(this, CANAL).setSmallIcon(R.drawable.aviso).setColor(getColor(R.color.amarelo))
            .setContentTitle("Baixa Vídeo").setContentText(t).setOngoing(andando).setAutoCancel(!andando)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Tela.class), PendingIntent.FLAG_IMMUTABLE));
        if (andando) b.setProgress(100, Math.max(0, p), p < 0);
        return b.build();
    }

    private String baixa(Intent i) throws Exception {
        String info = i.getStringExtra("info");
        File pasta = new File(getCacheDir(), "baixando");
        limpa(pasta);
        if (!pasta.mkdirs()) throw new IOException("No space left");
        try {
            Map<String, String> o = new LinkedHashMap<>();
            String junta = i.getStringExtra("junta"), converte = i.getStringExtra("converte");
            o.put("-f", i.getStringExtra("formato"));
            int lado = i.getIntExtra("lado", 0);
            o.put("-S", (lado > 0 ? "res:" + lado : "res") + ",vcodec:h264,acodec:aac"); // só vale quando o formato não é um número certo
            o.put("--no-mtime", null);
            o.put("-o", pasta + "/%(title).80B%(playlist_index& - {}|)s.%(ext)s");
            if (junta != null) o.put("--merge-output-format", junta);
            if (converte != null) { o.put("-x", null); o.put("--audio-format", converte); o.put("--audio-quality", "2"); }
            File guardado = info == null ? null : new File(info);
            Motor.roda(getApplicationContext(), i.getStringExtra("link"), guardado != null && guardado.exists() ? guardado : null, o, PROCESSO, t -> diz(t, -1), (p, linha) -> {
                if (cancelado) cancela(); // cancelou enquanto ainda preparava
                if (linha.startsWith("[Merger]") || linha.startsWith("[ExtractAudio]")) diz("Finalizando…", -1);
                else if (p >= 0 && linha.startsWith("[download]")) diz("Baixando… " + (int) p + "%", (int) p);
            });
            if (cancelado) return "Cancelado.";
            diz("Salvando…", -1);
            int n = 0;
            File[] veio = pasta.listFiles();
            if (veio != null) for (File f : veio) if (f.length() > 0 && !f.getName().endsWith(".part") && !f.getName().endsWith(".ytdl")) { salva(f); n++; }
            if (n == 0) return "Não achei nenhum vídeo nesse link.";
            principal.post(() -> salvos++);
            return n > 1 ? "Pronto! " + n + " arquivos salvos no celular." : "Pronto! Salvo no celular.";
        } finally { limpa(pasta); if (info != null) new File(info).delete(); }
    }
    private void salva(File f) throws IOException {
        String nome = f.getName(), mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(nome.substring(nome.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
        if (mime == null) mime = "application/octet-stream";
        ContentValues v = new ContentValues();
        v.put("_display_name", nome);
        v.put("mime_type", mime);
        v.put("relative_path", (mime.startsWith("video/") ? "Movies/" : mime.startsWith("audio/") ? "Music/" : "Download/") + PASTA);
        v.put("is_pending", 1);
        ContentResolver c = getContentResolver();
        Uri u = c.insert(colecao(mime), v);
        if (u == null) throw new IOException("sem acesso ao armazenamento");
        try (OutputStream o = c.openOutputStream(u)) { Files.copy(f.toPath(), o); }
        catch (IOException | RuntimeException e) { c.delete(u, null, null); throw e; }
        v.clear();
        v.put("is_pending", 0);
        c.update(u, v, null, null);
    }
    private static void limpa(File p) {
        File[] l = p.listFiles();
        if (l != null) for (File f : l) limpa(f);
        p.delete();
    }
}
