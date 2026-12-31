package io.github.caranguejonabarra.baixa;

import android.content.*;
import android.provider.Settings;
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

    private static File bin(Context c) { return new File(c.getNoBackupFilesDir(), "youtubedl-android/yt-dlp/yt-dlp"); }
    private static File pronto(Context c) { return new File(c.getNoBackupFilesDir(), "yt-dlp-novo"); }
    private static SharedPreferences guarda(Context c) { return c.getSharedPreferences("motor", Context.MODE_PRIVATE); }

    /** Deixa o yt-dlp pronto para rodar. Nada aqui usa a internet, para nunca segurar a busca. */
    private static synchronized void prepara(Context c) throws Exception {
        SharedPreferences s = guarda(c);
        File bin = bin(c);
        long app = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        if (usando == 0 && s.getLong("app", 0) != app) { // app novo traz um yt-dlp mais novo que o guardado
            bin.delete();
            pronto(c).delete();
            s.edit().putLong("app", app).remove("versao").remove("quando").apply();
        }
        YoutubeDL.getInstance().init(c);
        if (!bin.exists()) YoutubeDL.getInstance().init_ytdlp(c, bin.getParentFile());
        FFmpeg.getInstance().init(c);
        if (usando == 0 && pronto(c).exists()) Files.move(pronto(c).toPath(), bin.toPath(), StandardCopyOption.REPLACE_EXISTING);
        usando++;
    }
    private static boolean atualizando;
    /** Os sites mudam toda hora. Sem o yt-dlp em dia, os downloads param de funcionar. Baixa em segundo plano e vale da próxima busca em diante. */
    static void atualiza(Context c) {
        SharedPreferences s = guarda(c);
        long passou = System.currentTimeMillis() - s.getLong("quando", 0);
        if (passou >= 0 && passou < 12 * HORA) return;
        synchronized (Motor.class) { if (atualizando) return; atualizando = true; }
        new Thread(() -> {
            try {
                // outro endereço só pode ser posto por cabo, no teste automático
                String casa = Settings.Global.getString(c.getContentResolver(), "baixa_casa");
                if (casa == null || casa.isEmpty()) casa = CASA;
                HttpURLConnection h = liga(casa + "latest", false);
                String onde = h.getHeaderField("Location"), v = onde == null ? "" : onde.substring(onde.lastIndexOf('/') + 1);
                h.disconnect();
                if (!v.matches("[\\d.]+")) throw new IOException("sem versao: " + h.getResponseCode());
                if (!v.equals(s.getString("versao", ""))) traz(c, casa + "download/" + v + "/");
                s.edit().putString("versao", v).putLong("quando", System.currentTimeMillis()).apply();
                Log.i("BaixaVideo", "yt-dlp " + v);
            } catch (Exception e) { Log.w("BaixaVideo", "nao atualizou: " + e); } // segue com o que tem
            finally { synchronized (Motor.class) { atualizando = false; } }
        }).start();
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
    private static void traz(Context c, String de) throws Exception {
        File novo = new File(c.getCacheDir(), "yt-dlp-baixando");
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        try (InputStream i = new DigestInputStream(liga(de + "yt-dlp", true).getInputStream(), m)) { Files.copy(i, novo.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        StringBuilder soma = new StringBuilder();
        for (byte b : m.digest()) soma.append(String.format("%02x", b));
        try (InputStream i = liga(de + "SHA2-256SUMS", true).getInputStream()) {
            if (!Arrays.asList(new String(i.readAllBytes(), "UTF-8").split("\n")).contains(soma + "  yt-dlp")) { novo.delete(); throw new IOException("arquivo veio diferente"); }
        }
        synchronized (Motor.class) { Files.move(novo.toPath(), pronto(c).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
    }

    /** O yt-dlp só lê plugins de uma pasta de verdade, então copia de dentro do app. */
    private static File plugins(Context c) throws IOException {
        String onde = "navegador/yt_dlp_plugins/extractor/navegador.py";
        File pasta = new File(c.getNoBackupFilesDir(), "plugins"), f = new File(pasta, onde);
        f.getParentFile().mkdirs();
        try (InputStream i = c.getAssets().open("plugins/" + onde)) { Files.copy(i, f.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        return pasta;
    }
    /** Como foi cada tentativa, para aparecer embaixo do erro. */
    static volatile String historico = "";

    interface Linha { void le(float porcento, String linha); }
    /** Roda o yt-dlp. O YouTube às vezes recusa por engano e aceita logo depois, então insiste antes de desistir. */
    static String roda(Context c, String link, File info, Map<String, String> opcoes, String processo, Consumer<String> diz, Linha l) throws Exception {
        boolean yt = youtube(link), procura = l == null;
        int demorou = 0;
        historico = "";
        for (int vez = info == null ? 0 : -1; ; vez++) {
            prepara(c);
            boolean[] estourou = {false};
            Timer relogio = new Timer(true);
            long comeco = System.currentTimeMillis();
            try {
                YoutubeDLRequest r = new YoutubeDLRequest(vez < 0 ? Collections.emptyList() : Collections.singletonList(link));
                if (vez < 0) r.addOption("--load-info-json", info.getPath());
                r.addOption("--no-playlist").addOption("--playlist-items", "1:20").addOption("--socket-timeout", "15").addOption("--no-warnings");
                r.addOption("--cache-dir", new File(c.getCacheDir(), "yt-dlp").getPath()); // guarda o que já decifrou do YouTube
                if (vez > 0) r.addOption("-4");
                if (yt) r.addOption("--plugin-dirs", plugins(c).getPath()).addOption("--extractor-args", Navegador.argumentos(c));
                // o YouTube recusa cada um destes jeitos de vez em quando; pedindo juntos, basta um responder (o embedded só vai até 360p)
                if (yt) r.addOption("--extractor-args", "youtube:player_client=" + (vez > 2 ? "mweb,web_embedded" : "tv_samsung,visionos,web_embedded"));
                for (Map.Entry<String, String> o : opcoes.entrySet()) if (o.getValue() == null) r.addOption(o.getKey()); else r.addOption(o.getKey(), o.getValue());
                // só a busca tem limite de tempo; um download grande pode demorar mesmo
                if (procura) relogio.schedule(new TimerTask() { public void run() { estourou[0] = true; YoutubeDL.getInstance().destroyProcessById(processo); } }, vez == 0 ? 60_000 : 90_000);
                return YoutubeDL.getInstance().execute(r, processo, (p, falta, linha) -> { if (l != null) l.le(p, linha); return kotlin.Unit.INSTANCE; }).getOut();
            } catch (YoutubeDLException | YoutubeDL.CanceledException e) {
                if (!estourou[0] && e instanceof YoutubeDL.CanceledException) throw e;
                String que = "tentativa " + vez + ", " + (System.currentTimeMillis() - comeco) / 1000 + "s: " + (estourou[0] ? "demorou demais" : erro(e));
                Log.w("BaixaVideo", que);
                historico += que.substring(0, Math.min(110, que.length())) + "\n";
                if (estourou[0] && ++demorou > 1) throw new IOException("timed out");
                // -1: o link guardado venceu, procura de novo. Depois, só insiste se o site recusou.
                if (vez >= 0 && !estourou[0] && (vez > 2 || !(yt ? insiste(e) : robo(erro(e).toLowerCase(Locale.ROOT))))) throw e;
                if (vez > 2) throw new IOException("timed out");
                if (vez >= 0) { diz.accept("Tentando de outro jeito…"); Thread.sleep(1500); }
            } finally { relogio.cancel(); solta(); }
        }
    }
    private static Video le(String link, String s) throws Exception { return new Video(link, s.substring(Math.max(0, s.indexOf('{')))); }
    private static boolean youtube(String link) { return link.matches("(?i)https?://([\\w-]+\\.)*(youtube(-nocookie)?\\.com|youtu\\.be)/.*"); }
    static Video procura(Context c, String link, String processo, Consumer<String> diz) throws Exception {
        diz.accept("Procurando o vídeo…");
        Log.i("BaixaVideo", "busca comecou");
        String s = roda(c, link, null, Collections.singletonMap("-J", null), processo, diz, null);
        Video v = le(link, s);
        if (youtube(link) && v.quantos == 1 && v.maior() <= 360) try { // respondeu só o jeito de 360p; os outros costumam aceitar em seguida
            diz.accept("Procurando em qualidade melhor…");
            Video m = le(link, roda(c, link, null, Collections.singletonMap("-J", null), processo, diz, null));
            if (m.maior() > v.maior()) return m;
        } catch (Exception e) { Log.w("BaixaVideo", "sem qualidade melhor: " + erro(e)); }
        return v;
    }

    /** O YouTube inventa motivos diferentes para a mesma recusa; só não adianta insistir nestes. */
    private static boolean insiste(Throwable t) {
        String e = erro(t).toLowerCase(Locale.ROOT);
        return !(e.contains("private video") || e.contains("drm") || e.contains("resolve") || e.contains("no space") || e.contains("members") || e.contains("confirm your age"));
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
        if (e.contains("resolve") || e.contains("timed out") || e.contains("unreachable") || e.contains("connection")) return "A internet falhou ou está muito lenta. Confira a conexão e tente de novo.";
        if (e.contains("unavailable") || e.contains("available") || e.contains("404") || e.contains("removed")) return "Esse vídeo não existe mais ou não está disponível.";
        return "Não consegui com esse link.";
    }
}
