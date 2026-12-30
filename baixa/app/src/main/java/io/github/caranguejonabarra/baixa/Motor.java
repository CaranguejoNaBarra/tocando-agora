package io.github.caranguejonabarra.baixa;

import android.content.*;
import android.util.Log;
import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.Consumer;

/** Conversa com o yt-dlp: mantém atualizado, procura o vídeo e traduz os erros. */
class Motor {
    private static final String CASA = "https://github.com/yt-dlp/yt-dlp-nightly-builds/releases/";
    private static final long HORA = 3600_000L;
    private static int usando;

    /** Os sites mudam toda hora. Sem o yt-dlp em dia, os downloads param de funcionar. */
    private static synchronized void prepara(Context c, Consumer<String> diz, boolean insiste) throws Exception {
        SharedPreferences s = c.getSharedPreferences("motor", Context.MODE_PRIVATE);
        File bin = new File(c.getNoBackupFilesDir(), "youtubedl-android/yt-dlp/yt-dlp");
        long app = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        if (s.getLong("app", 0) != app && usando == 0) { // app novo traz um yt-dlp mais novo que o guardado
            diz.accept("Preparando… só demora na primeira vez");
            bin.delete();
            s.edit().putLong("app", app).remove("versao").remove("quando").apply();
        }
        YoutubeDL.getInstance().init(c);
        if (!bin.exists()) YoutubeDL.getInstance().init_ytdlp(c, bin.getParentFile());
        FFmpeg.getInstance().init(c);
        long passou = System.currentTimeMillis() - s.getLong("quando", 0);
        if (usando == 0 && (passou < 0 || passou > (insiste ? HORA / 6 : 12 * HORA))) try {
            HttpURLConnection h = liga(CASA + "latest", false);
            String onde = h.getHeaderField("Location");
            h.disconnect();
            String v = onde == null ? "" : onde.substring(onde.lastIndexOf('/') + 1);
            if (!v.matches("[\\d.]+")) throw new IOException("sem versao: " + h.getResponseCode());
            if (!v.equals(s.getString("versao", ""))) {
                diz.accept("Atualizando o baixador…");
                troca(c, bin, CASA + "download/" + v + "/");
            }
            s.edit().putString("versao", v).putLong("quando", System.currentTimeMillis()).apply();
            Log.i("BaixaVideo", "yt-dlp " + v);
        } catch (Exception e) { Log.w("BaixaVideo", "nao atualizou: " + e); } // segue com o que tem
        usando++;
    }
    private static synchronized void solta() { usando--; }
    private static HttpURLConnection liga(String u, boolean segue) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setInstanceFollowRedirects(segue);
        h.setConnectTimeout(10000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "BaixaVideo");
        return h;
    }
    private static void troca(Context c, File bin, String de) throws Exception {
        File novo = new File(bin.getParentFile(), "novo");
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        try (InputStream i = new DigestInputStream(liga(de + "yt-dlp", true).getInputStream(), m)) { Files.copy(i, novo.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        StringBuilder soma = new StringBuilder();
        for (byte b : m.digest()) soma.append(String.format("%02x", b));
        try (InputStream i = liga(de + "SHA2-256SUMS", true).getInputStream()) {
            if (!Arrays.asList(new String(i.readAllBytes(), "UTF-8").split("\n")).contains(soma + "  yt-dlp")) { novo.delete(); throw new IOException("arquivo veio diferente"); }
        }
        Files.move(novo.toPath(), bin.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    interface Linha { void le(float porcento, String linha); }
    /** Roda o yt-dlp. O YouTube às vezes recusa por engano e aceita logo depois, então insiste antes de desistir. */
    static String roda(Context c, String link, File info, Map<String, String> opcoes, String processo, Consumer<String> diz, Linha l) throws Exception {
        for (int vez = info == null ? 0 : -1; ; vez++) {
            prepara(c, diz, vez > 0);
            try {
                YoutubeDLRequest r = new YoutubeDLRequest(vez < 0 ? Collections.emptyList() : Collections.singletonList(link));
                if (vez < 0) r.addOption("--load-info-json", info.getPath());
                r.addOption("--no-playlist").addOption("--playlist-items", "1:20").addOption("--socket-timeout", "20").addOption("--no-warnings");
                if (vez > 0) r.addOption("-4");
                if (vez == 2) r.addOption("--extractor-args", "youtube:player_client=tv_samsung");
                if (vez == 3) r.addOption("--extractor-args", "youtube:player_client=mweb,web_embedded"); // só até 360p, mas quase sempre responde
                for (Map.Entry<String, String> o : opcoes.entrySet()) if (o.getValue() == null) r.addOption(o.getKey()); else r.addOption(o.getKey(), o.getValue());
                return YoutubeDL.getInstance().execute(r, processo, (p, falta, linha) -> { if (l != null) l.le(p, linha); return kotlin.Unit.INSTANCE; }).getOut();
            } catch (YoutubeDLException e) {
                Log.w("BaixaVideo", "tentativa " + vez + ": " + erro(e));
                // -1: o link guardado venceu, procura de novo. Depois, só insiste quando a culpa é da desconfiança do site.
                if (vez >= 0 && (vez > 2 || !robo(erro(e).toLowerCase(Locale.ROOT)))) throw e;
                if (vez >= 0) { diz.accept("O site recusou. Tentando de outro jeito…"); Thread.sleep(2000); }
            } finally { solta(); }
        }
    }
    static Video procura(Context c, String link, String processo, Consumer<String> diz) throws Exception {
        diz.accept("Procurando o vídeo…");
        String s = roda(c, link, null, Collections.singletonMap("-J", null), processo, diz, null);
        return new Video(link, s.substring(Math.max(0, s.indexOf('{'))));
    }

    private static boolean robo(String e) { return e.contains("not a bot") || e.contains("429") || e.contains("403") || e.contains("try again later"); }
    static String erro(Throwable t) {
        String m = String.valueOf(t.getMessage());
        int i = m.lastIndexOf("ERROR:"); // antes disso são só avisos
        String d = (i < 0 ? m : m.substring(i + 6)).trim();
        return d.substring(0, Math.min(220, d.length()));
    }
    static String explica(Throwable t) {
        String e = erro(t).toLowerCase(Locale.ROOT);
        if (e.contains("drm")) return "Esse vídeo é protegido contra cópia e não dá para baixar.";
        if (e.contains("not a bot")) return "O site achou que o app é um robô e recusou. Tente de novo daqui a pouco, ou troque entre Wi-Fi e dados móveis.";
        if (e.contains("429") || e.contains("try again later")) return "O site recebeu pedidos demais desta internet. Espere um pouco ou troque entre Wi-Fi e dados móveis.";
        if (e.contains("private") || e.contains("log in") || e.contains("login") || e.contains("sign in") || e.contains("cookies")) return "Esse vídeo é privado ou exige login, então não dá para baixar.";
        if (e.contains("unsupported url") || e.contains("no video")) return "Não achei nenhum vídeo nesse link.";
        if (e.contains("no space left") || e.contains("enospc")) return "Falta espaço no celular.";
        if (e.contains("resolve") || e.contains("timed out") || e.contains("unreachable") || e.contains("connection")) return "A internet falhou. Confira a conexão e tente de novo.";
        if (e.contains("unavailable") || e.contains("404") || e.contains("removed")) return "Esse vídeo não existe mais ou não está disponível.";
        return "Não consegui com esse link.";
    }
}
