package teste.tocador;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioFormat;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import android.util.Log;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;

/** Só para teste: grava frases com as vozes em português do celular virtual e vê se o reconhecedor aceita som gravado. */
public class Vozes extends Activity {
    private static final String[] FRASES = {
        "Claude, que horas são agora em Tóquio?", "Claude, me conta uma piada curta.", "Claude.", "Ei Claude, qual a capital da Austrália?", "Clóde, quanto é quinze vezes doze?", "Cláudi, como faz arroz soltinho?", "Clôud, quem descobriu o Brasil?",
        "A Cláudia chegou agora do trabalho e trouxe pão.", "O Cláudio vai jogar bola no sábado.", "Claro que eu vou, quando você quiser.", "Está tudo claudicando, quando a gente for eu levo o áudio.", "Logo que der eu te ligo, pode deixar.", "O clube abriu as inscrições na quarta e fecha no domingo.",
        "Hoje de manhã eu acordei cedo, fui para a praia, o mar estava calmo e a água gelada. Depois tomei café com a minha família e voltei para casa. À tarde choveu bastante e a gente ficou vendo filme.",
        "Eu quero saber quanto custa o ingresso, porque o pessoal da escola está querendo ir junto no fim de semana. Se for caro demais, a gente deixa para o mês que vem."};
    private TextToSpeech t;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent().hasExtra("ouve")) { ouve(getIntent().getStringExtra("ouve")); return; }
        t = new TextToSpeech(this, r -> {
            t.setLanguage(new Locale("pt", "BR"));
            List<Voice> v = new ArrayList<>();
            for (Voice x : t.getVoices()) if (x.getLocale().getLanguage().equals("pt") && x.getLocale().getCountry().equals("BR")) v.add(x);
            v.sort(Comparator.comparing(Voice::isNetworkConnectionRequired).thenComparing(Voice::getName));
            Log.i("Vozes", "vozes " + v);
            int[] n = {0};
            t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String i) { }
                @Override public void onDone(String i) { Log.i("Vozes", "fez " + i); if (--n[0] == 0) Log.i("Vozes", "ACABOU"); }
                @Override public void onError(String i) { Log.i("Vozes", "errou " + i); if (--n[0] == 0) Log.i("Vozes", "ACABOU"); }
            });
            for (int k = 0; k < Math.min(6, v.size()); k++) { t.setVoice(v.get(k)); for (int i = 0; i < FRASES.length; i++) { n[0]++; String nome = "v" + k + "-f" + (i < 10 ? "0" : "") + i; t.synthesizeToFile(FRASES[i], null, new File(getExternalFilesDir(null), nome + ".wav"), nome); } }
        });
    }
    private void ouve(String nome) {
        try {
            byte[] w = Files.readAllBytes(new File(getExternalFilesDir(null), nome).toPath());
            int taxa = ByteBuffer.wrap(w).order(ByteOrder.LITTLE_ENDIAN).getInt(24);
            ParcelFileDescriptor[] c = ParcelFileDescriptor.createPipe();
            SpeechRecognizer r = SpeechRecognizer.createSpeechRecognizer(this);
            r.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle b) { Log.i("Vozes", "pronto"); } public void onBeginningOfSpeech() { Log.i("Vozes", "comecou"); } public void onRmsChanged(float f) { } public void onBufferReceived(byte[] b) { } public void onEndOfSpeech() { Log.i("Vozes", "fim da fala"); } public void onEvent(int i, Bundle b) { }
                public void onError(int e) { Log.i("Vozes", "OUVIU erro " + e); }
                public void onResults(Bundle b) { Log.i("Vozes", "OUVIU " + b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)); }
                public void onPartialResults(Bundle b) { Log.i("Vozes", "parcial " + b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)); }
            });
            r.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, c[0]).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, taxa).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1));
            new Thread(() -> { try (OutputStream o = new ParcelFileDescriptor.AutoCloseOutputStream(c[1])) { for (int i = 44; i < w.length; i += taxa / 5) { o.write(w, i, Math.min(taxa / 5, w.length - i)); Thread.sleep(100); } byte[] z = new byte[taxa / 5]; for (int i = 0; i < 20; i++) { o.write(z); Thread.sleep(100); } Log.i("Vozes", "mandou tudo"); } catch (Exception e) { Log.i("Vozes", "cano: " + e); } }).start();
        } catch (IOException e) { Log.i("Vozes", "OUVIU " + e); }
    }
}
