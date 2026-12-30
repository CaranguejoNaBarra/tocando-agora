package io.github.caranguejonabarra.tocando;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;

/** Fica esperando a tela apagar; se tiver música tocando, põe o app por cima da tela de bloqueio. */
public class Vigia extends Service {
    private final BroadcastReceiver tela = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            boolean apagou = Intent.ACTION_SCREEN_OFF.equals(i.getAction());
            if (!ligado(c)) { stopSelf(); return; }
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) { Pagina.apagou = false; return; }
            if (apagou) Pagina.apagou = true;
            else { Pagina.tenta(); Pagina.roda("window.tocando&&tocando.acordou&&tocando.acordou()"); }
            if (!temMusica(c) || (!apagou && !Pagina.trancado(c))) return;
            if (apagou) { Pagina.pega(c); Pagina.acorda(true); Pagina.troca(true); Pagina.roda("window.tocando&&tocando.apagou&&tocando.apagou()"); } // deixa pronto antes de acender
            if (Tela.naFrente(apagou)) return;
            startActivity(new Intent(c, Bloqueio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        }
    };

    static SharedPreferences opcoes(Context c) { return c.getSharedPreferences("opcoes", MODE_PRIVATE); }
    static boolean querBloqueio(Context c) { return opcoes(c).getBoolean("noBloqueio", true); }
    static boolean ligado(Context c) { return querBloqueio(c) && Settings.canDrawOverlays(c); }
    static void acerta(Context c) {
        Intent i = new Intent(c, Vigia.class);
        try { if (ligado(c)) c.startForegroundService(i); else c.stopService(i); } catch (RuntimeException e) { /* tenta de novo quando o app abrir */ }
    }

    static boolean temMusica(Context c) {
        // a segunda parte só pode ser ligada por cabo, no teste automático
        return c.getSystemService(AudioManager.class).isMusicActive() || Settings.Global.getInt(c.getContentResolver(), "tocando_teste", 0) == 1;
    }

    @Override public void onCreate() {
        super.onCreate();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(tela, f);
        Pagina.pega(this); // carrega já, para não esperar na hora do bloqueio
    }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("vigia", "Tela de bloqueio", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "vigia").setSmallIcon(R.drawable.nota).setContentTitle("Pronto para a tela de bloqueio")
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(Intent.ACTION_MAIN).setClass(this, Tela.class), PendingIntent.FLAG_IMMUTABLE)).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(1, n);
        return START_STICKY;
    }
    @Override public void onDestroy() { unregisterReceiver(tela); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }

    /** Volta a vigiar depois que o celular reinicia ou o app é atualizado. */
    public static class Inicio extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (ligado(c)) acerta(c);
            long t = System.currentTimeMillis() - opcoes(c).getLong("reabre", 0);
            opcoes(c).edit().remove("reabre").apply();
            if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()) || t < 0 || t > 600000 || Pagina.trancado(c)) return;
            // acabou de se atualizar: abre de novo, já na versão nova
            try { c.startActivity(new Intent(Intent.ACTION_MAIN).setClass(c, Tela.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* a pessoa abre pelo ícone */ }
        }
    }
}
