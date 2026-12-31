package teste.tocador;

import android.app.Activity;
import android.graphics.*;
import android.content.Intent;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.util.Log;

/** Finge que toca uma música: abre uma sessão de mídia e anota no log os botões que recebe. */
public class Toca extends Activity {
    private MediaSession s;
    private int faixa = 1;
    private AudioTrack som;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        som = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(44100).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(88200).build();
        som.write(new short[44100], 0, 44100);
        som.setLoopPoints(0, 44100, -1);
        s = new MediaSession(this, "teste");
        s.setCallback(new MediaSession.Callback() {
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
            .setState(toca ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 62000, toca ? 1 : 0).build());
        if (toca) som.play(); else som.pause();
        if (getIntent().getBooleanExtra("calado", false)) return; // como o Spotify com os avisos desligados
        sendBroadcast(new Intent("com.spotify.music.metadatachanged").putExtra("track", "Maré cheia de nome bem comprido, faixa " + faixa).putExtra("artist", "Os Caranguejos").putExtra("length", 201000));
        sendBroadcast(new Intent("com.spotify.music.playbackstatechanged").putExtra("playing", toca).putExtra("playbackPosition", 62000));
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) Log.i("Tocador", "toque");
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onDestroy() { s.release(); super.onDestroy(); }
}
