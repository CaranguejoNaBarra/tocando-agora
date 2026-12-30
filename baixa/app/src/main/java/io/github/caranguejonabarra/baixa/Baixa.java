package io.github.caranguejonabarra.baixa;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Log;
import android.webkit.MimeTypeMap;
import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

/** Baixa um link por vez com o yt-dlp, mesmo com o app fechado, e salva na galeria. */
public class Baixa extends Service {
    static final String PASTA = "Baixa Vídeo";
    private static final String CANAL = "baixando", PROCESSO = "baixa";
    private static final long DIA = 24 * 3600_000L;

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
        if (pendentes++ == 0) { ocupado = true; estado = "Preparando…"; porcento = -1; }
        startForeground(1, aviso(estado, porcento, true));
        if (aoMudar != null) aoMudar.run();
        String link = i.getStringExtra("link"), tipo = i.getStringExtra("tipo");
        fila.execute(() -> {
            cancelado = false;
            String fim;
            try { fim = baixa(link, tipo); }
            catch (Throwable e) { // inclui erro de biblioteca nativa
                Log.w("BaixaVideo", "falhou", e);
                fim = cancelado || e instanceof YoutubeDL.CanceledException ? "Cancelado." : explica(String.valueOf(e.getMessage()));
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

    private String baixa(String link, String tipo) throws Exception {
        diz("Preparando… na primeira vez demora um pouco", -1);
        YoutubeDL y = YoutubeDL.getInstance();
        y.init(getApplicationContext());
        FFmpeg.getInstance().init(getApplicationContext());
        atualiza(y);
        if (cancelado) return "Cancelado.";

        File pasta = new File(getCacheDir(), "baixando");
        limpa(pasta);
        if (!pasta.mkdirs()) throw new IOException("No space left");
        try {
            diz("Procurando o vídeo…", -1);
            YoutubeDLRequest r = new YoutubeDLRequest(link);
            r.addOption("--no-playlist").addOption("--playlist-items", "1:20"); // um post pode ter vários vídeos
            r.addOption("--no-mtime").addOption("--socket-timeout", "20");
            r.addOption("-o", pasta + "/%(title).80B%(playlist_index& - {}|)s.%(ext)s");
            if (tipo.equals("som")) r.addOption("-f", "ba/b").addOption("-x").addOption("--audio-format", "mp3").addOption("--audio-quality", "2");
            else // H.264 com AAC em MP4 abre em qualquer celular e no WhatsApp
                r.addOption("-S", tipo.equals("leve") ? "res:480,vcodec:h264,acodec:aac" : "vcodec:h264,res,acodec:aac").addOption("--merge-output-format", "mp4/mkv");
            y.execute(r, PROCESSO, (p, falta, linha) -> {
                if (linha.startsWith("[Merger]") || linha.startsWith("[ExtractAudio]")) diz("Finalizando…", -1);
                else if (p >= 0 && linha.startsWith("[download]")) diz("Baixando… " + p.intValue() + "%", p.intValue());
                return kotlin.Unit.INSTANCE;
            });
            if (cancelado) return "Cancelado.";
            diz("Salvando…", -1);
            int n = 0;
            File[] veio = pasta.listFiles();
            if (veio != null) for (File f : veio) if (f.length() > 0 && !f.getName().endsWith(".part") && !f.getName().endsWith(".ytdl")) { salva(f); n++; }
            if (n == 0) return "Não achei nenhum vídeo nesse link.";
            principal.post(() -> salvos++);
            return n > 1 ? "Pronto! " + n + " arquivos salvos no celular." : "Pronto! Salvo no celular.";
        } finally { limpa(pasta); }
    }
    /** Os sites mudam toda hora; sem o yt-dlp em dia, os downloads param de funcionar. */
    private void atualiza(YoutubeDL y) {
        SharedPreferences s = getSharedPreferences("baixa", MODE_PRIVATE);
        long passou = System.currentTimeMillis() - s.getLong("atualizou", 0);
        if (passou >= 0 && passou < DIA) return;
        try {
            diz("Atualizando o baixador…", -1);
            y.updateYoutubeDL(getApplicationContext(), YoutubeDL.UpdateChannel._STABLE);
            s.edit().putLong("atualizou", System.currentTimeMillis()).apply();
        } catch (Exception e) { Log.w("BaixaVideo", "nao atualizou: " + e); } // segue com a versão que tem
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

    private static String explica(String m) {
        int i = m.lastIndexOf("ERROR:"); // antes disso são só avisos
        String d = (i < 0 ? m : m.substring(i + 6)).trim(), e = d.toLowerCase(Locale.ROOT);
        if (e.contains("drm")) return "Esse vídeo é protegido contra cópia e não dá para baixar.";
        if (e.contains("not a bot") || e.contains("429")) return "O site bloqueou por excesso de pedidos. Tente mais tarde ou em outra rede.";
        if (e.contains("private") || e.contains("log in") || e.contains("login") || e.contains("sign in") || e.contains("cookies")) return "Esse vídeo é privado ou exige login, então não dá para baixar.";
        if (e.contains("unsupported url") || e.contains("no video")) return "Não achei nenhum vídeo nesse link.";
        if (e.contains("no space left") || e.contains("enospc")) return "Falta espaço no celular.";
        if (e.contains("resolve") || e.contains("timed out") || e.contains("unreachable") || e.contains("connection")) return "A internet falhou. Confira a conexão e tente de novo.";
        if (e.contains("unavailable") || e.contains("404") || e.contains("removed")) return "Esse vídeo não existe mais ou não está disponível.";
        return "Não consegui baixar. " + d.substring(0, Math.min(160, d.length()));
    }
}
