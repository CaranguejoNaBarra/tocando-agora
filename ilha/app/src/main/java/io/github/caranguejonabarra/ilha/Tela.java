package io.github.caranguejonabarra.ilha;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Liga as permissões e ajusta o tamanho da ilha. */
public class Tela extends Activity {
    private static final int[] BARRAS = {R.id.largura, R.id.altura, R.id.topo}, MEIO = {20, 8, 30};
    private static final String[] NOMES = {"largura", "altura", "topo"};
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable olha = new Runnable() { @Override public void run() { confere(); h.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.tela);
        findViewById(R.id.liga_ilha).setOnClickListener(v -> abre(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        findViewById(R.id.liga_musica).setOnClickListener(v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(Musica.SPOTIFY);
            if (i == null || !abre(i)) Toast.makeText(this, "Não achei o Spotify neste celular", Toast.LENGTH_LONG).show();
        });
        int[] fichas = {R.id.t1, R.id.t5, R.id.t10, R.id.t15, R.id.t30}, minutos = {1, 5, 10, 15, 30};
        for (int i = 0; i < 5; i++) { int m = minutos[i]; findViewById(fichas[i]).setOnClickListener(v -> { if (Servico.eu != null) { Servico.eu.tempo.comeca(m); Servico.eu.atualiza(); } }); }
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
        p.setChecked(o.getBoolean("parada", false));
        p.setOnCheckedChangeListener((v, sim) -> { o.edit().putBoolean("parada", sim).apply(); if (Servico.eu != null) Servico.eu.atualiza(); });
        Switch g = findViewById(R.id.ligada);
        g.setChecked(o.getBoolean("ligada", true));
        g.setOnCheckedChangeListener((v, sim) -> { o.edit().putBoolean("ligada", sim).apply(); Servico.acerta(this); confere(); });
    }
    private boolean abre(Intent i) {
        try { startActivity(i); return true; } catch (RuntimeException e) { return false; }
    }
    @Override protected void onResume() { super.onResume();
        Servico.acerta(this);
        olha.run();
        // para dar para parar o timer com o celular bloqueado; pergunta uma vez só
        SharedPreferences o = Servico.opcoes(this);
        if (Build.VERSION.SDK_INT >= 33 && Servico.podeLigar(this) && !o.getBoolean("perguntou", false) && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            o.edit().putBoolean("perguntou", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
    @Override protected void onPause() { h.removeCallbacks(olha); super.onPause(); }

    private void confere() {
        boolean pode = Settings.canDrawOverlays(this), ligada = Servico.opcoes(this).getBoolean("ligada", true), musica = Servico.opcoes(this).getBoolean("spotify", false);
        mostra(R.id.passo1, !pode);
        mostra(R.id.preso, !pode);
        mostra(R.id.passo2, pode && ligada && !musica);
        mostra(R.id.ligada, pode);
        mostra(R.id.ajustes, pode && ligada);
        ((TextView) findViewById(R.id.situacao)).setText(!pode ? "Música, timer e carregamento no topo da tela. Falta uma permissão." : !ligada ? "Desligada." : "Ligada. Ela aparece quando tem música, timer ou carregador.");
    }
    private void mostra(int id, boolean v) { findViewById(id).setVisibility(v ? View.VISIBLE : View.GONE); }
}
