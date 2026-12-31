package io.github.caranguejonabarra.ilha;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;
import java.io.*;

/** Mantém a ilha na tela e decide o que ela mostra. */
public class Servico extends Service {
    static Servico eu;
    static SharedPreferences opcoes(Context c) { return c.getSharedPreferences("opcoes", MODE_PRIVATE); }

    static boolean podeLigar(Context c) { return Settings.canDrawOverlays(c) && opcoes(c).getBoolean("ligada", true); }
    /** Liga ou desliga conforme a permissão e a chave da tela de ajustes. */
    static void acerta(Context c) {
        Intent i = new Intent(c, Servico.class);
        try { if (!podeLigar(c)) c.stopService(i); else if (eu == null) c.startForegroundService(i); } catch (RuntimeException e) { Log.w("Ilha", "não ligou: " + e); }
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    Musica musica;
    Tempo tempo;
    int carga;
    private Ilha ilha;
    private WindowManager.LayoutParams p;
    private Bitmap ultimaCapa;
    private boolean aberta, aviso, alarme, acesa = true, deitada;
    private MediaPlayer som;
    private PowerManager.WakeLock luz;

    private final Runnable some = this::fecha, tiraAviso = () -> { aviso = false; atualiza(); }, cala = this::silencio;
    private final Runnable passo = new Runnable() {
        @Override public void run() {
            if (tempo.venceu()) { acabou(); return; }
            ilha.relogios();
            agenda();
        }
    };

    private final BroadcastReceiver sistema = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            Log.i("Ilha", "aviso " + i.getAction() + " " + i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1));
            switch (String.valueOf(i.getAction())) {
                case Intent.ACTION_BATTERY_CHANGED -> carga = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                case Intent.ACTION_POWER_CONNECTED -> avisaCarga();
                case Intent.ACTION_POWER_DISCONNECTED -> { h.removeCallbacks(tiraAviso); tiraAviso.run(); }
                case Intent.ACTION_SCREEN_OFF -> { acesa = false; if (alarme) silencio(); aberta = false; atualiza(); }
                case Intent.ACTION_SCREEN_ON -> { acesa = true; atualiza(); }
            }
        }
    };

    @Override public int onStartCommand(Intent i, int flags, int id) {
        notifica();
        if (i != null && "parar".equals(i.getAction())) silencio();
        if (!podeLigar(this)) stopSelf();
        return START_STICKY;
    }
    /** O Android exige um aviso fixo; quando o timer acaba, é nele que dá para parar com o celular bloqueado. */
    private void notifica() {
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("ilha", "Ilha ligada", NotificationManager.IMPORTANCE_MIN));
        NotificationChannel t = new NotificationChannel("timer", "Fim do timer", NotificationManager.IMPORTANCE_HIGH);
        t.setSound(null, null); // o som é tocado aqui
        m.createNotificationChannel(t);
        // desbloqueado, o botão está na própria ilha, e o aviso só taparia ela
        boolean grita = alarme && getSystemService(KeyguardManager.class).isKeyguardLocked();
        Notification.Builder b = new Notification.Builder(this, grita ? "timer" : "ilha").setSmallIcon(R.drawable.nota).setContentTitle(alarme ? "Acabou o tempo" : "Ilha ligada")
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Tela.class), PendingIntent.FLAG_IMMUTABLE));
        if (alarme) b.setCategory(Notification.CATEGORY_ALARM).addAction(new Notification.Action.Builder(null, "Parar",
            PendingIntent.getService(this, 2, new Intent(this, Servico.class).setAction("parar"), PendingIntent.FLAG_IMMUTABLE)).build());
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(1, b.build());
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        notifica();
        if (!podeLigar(this)) { stopSelf(); return; }
        tempo = new Tempo(this);
        musica = new Musica(this, this::atualiza);
        ilha = new Ilha(this);
        ilha.setVisibility(View.GONE);
        acesa = getSystemService(PowerManager.class).isInteractive();
        p = new WindowManager.LayoutParams(1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setFitInsetsTypes(0);
        p.setTitle("Ilha");
        if (Build.VERSION.SDK_INT >= 34) p.setCanPlayMoveAnimation(false);
        getSystemService(WindowManager.class).addView(ilha, p);
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        for (String a : new String[]{Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON}) f.addAction(a);
        registerReceiver(sistema, f);
        eu = this;
        mede();
        musica.liga();
        if (tempo.venceu()) acabou();
        Log.i("Ilha", "ilha no ar");
    }
    /** Encaixa a janela no pedaço da tela que a ilha está usando. */
    void janela(Rect r) {
        p.x = r.left; p.y = r.top; p.width = r.width(); p.height = r.height();
        if (ilha != null && ilha.isAttachedToWindow()) getSystemService(WindowManager.class).updateViewLayout(ilha, p);
    }
    @Override public void onDestroy() { desmonta(); super.onDestroy(); }
    private void desmonta() {
        if (ilha == null) return;
        eu = null;
        silencio();
        h.removeCallbacksAndMessages(null);
        musica.desliga();
        h.removeCallbacksAndMessages(null);
        unregisterReceiver(sistema);
        getSystemService(WindowManager.class).removeViewImmediate(ilha);
        ilha = null;
    }

    void mede() {
        if (ilha == null) return;
        Rect tela = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        deitada = tela.width() > tela.height();
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        float barra = id > 0 ? getResources().getDimensionPixelSize(id) : 28 * getResources().getDisplayMetrics().density;
        SharedPreferences o = opcoes(this);
        ilha.mede(tela.width(), barra, o.getInt("largura", 0), o.getInt("altura", 0), o.getInt("topo", 0));
        atualiza();
    }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); aberta = aberta && alarme; mede(); }

    void atualiza() {
        if (ilha == null) return;
        if (musica.capa != ultimaCapa) { ultimaCapa = musica.capa; ilha.capaNova(); }
        int e = deitada && !alarme ? Ilha.ESCONDIDA : aberta ? Ilha.ABERTA : aviso ? Ilha.AVISO : musica.tem() || tempo.tem() ? Ilha.ATIVA
            : opcoes(this).getBoolean("parada", false) ? Ilha.PARADA : Ilha.ESCONDIDA;
        ilha.vai(e);
        agenda();
    }
    /** Só redesenha enquanto há algo mexendo e a tela está acesa, para não gastar bateria. */
    private void agenda() {
        h.removeCallbacks(passo);
        int e = ilha.estado();
        if (!acesa || e == Ilha.ESCONDIDA) return;
        boolean ondas = e == Ilha.ATIVA && musica.tocando() && !tempo.tem();
        if (ondas) h.postDelayed(passo, 66);
        else if ((tempo.tem() && !tempo.pausado()) || (e == Ilha.ABERTA && musica.tocando())) h.postDelayed(passo, 250);
    }

    void abre() { aberta = true; h.removeCallbacks(tiraAviso); aviso = false; atualiza(); adia(); }
    void fecha() { if (alarme) return; h.removeCallbacks(some); aberta = false; atualiza(); }
    /** Fecha sozinha se ninguém mexer. */
    void adia() { h.removeCallbacks(some); h.postDelayed(some, 8000); }
    void ajustes() { startActivity(new Intent(this, Tela.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }

    void avisaCarga() {
        carga = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if (aberta) return;
        aviso = true;
        h.removeCallbacks(tiraAviso);
        h.postDelayed(tiraAviso, 4000);
        atualiza();
    }

    boolean tocandoAlarme() { return alarme; }
    private void acabou() {
        tempo.cancela();
        if (alarme) return;
        alarme = aberta = true;
        aviso = false;
        h.removeCallbacks(some);
        h.removeCallbacks(tiraAviso);
        try { // acende a tela para dar para ver e parar
            luz = getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "ilha:timer");
            luz.acquire(60000);
        } catch (RuntimeException e) { Log.w("Ilha", "não acendeu a tela: " + e); }
        AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        android.net.Uri u = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        for (android.net.Uri x : new android.net.Uri[]{u, RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE)}) {
            if (x == null) continue;
            som = new MediaPlayer();
            try { som.setAudioAttributes(a); som.setDataSource(this, x); som.setLooping(true); som.prepare(); som.start(); break; }
            catch (IOException | RuntimeException e) { Log.w("Ilha", "sem som: " + e); som.release(); som = null; }
        }
        getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 500, 500}, 0), a);
        h.postDelayed(cala, 60000);
        notifica();
        atualiza();
    }
    void silencio() {
        h.removeCallbacks(cala);
        if (!alarme) return;
        alarme = aberta = false;
        if (som != null) { som.release(); som = null; }
        getSystemService(Vibrator.class).cancel();
        if (luz != null && luz.isHeld()) luz.release();
        luz = null;
        if (eu != null) notifica();
        atualiza();
    }

    /** O despertador do Android chama aqui quando o timer vence, mesmo com o celular dormindo. */
    public static class Despertou extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (eu == null) acerta(c); else if (eu.tempo.venceu()) eu.acabou(); }
    }
    /** Volta sozinha depois que o celular reinicia ou o app é atualizado. */
    public static class Inicio extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (podeLigar(c)) acerta(c); }
    }

    @Override protected void dump(FileDescriptor f, PrintWriter p, String[] a) { if (ilha != null) ilha.conta(p); }
}
