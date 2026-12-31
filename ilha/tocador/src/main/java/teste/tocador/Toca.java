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
            @Override public void onSeekTo(long p) { Log.i("Tocador", "foi para " + p); }
            @Override public void onPlay() { Log.i("Tocador", "play"); estado(true); }
            @Override public void onPause() { Log.i("Tocador", "pause"); estado(false); }
            @Override public void onSkipToNext() { Log.i("Tocador", "next"); faixa++; musica(); estado(true); }
            @Override public void onSkipToPrevious() { Log.i("Tocador", "prev"); faixa--; musica(); estado(true); }
        });
        musica();
        estado(true);
        s.setActive(true);
    }
    private void musica() {
        Bitmap c = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(c);
        k.drawColor(0xffe0457b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xffffd21f);
        k.drawCircle(150, 170, 90, p);
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Maré cheia de nome bem comprido, faixa " + faixa)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Os Caranguejos").putLong(MediaMetadata.METADATA_KEY_DURATION, 201000)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, c).build());
    }
    private void estado(boolean toca) {
        s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
            .addCustomAction("aleatorio", "Aleatório", android.R.drawable.ic_menu_sort_by_size).addCustomAction("curtir", "Curtir", android.R.drawable.btn_star_big_on)
            .setState(toca ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 62000, toca ? 1 : 0).build());
    }
    @Override protected void onDestroy() { s.release(); super.onDestroy(); }
}
