package teste.tocador;

import android.app.Activity;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.util.Log;

/** Finge que toca uma música: abre uma sessão de mídia e anota no log os botões que recebe. */
public class Toca extends Activity {
    private MediaSession s;
    private int faixa = 1;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = new MediaSession(this, "teste");
        s.setCallback(new MediaSession.Callback() {
            @Override public void onCustomAction(String a, Bundle b) { Log.i("Tocador", "extra " + a); }
            @Override public void onPlayFromSearch(String q, Bundle b) { Log.i("Tocador", "busca " + q); if (!surdo) procura(q); }
            @Override public void onSeekTo(long p) { Log.i("Tocador", "foi para " + p); }
            @Override public void onPlay() { Log.i("Tocador", "play"); estado(true); }
            @Override public void onPause() { Log.i("Tocador", "pause"); estado(false); }
            @Override public void onSkipToNext() { Log.i("Tocador", "next"); faixa++; musica(); estado(true); }
            @Override public void onSkipToPrevious() { Log.i("Tocador", "prev"); faixa--; musica(); estado(true); }
        });
        musica();
        estado(true);
        s.setActive(true);
        if (PEDE.equals(getIntent().getAction())) { Log.i("Tocador", "aberto com " + getIntent().getStringExtra("query")); procura(getIntent().getStringExtra("query")); }
    }
    private static final String PEDE = "android.media.action.MEDIA_PLAY_FROM_SEARCH";
    private boolean surdo; // não obedece à busca pela sessão, só à que abre o app
    private String achou;
    private void procura(String q) { achou = q; musica(); estado(true); }
    /** Com "video", vira um player sem faixa seguinte e sem capa. */
    private boolean video;
    @Override protected void onNewIntent(android.content.Intent i) { super.onNewIntent(i); Log.i("Tocador", getPackageName() + " chamado"); if (i.getBooleanExtra("cheia", false)) getWindow().getInsetsController().hide(android.view.WindowInsets.Type.statusBars()); else getWindow().getInsetsController().show(android.view.WindowInsets.Type.statusBars()); surdo = i.getBooleanExtra("surdo", false); if (PEDE.equals(i.getAction())) { Log.i("Tocador", "aberto com " + i.getStringExtra("query")); procura(i.getStringExtra("query")); return; } video = i.getBooleanExtra("video", false); musica(); estado(true); }
    private void musica() {
        if (video) { s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Vídeo de surfe").putLong(MediaMetadata.METADATA_KEY_DURATION, 201000).build()); return; }
        Bitmap c = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(c);
        k.drawColor(0xffe0457b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xffffd21f);
        k.drawCircle(150, 170, 90, p);
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, achou != null ? achou : getPackageName().contains("spotify") ? "Concha" : "Maré cheia de nome bem comprido, faixa " + faixa)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Os Caranguejos").putLong(MediaMetadata.METADATA_KEY_DURATION, 201000)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, c).build());
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { if (e.getActionMasked() == 0) Log.i("Tocador", "dedo " + (int) e.getRawX() + " " + (int) e.getRawY()); return super.dispatchTouchEvent(e); }
    private void estado(boolean toca) {
        Log.i("Tocador", getPackageName() + " toca=" + toca + " video=" + video + " tela=" + hashCode());
        if (video) { s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SEEK_TO).setState(toca ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 62000, toca ? 1 : 0).build()); return; }
        s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
            .addCustomAction("aleatorio", "Aleatório", android.R.drawable.ic_menu_sort_by_size).addCustomAction("curtir", "Curtir", android.R.drawable.btn_star_big_on)
            .setState(toca ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 62000, toca ? 1 : 0).build());
    }
    @Override protected void onDestroy() { Log.i("Tocador", getPackageName() + " fechou " + hashCode()); s.release(); super.onDestroy(); }
}
