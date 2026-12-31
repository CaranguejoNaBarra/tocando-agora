package io.github.caranguejonabarra.ilha;

import android.accessibilityservice.AccessibilityService;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.display.DisplayManager;
import android.media.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;
import java.io.*;

/** Mantém a ilha na tela e decide o que ela mostra. É de acessibilidade só porque o Android exige isso para desenhar na barra de status. */
public class Servico extends AccessibilityService {
    static Servico eu;
    static SharedPreferences opcoes(Context c) { return c.getSharedPreferences("opcoes", MODE_PRIVATE); }

    private final Handler h = new Handler(Looper.getMainLooper());
    Musica musica;
    Tempo tempo;
    Cronometro crono;
    boolean acesaLanterna;
    private String luzTraseira;
    private boolean oculta; // escondida um instante para não sair no print
    int carga;
    private int cargaAntes = -1;
    int avisoTipo;            // o que a pílula está avisando
    String avisoTexto = "";
    Avisos.Msg recado;
    boolean escreve;          // o teclado está aberto para um campo da ilha
    private PowerManager.WakeLock vigilia; // segura a tela acesa
    private Ilha ilha;
    private WindowManager.LayoutParams p;
    private View escudo, faixa; // atrás da ilha: o que segura os toques com ela aberta, e o preto por cima da barra do Android
    private boolean viuBarra, preta;
    private boolean cheia;      // o app da frente escondeu a barra do Android
    private Bitmap ultimaCapa;
    private boolean aberta, aviso, alarme, acesa = true, deitada;
    private MediaPlayer som;
    private PowerManager.WakeLock luz;

    private final Runnable some = this::fecha, tiraAviso = () -> { aviso = false; atualiza(); }, destrancou = this::atualiza, cala = this::silencio;
    private final Runnable passo = new Runnable() {
        @Override public void run() {
            if (tempo.venceu()) { acabou(); return; }
            ilha.relogios();
            agenda();
        }
    };

