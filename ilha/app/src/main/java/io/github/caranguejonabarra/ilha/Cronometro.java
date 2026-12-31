package io.github.caranguejonabarra.ilha;

import android.content.SharedPreferences;

/** Conta para cima. Fica guardado como o timer. */
class Cronometro {
    private final SharedPreferences p;
    private long desde, soma; // desde = hora em que voltou a contar, 0 se está parado

    Cronometro(SharedPreferences p) { this.p = p; desde = p.getLong("desde", 0); soma = p.getLong("soma", 0); }
    boolean tem() { return desde > 0 || soma > 0; }
    boolean anda() { return desde > 0; }
    long passou() { return soma + (desde > 0 ? Math.max(0, System.currentTimeMillis() - desde) : 0); }
    void alterna() {
        long t = System.currentTimeMillis();
        if (desde > 0) { soma = Math.max(1, passou()); desde = 0; } else desde = t;
        guarda();
    }
    void zera() { desde = soma = 0; guarda(); }
    private void guarda() { p.edit().putLong("desde", desde).putLong("soma", soma).apply(); }
}
