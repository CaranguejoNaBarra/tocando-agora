package io.github.caranguejonabarra.ilha;

import android.content.Context;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import org.vosk.*;

/** Espera alguém dizer "Claude". O nome é reconhecido dentro do celular; o som só vai para o serviço de voz depois disso.
    Só decodifica o começo de cada fala: quem chama diz o nome logo depois de uma pausa, e isso poupa bateria. */
class Escuta {
    static final int FALTA = 0, BAIXANDO = 1, PRONTA = 2, FALHOU = 3;
    static int estado = FALTA, porcento;
    private static final String ZIP = "vosk-model-small-pt-0.3", SOMA = "6e1ce909032e1afa7a88e68a3d628ecafff302bdf195befab308826c395e93b7";
    private static final String[] ONDE = {"https://github.com/caranguejonabarra/tocando-agora/releases/download/ilha/voz-pt.zip", "https://alphacephei.com/vosk/models/" + ZIP + ".zip"};
    private static final String PALAVRAS = "[\"claude\",\"claudia\",\"claudio\",\"claro\",\"clube\",\"logo\",\"a\",\"o\",\"e\",\"é\",\"ei\",\"oi\",\"ok\",\"[unk]\"]"; // as parecidas estão aqui para não virarem "claude"
    private static final Set<String> ANTES = Set.of("ei", "oi", "ok", "e", "é");
    private static final int TAXA = 16000, BLOCO = 1600; // 100 ms

    private final Servico s;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Fio fio;
    private boolean outro; // outro app está gravando
    int vezes;
    private final Object trava = new Object(); // um fio por vez no microfone e no modelo
    private volatile Model modelo; // demora a carregar: fica na memória enquanto a escuta estiver ligada

    Escuta(Servico s) { this.s = s; }

    static File pasta(Context c) { return new File(c.getFilesDir(), "voz/" + ZIP); }
    static boolean quer(Context c) { return Servico.opcoes(c).getBoolean("chama", false); }
    static boolean baixada(Context c) { return pasta(c).isDirectory(); }