    private final BroadcastReceiver sistema = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            switch (String.valueOf(i.getAction())) {
                case Intent.ACTION_BATTERY_CHANGED -> {
                    int antes = cargaAntes;
                    cargaAntes = carga = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                    boolean ligada = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
                    if (antes < 0 || !opcoes(c).getBoolean("com_bateria", true)) break;
                    if (!ligada && antes > 20 && carga <= 20) avisa(Ilha.BATERIA, "Bateria", 6000);
                    else if (ligada && antes < 100 && carga == 100) avisa(Ilha.BATERIA, "Completa", 6000);
                    else if (ligada && antes < 80 && carga >= 80) avisa(Ilha.BATERIA, "Já deu 80%", 6000);
                }
                case Intent.ACTION_POWER_CONNECTED -> { if (opcoes(c).getBoolean("com_carga", true)) avisaCarga(); }
                case Intent.ACTION_POWER_DISCONNECTED -> { h.removeCallbacks(tiraAviso); tiraAviso.run(); }
                case Intent.ACTION_SCREEN_OFF -> { acesa = false; naoApaga(false); if (alarme) silencio(); aberta = false; atualiza(); }
                case Intent.ACTION_USER_PRESENT -> atualiza();
                case Intent.ACTION_SCREEN_ON -> { acesa = true; atualiza(); Atualiza.procura(c, false); }
            }
        }
    };

    @Override protected void onServiceConnected() {
        if (ilha != null) return;
        tempo = new Tempo(this);
        crono = new Cronometro(opcoes(this));
        musica = new Musica(this, this::atualiza);
        ilha = new Ilha(this);
        ilha.setVisibility(View.GONE);
        acesa = getSystemService(PowerManager.class).isInteractive();
        p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, (int) (460 * getResources().getDisplayMetrics().density),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setFitInsetsTypes(0);
        p.setTitle("Ilha");
        // as de trás entram antes: a última janela a entrar fica na frente
        faixa = atras(true);
        faixa.setOnApplyWindowInsetsListener((v, i) -> {
            boolean ve = i.isVisible(WindowInsets.Type.statusBars()), c = viuBarra && !ve; // antes do primeiro aviso de verdade o Android diz que a barra não está
            Log.i("Ilha", "barra do Android: " + ve);
            viuBarra |= ve;
            if (c != cheia) { cheia = c; h.post(this::atualiza); }
            return i;
        });
        escudo = atras(false);
        escudo.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) fecha(); return true; });
        getSystemService(WindowManager.class).addView(ilha, p);
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        for (String a : new String[]{Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT}) f.addAction(a);
        registerReceiver(sistema, f);
        eu = this;
        mede();
        musica.liga();
        CameraManager k = getSystemService(CameraManager.class);
        try {
            for (String i : k.getCameraIdList()) if (Boolean.TRUE.equals(k.getCameraCharacteristics(i).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { luzTraseira = i; break; }
        } catch (CameraAccessException | RuntimeException e) { Log.w("Ilha", "lanterna: " + e); }
        k.registerTorchCallback(flash, h);
        getSystemService(AudioManager.class).registerAudioDeviceCallback(fones, h);
        Atualiza.procura(this, false);
        if (tempo.venceu()) acabou();
        Log.i("Ilha", "ilha no ar");
    }
    @Override public boolean onUnbind(Intent i) { desmonta(); return false; }
    @Override public void onDestroy() { desmonta(); super.onDestroy(); }
    private void desmonta() {
        if (ilha == null) return;
        eu = null;
        silencio();
        h.removeCallbacksAndMessages(null);
        musica.desliga();
        getSystemService(AudioManager.class).unregisterAudioDeviceCallback(fones);
        if (vigilia != null) { vigilia.release(); vigilia = null; }
        escreve = false;
        getSystemService(CameraManager.class).unregisterTorchCallback(flash);
        h.removeCallbacksAndMessages(null);
        unregisterReceiver(sistema);
        for (View v : new View[]{ilha, escudo, faixa}) getSystemService(WindowManager.class).removeViewImmediate(v);
        escudo = faixa = null;
        ilha = null;
    }

    private View atras(boolean barra) {
        View v = new View(this);
        int alto = WindowManager.LayoutParams.MATCH_PARENT;
        if (barra) alto = getSystemService(WindowManager.class).getMaximumWindowMetrics().getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, alto, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | (barra ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0), PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        l.setFitInsetsTypes(0);
        l.setTitle(barra ? "Ilha faixa" : "Ilha escudo");
        v.setVisibility(View.GONE);
        getSystemService(WindowManager.class).addView(v, l);
        return v;
    }
    boolean escudo() { return escudo != null && escudo.getVisibility() == View.VISIBLE; }
    boolean faixa() { return faixa != null && preta; }
    private final Runnable baixa = () -> { if (escudo != null) escudo.setVisibility(View.GONE); };
    /** Com a ilha aberta, nenhum toque chega ao celular. Ao fechar, ainda segura um instante, para o fim do gesto não abrir nada.
        Digitando ele sai, senão cobriria o teclado; e no alarme do timer também, para não travar o celular. */
    private void protege(boolean sim, boolean ja) {
        h.removeCallbacks(baixa);
        if (sim) escudo.setVisibility(View.VISIBLE); else if (ja) baixa.run(); else if (escudo()) h.postDelayed(baixa, 450);
    }

    /** A janela nasce sem receber toque: até a área da pílula ser informada, ela seguraria os toques de meia tela. */
    void tocavel() {
        if (ilha == null || (p.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0) return;
        h.postDelayed(() -> {
            if (ilha == null) return;
            p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            getSystemService(WindowManager.class).updateViewLayout(ilha, p);
        }, 300);
    }

    void mede() {
        if (ilha == null) return;
        Rect tela = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds(), camera = null;
        deitada = tela.width() > tela.height();
        DisplayCutout d = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getCutout();
        if (d != null && !deitada) camera = d.getBoundingRectTop();
        SharedPreferences o = opcoes(this);
        ilha.mede(tela.width(), camera, o.getInt("largura", 0), o.getInt("altura", 0), o.getInt("topo", 0));
        atualiza();
    }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); aberta = aberta && alarme; mede(); }

    void atualiza() {
        if (ilha == null) return;
        if (musica.capa != ultimaCapa) { ultimaCapa = musica.capa; ilha.capaNova(); }
        boolean toca = musica.tem() && opcoes(this).getBoolean("com_musica", true);
        // fora da tela de bloqueio; só o timer que acabou aparece lá, senão não teria como parar o som
        h.removeCallbacks(destrancou);
        boolean trancada = !alarme && (!acesa || getSystemService(KeyguardManager.class).isKeyguardLocked());
        if (trancada) { aberta = aviso = false; if (acesa) h.postDelayed(destrancou, 400); }
        int e = trancada || (deitada && !alarme) || oculta ? Ilha.ESCONDIDA : aberta ? Ilha.ABERTA : aviso ? Ilha.AVISO : toca || tempo.tem() || crono.tem() ? Ilha.ATIVA
            : opcoes(this).getBoolean("parada", true) ? Ilha.PARADA : Ilha.ESCONDIDA;
        if (escreve && e != Ilha.ABERTA) teclado(false);
        if (e != Ilha.ABERTA) ilha.calaVoz();
        protege(e == Ilha.ABERTA && !alarme && !escreve, trancada || escreve || alarme);
        boolean quer = opcoes(this).getBoolean("faixa", false) || android.provider.Settings.Global.getInt(getContentResolver(), "ilha_faixa", 0) == 1; // o segundo é do teste automático
        preta = quer && !trancada && !deitada && !cheia && !oculta;
        // ligada, ela fica sempre na tela, às vezes transparente: só assim continua sabendo quando um app entra em tela cheia
        faixa.setBackgroundColor(preta ? Color.BLACK : Color.TRANSPARENT);
        faixa.setVisibility(quer ? View.VISIBLE : View.GONE);
        ilha.vai(e);
        if (trancada) ilha.some();
        agenda();
    }
    /** Só redesenha enquanto há algo mexendo e a tela está acesa, para não gastar bateria. */
    private void agenda() {
        h.removeCallbacks(passo);
        int e = ilha.estado();
        if (!acesa || e == Ilha.ESCONDIDA) return;
        boolean ondas = e == Ilha.ATIVA && musica.tocando() && !tempo.tem() && !crono.tem();
        if (ondas) h.postDelayed(passo, 66);
        else if ((tempo.tem() && !tempo.pausado()) || crono.anda() || (e == Ilha.ABERTA && musica.tocando())) h.postDelayed(passo, 250);
        else if (e == Ilha.ABERTA) h.postDelayed(passo, 1000); // hora e velocidade da internet
    }

    void abre() { aberta = true; h.removeCallbacks(tiraAviso); aviso = false; atualiza(); adia(); }
    void fecha() { if (alarme) return; h.removeCallbacks(some); aberta = false; atualiza(); }
    /** Fecha sozinha se ninguém mexer. */
    void adia() { h.removeCallbacks(some); if (!escreve && !ilha.ouvindo()) h.postDelayed(some, 8000); }
    void ajustes() { startActivity(new Intent(this, Tela.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }

    private final CameraManager.TorchCallback flash = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String i, boolean v) { if (i.equals(luzTraseira)) { acesaLanterna = v; atualiza(); } }
    };
    void lanterna() {
        try { if (luzTraseira != null) { getSystemService(CameraManager.class).setTorchMode(luzTraseira, !acesaLanterna); return; } }
        catch (CameraAccessException | RuntimeException e) { Log.w("Ilha", "lanterna: " + e); }
        Toast.makeText(this, "A lanterna não está disponível agora", Toast.LENGTH_SHORT).show();
    }
    void print() {
        aberta = false;
        oculta = true;
        atualiza();
        h.postDelayed(() -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT), 700);
        h.postDelayed(() -> { oculta = false; atualiza(); }, 2200);
    }
    void bloqueia() { fecha(); performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); }
    int volume() { return getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC); }
    int volumeMaximo() { return getSystemService(AudioManager.class).getStreamMaxVolume(AudioManager.STREAM_MUSIC); }
    void som(int v) { getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); }

    void avisaCarga() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) carga = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        avisa(Ilha.CARGA, "Carregando", 4000);
    }
    private void avisa(int tipo, String texto, long dura) {
        if (aberta || ilha == null) return;
        avisoTipo = tipo;
        avisoTexto = texto;
        aviso = true;
        h.removeCallbacks(tiraAviso);
        h.postDelayed(tiraAviso, dura);
        atualiza();
    }
    void mensagem(Avisos.Msg m) {
        if (!opcoes(this).getBoolean("com_mensagem", true)) return;
        recado = m;
        avisa(Ilha.MENSAGEM, m.quem, 5000);
    }

    boolean telaAcesa() { return vigilia != null; }
    /** Vale até a pessoa desligar aqui ou apagar a tela no botão. */
    void naoApaga(boolean sim) {
        if (sim == (vigilia != null)) return;
        if (sim) { vigilia = getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "ilha:acesa"); vigilia.acquire(); }
        else { vigilia.release(); vigilia = null; }
        atualiza();
    }

    /** O nome do fone (ou caixa) ligado, ou null. */
    String fone() {
        for (AudioDeviceInfo d : getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) switch (d.getType()) {
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> { return d.getProductName().toString(); }
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET -> { return "Com fio"; }
        }
        return android.provider.Settings.Global.getString(getContentResolver(), "ilha_fone"); // só existe no teste automático
    }
    private final AudioDeviceCallback fones = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) { atualiza(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) { atualiza(); }
    };

    /** Para digitar, a janela precisa do foco; fora disso ela nunca o tira do app de baixo. */
    void teclado(boolean sim) {
        if (ilha == null || escreve == sim) return;
        escreve = sim;
        if (sim) p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE; else p.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        getSystemService(WindowManager.class).updateViewLayout(ilha, p);
        ilha.foco(sim);
        protege(aberta && !alarme && !sim, sim);
        if (aberta) adia();
    }
    /** O app do Claude recebe a pergunta como texto compartilhado. Ela também fica copiada, para colar se ele não a puser no lugar. */
    void claude(String t) {
        t = t.trim();
        if (t.isEmpty()) return;
        fecha();
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Pergunta", t));
        try { startActivity(new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage("com.anthropic.claude").putExtra(Intent.EXTRA_TEXT, t).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
        catch (RuntimeException e) { Log.i("Ilha", "sem o app do Claude: " + e); }
        try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://claude.ai/new?q=" + android.net.Uri.encode(t))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { Toast.makeText(this, "Não achei o app do Claude", Toast.LENGTH_SHORT).show(); }
    }
    void pedeMicrofone() { fecha(); startActivity(new Intent(this, Tela.class).putExtra("microfone", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    void pesquisa(String t) {
        t = t.trim();
        if (t.isEmpty()) return;
        fecha();
        Intent i = new Intent(Intent.ACTION_WEB_SEARCH).setPackage("com.google.android.googlequicksearchbox").putExtra(SearchManager.QUERY, t).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); return; } catch (RuntimeException e) { Log.i("Ilha", "sem o app do Google: " + e); }
        try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(t))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { Toast.makeText(this, "Não achei um navegador para abrir", Toast.LENGTH_SHORT).show(); }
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
        getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 500, 500}, 0), new VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build());
        h.postDelayed(cala, 60000);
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
        atualiza();
    }

    /** O despertador do Android chama aqui quando o timer vence, mesmo com o celular dormindo. */
    public static class Despertou extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (eu != null && eu.tempo.venceu()) eu.acabou(); }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { /* não pede nenhum */ }
    @Override public void onInterrupt() { }
    @Override protected void dump(FileDescriptor f, PrintWriter p, String[] a) { if (ilha != null) ilha.conta(p); }
}
