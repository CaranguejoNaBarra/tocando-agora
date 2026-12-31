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
    private static final int[] VALOR = {R.id.largura, R.id.altura, R.id.topo}, MENOS = {R.id.largura_menos, R.id.altura_menos, R.id.topo_menos}, MAIS = {R.id.largura_mais, R.id.altura_mais, R.id.topo_mais};
    private static final int[] PASSO = {4, 2, 2}, MIN = {-20, -8, -10}, MAX = {60, 16, 40};
    private static final String[] NOMES = {"largura", "altura", "topo"};
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable olha = new Runnable() { @Override public void run() { confere(); h.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.tela);
        findViewById(R.id.liga_ilha).setOnClickListener(v -> abre(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        findViewById(R.id.liga_musica).setOnClickListener(v -> acesso(Ouvinte.class));
        findViewById(R.id.liga_mensagem).setOnClickListener(v -> acesso(Avisos.class));
        if (b == null) microfone(getIntent());
        findViewById(R.id.libera).setOnClickListener(v -> abre(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        findViewById(R.id.testa).setOnClickListener(v -> { if (Servico.eu != null) Servico.eu.avisaCarga(); });
        for (int i = 0; i < 3; i++) {
            int n = i;
            findViewById(MENOS[i]).setOnClickListener(v -> ajusta(n, medida(n) - PASSO[n]));
            findViewById(MAIS[i]).setOnClickListener(v -> ajusta(n, medida(n) + PASSO[n]));
            ajusta(i, medida(i));
        }
        findViewById(R.id.padrao).setOnClickListener(v -> { for (int i = 0; i < 3; i++) ajusta(i, 0); });
        chave(R.id.parada, "parada");
        chave(R.id.com_musica, "com_musica");
        chave(R.id.com_carga, "com_carga");
        chave(R.id.faixa_preta, "faixa");
        chave(R.id.com_bateria, "com_bateria");
        chave(R.id.com_mensagem, "com_mensagem");
        findViewById(R.id.atualizar).setOnClickListener(v -> { if (Atualiza.estado == Atualiza.TEM || (Atualiza.estado == Atualiza.FALHOU && Atualiza.nova > 0)) Atualiza.instala(this); else Atualiza.procura(this, true); confere(); });
    }
    private void acesso(Class<?> c) {
        if (!abre(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, c).flattenToString())))
            abre(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); microfone(i); }
    private void microfone(Intent i) {
        if (!i.getBooleanExtra("microfone", false)) return;
        i.removeExtra("microfone");
        requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 1);
    }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) {
        if (r.length == 0) return;
        boolean sim = r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        Toast.makeText(this, sim ? "Pronto. Toque no microfone da ilha de novo" : "Sem o microfone, dá para digitar a pergunta", Toast.LENGTH_LONG).show();
        // negado de vez: o Android não pergunta mais, só dá para ligar nos dados do app
        if (!sim && !shouldShowRequestPermissionRationale(p[0])) abre(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        else if (sim) finish();
    }
    private int medida(int n) { return Servico.opcoes(this).getInt(NOMES[n], 0); }
    private void ajusta(int n, int v) {
        v = Math.max(MIN[n], Math.min(MAX[n], v));
        Servico.opcoes(this).edit().putInt(NOMES[n], v).apply();
        ((TextView) findViewById(VALOR[n])).setText(v > 0 ? "+" + v : v < 0 ? "−" + -v : "0");
        if (Servico.eu != null) Servico.eu.mede();
    }
    private void chave(int id, String nome) {
        Switch s = findViewById(id);
        s.setChecked(Servico.opcoes(this).getBoolean(nome, !nome.equals("faixa")));
        s.setOnCheckedChangeListener((v, sim) -> { Servico.opcoes(this).edit().putBoolean(nome, sim).apply(); if (Servico.eu != null) Servico.eu.atualiza(); });
    }
    private boolean abre(Intent i) {
        try { startActivity(i); return true; } catch (RuntimeException e) { return false; }
    }
    @Override protected void onResume() { super.onResume(); Atualiza.procura(this, false); olha.run(); }
    @Override protected void onPause() { h.removeCallbacks(olha); super.onPause(); }

    private void confere() {
        boolean ilha = Servico.eu != null;
        boolean musica = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Ouvinte.class));
        mostra(R.id.passo1, !ilha);
        mostra(R.id.passo2, !musica);
        mostra(R.id.preso, !ilha || !musica);
        mostra(R.id.ajustes, ilha);
        boolean le = getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Avisos.class));
        texto(R.id.recado_explica, le ? "Aparece quem mandou. Toque na ilha para ler e abrir." : "Opcional. Mostra quem mandou mensagem. Para isso a Ilha passa a ler suas notificações. Elas não saem do celular.");
        mostra(R.id.com_mensagem, le);
        mostra(R.id.liga_mensagem, !le);
        ((TextView) findViewById(R.id.situacao)).setText(ilha && musica ? "Tudo ligado. Ela está ali em cima." : ilha ? "Ela já está ali em cima. Falta só a música." : musica ? "Falta um passo para ela aparecer." : "Música, timer e atalhos em volta da câmera. Faltam dois passos.");
        String v = "Você está na versão " + Atualiza.atual(this) + ".", d, b = "Procurar versão nova";
        switch (Atualiza.estado) {
            case Atualiza.PROCURANDO -> d = "Procurando…";
            case Atualiza.TEM -> { d = "Saiu a versão " + Atualiza.nova + ". Ela instala por cima e as permissões continuam ligadas."; b = getPackageManager().canRequestPackageInstalls() ? "Atualizar" : "Permitir e atualizar"; }
            case Atualiza.BAIXANDO -> d = "Baixando… " + Atualiza.porcento + "%";
            case Atualiza.CONFIRMA -> d = "Confirme a instalação na janela do Android.";
            case Atualiza.FALHOU -> { d = "Não consegui atualizar. " + v; b = "Tentar de novo"; }
            case Atualiza.EM_DIA -> d = v + " É a mais nova.";
            case Atualiza.SEM_REDE -> d = v + " Não consegui procurar agora. Veja a internet e tente de novo.";
            default -> d = v;
        }
        // se a janela do Android sumiu sem resposta, deixa tentar outra vez
        if (Atualiza.estado == Atualiza.CONFIRMA && hasWindowFocus() && ++sozinha > 3) { sozinha = 0; Atualiza.estado = Atualiza.TEM; } else if (!hasWindowFocus()) sozinha = 0;
        texto(R.id.nova_texto, d);
        texto(R.id.atualizar, b);
        Button bt = findViewById(R.id.atualizar);
        boolean tem = Atualiza.estado == Atualiza.TEM; // com versão nova, o botão chama atenção
        if (!Boolean.valueOf(tem).equals(bt.getTag())) { bt.setTag(tem); bt.setBackgroundResource(tem ? R.drawable.amarelo : R.drawable.contorno); bt.setTextColor(getColor(tem ? R.color.noite : R.color.tinta)); }
        findViewById(R.id.atualizar).setEnabled(Atualiza.estado != Atualiza.PROCURANDO && Atualiza.estado != Atualiza.BAIXANDO);
    }
    /** Para o teste automático: onde está o botão de atualizar. O uiautomator desligaria a ilha e mudaria a tela. */
    @Override public void dump(String prefixo, java.io.FileDescriptor f, java.io.PrintWriter w, String[] a) {
        View b = findViewById(R.id.atualizar);
        int[] o = new int[2];
        b.getLocationOnScreen(o);
        w.println("TELA atualizar " + (o[0] + b.getWidth() / 2) + " " + (o[1] + b.getHeight() / 2) + " estado=" + Atualiza.estado);
    }
    private int sozinha;
    private void texto(int id, String t) { TextView v = findViewById(id); if (!t.contentEquals(v.getText())) v.setText(t); }
    private void mostra(int id, boolean v) { findViewById(id).setVisibility(v ? View.VISIBLE : View.GONE); }
}