    static void baixa(Context x) {
        Context c = x.getApplicationContext();
        if (estado == BAIXANDO) return;
        if (baixada(c)) { estado = PRONTA; avisa(); return; }
        estado = BAIXANDO;
        porcento = 0;
        new Thread(() -> {
            File z = new File(c.getCacheDir(), "voz.zip"), tmp = new File(c.getFilesDir(), "voz.tmp");
            boolean foi = false;
            for (String u : ONDE) {
                try { traz(u, z); apaga(tmp); abre(z, tmp); apaga(new File(c.getFilesDir(), "voz")); foi = tmp.renameTo(new File(c.getFilesDir(), "voz")); if (foi) break; }
                catch (Exception e) { Log.w("Ilha", "escuta: " + e); }
            }
            z.delete();
            apaga(tmp);
            estado = foi ? PRONTA : FALHOU;
            avisa();
        }).start();
    }
    private static void avisa() { new Handler(Looper.getMainLooper()).post(() -> { if (Servico.eu != null) Servico.eu.atualiza(); }); }
    private static void traz(String u, File f) throws Exception {
        HttpURLConnection l = (HttpURLConnection) new URL(u).openConnection();
        l.setConnectTimeout(15000);
        l.setReadTimeout(30000);
        if (l.getResponseCode() != 200) throw new IOException("resposta " + l.getResponseCode());
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        long tudo = Math.max(1, l.getContentLengthLong()), veio = 0;
        try (InputStream i = l.getInputStream(); OutputStream o = new FileOutputStream(f)) {
            byte[] b = new byte[65536];
            for (int n; (n = i.read(b)) > 0; ) { o.write(b, 0, n); m.update(b, 0, n); veio += n; porcento = (int) Math.min(99, veio * 100 / tudo); }
        }
        StringBuilder t = new StringBuilder();
        for (byte b : m.digest()) t.append(String.format("%02x", b));
        if (!t.toString().equals(SOMA)) throw new IOException("arquivo diferente do esperado");
    }
    private static void abre(File z, File para) throws IOException {
        try (ZipInputStream i = new ZipInputStream(new BufferedInputStream(new FileInputStream(z)))) {
            for (ZipEntry e; (e = i.getNextEntry()) != null; ) {
                File f = new File(para, e.getName());
                if (!f.getCanonicalPath().startsWith(para.getCanonicalPath() + "/")) throw new IOException("nome estranho");
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(f)) { i.transferTo(o); }
            }
        }
    }
    private static void apaga(File f) { File[] d = f.listFiles(); if (d != null) for (File x : d) apaga(x); f.delete(); }

    void comeca() {
        AudioManager a = s.getSystemService(AudioManager.class);
        a.registerAudioRecordingCallback(gravando, h);
        a.addOnModeChangedListener(s.getMainExecutor(), chamada);
    }
    void desliga() {
        AudioManager a = s.getSystemService(AudioManager.class);
        a.unregisterAudioRecordingCallback(gravando);
        a.removeOnModeChangedListener(chamada);
        h.removeCallbacksAndMessages(null);
        if (fio != null) { fio.vale = false; fio = null; }
    }
    private final AudioManager.OnModeChangedListener chamada = this::modo;
    private void modo(int m) { s.atualiza(); }
    /** Solta o microfone quando outro app grava, para nunca atrapalhar um áudio ou uma ligação. */
    private final AudioManager.AudioRecordingCallback gravando = new AudioManager.AudioRecordingCallback() {
        @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> l) {
            boolean o = false;
            for (AudioRecordingConfiguration c : l) if (fio == null || c.getClientAudioSessionId() != fio.sessao) o = true;
            if (o != outro) { outro = o; s.atualiza(); }
        }
    };
    /** Liga ou desliga conforme o momento. */
    void confere(boolean livre) {
        boolean liga = livre && !outro && quer(s) && Voz.pode(s) && baixada(s) && s.getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL;
        if (!liga && modelo != null && !quer(s)) new Thread(() -> { synchronized (trava) { if (modelo != null && !quer(s)) { modelo.close(); modelo = null; } } }).start();
        if (liga == (fio != null)) return;
        if (liga) { fio = new Fio(); fio.start(); } else { fio.vale = false; fio = null; }
    }
    boolean anda() { return fio != null && fio.ouvindo; }

    private class Fio extends Thread {
        volatile boolean vale = true, ouvindo;
        volatile int sessao = -1;
        private AudioRecord r;
        private InputStream falso; // só no teste automático
        private long hora;

        Fio() { super("escuta"); }
        private boolean le(short[] b) throws IOException {
            if (falso == null) { for (int n = 0; n < b.length; ) { int k = r.read(b, n, b.length - n); if (k <= 0) return false; n += k; } return true; }
            byte[] x = falso.readNBytes(b.length * 2);
            for (int i = 0; i < b.length; i++) b[i] = i * 2 + 1 < x.length ? (short) (x[i * 2] & 255 | x[i * 2 + 1] << 8) : 0;
            hora = Math.max(hora + 100, SystemClock.uptimeMillis() - 1000);
            SystemClock.sleep(Math.max(0, hora - SystemClock.uptimeMillis()));
            return true;
        }
        @Override public void run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            synchronized (trava) { trabalha(); }
        }
        private void trabalha() {
            if (!vale) return;
            Recognizer q = null;
            try {
                LibVosk.setLogLevel(LogLevel.WARNINGS);
                if (modelo == null) modelo = new Model(pasta(s).getPath());
                q = new Recognizer(modelo, TAXA, PALAVRAS);
                if (!vale) return;
                r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(TAXA, AudioRecord.getMinBufferSize(TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)));
                sessao = r.getAudioSessionId();
                r.startRecording();
                r.read(new short[BLOCO], 0, BLOCO); // só depois do primeiro som o Android sabe dizer se ele está chegando
                AudioRecordingConfiguration g = r.getActiveRecordingConfiguration();
                Log.i("Ilha", "escuta: no ar, calada=" + (g == null ? "?" : g.isClientSilenced()));
                String t = Settings.Global.getString(s.getContentResolver(), "ilha_escuta");
                if (t != null && t.startsWith("http://10.0.2.2:")) falso = new URL(t).openStream();
                ouvindo = true;
                espera(q);
            } catch (IOException | RuntimeException | UnsatisfiedLinkError e) {
                Log.w("Ilha", "escuta: " + e);
                if (vale) h.postDelayed(() -> { if (fio == this) { fio = null; s.atualiza(); } }, 10000); // tenta de novo daqui a pouco
            } finally {
                ouvindo = false;
                if (r != null) r.release();
                if (q != null) q.close();
                try { if (falso != null) falso.close(); } catch (IOException e) { /* acabou mesmo */ }
            }
        }
        private void espera(Recognizer q) throws IOException {
            ArrayDeque<short[]> antes = new ArrayDeque<>();
            List<short[]> fala = null;
            float piso = 60;
            int calado = 0;
            boolean decide = false, visto = false;
            while (vale) {
                short[] b = new short[BLOCO];
                if (!le(b)) throw new IOException("o microfone parou");
                double soma = 0;
                for (short x : b) soma += x * (double) x;
                float forte = (float) Math.sqrt(soma / b.length);
                piso = Math.max(20, forte < piso * 3 ? Math.min(forte, piso * 1.03f) : piso * 1.01f); // o barulho do lugar
                boolean alto = forte > Math.max(piso * 3, 90);
                antes.add(b);
                if (antes.size() > 5) antes.poll();
                int novos = 1;
                if (fala == null) {
                    if (!alto) continue;
                    fala = new ArrayList<>(antes);
                    novos = fala.size();
                    calado = 0;
                    decide = true;
                    visto = false;
                    q.reset();
                } else if (decide) fala.add(b);
                calado = alto ? 0 : calado + 1;
                if (decide) {
                    for (short[] x : fala.subList(fala.size() - novos, fala.size())) q.acceptWaveForm(x, x.length);
                    boolean nome = chamou(q.getPartialResult(), "partial");
                    if (nome && visto) { entrega(fala); return; } // duas vezes seguidas, para não ir num palpite
                    visto = nome;
                    if (fala.size() >= 28) decide = false; // passou do começo da frase: espera a próxima pausa
                }
                if (calado >= 4) {
                    if (decide && chamou(q.getFinalResult(), "text")) { entrega(fala); return; }
                    fala = null;
                }
            }
        }
        private boolean chamou(String j, String campo) {
            try {
                for (String p : new JSONObject(j).optString(campo).trim().split("\\s+")) if (!ANTES.contains(p)) return p.equals("claude");
            } catch (JSONException e) { /* sem palavra nenhuma */ }
            return false;
        }
        /** Passa a frase desde o começo para o serviço de voz, e continua com o que ainda está sendo dito. */
        private void entrega(List<short[]> fala) throws IOException {
            ParcelFileDescriptor[] c = ParcelFileDescriptor.createPipe();
            Som som = new Som(c[0]);
            h.post(() -> { vezes++; if (vale && fio == this) s.chamou(som); else som.fecha(); });
            try (OutputStream o = new ParcelFileDescriptor.AutoCloseOutputStream(c[1])) {
                for (short[] x : fala) som.foi += manda(o, x);
                for (int i = 0; i < 150 && !som.fim; i++) { short[] b = new short[BLOCO]; if (!le(b)) break; som.foi += manda(o, b); }
            } catch (IOException e) { /* o serviço de voz já ouviu o que precisava */ }
        }
        private int manda(OutputStream o, short[] x) throws IOException {
            byte[] b = new byte[x.length * 2];
            for (int i = 0; i < x.length; i++) { b[i * 2] = (byte) x[i]; b[i * 2 + 1] = (byte) (x[i] >> 8); }
            o.write(b);
            return b.length;
        }
    }
    /** O som que o serviço de voz lê, começando no nome. */
    static class Som {
        final ParcelFileDescriptor lado;
        volatile boolean fim;
        volatile int foi;
        Som(ParcelFileDescriptor l) { lado = l; }
        /** Se ninguém tira nada do cano, ele entope em 64 KB: aí o serviço ignorou este som e abriu o microfone por conta própria. */
        boolean usado() { return foi > 70000; }
        void fecha() { fim = true; try { lado.close(); } catch (IOException e) { /* já estava */ } }
    }
}
