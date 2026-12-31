package io.github.caranguejonabarra.ilha;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import android.speech.tts.*;
import android.util.Log;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Pergunta ao Claude, mostra a resposta na ilha e lê em voz alta. Usa a chave da própria pessoa, que só fica neste celular. */
class Chat {
    static final int PARADO = 0, PENSANDO = 1, FALANDO = 2, LENDO = 3; // LENDO: sem voz, dá tempo de ler na tela
    private static final String MODELO = "claude-haiku-5-5"; // o mais barato
    private static final long ESQUECE = 5 * 60000; // depois disso a próxima pergunta começa outra conversa
    private final Servico s;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<String[]> conversa = new ArrayList<>();
    private long ultima;
    private int estado, vez;
    String resposta = "";
    private TextToSpeech voz;
    private boolean vozPronta, falou;
    private AudioFocusRequest foco;

    Chat(Servico s) { this.s = s; }

    private static SharedPreferences cofre(Context c) { return c.getSharedPreferences("claude", Context.MODE_PRIVATE); }
    /** O endereço só pode ser trocado por cabo, no teste automático, e aí a chave de verdade não é usada. */
    private static String teste(Context c) { String t = Settings.Global.getString(c.getContentResolver(), "ilha_api"); return t != null && t.startsWith("http://10.0.2.2:") ? t : null; }
    static String chave(Context c) { return teste(c) != null ? "teste" : cofre(c).getString("chave", ""); }
    static boolean guardada(Context c) { return !cofre(c).getString("chave", "").isEmpty(); }
    static void guarda(Context c, String k) { cofre(c).edit().putString("chave", k).apply(); }
    static boolean tem(Context c) { return !chave(c).isEmpty(); }

    int estado() { return estado; }
    boolean ocupado() { return estado != PARADO; }
    boolean falou() { return falou; }

    private static HttpURLConnection liga(Context c, String caminho, String chave) throws IOException {
        String t = teste(c);
        HttpURLConnection l = (HttpURLConnection) new URL((t != null ? t : "https://api.anthropic.com") + caminho).openConnection();
        l.setConnectTimeout(10000);
        l.setReadTimeout(30000);
        l.setRequestProperty("x-api-key", chave);
        l.setRequestProperty("anthropic-version", "2026-10-21");
        l.setRequestProperty("content-type", "application/json");
        return l;
    }
    /** Vê se a chave vale sem gastar nada: só pede a lista de modelos. Responde null se deu certo. */
    static void confere(Context c, String chave, java.util.function.Consumer<String> fim) {
        new Thread(() -> {
            String e;
            try { int r = liga(c, "/v1/models", chave).getResponseCode(); e = r == 200 ? null : explica(r); }
            catch (IOException | RuntimeException x) { e = "Sem internet para conferir a chave"; }
            String f = e;
            new Handler(Looper.getMainLooper()).post(() -> fim.accept(f));
        }).start();
    }
    private static String explica(int r) {
        return switch (r) {
            case 401, 403 -> "A chave do Claude não foi aceita. Confira nos ajustes da Ilha.";
            case 402 -> "Acabou o crédito da chave do Claude.";
            case 429 -> "Muitas perguntas agora, ou chegou no limite de gasto da chave. Tente daqui a pouco.";
            case 500, 503, 504, 529 -> "O Claude está ocupado agora. Tente de novo.";
            default -> "O Claude não respondeu (erro " + r + ").";
        };
    }

