package io.github.caranguejonabarra.ilha;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.*;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.util.Log;
import java.util.*;

/** Acompanha o que está tocando em qualquer app que use os controles de mídia do Android. */
class Musica {
    private static final String SPOTIFY = "com.spotify.music";
    private static final long GUARDA = 600000; // pausada fica enquanto o player existir; se ele fechar, ainda fica dez minutos
    private final Context c;
    private final Runnable mudou;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final MediaSessionManager m;
    private final List<MediaController> todos = new ArrayList<>();
    private MediaController atual;
    private MediaSession.Token escolhida; // a pessoa trocou de player no botão
    private final Set<MediaSession.Token> tocavam = new HashSet<>();
    private final Map<String, android.graphics.drawable.Drawable> icones = new HashMap<>();
    private boolean ligada;
    private long fechou;
    private boolean orfa; // o player fechou, mas a última música continua à mostra
    private Bitmap origem;

    String nome, artista;
    Bitmap capa;
    int cor = Color.WHITE;
    long duracao;

    Musica(Context c, Runnable mudou) { this.c = c; this.mudou = mudou; m = c.getSystemService(MediaSessionManager.class); }

    private final MediaController.Callback ouve = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { escolhe(); }
        @Override public void onMetadataChanged(MediaMetadata d) { escolhe(); }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener lista = this::troca;
    private final Runnable venceu = this::escolhe;

    void liga() {
        if (ligada) return;
        ComponentName o = new ComponentName(c, Ouvinte.class);
        try {
            m.addOnActiveSessionsChangedListener(lista, o, h);
            ligada = true;
            troca(m.getActiveSessions(o));
        } catch (SecurityException e) { Log.i("Ilha", "ainda sem acesso à música"); }
    }
    void desliga() {
        if (ligada) m.removeOnActiveSessionsChangedListener(lista);
        ligada = false;
        troca(null);
    }

