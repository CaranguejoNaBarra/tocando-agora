package io.github.caranguejonabarra.ilha;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.*;
import android.util.Log;
import java.util.List;
import java.util.regex.*;

/** Escuta uma frase, depois do toque no microfone ou de alguém dizer "Claude". Quem transforma a voz em texto é o serviço de voz do próprio celular. */
class Voz implements RecognitionListener {
    interface Ouve { void parcial(String t); void fim(String t); void falhou(String porque); void altura(float a); void chamado(String t); }
    private static final Pattern CHAMA = Pattern.compile("^\\s*(?:(?:ok|okay|ei|oi|hey)[ ,]+)?(claude|claudi|claud|clode|cloud|google)\\b[\\s,.:!]*(.*)$", Pattern.CASE_INSENSITIVE);
    private final Context c;
    private final Ouve o;
    private SpeechRecognizer r;
    private Escuta.Som som;      // quando chamaram pelo nome: a frase desde o começo
    private boolean nome;        // o serviço de voz também ouviu o nome
    private String ultimo = "";

    Voz(Context c, Ouve o) { this.c = c; this.o = o; }
    boolean ouvindo() { return r != null; }
    static boolean pode(Context c) { return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED; }

    void comeca() { comeca(null); }
    void comeca(Escuta.Som x) {
        para();
        som = x;
        nome = false;
        ultimo = "";
        String t = Settings.Global.getString(c.getContentResolver(), "ilha_voz"); // só existe no teste automático
        if (t != null && som == null) { o.fim(t); return; }
        if (!SpeechRecognizer.isRecognitionAvailable(c)) { o.falhou("Este celular não tem serviço de voz"); return; }
        r = SpeechRecognizer.createSpeechRecognizer(c);
        r.setRecognitionListener(this);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, new java.util.ArrayList<>(List.of("Claude")));
        if (som != null) i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, som.lado).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1);
        r.startListening(i);
    }
    void para() { if (som != null) { som.fecha(); som = null; } if (r == null) return; SpeechRecognizer x = r; r = null; x.setRecognitionListener(null); x.destroy(); }

    /** "Claude, me ajuda com isso" vira {"claude", "me ajuda com isso"}; sem chamar ninguém, o primeiro vem null. */
    static String[] quem(String t) {
        Matcher m = CHAMA.matcher(t);
        if (!m.matches() || m.group(2).isBlank()) return new String[]{null, t.trim()};
        return new String[]{m.group(1).equalsIgnoreCase("google") ? "google" : "claude", m.group(2).trim()};
    }
    // o serviço de voz escreve o nome de muitos jeitos: Cloud, iCloud, Clode...
    private static final Pattern PARECIDO = Pattern.compile("^\\s*(?:(?:ok|okay|ei|oi|hey|e|é)[ ,]+)?(?:i?cl|kl|gl)\\p{L}*[\\s,.:!?]*(.*)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Terminou a frase de quem chamou pelo nome: "" quando só disse o nome, null quando era outra conversa. */
    private String chamado(String t) {
        boolean usou = som != null && som.usado();
        Matcher m = PARECIDO.matcher(t);
        if (m.matches()) return m.group(1).trim();
        return nome || !usou || t.isBlank() ? t.trim() : null;
    }
    private static String melhor(Bundle b) { List<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return l == null || l.isEmpty() ? "" : l.get(0); }

    @Override public void onPartialResults(Bundle b) { String t = melhor(b); if (r == null || t.isBlank()) return; ultimo = t; if (PARECIDO.matcher(t).matches()) nome = true; Matcher m = PARECIDO.matcher(t); o.parcial(som != null && m.matches() ? m.group(1) : t); }
    @Override public void onResults(Bundle b) { if (r == null) return; String t = melhor(b); if (t.isBlank()) t = ultimo; // com som gravado, o resultado final pode vir vazio
        if (som != null) { String c = chamado(t); para(); o.chamado(c); return; }
        para(); if (t.isBlank()) o.falhou("Não entendi. Tente de novo"); else o.fim(t); }
    @Override public void onError(int e) {
        if (r == null) return;
        Log.i("Ilha", "voz: erro " + e);
        if (som != null && (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) { String c = chamado(ultimo); para(); o.chamado(c); return; }
        para();
        o.falhou(switch (e) {
            case SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não entendi. Tente de novo";
            case SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "Sem internet para ouvir";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "O microfone não foi liberado";
            default -> "O microfone falhou. Tente de novo";
        });
    }
    @Override public void onRmsChanged(float db) { if (r != null) o.altura(Math.max(0, Math.min(1, db / 10))); }
    @Override public void onReadyForSpeech(Bundle b) { Log.i("Ilha", "voz: ouvindo"); }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { if (som != null) som.fim = true; /* com som gravado, ele só responde quando o som acaba */ }
    @Override public void onEvent(int t, Bundle b) { }
}