    void pergunta(String t) {
        para();
        if (SystemClock.elapsedRealtime() - ultima > ESQUECE) conversa.clear();
        ultima = SystemClock.elapsedRealtime();
        int n = vez;
        estado = PENSANDO;
        resposta = "Pensando…";
        falou = false;
        ligaVoz();
        String chave = chave(s);
        List<String[]> antes = new ArrayList<>(conversa);
        new Thread(() -> {
            String r = null, erro = null;
            try {
                HttpURLConnection l = liga(s, "/v1/messages", chave);
                l.setDoOutput(true);
                try (OutputStream o = l.getOutputStream()) { o.write(pedido(antes, t).getBytes(StandardCharsets.UTF_8)); }
                int c = l.getResponseCode();
                if (c != 200) { Log.w("Ilha", "claude: " + c); erro = explica(c); }
                else try (InputStream i = l.getInputStream()) { r = le(new String(i.readAllBytes(), StandardCharsets.UTF_8)); }
                if (c == 200 && r.isEmpty()) erro = "O Claude não quis responder essa.";
            } catch (JSONException e) { erro = "Não entendi a resposta do Claude."; }
            catch (IOException | RuntimeException e) { Log.w("Ilha", "claude: " + e.getClass().getSimpleName()); erro = "Sem internet para falar com o Claude."; }
            String rr = r, ee = erro;
            h.post(() -> {
                if (n != vez) return; // a pessoa já fechou ou perguntou outra coisa
                if (ee == null) { conversa.add(new String[]{t, rr}); if (conversa.size() > 6) conversa.remove(0); ultima = SystemClock.elapsedRealtime(); }
                resposta = ee == null ? rr : ee;
                diz();
            });
        }).start();
        s.atualiza();
    }
    private static JSONObject fala(String quem, String t) throws JSONException { return new JSONObject().put("role", quem).put("content", t); }
    private static String pedido(List<String[]> antes, String t) throws JSONException {
        JSONArray m = new JSONArray();
        for (String[] a : antes) m.put(fala("user", a[0])).put(fala("assistant", a[1]));
        m.put(fala("user", t));
        String agora = new SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy, HH:mm", new Locale("pt", "BR")).format(new Date());
        return new JSONObject().put("model", MODELO).put("max_tokens", 500).put("messages", m)
            .put("thinking", new JSONObject().put("type", "disabled")).put("output_config", new JSONObject().put("effort", "low")) // responder rápido
            .put("system", "Você é o Claude, respondendo por voz no celular da pessoa. Responda em português do Brasil, em uma a três frases curtas, do jeito que se fala. "
                + "A resposta é lida em voz alta: não use listas, markdown, emoji nem links. "
                + "A pergunta veio de um reconhecedor de voz e pode ter palavras trocadas: responda ao que a pessoa provavelmente quis dizer. "
                + "Você não tem internet e não controla o celular; se a pergunta depender disso, diga isso em uma frase. Agora são: " + agora + ".").toString();
    }
    private static String le(String j) throws JSONException {
        JSONObject o = new JSONObject(j);
        if ("refusal".equals(o.optString("stop_reason"))) return "";
        StringBuilder b = new StringBuilder();
        JSONArray c = o.getJSONArray("content");
        for (int i = 0; i < c.length(); i++) if ("text".equals(c.getJSONObject(i).optString("type"))) b.append(c.getJSONObject(i).getString("text"));
        return b.toString().trim();
    }

    /** O motor de voz demora a acordar: liga junto com a pergunta, para já estar pronto quando a resposta chegar. */
    private void ligaVoz() {
        if (voz != null || !Servico.opcoes(s).getBoolean("com_voz", true)) return;
        TextToSpeech[] v = new TextToSpeech[1];
        voz = v[0] = new TextToSpeech(s, r -> h.post(() -> {
            if (voz != v[0] || voz == null) return;
            int l = r == TextToSpeech.SUCCESS ? voz.setLanguage(new Locale("pt", "BR")) : TextToSpeech.ERROR;
            vozPronta = l >= TextToSpeech.LANG_AVAILABLE;
            Log.i("Ilha", "voz da resposta: " + l);
            if (!vozPronta) { voz.shutdown(); voz = null; } // tenta outra vez na próxima
            else voz.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String i) { h.post(() -> { if (i.equals("" + vez)) falou = true; }); }
                @Override public void onDone(String i) { h.post(() -> { if (i.equals("" + vez)) acaba(700); }); }
                @Override public void onError(String i) { h.post(() -> { if (i.equals("" + vez)) paraLer(); }); }
            });
        }));
    }
    private void diz() {
        if (voz != null && !vozPronta) { int n = vez; long ate = SystemClock.uptimeMillis() + 3000; estado = FALANDO; s.atualiza(); espera(n, ate); return; }
        if (voz == null || !Servico.opcoes(s).getBoolean("com_voz", true)) { paraLer(); return; }
        AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(a).setOnAudioFocusChangeListener(x -> {}).build();
        s.getSystemService(AudioManager.class).requestAudioFocus(foco); // a música abaixa enquanto ele fala
        voz.setAudioAttributes(a);
        estado = FALANDO;
        if (voz.speak(resposta, TextToSpeech.QUEUE_FLUSH, null, "" + vez) != TextToSpeech.SUCCESS) paraLer();
        else h.postDelayed(fim, 90000); // se o motor de voz travar, a ilha não fica aberta para sempre
        s.atualiza();
    }
    private void espera(int n, long ate) {
        h.postDelayed(() -> { if (n != vez) return; if (voz == null || vozPronta) diz(); else if (SystemClock.uptimeMillis() > ate) paraLer(); else espera(n, ate); }, 100);
    }
    private void paraLer() { soltaFoco(); estado = LENDO; acaba(3000 + 60L * resposta.length()); s.atualiza(); }
    private final Runnable fim = this::fecha;
    private void fecha() { if (ocupado()) s.fecha(); }
    private void acaba(long em) { h.removeCallbacks(fim); h.postDelayed(fim, em); }
    private void soltaFoco() { if (foco != null) { s.getSystemService(AudioManager.class).abandonAudioFocusRequest(foco); foco = null; } }

    /** Cala e esquece o que estava a caminho. */
    void para() {
        vez++;
        h.removeCallbacks(fim);
        if (estado == PARADO) return;
        estado = PARADO;
        if (voz != null) voz.stop();
        soltaFoco();
    }
    void desliga() { para(); h.removeCallbacksAndMessages(null); if (voz != null) { voz.shutdown(); voz = null; vozPronta = false; } }
}