    private void troca(List<MediaController> l) {
        for (MediaController x : todos) x.unregisterCallback(ouve);
        todos.clear();
        if (l != null) todos.addAll(l);
        for (MediaController x : todos) x.registerCallback(ouve, h);
        escolhe();
    }
    private static boolean toca(MediaController x) {
        PlaybackState s = x == null ? null : x.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }
    private static String texto(MediaMetadata d, String... chaves) {
        for (String k : chaves) { CharSequence t = d.getText(k); if (t != null && t.length() > 0) return t.toString(); }
        return "";
    }
    private static String titulo(MediaController x) { MediaMetadata d = x.getMetadata(); return d == null ? "" : texto(d, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE); }
    private static boolean pausado(MediaController x) { PlaybackState s = x.getPlaybackState(); return s != null && s.getState() == PlaybackState.STATE_PAUSED && !titulo(x).isEmpty(); }
    private static boolean mesmo(MediaController a, MediaController b) { return a != null && b != null && a.getSessionToken().equals(b.getSessionToken()); }
    private String app(String p) { try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(p, 0)).toString(); } catch (Exception e) { return "Mídia"; } }
    private android.graphics.drawable.Drawable icone(MediaController x) {
        if (x == null) return null;
        android.graphics.drawable.Drawable d = icones.computeIfAbsent(x.getPackageName(), p -> { try { return c.getPackageManager().getApplicationIcon(p); } catch (Exception e) { return null; } });
        return d == null || d.getConstantState() == null ? d : d.getConstantState().newDrawable().mutate(); // cada lugar da tela com a sua cópia, senão um muda o tamanho do outro
    }
    /** O app que está na ilha. */
    android.graphics.drawable.Drawable icone() { return icone(atual); }
    String player() { return atual == null ? null : atual.getPackageName(); }

    /** O próximo player da fila, tocando ou pausado, para o botão de trocar. */
    private MediaController outro() {
        List<MediaController> l = new ArrayList<>();
        for (MediaController x : todos) if (toca(x) || pausado(x) || mesmo(x, atual)) l.add(x);
        int i = 0;
        while (i < l.size() && !mesmo(l.get(i), atual)) i++;
        if (l.size() < 2 && i < l.size()) return null;
        return l.isEmpty() ? null : l.get((i + 1) % l.size());
    }
    android.graphics.drawable.Drawable iconeOutro() { return icone(outro()); }
    String nomeOutro() { MediaController x = outro(); return x == null ? "" : app(x.getPackageName()); }
    void troca() { MediaController x = outro(); if (x != null) { escolhida = x.getSessionToken(); escolhe(); } }

    /** O Spotify tocando ganha de todos; depois quem mais estiver tocando; se ninguém toca, fica o último. A troca feita no botão vale até outro player começar. */
    private void escolhe() {
        h.removeCallbacks(venceu);
        MediaController novo = null;
        Set<MediaSession.Token> tocam = new HashSet<>();
        for (MediaController x : todos) if (toca(x)) {
            tocam.add(x.getSessionToken());
            if (!tocavam.contains(x.getSessionToken()) && !x.getSessionToken().equals(escolhida)) escolhida = null;
            // se dois tocam juntos, fica no que já estava
            if (novo == null || x.getPackageName().equals(SPOTIFY) || (mesmo(x, atual) && !novo.getPackageName().equals(SPOTIFY))) novo = x;
        }
        tocavam.clear();
        tocavam.addAll(tocam);
        if (escolhida != null) {
            MediaController e = null;
            for (MediaController x : todos) if (x.getSessionToken().equals(escolhida)) e = x;
            if (e == null) escolhida = null; else novo = e;
        }
        if (novo == null && atual != null) {
            for (MediaController x : todos) if (mesmo(x, atual)) novo = x;
            if (novo == null) {
                if (!orfa) { orfa = true; fechou = SystemClock.elapsedRealtime(); }
                long resta = fechou + GUARDA - SystemClock.elapsedRealtime();
                if (resta > 0) { h.postDelayed(venceu, resta); mudou.run(); return; }
            }
        }
        orfa = false;
        atual = novo;
        if (novo == null) { nome = artista = null; origem = capa = null; cor = Color.WHITE; }
        else {
            MediaMetadata d = novo.getMetadata();
            if (d == null) d = new MediaMetadata.Builder().build();
            nome = titulo(novo);
            if (nome.isEmpty()) nome = app(novo.getPackageName()); // vídeo de site, por exemplo, pode vir sem nome
            artista = texto(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
            duracao = d.getLong(MediaMetadata.METADATA_KEY_DURATION);
            Bitmap b = d.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (b == null) b = d.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (b == null) b = d.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            if (b == null || origem == null || !b.sameAs(origem)) { origem = b; capa = quadrada(b); cor = cor(capa); }
        }
        mudou.run();
    }

    private static Bitmap quadrada(Bitmap b) {
        if (b == null) return null;
        if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false);
        if (b == null) return null;
        int l = Math.min(b.getWidth(), b.getHeight()), t = Math.min(l, 256);
        Bitmap s = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888);
        int x = (b.getWidth() - l) / 2, y = (b.getHeight() - l) / 2;
        new Canvas(s).drawBitmap(b, new Rect(x, y, x + l, y + l), new Rect(0, 0, t, t), new Paint(Paint.FILTER_BITMAP_FLAG));
        return s;
    }
    /** A cor mais viva da capa, clareada para aparecer no preto. */
    private static int cor(Bitmap b) {
        if (b == null) return Color.WHITE;
        float[] v = new float[3], melhor = {0, 0, 1};
        for (int y = 8; y < b.getHeight(); y += 16) for (int x = 8; x < b.getWidth(); x += 16) {
            Color.colorToHSV(b.getPixel(x, y), v);
            if (v[1] * v[2] > melhor[1]) { melhor[0] = v[0]; melhor[1] = v[1] * v[2]; }
        }
        return melhor[1] < .2f ? Color.WHITE : Color.HSVToColor(new float[]{melhor[0], Math.min(melhor[1], .65f), 1});
    }

    boolean tem() { return atual != null; }
    boolean tocando() { return !orfa && toca(atual); }

    /** Botões que o próprio player oferece, como o aleatório e o curtir do Spotify. */
    List<PlaybackState.CustomAction> extras() {
        PlaybackState s = atual == null || orfa ? null : atual.getPlaybackState();
        return s == null ? List.of() : s.getCustomActions();
    }
    android.graphics.drawable.Drawable icone(PlaybackState.CustomAction a) {
        try { return c.getPackageManager().getResourcesForApplication(atual.getPackageName()).getDrawable(a.getIcon(), null); } catch (Exception e) { return null; }
    }
    void extra(PlaybackState.CustomAction a) { if (atual != null) atual.getTransportControls().sendCustomAction(a, a.getExtras()); }
    /** Sem player à vista, vale o botão de um fone de ouvido: acorda o app que tocou por último. */
    private boolean tecla(int k) {
        if (atual != null && !orfa) return false;
        android.media.AudioManager a = c.getSystemService(android.media.AudioManager.class);
        a.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, k));
        a.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, k));
        return true;
    }
    long posicao() {
        PlaybackState s = atual == null ? null : atual.getPlaybackState();
        if (s == null) return 0;
        long p = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0) p += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        return Math.max(0, duracao > 0 ? Math.min(p, duracao) : p);
    }
    void alterna() { if (!tecla(android.view.KeyEvent.KEYCODE_MEDIA_PLAY)) { if (tocando()) atual.getTransportControls().pause(); else atual.getTransportControls().play(); } }
    private boolean faz(long acao) { PlaybackState s = atual == null || orfa ? null : atual.getPlaybackState(); return s != null && (s.getActions() & acao) != 0; }
    /** Vídeo e podcast costumam não ter faixa seguinte: aí os botões pulam dez segundos. */
    boolean pula() { return !faz(PlaybackState.ACTION_SKIP_TO_NEXT) && !faz(PlaybackState.ACTION_SKIP_TO_PREVIOUS) && faz(PlaybackState.ACTION_SEEK_TO); }
    void proxima() { if (pula()) { vai(duracao > 0 ? Math.min(duracao, posicao() + 10000) : posicao() + 10000); return; } if (!tecla(android.view.KeyEvent.KEYCODE_MEDIA_NEXT)) atual.getTransportControls().skipToNext(); }
    void anterior() { if (pula()) { vai(Math.max(0, posicao() - 10000)); return; } if (!tecla(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)) atual.getTransportControls().skipToPrevious(); }
    void vai(long p) { if (atual != null) atual.getTransportControls().seekTo(p); }

    private final Set<MediaSession.Token> calados = new HashSet<>(); // o que estava tocando quando a pessoa começou a falar
    private android.media.AudioFocusRequest foco;
    boolean calada() { return foco != null; }
    /** Para o som do celular enquanto a pessoa fala e o Claude responde. */
    void cala() {
        if (foco != null) return;
        for (MediaController x : todos) if (toca(x)) { calados.add(x.getSessionToken()); x.getTransportControls().pause(); }
        // quem não tem controles de mídia, como um jogo ou um vídeo de rede social, para por aqui
        foco = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setOnAudioFocusChangeListener(x -> {}, h)
            .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()).build();
        c.getSystemService(android.media.AudioManager.class).requestAudioFocus(foco);
        Log.i("Ilha", "som: calou " + calados.size());
    }
    /** Devolve o som; só volta a tocar o que foi parado aqui. */
    void solta(boolean volta) {
        if (foco == null) return;
        c.getSystemService(android.media.AudioManager.class).abandonAudioFocusRequest(foco);
        foco = null;
        if (volta) for (MediaController x : todos) if (calados.contains(x.getSessionToken()) && !toca(x)) x.getTransportControls().play();
        calados.clear();
        Log.i("Ilha", "som: soltou, volta=" + volta);
    }
    void continua() { solta(true); h.postDelayed(() -> { if (!tocando()) alterna(); }, 600); }

    private MediaController spotify() { for (MediaController x : todos) if (x.getPackageName().equals(SPOTIFY)) return x; return null; }
    private int procura;
    /** Pede direto ao Spotify, sem abrir nada. Se ele estiver fechado ou não obedecer, abre o app já com a busca. */
    void toca(String q) {
        int n = ++procura;
        MediaController x = spotify();
        if (x == null) { abreBusca(q); return; }
        String antes = titulo(x);
        x.getTransportControls().playFromSearch(q, foco());
        Log.i("Ilha", "spotify: pediu na sessão");
        confere(n, q, antes, SystemClock.uptimeMillis() + 4000);
    }
    private void confere(int n, String q, String antes, long ate) {
        h.postDelayed(() -> {
            if (n != procura) return;
            MediaController x = spotify();
            if (toca(x) && !titulo(x).equals(antes)) { Log.i("Ilha", "spotify: tocou"); return; }
            if (SystemClock.uptimeMillis() > ate) abreBusca(q); else confere(n, q, antes, ate);
        }, 300);
    }
    private static Bundle foco() { Bundle b = new Bundle(); b.putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"); return b; }
    private void abreBusca(String q) {
        Log.i("Ilha", "spotify: abriu a busca");
        Intent[] l = {new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtras(foco()).putExtra(android.app.SearchManager.QUERY, q),
            new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("spotify:search:" + android.net.Uri.encode(q)))};
        for (Intent i : l) try { c.startActivity(i.setPackage(SPOTIFY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (RuntimeException e) { Log.i("Ilha", "spotify: " + e); }
        android.widget.Toast.makeText(c, "Não achei o Spotify neste celular", android.widget.Toast.LENGTH_SHORT).show();
    }

    void abre() {
        if (atual == null) return;
        PendingIntent p = atual.getSessionActivity();
        try {
            if (p != null) {
                ActivityOptions o = ActivityOptions.makeBasic();
                if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                p.send(c, 0, null, null, null, null, o.toBundle());
                return;
            }
            Intent i = c.getPackageManager().getLaunchIntentForPackage(atual.getPackageName());
            if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (PendingIntent.CanceledException | RuntimeException e) { Log.w("Ilha", "não abriu o player: " + e); }
    }
}
