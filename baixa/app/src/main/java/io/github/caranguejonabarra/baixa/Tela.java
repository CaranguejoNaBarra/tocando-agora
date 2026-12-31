package io.github.caranguejonabarra.baixa;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.yausername.youtubedl_android.YoutubeDL;
import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.util.regex.*;

public class Tela extends Activity {
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final String PROCESSO = "procura";
    private EditText link;
    private final Handler relogio = new Handler(Looper.getMainLooper());
    private final Handler relogio2 = new Handler(Looper.getMainLooper());
    private String procurado = "";
    private int busca; // cada link novo invalida a resposta do anterior
    private boolean vendoLista;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.tela);
        ((ViewGroup) findViewById(R.id.inicio)).setLayoutTransition(new LayoutTransition());
        link = findViewById(R.id.link);
        findViewById(R.id.colar).setOnClickListener(v -> {
            ClipData c = getSystemService(ClipboardManager.class).getPrimaryClip();
            poe(c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).coerceToText(this));
        });
        link.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int n, int d) { }
            public void onTextChanged(CharSequence s, int a, int n, int d) { }
            public void afterTextChanged(Editable e) { relogio.removeCallbacksAndMessages(null); relogio.postDelayed(() -> procura(false), 900); }
        });
        link.setOnEditorActionListener((v, a, e) -> { procura(true); return true; });
        findViewById(R.id.denovo).setOnClickListener(v -> procura(true));
        findViewById(R.id.baixados).setOnClickListener(v -> troca(!vendoLista));
        findViewById(R.id.cancelar).setOnClickListener(v -> {
            if (Baixa.ocupado) Baixa.cancela(); else { Baixa.estado = null; mostra(); troca(true); }
        });
        if (b == null) recebe(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); recebe(i); }
    @Override protected void onStart() { super.onStart(); Baixa.aoMudar = this::mostra; mostra(); if (vendoLista) lista(); Motor.atualiza(getApplicationContext()); }
    @Override protected void onStop() { Baixa.aoMudar = null; super.onStop(); }
    @Override public void onBackPressed() { if (vendoLista) troca(false); else super.onBackPressed(); }

    private void recebe(Intent i) {
        // aberto pela lista de recentes, o Android repete o compartilhamento antigo
        if (Intent.ACTION_SEND.equals(i.getAction()) && (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) poe(i.getCharSequenceExtra(Intent.EXTRA_TEXT));
    }
    private static String acha(CharSequence t) {
        Matcher m = LINK.matcher(t == null ? "" : t);
        if (m.find()) return m.group();
        String s = t == null ? "" : t.toString().trim();
        return s.matches("[\\w-]+(\\.[\\w-]+)+/\\S+") ? "https://" + s : null;
    }
    private void poe(CharSequence t) {
        String u = acha(t);
        if (u == null) { avisa("Não achei nenhum link para colar."); return; }
        troca(false);
        link.setText(u);
        link.clearFocus();
        procura(true);
    }
    private void avisa(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }
    private void ve(int id, boolean sim) { findViewById(id).setVisibility(sim ? View.VISIBLE : View.GONE); }
    private void escreve(int id, CharSequence t) { ((TextView) findViewById(id)).setText(t); }

    private void procura(boolean insiste) {
        relogio.removeCallbacksAndMessages(null);
        String u = acha(link.getText());
        if (u == null) {
            if (insiste) avisa("Cole um link que comece com https://");
            if (link.getText().toString().trim().isEmpty()) { procurado = ""; busca++; fase(0); }
            return;
        }
        if (u.equals(procurado) && !insiste) return;
        procurado = u;
        int n = ++busca;
        fase(R.id.procurando);
        if (!Baixa.ocupado) { Baixa.estado = null; mostra(); } // tira o aviso do download anterior
        passo = "Procurando o vídeo…";
        conta(n, 0);
        Context c = getApplicationContext();
        new Thread(() -> {
            YoutubeDL.getInstance().destroyProcessById(PROCESSO + (n - 1));
            try {
                Video v = Motor.procura(c, u, PROCESSO + n, t -> runOnUiThread(() -> { if (n == busca) passo = t; }));
                Log.i("BaixaVideo", "achou " + v.titulo + ", opcoes: " + v.opcoes.size());
                runOnUiThread(() -> { if (n == busca) mostra(v); });
                Bitmap b = n == busca ? capa(v.capa) : null;
                if (b != null) runOnUiThread(() -> { if (n == busca) { ((ImageView) findViewById(R.id.capa)).setImageBitmap(b); ve(R.id.moldura, true); } });
            } catch (Throwable e) {
                Log.w("BaixaVideo", "procura", e);
                runOnUiThread(() -> {
                    if (n != busca) return;
                    fase(R.id.problema);
                    escreve(R.id.erro, Motor.explica(e));
                    escreve(R.id.detalhe, Motor.historico.isEmpty() ? Motor.erro(e) : Motor.historico.trim());
                });
            }
        }).start();
    }
    private String passo;
    /** Os segundos passando mostram que não travou. */
    private void conta(int n, int s) {
        if (n != busca || findViewById(R.id.procurando).getVisibility() != View.VISIBLE) return;
        escreve(R.id.passo, passo + (s < 5 ? "" : " " + s + "s") + (s < 20 ? "" : "\nCelulares e sites mais lentos demoram um pouco."));
        relogio2.postDelayed(() -> conta(n, s + 1), 1000);
    }
    /** Mostra só uma parte por vez; o ícone grande aparece enquanto não tem link. */
    private void fase(int qual) {
        ve(R.id.seta, qual == 0);
        for (int id : new int[]{R.id.procurando, R.id.problema, R.id.achado}) ve(id, id == qual);
    }
    private static Bitmap capa(String u) {
        if (!u.startsWith("https://")) return null;
        try {
            URLConnection h = new URL(u).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            if (h.getContentLengthLong() > 8_000_000) return null;
            byte[] d;
            try (InputStream i = h.getInputStream()) { d = i.readAllBytes(); }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 1280);
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeByteArray(d, 0, d.length, o);
        } catch (Exception e) { return null; }
    }

    private void mostra(Video v) {
        fase(R.id.achado);
        ((ImageView) findViewById(R.id.capa)).setImageDrawable(null);
        ve(R.id.moldura, false);
        escreve(R.id.titulo, v.titulo);
        escreve(R.id.autor, v.autor);
        escreve(R.id.duracao, android.text.format.DateUtils.formatElapsedTime(v.segundos));
        ve(R.id.duracao, v.segundos > 0);
        boolean video = false, audio = false;
        for (Video.Opcao o : v.opcoes) { video |= !o.audio; audio |= o.audio; }
        ve(R.id.abas, video && audio);
        findViewById(R.id.aba_video).setOnClickListener(x -> opcoes(v, false));
        findViewById(R.id.aba_audio).setOnClickListener(x -> opcoes(v, true));
        opcoes(v, !video);
    }
    private void opcoes(Video v, boolean audio) {
        for (int id : new int[]{R.id.aba_video, R.id.aba_audio}) {
            TextView t = findViewById(id);
            boolean esta = (id == R.id.aba_audio) == audio;
            t.setSelected(esta);
            t.setBackgroundResource(esta ? R.drawable.botao : R.drawable.cartao);
            t.setTextColor(getColor(esta ? R.color.fundo : R.color.claro));
            t.setCompoundDrawableTintList(getColorStateList(esta ? R.color.fundo : R.color.amarelo));
        }
        LinearLayout l = findViewById(R.id.opcoes);
        l.removeAllViews();
        for (Video.Opcao o : v.opcoes) {
            if (o.audio != audio) continue;
            View r = linha(l, o.nome, o.sobre, o.tamanho, true);
            if (o.recomendada) { TextView m = r.findViewById(R.id.marca); m.setText("Recomendado"); m.setVisibility(View.VISIBLE); }
            r.setOnClickListener(x -> baixar(v, o));
        }
    }
    private View linha(ViewGroup l, String nome, String sobre, long tamanho, boolean cerca) {
        View r = getLayoutInflater().inflate(R.layout.opcao, l, false);
        ((TextView) r.findViewById(R.id.nome)).setText(nome);
        ((TextView) r.findViewById(R.id.sobre)).setText(sobre);
        ((TextView) r.findViewById(R.id.tamanho)).setText(tamanho > 0 ? (cerca ? "~" : "") + android.text.format.Formatter.formatShortFileSize(this, tamanho) : "");
        l.addView(r);
        return r;
    }

    private void baixar(Video v, Video.Opcao o) {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        // cópia do que já foi achado: o download começa sem perguntar tudo de novo ao site
        String info = null;
        try {
            File f = File.createTempFile("info", ".json", getCacheDir());
            Files.write(f.toPath(), v.json.getBytes("UTF-8"));
            info = f.getPath();
        } catch (IOException e) { Log.w("BaixaVideo", "info: " + e); }
        startForegroundService(new Intent(this, Baixa.class).putExtra("link", v.link).putExtra("info", info)
            .putExtra("formato", o.formato).putExtra("junta", o.junta).putExtra("converte", o.converte).putExtra("lado", o.lado));
        if (Baixa.ocupado) avisa("Entrou na fila.");
    }

    private void mostra() {
        ve(R.id.andamento, Baixa.estado != null);
        escreve(R.id.estado, Baixa.estado);
        ProgressBar p = findViewById(R.id.barra);
        p.setVisibility(Baixa.ocupado ? View.VISIBLE : View.GONE);
        p.setIndeterminate(Baixa.porcento < 0);
        p.setProgress(Math.max(0, Baixa.porcento));
        escreve(R.id.cancelar, Baixa.ocupado ? "Cancelar" : "Ver baixados");
        if (vendoLista && Baixa.salvos != vistos) lista();
    }

    private void troca(boolean ver) {
        vendoLista = ver;
        ve(R.id.inicio, !ver);
        ve(R.id.lista, ver);
        escreve(R.id.nome, ver ? "Baixados" : "Baixa Vídeo");
        escreve(R.id.baixados, ver ? "Voltar" : "Baixados");
        findViewById(R.id.rolagem).scrollTo(0, 0);
        if (ver) lista();
    }
    private int vistos;
    /** Os arquivos que este app salvou; o Android deixa ler os próprios sem pedir permissão. */
    private void lista() {
        vistos = Baixa.salvos;
        LinearLayout l = findViewById(R.id.lista);
        l.removeAllViews();
        Uri tudo = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        try (Cursor c = getContentResolver().query(tudo, new String[]{"_id", "_display_name", "mime_type", "_size"},
                "relative_path LIKE ? AND owner_package_name=?", new String[]{"%/" + Baixa.PASTA + "/", getPackageName()}, "date_added DESC, _id DESC")) {
            for (int n = 0; c != null && n < 100 && c.moveToNext(); n++) {
                String nome = c.getString(1), mime = c.getString(2) == null ? "*/*" : c.getString(2);
                Uri u = ContentUris.withAppendedId(Baixa.colecao(mime), c.getLong(0));
                View r = linha(l, nome, mime.startsWith("audio/") ? "Áudio" : mime.startsWith("video/") ? "Vídeo" : "Arquivo", c.getLong(3), false);
                ImageView i = r.findViewById(R.id.icone);
                i.setImageResource(android.R.drawable.ic_menu_share);
                i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                i.setContentDescription("Enviar");
                float d = getResources().getDisplayMetrics().density;
                i.getLayoutParams().width = i.getLayoutParams().height = (int) (48 * d);
                i.setPadding((int) (11 * d), (int) (11 * d), (int) (11 * d), (int) (11 * d));
                i.setOnClickListener(v -> {
                    Intent e = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    e.setClipData(ClipData.newRawUri(nome, u));
                    startActivity(Intent.createChooser(e, null));
                });
                r.setOnClickListener(v -> {
                    try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
                    catch (ActivityNotFoundException e) { avisa("Nenhum app do celular abre este arquivo."); }
                });
            }
        }
        if (l.getChildCount() == 0) {
            TextView t = new TextView(this);
            t.setText("O que você baixar aparece aqui.");
            t.setTextSize(16);
            t.setTextColor(getColor(R.color.fraco));
            l.addView(t);
        }
    }
}
