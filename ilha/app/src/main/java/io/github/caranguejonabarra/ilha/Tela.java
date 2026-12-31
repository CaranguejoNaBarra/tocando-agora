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
        chave(R.id.com_bateria, "com_bateria");
        chave(R.id.com_mensagem, "com_mensagem");
        chave(R.id.com_voz, "com_voz");
        Switch n = findViewById(R.id.chama);
        n.setChecked(Escuta.quer(this));
        n.setOnCheckedChangeListener((v, sim) -> {
            Servico.opcoes(this).edit().putBoolean("chama", sim).apply();
            if (sim && !Voz.pode(this)) requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 2);
            else if (sim) Escuta.baixa(this);
            if (Servico.eu != null) Servico.eu.atualiza();
            confere();
        });
        findViewById(R.id.testa_claude).setOnClickListener(v -> { if (Servico.eu != null) Servico.eu.testaClaude(); });
        findViewById(R.id.cria_chave).setOnClickListener(v -> abre(new Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.claude.com/keys/api-keys"))));
        findViewById(R.id.tira_chave).setOnClickListener(v -> { Chat.guarda(this, ""); aviso = ""; confere(); });
        findViewById(R.id.salva_chave).setOnClickListener(v -> {
            EditText e = findViewById(R.id.chave);
            String k = e.getText().toString().trim();
            if (!k.matches("sk-ant-[A-Za-z0-9_-]{8,}")) { aviso = "Isso não parece uma chave do Claude. Ela começa com sk-ant."; confere(); return; }
            aviso = "Conferindo a chave…";
            v.setEnabled(false);
            confere();
            Chat.confere(getApplicationContext(), k, erro -> {
                v.setEnabled(true);
                if (erro == null) { Chat.guarda(getApplicationContext(), k); e.setText(""); getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(e.getWindowToken(), 0); }
                aviso = erro == null ? "" : erro;
                confere();
            });
        });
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
        if (q == 2) {
            if (sim) Escuta.baixa(this); else ((Switch) findViewById(R.id.chama)).setChecked(false);
            if (!sim && !shouldShowRequestPermissionRationale(p[0])) abre(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            confere();
            return;
        }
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
        s.setChecked(Servico.opcoes(this).getBoolean(nome, true));
        s.setOnCheckedChangeListener((v, sim) -> { Servico.opcoes(this).edit().putBoolean(nome, sim).apply(); if (Servico.eu != null) Servico.eu.atualiza(); });
    }
    private boolean abre(Intent i) {
        try { startActivity(i); return true; } catch (RuntimeException e) { return false; }
    }
    @Override protected void onResume() { super.onResume(); Atualiza.procura(this, false); olha.run(); }
    @Override protected void onPause() { h.removeCallbacks(olha); super.onPause(); }

    private String aviso = "";
    private void confere() {
        boolean tem = Chat.guardada(this);
        texto(R.id.claude_explica, !aviso.isEmpty() ? aviso : tem ? (Chat.semVoz ? "Este celular está sem voz em português, então a resposta só aparece escrita. Instale o app Serviços de Fala do Google e toque em Testar. " : "") + "Ligado. Fale com o microfone da ilha: ele responde ali mesmo e ela fecha no fim. As perguntas gastam o crédito da sua chave."
            : "Opcional. Ele responde curto e em voz alta, sem abrir o app. Para isso precisa de uma chave da conta de desenvolvedor do Claude, que é paga à parte. Ela fica só neste celular. Sem chave, a pergunta abre o app do Claude.");
        texto(R.id.chama_explica, !Escuta.quer(this) ? "Diga “Claude” e a pergunta, sem tocar em nada. Baixa 31 MB uma vez só. Quem reconhece o nome é o próprio celular: antes dele, nada do que você fala sai daqui. Funciona com a tela ligada e desbloqueada. A bolinha verde do microfone fica acesa e gasta mais bateria."
            : !Voz.pode(this) ? "Falta liberar o microfone." : Escuta.estado == Escuta.BAIXANDO ? "Baixando… " + Escuta.porcento + "%" : Escuta.baixada(this) ? (Chat.tem(this) ? "" : "Falta a chave do Claude, no cartão de cima: sem ela, a pergunta abre no app dele. ") + "Ligado. Diga tudo junto: “Claude, que horas são em Tóquio?” ou “Claude, toca Djavan”. Para música não precisa de chave. Ele para de ouvir quando outro app usa o microfone." : "Não consegui baixar. Veja a internet, desligue e ligue de novo.");
        for (int id : new int[]{R.id.chave, R.id.salva_chave, R.id.cria_chave}) mostra(id, !tem);
        for (int id : new int[]{R.id.com_voz, R.id.testa_claude, R.id.tira_chave}) mostra(id, tem);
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
        boolean saiu = Atualiza.estado == Atualiza.TEM; // com versão nova, o botão chama atenção
        if (!Boolean.valueOf(saiu).equals(bt.getTag())) { bt.setTag(saiu); bt.setBackgroundResource(saiu ? R.drawable.amarelo : R.drawable.contorno); bt.setTextColor(getColor(saiu ? R.color.noite : R.color.tinta)); }
        findViewById(R.id.atualizar).setEnabled(Atualiza.estado != Atualiza.PROCURANDO && Atualiza.estado != Atualiza.BAIXANDO);
    }
    /** Para o teste automático: onde está o botão de atualizar. O uiautomator desligaria a ilha e mudaria a tela. */
    @Override public void dump(String prefixo, java.io.FileDescriptor f, java.io.PrintWriter w, String[] a) {
        View b = findViewById(R.id.atualizar);
        int[] o = new int[2];
        b.getLocationOnScreen(o);
        w.println("TELA atualizar " + (o[0] + b.getWidth() / 2) + " " + (o[1] + b.getHeight() / 2) + " estado=" + Atualiza.estado);
        for (int id : new int[]{R.id.chave, R.id.salva_chave, R.id.testa_claude, R.id.tira_chave, R.id.chama}) { View v = findViewById(id); v.getLocationOnScreen(o); if (v.isShown()) w.println("CAMPO " + getResources().getResourceEntryName(id) + " " + (o[0] + v.getWidth() / 2) + " " + (o[1] + v.getHeight() / 2)); }
        w.println("CAMPO guardada=" + Chat.guardada(this));
    }
    private int sozinha;
    private void texto(int id, String t) { TextView v = findViewById(id); if (!t.contentEquals(v.getText())) v.setText(t); }
    private void mostra(int id, boolean v) { findViewById(id).setVisibility(v ? View.VISIBLE : View.GONE); }
}
