package io.github.caranguejonabarra.ilha;

import android.app.*;
import android.content.*;

/** O timer. Fica guardado, para continuar valendo se o Android reiniciar o app. */
class Tempo {
    private final Context c;
    private final SharedPreferences p;
    private final AlarmManager a;
    private long fim, resta; // fim = hora em que acaba; resta = quanto faltava quando foi pausado
    private long total;

    Tempo(Context c) {
        this.c = c;
        p = Servico.opcoes(c);
        a = c.getSystemService(AlarmManager.class);
        fim = p.getLong("fim", 0);
        resta = p.getLong("resta", 0);
        total = p.getLong("total", 1);
        if (fim > 0) marca();
    }
    boolean tem() { return fim > 0 || resta > 0; }
    boolean pausado() { return resta > 0; }
    long falta() { return pausado() ? resta : Math.max(0, fim - System.currentTimeMillis()); }
    boolean venceu() { return fim > 0 && falta() == 0; }
    float fracao() { return total <= 0 ? 0 : Math.min(1, falta() / (float) total); }

    void comeca(int min) { total = min * 60000L; fim = System.currentTimeMillis() + total; resta = 0; guarda(); }
    void mais() { total += 60000; if (pausado()) resta += 60000; else fim += 60000; guarda(); }
    void alterna() {
        if (pausado()) { fim = System.currentTimeMillis() + resta; resta = 0; }
        else { resta = Math.max(1, falta()); fim = 0; }
        guarda();
    }
    void cancela() { fim = resta = 0; guarda(); }

    private PendingIntent aviso() { return PendingIntent.getBroadcast(c, 1, new Intent(c, Servico.Despertou.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }
    private void marca() { a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fim, aviso()); }
    private void guarda() {
        p.edit().putLong("fim", fim).putLong("resta", resta).putLong("total", total).apply();
        if (fim > 0) marca(); else a.cancel(aviso());
    }

    static String relogio(long ms, boolean praCima) {
        long s = praCima ? (ms + 999) / 1000 : ms / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
