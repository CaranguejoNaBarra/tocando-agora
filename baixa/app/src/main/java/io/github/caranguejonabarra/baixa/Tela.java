package io.github.caranguejonabarra.baixa;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.regex.*;

public class Tela extends Activity {
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private EditText link;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.tela);
        link = findViewById(R.id.link);
        findViewById(R.id.colar).setOnClickListener(v -> {
            ClipData c = getSystemService(ClipboardManager.class).getPrimaryClip();
            poe(c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).coerceToText(this));
        });
        findViewById(R.id.baixar).setOnClickListener(v -> baixar());
        link.setOnEditorActionListener((v, a, e) -> { baixar(); return true; });
        findViewById(R.id.cancelar).setOnClickListener(v -> Baixa.cancela());
        if (b == null) recebe(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); recebe(i); }
    @Override protected void onStart() { super.onStart(); Baixa.aoMudar = this::mostra; mostra(); lista(); }
    @Override protected void onStop() { Baixa.aoMudar = null; super.onStop(); }

    private void recebe(Intent i) {
        // aberto pela lista de recentes, o Android repete o compartilhamento antigo
        if (Intent.ACTION_SEND.equals(i.getAction()) && (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) poe(i.getCharSequenceExtra(Intent.EXTRA_TEXT));
    }
    private static String acha(CharSequence t) {
        Matcher m = LINK.matcher(t == null ? "" : t);
        return m.find() ? m.group() : null;
    }
    private void poe(CharSequence t) {
        String u = acha(t);
        if (u == null) avisa("Não achei nenhum link para colar."); else link.setText(u);
    }
    private void avisa(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private void baixar() {
        String t = link.getText().toString().trim(), u = acha(t);
        if (u == null && t.matches("[\\w-]+(\\.[\\w-]+)+/\\S+")) u = "https://" + t;
        if (u == null) { avisa("Cole um link que comece com https://"); return; }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        int tipo = ((RadioGroup) findViewById(R.id.tipo)).getCheckedRadioButtonId();
        startForegroundService(new Intent(this, Baixa.class).putExtra("link", u)
            .putExtra("tipo", tipo == R.id.som ? "som" : tipo == R.id.leve ? "leve" : "melhor"));
        link.setText("");
    }

    private void mostra() {
        findViewById(R.id.andamento).setVisibility(Baixa.estado == null ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.estado)).setText(Baixa.estado);
        ProgressBar p = findViewById(R.id.barra);
        p.setVisibility(Baixa.ocupado ? View.VISIBLE : View.GONE);
        p.setIndeterminate(Baixa.porcento < 0);
        p.setProgress(Math.max(0, Baixa.porcento));
        findViewById(R.id.cancelar).setVisibility(Baixa.ocupado ? View.VISIBLE : View.GONE);
        if (Baixa.salvos != vistos) lista();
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
            for (int n = 0; c != null && n < 50 && c.moveToNext(); n++) {
                String mime = c.getString(2) == null ? "*/*" : c.getString(2);
                l.addView(linha(c.getString(1), mime, c.getLong(3), ContentUris.withAppendedId(Baixa.colecao(mime), c.getLong(0))));
            }
        }
        findViewById(R.id.titulo).setVisibility(l.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }
    private View linha(String nome, String mime, long tamanho, Uri u) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackgroundResource(R.drawable.cartao);
        r.setPadding((int) (16 * d), (int) (6 * d), 0, (int) (6 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = (int) (10 * d);
        r.setLayoutParams(p);
        TextView t = new TextView(this);
        t.setText(nome + "\n" + android.text.format.Formatter.formatShortFileSize(this, tamanho));
        t.setTextSize(15);
        t.setTextColor(getColor(R.color.claro));
        t.setMaxLines(3);
        t.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText("Enviar");
        b.setAllCaps(false);
        b.setTextColor(getColor(R.color.amarelo));
        b.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri(nome, u));
            startActivity(Intent.createChooser(i, null));
        });
        r.addView(b);
        r.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
            catch (ActivityNotFoundException e) { avisa("Nenhum app do celular abre este arquivo."); }
        });
        return r;
    }
}
