package io.github.caranguejonabarra.ilha;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Liga as permissões e ajusta o tamanho da ilha. */
public class Tela extends Activity {
    private static final int[] BARRAS = {R.id.largura, R.id.altura, R.id.topo}, MEIO = {20, 8, 10};
    private static final String[] NOMES = {"largura", "altura", "topo"};
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable olha = new Runnable() { @Override public void run() { confere(); h.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.tela);
        findViewById(R.id.liga_ilha).setOnClickListener(v -> abre(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        findViewById(R.id.liga_musica).setOnClickListener(v -> {
            ComponentName o = new ComponentName(this, Ouvinte.class);
            if (!abre(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, o.flattenToString())))
                abre(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        });
        findViewById(R.id.libera).setOnClickListener(v -> abre(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        findViewById(R.id.testa).setOnClickListener(v -> { if (Servico.eu != null) Servico.eu.avisaCarga(); });
        findViewById(R.id.padrao).setOnClickListener(v -> { for (int i = 0; i < 3; i++) ((SeekBar) findViewById(BARRAS[i])).setProgress(MEIO[i], true); });
        SharedPreferences o = Servico.opcoes(this);
        for (int i = 0; i < 3; i++) {
            int n = i;
            SeekBar s = findViewById(BARRAS[i]);
            s.setProgress(o.getInt(NOMES[i], 0) + MEIO[i]);
            s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar b, int p, boolean dedo) {
                    o.edit().putInt(NOMES[n], p - MEIO[n]).apply();
                    if (Servico.eu != null) Servico.eu.mede();
                }
                @Override public void onStartTrackingTouch(SeekBar b) { }
                @Override public void onStopTrackingTouch(SeekBar b) { }
            });
        }
        Switch p = findViewById(R.id.parada);
        p.setChecked(o.getBoolean("parada", true));
        p.setOnCheckedChangeListener((v, sim) -> { o.edit().putBoolean("parada", sim).apply(); if (Servico.eu != null) Servico.eu.atualiza(); });
    }
    private boolean abre(Intent i) {
        try { startActivity(i); return true; } catch (RuntimeException e) { return false; }
    }
    @Override protected void onResume() { super.onResume(); olha.run(); }
    @Override protected void onPause() { h.removeCallbacks(olha); super.onPause(); }

    private void confere() {
        boolean ilha = Servico.eu != null;
        boolean musica = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Ouvinte.class));
        mostra(R.id.passo1, !ilha);
        mostra(R.id.passo2, !musica);
        mostra(R.id.preso, !ilha || !musica);
        mostra(R.id.ajustes, ilha);
        ((TextView) findViewById(R.id.situacao)).setText(ilha && musica ? "Tudo ligado. Ela está ali em cima." : ilha ? "Ela já está ali em cima. Falta só a música." : musica ? "Falta um passo para ela aparecer." : "Música, timer e carregamento em volta da câmera. Faltam dois passos.");
    }
    private void mostra(int id, boolean v) { findViewById(id).setVisibility(v ? View.VISIBLE : View.GONE); }
}
