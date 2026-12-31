package io.github.caranguejonabarra.ilha;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.media.*;
import android.os.*;
import android.util.Log;
import android.view.KeyEvent;
import java.util.List;

/** O Spotify avisa os outros apps do que está tocando (se a pessoa ligar isso nele). Dos demais, só dá para saber que há música. */
class Musica extends BroadcastReceiver {
    static final String SPOTIFY = "com.spotify.music";
    private static final long GUARDA = 60000; // quanto tempo uma música pausada continua na ilha
    private final Context c;
    private final Runnable mudou;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AudioManager a;
    private boolean doSpotify, spotifyToca, som, visivel;
    private String faixa, quem;
    private long tempo, posicao, em;

    String nome, artista;
    Bitmap capa;
    int cor = Color.WHITE;
    long duracao;

    Musica(Context c, Runnable mudou) { this.c = c; this.mudou = mudou; a = c.getSystemService(AudioManager.class); }

    private final Runnable parou = () -> { som = false; confere(); }, comecou = () -> { som = true; confere(); }, venceu = () -> { visivel = false; mostra(); };
    private final AudioManager.AudioPlaybackCallback ouve = new AudioManager.AudioPlaybackCallback() {
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) {
            boolean ha = false;
            for (AudioPlaybackConfiguration x : l) {
                AudioAttributes t = x.getAudioAttributes();
                ha |= t.getUsage() == AudioAttributes.USAGE_MEDIA && t.getContentType() == AudioAttributes.CONTENT_TYPE_MUSIC;
            }
            h.removeCallbacks(parou);
            h.removeCallbacks(comecou);
            // a folga evita piscar na troca de faixa e em sons curtinhos
            if (ha != som) h.postDelayed(ha ? comecou : parou, 1500);
        }
    };

    void liga() {
        IntentFilter f = new IntentFilter(SPOTIFY + ".metadatachanged");
        f.addAction(SPOTIFY + ".playbackstatechanged");
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(this, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(this, f);
        a.registerAudioPlaybackCallback(ouve, h);
        ouve.onPlaybackConfigChanged(a.getActivePlaybackConfigurations());
    }
    void desliga() { c.unregisterReceiver(this); a.unregisterAudioPlaybackCallback(ouve); h.removeCallbacksAndMessages(null); }

    @Override public void onReceive(Context x, Intent i) {
        String t = i.getStringExtra("track");
        if (t != null && !t.isEmpty()) {
            faixa = t;
            quem = i.getStringExtra("artist");
            tempo = i.getIntExtra("length", 0);
            if (tempo < 3600) tempo *= 1000; // a documentação diz segundos, o app manda milissegundos
        }
        if (faixa == null) return;
        if (i.hasExtra("playing")) spotifyToca = i.getBooleanExtra("playing", false);
        posicao = i.getIntExtra("playbackPosition", 0);
        em = SystemClock.elapsedRealtime();
        if (!doSpotify) { doSpotify = true; Servico.opcoes(c).edit().putBoolean("spotify", true).apply(); }
        // o som de verdade demora a aparecer na lista; até lá vale a palavra do Spotify
        if (spotifyToca && !som) { som = true; h.removeCallbacks(parou); h.postDelayed(() -> ouve.onPlaybackConfigChanged(a.getActivePlaybackConfigurations()), 3000); }
        confere();
    }

    private void confere() {
        // o Spotify fechou sem avisar
        if (!som && spotifyToca) { posicao = posicao(); em = SystemClock.elapsedRealtime(); spotifyToca = false; }
        h.removeCallbacks(venceu);
        if (tocando()) visivel = true; else if (visivel) h.postDelayed(venceu, GUARDA);
        mostra();
    }
    private void mostra() {
        boolean dele = faixa != null && (spotifyToca || !som);
        nome = !visivel ? null : dele ? faixa : "Música tocando";
        artista = dele && quem != null ? quem : "";
        duracao = dele ? tempo : 0;
        if (dele && capa == null) { capa = icone(); cor = capa == null ? Color.WHITE : 0xff4be08a; }
        else if (!dele) { capa = null; cor = Color.WHITE; }
        mudou.run();
    }
    /** A capa do disco exigiria internet ou acesso a notificações; fica o ícone do Spotify. */
    private Bitmap icone() {
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(SPOTIFY);
            Bitmap b = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 192, 192);
            d.draw(new Canvas(b));
            return b;
        } catch (Exception e) { return null; }
    }

    boolean tem() { return visivel; }
    boolean tocando() { return som; }
    long posicao() {
        long p = posicao + (spotifyToca ? SystemClock.elapsedRealtime() - em : 0);
        return Math.max(0, Math.min(p, tempo));
    }
    /** Os mesmos botões de um fone de ouvido: vão para o app que tocou por último. */
    private void tecla(int k) {
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k));
    }
    void alterna() { tecla(tocando() ? KeyEvent.KEYCODE_MEDIA_PAUSE : KeyEvent.KEYCODE_MEDIA_PLAY); }
    void proxima() { tecla(KeyEvent.KEYCODE_MEDIA_NEXT); }
    void anterior() { tecla(KeyEvent.KEYCODE_MEDIA_PREVIOUS); }
    boolean abre() {
        Intent i = duracao > 0 ? c.getPackageManager().getLaunchIntentForPackage(SPOTIFY) : null;
        if (i == null) return false;
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { Log.w("Ilha", "não abriu o Spotify: " + e); }
        return true;
    }
}
