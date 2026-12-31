package io.github.caranguejonabarra.ilha;

import android.animation.ValueAnimator;
import android.content.*;
import android.graphics.*;
import android.net.TrafficStats;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.media.session.PlaybackState;
import java.util.List;

/** A pílula preta. A janela tem tamanho fixo; o que cresce e encolhe é o desenho, e só ele recebe toque. */
class Ilha extends FrameLayout {
    static final int ESCONDIDA = 0, PARADA = 1, ATIVA = 2, AVISO = 3, ABERTA = 4;
    static final int CARGA = 0, BATERIA = 1, MENSAGEM = 2;
    private static final float NOME = 80; // o nome de quem mandou mensagem corta aqui
    private static final int RECADOS = 5; // a última página
    private final Servico s;
    private final View painel;
    private final Paginas paginas;
    private final Sinais sinais;
    private final Onda onda;
    private final float dp;
    private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG), foto = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path borda = new Path();
    private final RectF r = new RectF(), q = new RectF();
    private final int[] ids = {R.id.m1, R.id.m5, R.id.m10, R.id.m15, R.id.m30}, minutos = {1, 5, 10, 15, 30};

    private int estado = ESCONDIDA;
    private float metade; // o que sobra de cada lado da câmera na faixa de cima
    private float meio, topo, altura, vao, extra; // medidas da pílula, em pixels
    private float w, h, vw, vh, alvoW, alvoH;     // tamanho atual, velocidade e destino da mola
    private long antes;
    private boolean anda, arrasta;
    private Bitmap capaPronta;
    private float x0, y0;
    private final EditText busca, nota;
    private final Voz voz;
    private Runnable manda;   // o pedido falado que está para sair
    private EditText campo;   // o que está sendo digitado
    private String apagada, nomeFone;
    private long redeQuando, redeVeio, redeFoi;

    Ilha(Servico s) {
        super(s);
        this.s = s;
        dp = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        painel = LayoutInflater.from(new ContextThemeWrapper(s, R.style.Tema)).inflate(R.layout.painel, this, false);
        addView(painel);
        painel.setVisibility(INVISIBLE);
        painel.addOnLayoutChangeListener((v, a, b, c, d, e, f, g, i) -> { if (d - b != i - f && estado == ABERTA) post(this::mira); });

        clique(R.id.abre_player, () -> { s.fecha(); s.musica.abre(); });
        clique(R.id.anterior, s.musica::anterior);
        clique(R.id.tocar, s.musica::alterna);
        clique(R.id.proxima, s.musica::proxima);
        clique(R.id.outro, s.musica::troca);
        for (int i = 0; i < ids.length; i++) { int m = minutos[i]; clique(ids[i], () -> { s.tempo.comeca(m); s.fecha(); }); }
        clique(R.id.mais, () -> { s.tempo.mais(); s.atualiza(); });
        clique(R.id.segura, () -> { s.tempo.alterna(); s.atualiza(); });
        clique(R.id.cancela, () -> { s.tempo.cancela(); s.atualiza(); });
        clique(R.id.para, s::silencio);
        clique(R.id.crono_segura, () -> { s.crono.alterna(); s.atualiza(); });
        clique(R.id.crono_zera, () -> { s.crono.zera(); s.atualiza(); });
        clique(R.id.lanterna, s::lanterna);
        clique(R.id.print, s::print);
        clique(R.id.bloquear, s::bloqueia);
        clique(R.id.cronometro, () -> { s.crono.alterna(); s.atualiza(); });
        clique(R.id.versao, () -> { s.fecha(); s.ajustes(); });
        clique(R.id.ajustar, () -> { s.fecha(); s.ajustes(); });
        sinais = painel.findViewById(R.id.sinais);
        paginas = painel.findViewById(R.id.paginas);
        paginas.mudou = () -> { fone(); if (s.escreve && Math.abs(paginas.pos() - Math.round(paginas.pos())) > .3f) s.teclado(false); invalidate(); };
        clique(R.id.acesa, () -> s.naoApaga(!s.telaAcesa()));
        busca = painel.findViewById(R.id.busca);
        nota = painel.findViewById(R.id.nota);
        // quebra a linha em vez de rolar para o lado, mas o Enter continua pesquisando
        busca.setHorizontallyScrolling(false);
        busca.setMaxLines(3);
        for (EditText e : new EditText[]{busca, nota}) e.setOnTouchListener((v, m) -> { if (m.getActionMasked() == MotionEvent.ACTION_UP) { campo = e; e.requestFocus(); s.teclado(true); mostraTeclado(); } return false; });
        clique(R.id.pesquisar, this::pesquisa);
        clique(R.id.claude, () -> { String t = busca.getText().toString(); if (!t.isBlank()) { if (!Chat.tem(s)) busca.setText(""); s.claude(t); } });
        clique(R.id.resposta, () -> { String t = busca.getText().toString(); if (s.chat.ocupado() && !t.isBlank()) s.appClaude(t); });
        voz = new Voz(s, new Voz.Ouve() {
            @Override public void parcial(String t) { busca.setText(t); busca.setSelection(busca.length()); }
            @Override public void fim(String t) {
                String[] q = Voz.quem(t);
                ouviu();
                parcial(q[1]);
                Pedido p = "google".equals(q[0]) ? null : Pedido.de(q[1]);
                if (p != null) { postDelayed(manda = () -> { manda = null; if (estado != ABERTA) return; busca.setText(""); s.pedido(p); }, 500); return; }
                if (q[0] == null && Chat.tem(s)) q[0] = "claude"; // com a chave, vai sozinho
                if (q[0] == null) { s.adia(); return; } // sem chamar ninguém, a pessoa escolhe no botão
                // dá tempo de ler o que ela entendeu
                postDelayed(manda = () -> { manda = null; if (estado != ABERTA) return; if (q[0].equals("claude")) { if (!Chat.tem(s)) busca.setText(""); s.claude(q[1]); } else { busca.setText(""); s.pesquisa(q[1]); } }, Chat.tem(s) && q[0].equals("claude") ? 150 : 900);
            }
            @Override public void falhou(String porque) { ouviu(); busca.setText(""); busca.setHint(porque); s.adia(); }
            @Override public void chamado(String t) {
                if (t == null) { Log.i("Ilha", "escuta: não era com ele"); ouviu(); s.fecha(); return; }
                if (t.isEmpty()) { ouve(null); busca.setHint("Pode falar…"); return; } // só disse o nome
                fim("Claude, " + t);
            }
            @Override public void altura(float a) { View v = painel.findViewById(R.id.microfone); v.setScaleX(1 + .12f * a); v.setScaleY(1 + .12f * a); }
        });
        clique(R.id.microfone, () -> {
            if (voz.ouvindo()) { calaVoz(); s.adia(); return; }
            if (!Voz.pode(s)) { s.pedeMicrofone(); return; }
            ouve(null);
        });
        busca.setOnEditorActionListener((v, a, k) -> { if (k == null || k.getAction() == KeyEvent.ACTION_DOWN) pesquisa(); return true; });
        nota.setText(Servico.opcoes(s).getString("nota", ""));
        nota.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable t) { Servico.opcoes(s).edit().putString("nota", t.toString()).apply(); if (t.length() > 0) apagada = null; botoesNota(); }
        });
        clique(R.id.copiar, () -> { s.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Nota", nota.getText().toString())); });
        clique(R.id.limpar, () -> { if (nota.length() == 0 && apagada != null) nota.setText(apagada); else { String t = nota.getText().toString(); nota.setText(""); apagada = t; } botoesNota(); });
        ViewGroup g = painel.findViewById(R.id.recados);
        for (int i = 0; i < 3; i++) g.addView(LayoutInflater.from(painel.getContext()).inflate(R.layout.recado, g, false));
        botoesNota();
        onda = painel.findViewById(R.id.trilha);
        onda.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean dedo) { if (dedo) texto(R.id.passou, Tempo.relogio(s.musica.duracao * p / 1000, false)); }
            @Override public void onStartTrackingTouch(SeekBar b) { arrasta = true; }
            @Override public void onStopTrackingTouch(SeekBar b) { arrasta = false; s.musica.vai(s.musica.duracao * b.getProgress() / 1000); }
        });
        ((SeekBar) painel.findViewById(R.id.volume)).setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean dedo) { if (dedo) s.som(p); }
            @Override public void onStartTrackingTouch(SeekBar b) { arrasta = true; paginas.requestDisallowInterceptTouchEvent(true); }
            @Override public void onStopTrackingTouch(SeekBar b) { arrasta = false; }
        });
        setOnClickListener(v -> { if (estado != ABERTA) s.abre(); });
    }
    /** Começa a ouvir a pergunta; quando chamaram pelo nome, ela já vem começada. */
    void ouve(Escuta.Som som) {
        s.chat.para();
        s.teclado(false);
        busca.setText("");
        busca.setHint("Ouvindo…");
        painel.findViewById(R.id.microfone).setActivated(true);
        s.musica.cala(); // antes de abrir o microfone, para a música não entrar na frase
        voz.comeca(som);
        s.atualiza();
        s.adia();
    }
    void perguntas() { paginas.vai(3, false); }
    boolean ouvindo() { return voz.ouvindo(); }
    void calaVoz() { if (manda != null) { removeCallbacks(manda); manda = null; } if (!voz.ouvindo() && !painel.findViewById(R.id.microfone).isActivated()) { busca.setHint(R.string.pergunte); return; } voz.para(); ouviu(); }
    private void ouviu() { View v = painel.findViewById(R.id.microfone); v.setActivated(false); v.setScaleX(1); v.setScaleY(1); busca.setHint(R.string.pergunte); post(s::atualiza); }
    private void pesquisa() { String t = busca.getText().toString(); if (t.isBlank()) return; busca.setText(""); s.pesquisa(t); }
    private void botoesNota() {
        boolean tem = nota.length() > 0, volta = !tem && apagada != null;
        texto(R.id.limpar, volta ? "Desfazer" : "Limpar");
        for (int id : new int[]{R.id.copiar, R.id.limpar}) { View v = painel.findViewById(id); boolean vale = tem || (volta && id == R.id.limpar); v.setEnabled(vale); v.setAlpha(vale ? 1 : .4f); }
    }
    private void mostraTeclado() { if (campo != null && hasWindowFocus()) s.getSystemService(InputMethodManager.class).showSoftInput(campo, 0); }
    @Override public void onWindowFocusChanged(boolean tem) { super.onWindowFocusChanged(tem); if (tem && s.escreve) post(this::mostraTeclado); }
    /** Digitando, a janela inteira recebe toque: assim tocar fora da ilha fecha, em vez de cair no app de baixo. */
    void foco(boolean sim) {
        if (!sim) { s.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0); if (campo != null) campo.clearFocus(); campo = null; }
        regiao();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && estado == ABERTA) { if (e.getAction() == KeyEvent.ACTION_UP) s.fecha(); return true; }
        return super.dispatchKeyEvent(e);
    }
    private void fone() { mostra(R.id.fone, nomeFone != null && paginas.pos() < .5f); }
    private void clique(int id, Runnable f) { painel.findViewById(id).setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); s.adia(); f.run(); }); }
    private void texto(int id, String t) { TextView v = painel.findViewById(id); if (!t.contentEquals(v.getText())) v.setText(t); }
    private void mostra(int id, boolean v) { painel.findViewById(id).setVisibility(v ? VISIBLE : GONE); }

    /** Onde a câmera está e quanto a pessoa ajustou. */
    void mede(int telaW, Rect camera, int maisW, int maisH, int maisY) {
        meio = telaW / 2f;
        vao = 26 * dp;
        altura = 28 * dp;
        float centro = 18 * dp;
        // câmera no canto fica fora da pílula; no meio, fica dentro
        if (camera != null && !camera.isEmpty() && Math.abs(camera.exactCenterX() - meio) < telaW * .15f) {
            meio = camera.exactCenterX();
            vao = Math.min(camera.width(), 90 * dp) + 4 * dp;
            altura = Math.max(altura, Math.min(camera.height() + 2 * dp, 44 * dp));
            centro = camera.exactCenterY();
        }
        altura = Math.max(22 * dp, altura + maisH * dp);
        extra = maisW * dp;
        topo = Math.max(0, Math.max(2 * dp, centro - altura / 2) + maisY * dp);
        capaPronta = null;
        LayoutParams p = (LayoutParams) painel.getLayoutParams();
        p.width = (int) Math.min(telaW - 16 * dp, 400 * dp);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.leftMargin = (int) Math.max(8 * dp, Math.min(meio - p.width / 2f, telaW - 8 * dp - p.width));
        p.topMargin = (int) topo;
        painel.setLayoutParams(p);
        painel.setPadding(painel.getPaddingLeft(), 0, painel.getPaddingRight(), painel.getPaddingBottom());
        View f = painel.findViewById(R.id.faixa);
        f.getLayoutParams().height = (int) Math.max(altura, 24 * dp);
        View v = painel.findViewById(R.id.vao);
        v.getLayoutParams().width = (int) vao;
        v.requestLayout();
        metade = (p.width - 36 * dp - vao) / 2;
        mira();
    }

    void vai(int novo) {
        boolean mudou = novo != estado;
        if (mudou && estado == ESCONDIDA) { setVisibility(VISIBLE); w = vao; h = altura; vw = vh = 0; }
        // abre na página do que está acontecendo
        if (mudou && novo == ABERTA) paginas.vai(estado == AVISO && s.avisoTipo == MENSAGEM ? RECADOS : s.musica.tem() ? 0 : s.tempo.tem() || s.crono.tem() ? 1 : 2, false);
        estado = novo;
        preenche();
        if (novo == ABERTA) painel.setVisibility(VISIBLE);
        mira();
    }
    int estado() { return estado; }

    private void mira() {
        float larga = switch (estado) {
            case ESCONDIDA -> 0;
            case PARADA -> vao + 28 * dp;
            case ATIVA -> vao + 2 * Math.max((conta().isEmpty() ? 36 : 52) * dp, conta().isEmpty() ? 0 : letra().measureText(conta().replaceAll("\\d", "0")) + 14 * dp);
            case AVISO -> vao + 2 * (s.avisoTipo == MENSAGEM ? Math.max(altura + 6 * dp, Math.min(NOME * dp, letra().measureText(s.avisoTexto)) + 18 * dp)
                : Math.max(letra().measureText(s.avisoTexto) + 18 * dp, letra().measureText("100%") + 48 * dp));
            default -> painel.getLayoutParams().width;
        };
        alvoW = estado == ABERTA || estado == ESCONDIDA ? larga : Math.min(larga + extra, painel.getLayoutParams().width);
        alvoH = estado == ABERTA ? Math.max(altura, painel.getHeight()) : altura;
        regiao();
        if (!ValueAnimator.areAnimatorsEnabled()) { w = alvoW; h = alvoH; vw = vh = 0; assenta(); return; }
        if (!anda) { anda = true; antes = 0; postOnAnimation(mola); }
    }
    /** Só a pílula (ou o painel aberto) segura o toque; o resto da janela deixa passar para o app de baixo. */
    private void regiao() {
        AttachedSurfaceControl a = getRootSurfaceControl();
        if (a == null) return;
        if (s.escreve && estado == ABERTA) { a.setTouchableRegion(new Region(0, 0, getWidth(), getHeight())); return; }
        RectF t = new RectF();
        caixa(t, alvoW, alvoH);
        if (estado != ABERTA) t.inset(-6 * dp, -6 * dp);
        Rect i = new Rect();
        t.roundOut(i);
        a.setTouchableRegion(new Region(i));
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(this::regiao); }

    private final Runnable mola = new Runnable() {
        @Override public void run() {
            long agora = SystemClock.uptimeMillis();
            float t = antes == 0 ? .016f : Math.min(.05f, (agora - antes) / 1000f);
            antes = agora;
            float k = 340, atrito = estado == ABERTA || estado == AVISO ? 27 : 32;
            for (int i = 0; i < 4; i++) { // em pedacinhos, para não estourar se um quadro atrasar
                float d = t / 4;
                vw += (k * (alvoW - w) - atrito * vw) * d; w += vw * d;
                vh += (k * (alvoH - h) - atrito * vh) * d; h += vh * d;
            }
            if (Math.abs(alvoW - w) < .5f && Math.abs(alvoH - h) < .5f && Math.abs(vw) < 8 && Math.abs(vh) < 8) { w = alvoW; h = alvoH; vw = vh = 0; anda = false; assenta(); return; }
            quadro();
            postOnAnimation(this);
        }
    };
    /** Some na hora, sem animação: com a tela apagando, os quadros param e ela piscaria na tela de bloqueio. */
    void some() { removeCallbacks(mola); w = alvoW; h = alvoH; vw = vh = 0; anda = false; assenta(); }
    private void assenta() {
        // de novo com a janela já à mostra: a área informada antes de ela aparecer pode se perder, e aí ela segura os toques de meia tela
        regiao();
        s.tocavel();
        quadro();
        if (estado != ABERTA) painel.setVisibility(INVISIBLE);
        if (estado == ESCONDIDA) setVisibility(GONE);
    }
    private float aberto() { float tudo = painel.getHeight() - altura; return tudo <= 0 ? 0 : Math.max(0, Math.min(1, (h - altura) / tudo)); }
    private void quadro() { painel.setAlpha(Math.max(0, Math.min(1, (aberto() - .35f) / .5f))); invalidate(); }

    private void caixa(RectF o, float larg, float alt) {
        float p = Math.max(0, Math.min(1, painel.getHeight() <= altura ? 0 : (alt - altura) / (painel.getHeight() - altura)));
        LayoutParams l = (LayoutParams) painel.getLayoutParams();
        float c = meio + (l.leftMargin + l.width / 2f - meio) * p; // câmera fora do centro: o painel volta para dentro da tela
        o.set(c - larg / 2, topo, c + larg / 2, topo + Math.max(0, alt));
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (w < 1) return;
        caixa(r, w, h);
        float raio = Math.min(r.height() / 2, 30 * dp);
        tinta.setStyle(Paint.Style.FILL);
        tinta.setColor(Color.BLACK);
        c.drawRoundRect(r, raio, raio, tinta);
        borda.rewind();
        borda.addRoundRect(r, raio, raio, Path.Direction.CW);
        c.save();
        c.clipPath(borda);
        int a = (int) (255 * Math.max(0, 1 - aberto() * 4));
        if (a > 0) fechada(c, a);
        super.dispatchDraw(c);
        if (aberto() > .4f && !s.tocandoAlarme()) { // em que página está
            tinta.setStyle(Paint.Style.FILL);
            int n = paginas.getChildCount();
            float larg = n * 6 * dp + 14 * dp + (n - 1) * 6 * dp, x = r.centerX() - larg / 2, y = topo + painel.getHeight() - 13 * dp;
            for (int i = 0; i < n; i++) {
                float perto = Math.max(0, 1 - Math.abs(i - paginas.pos())), l = (6 + 14 * perto) * dp;
                tinta.setColor(Color.WHITE);
                tinta.setAlpha((int) ((80 + 175 * perto) * painel.getAlpha()));
                c.drawRoundRect(x, y - 3 * dp, x + l, y + 3 * dp, 3 * dp, 3 * dp, tinta);
                x += l + 6 * dp;
            }
        }
        c.restore();
        // um fio claro para a ilha não sumir em fundo preto
        tinta.setStyle(Paint.Style.STROKE);
        tinta.setStrokeWidth(dp);
        tinta.setColor(0x24ffffff);
        r.inset(dp / 2, dp / 2);
        c.drawRoundRect(r, raio, raio, tinta);
    }

    /** O tempo que aparece na pílula: timer primeiro, depois cronômetro. */
    private String conta() { return s.tempo.tem() ? Tempo.relogio(s.tempo.falta(), true) : s.crono.tem() ? Tempo.relogio(s.crono.passou(), false) : ""; }
    /** O tamanho acompanha a pílula, e a pílula acompanha a largura do texto: assim nada passa por cima da câmera. */
    private Paint letra() {
        tinta.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tinta.setTextSize(Math.min(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()), altura * .56f));
        return tinta;
    }

    private void fechada(Canvas c, int a) {
        float y = topo + altura / 2, folga = altura * .18f + 2 * dp, lado = altura - 2 * folga + 2 * dp;
        tinta.setStyle(Paint.Style.FILL);
        letra();
        float base = y - (tinta.ascent() + tinta.descent()) / 2, esq = r.left + folga + 2 * dp, dir = r.right - folga - 3 * dp;
        if (estado == AVISO) {
            tinta.setColor(Color.WHITE); tinta.setAlpha(a);
            if (s.avisoTipo == MENSAGEM) {
                if (s.recado != null && s.recado.icone != null) { s.recado.icone.setBounds((int) esq, (int) (y - lado / 2), (int) (esq + lado), (int) (y + lado / 2)); s.recado.icone.setAlpha(a); s.recado.icone.draw(c); s.recado.icone.setAlpha(255); }
                tinta.setTextAlign(Paint.Align.RIGHT);
                c.drawText(android.text.TextUtils.ellipsize(s.avisoTexto, new android.text.TextPaint(tinta), NOME * dp, android.text.TextUtils.TruncateAt.END).toString(), dir - 2 * dp, base, tinta);
                tinta.setTextAlign(Paint.Align.LEFT);
                return;
            }
            int cor = s.carga <= 20 ? 0xffff6b5e : 0xff4be08a;
            c.drawText(s.avisoTexto, esq + 4 * dp, base, tinta);
            // pilha com o nível dentro
            float bl = 25 * dp, ba = 12 * dp;
            q.set(dir - bl - 2 * dp, y - ba / 2, dir - 2 * dp, y + ba / 2);
            tinta.setColor(0xff3a3a40); tinta.setAlpha(a);
            c.drawRoundRect(q, 4 * dp, 4 * dp, tinta);
            c.drawRoundRect(q.right + dp, y - 2.5f * dp, q.right + 3 * dp, y + 2.5f * dp, dp, dp, tinta);
            tinta.setColor(cor); tinta.setAlpha(a);
            q.right = q.left + Math.max(6 * dp, bl * s.carga / 100f);
            c.drawRoundRect(q, 4 * dp, 4 * dp, tinta);
            tinta.setTextAlign(Paint.Align.RIGHT);
            c.drawText(s.carga + "%", dir - bl - 8 * dp, base, tinta);
            tinta.setTextAlign(Paint.Align.LEFT);
            return;
        }
        if (estado != ATIVA && estado != ABERTA) return;
        boolean musica = s.musica.tem(), tempo = s.tempo.tem(), crono = s.crono.tem();
        if (musica) {
            if (s.musica.capa != null) {
                if (capaPronta == null) capaPronta = redonda(s.musica.capa, (int) lado);
                foto.setAlpha(a);
                c.drawBitmap(capaPronta, esq, y - lado / 2, foto);
            } else {
                android.graphics.drawable.Drawable n = s.musica.icone();
                if (n == null) n = getContext().getDrawable(R.drawable.nota);
                n.setBounds((int) esq, (int) (y - lado / 2), (int) (esq + lado), (int) (y + lado / 2));
                n.setAlpha(a);
                n.draw(c);
            }
        } else if (tempo || crono) {
            tinta.setStyle(Paint.Style.STROKE);
            tinta.setStrokeWidth(2.5f * dp);
            tinta.setStrokeCap(Paint.Cap.ROUND);
            q.set(esq + 2 * dp, y - lado / 2 + 2 * dp, esq + lado - 2 * dp, y + lado / 2 - 2 * dp);
            tinta.setColor(0xff3a3a40); tinta.setAlpha(a);
            c.drawOval(q, tinta);
            tinta.setColor(tempo ? 0xffffc629 : 0xffffffff); tinta.setAlpha(a);
            // o cronômetro dá uma volta por minuto
            c.drawArc(q, -90, tempo ? -360 * s.tempo.fracao() : 360 * (s.crono.passou() % 60000) / 60000f, false, tinta);
            tinta.setStyle(Paint.Style.FILL);
        }
        if (tempo || crono) {
            tinta.setColor(tempo ? 0xffffc629 : 0xffffffff); tinta.setAlpha((tempo ? s.tempo.pausado() : !s.crono.anda()) ? a * 6 / 10 : a);
            tinta.setFontFeatureSettings("tnum");
            tinta.setTextAlign(Paint.Align.RIGHT);
            c.drawText(conta(), dir, base, tinta);
            tinta.setTextAlign(Paint.Align.LEFT);
            tinta.setFontFeatureSettings(null);
        } else if (musica) {
            tinta.setColor(s.musica.cor); tinta.setAlpha(a);
            double t = SystemClock.uptimeMillis() / 1000.0;
            for (int i = 0; i < 4; i++) {
                double onda = s.musica.tocando() ? .5 + .28 * Math.sin(t * (7 + i * 1.7) + i * 2) + .22 * Math.sin(t * (11 - i) + i) : .12;
                float alt = (float) (3 * dp + (lado - 5 * dp) * onda), x = dir - (4 - i) * 4.6f * dp;
                c.drawRoundRect(x, y - alt / 2, x + 3 * dp, y + alt / 2, 1.5f * dp, 1.5f * dp, tinta);
            }
        }
    }
    private Bitmap redonda(Bitmap b, int l) {
        Bitmap o = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(l / (float) b.getWidth(), l / (float) b.getHeight());
        sh.setLocalMatrix(m);
        p.setShader(sh);
        new Canvas(o).drawRoundRect(0, 0, l, l, l * .28f, l * .28f, p);
        return o;
    }

    /** A capa mudou: a miniatura precisa ser refeita. */
    void capaNova() { capaPronta = null; }

    void preenche() {
        Musica m = s.musica;
        Tempo t = s.tempo;
        boolean toca = s.tocandoAlarme();
        setContentDescription(toca ? "Ilha: acabou o tempo" : (m.tem() ? "Ilha: " + m.nome + ", " + m.artista : t.tem() ? "Ilha: timer" : s.crono.tem() ? "Ilha: cronômetro" : "Ilha") + ". Toque para abrir");
        if (estado != ABERTA) { invalidate(); return; }
        mostra(R.id.paginas, !toca);
        mostra(R.id.pontinhos, !toca);
        mostra(R.id.correndo, t.tem());
        mostra(R.id.escolher, !t.tem());
        mostra(R.id.acabou, toca);
        mostra(R.id.contando, s.crono.tem());
        mostra(R.id.cronometro, !s.crono.tem());
        boolean fala = s.chat.ocupado();
        if (fala) texto(R.id.resposta, s.chat.resposta);
        if (!fala && painel.findViewById(R.id.resposta).getVisibility() == VISIBLE && !voz.ouvindo()) busca.setText("");
        mostra(R.id.resposta, fala);
        mostra(R.id.versao, !toca && Atualiza.estado == Atualiza.TEM);
        botao(R.id.crono_segura, s.crono.anda(), "Pausar o cronômetro", "Continuar o cronômetro");
        painel.findViewById(R.id.lanterna).setActivated(s.acesaLanterna);
        painel.findViewById(R.id.lanterna).setContentDescription(s.acesaLanterna ? "Apagar a lanterna" : "Acender a lanterna");
        hora();
        // o nome do fone cabe entre a hora e a câmera
        TextView hr = painel.findViewById(R.id.hora);
        ((TextView) painel.findViewById(R.id.fone)).setMaxWidth((int) Math.max(20 * dp, metade - hr.getPaint().measureText("00:00") - 16 * dp));
        painel.findViewById(R.id.acesa).setActivated(s.telaAcesa());
        nomeFone = s.fone();
        if (nomeFone != null) { texto(R.id.fone, nomeFone); painel.findViewById(R.id.fone).setContentDescription("Som em: " + nomeFone); }
        fone();
        recados();
        SeekBar vol = painel.findViewById(R.id.volume);
        if (!arrasta) { vol.setMax(s.volumeMaximo()); vol.setProgress(s.volume()); }
        texto(R.id.nome, m.tem() ? m.nome : "Nada tocando");
        texto(R.id.artista, m.tem() ? m.artista : "O play continua de onde parou");
        mostra(R.id.artista, !m.tem() || !m.artista.isEmpty());
        ImageView c = painel.findViewById(R.id.capa);
        if (m.capa != null) { c.setScaleType(ImageView.ScaleType.CENTER_CROP); c.setImageBitmap(m.capa); } else if (m.icone() != null) { c.setScaleType(ImageView.ScaleType.CENTER_INSIDE); c.setImageDrawable(m.icone()); } else { c.setScaleType(ImageView.ScaleType.CENTER); c.setImageResource(R.drawable.nota); }
        // de que app vem; sem capa, o ícone já está no lugar dela
        mostra(R.id.player, m.capa != null && m.icone() != null);
        ((ImageView) painel.findViewById(R.id.player)).setImageDrawable(m.icone());
        ImageButton o = painel.findViewById(R.id.outro);
        o.setImageDrawable(m.iconeOutro());
        o.setContentDescription("Trocar para " + m.nomeOutro());
        mostra(R.id.outro, m.iconeOutro() != null);
        boolean pula = m.pula();
        ((ImageButton) painel.findViewById(R.id.anterior)).setImageResource(pula ? R.drawable.menos10 : R.drawable.anterior);
        ((ImageButton) painel.findViewById(R.id.proxima)).setImageResource(pula ? R.drawable.mais10 : R.drawable.proxima);
        painel.findViewById(R.id.anterior).setContentDescription(pula ? "Voltar 10 segundos" : "Música anterior");
        painel.findViewById(R.id.proxima).setContentDescription(pula ? "Avançar 10 segundos" : "Próxima música");
        botao(R.id.tocar, m.tocando(), "Pausar", "Tocar");
        mostra(R.id.linha, m.duracao > 0 && m.tem());
        onda.mostra(m.cor, m.tocando());
        List<PlaybackState.CustomAction> x = m.extras();
        extra(R.id.extra1, x.size() > 0 ? x.get(0) : null);
        extra(R.id.extra2, x.size() > 1 ? x.get(1) : null);
        botao(R.id.segura, !t.pausado(), "Pausar o timer", "Continuar o timer");
        relogios();
    }
    private void recados() {
        ViewGroup g = painel.findViewById(R.id.recados);
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            Avisos.Msg m = i < Avisos.lista.size() ? Avisos.lista.get(i) : null;
            v.setVisibility(m == null ? GONE : VISIBLE);
            if (m == null) continue;
            ((ImageView) v.findViewById(R.id.recado_icone)).setImageDrawable(m.icone);
            ((TextView) v.findViewById(R.id.recado_quem)).setText(m.quem);
            ((TextView) v.findViewById(R.id.recado_texto)).setText(m.texto.isEmpty() ? m.app : m.texto);
            v.setOnClickListener(x -> { s.fecha(); Avisos.abre(m); });
        }
        boolean liga = Avisos.eu == null;
        mostra(R.id.sem_recado, Avisos.lista.isEmpty());
        texto(R.id.sem_recado, liga ? "Toque para ligar as mensagens" : "Nenhuma mensagem nova");
        painel.findViewById(R.id.sem_recado).setOnClickListener(liga ? x -> { s.fecha(); s.ajustes(); } : null);
    }
    private void hora() { texto(R.id.hora, android.text.format.DateFormat.format(android.text.format.DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm", new java.util.Date()).toString()); sinais.olha(s.carga, s.ligada); }
    /** Mede a cada segundo, só com a ilha aberta. */
    private void rede() {
        long agora = SystemClock.elapsedRealtime(), veio = TrafficStats.getTotalRxBytes(), foi = TrafficStats.getTotalTxBytes(), t = agora - redeQuando;
        if (t < 900) return;
        if (t < 3000) texto(R.id.rede, "↓ " + ritmo((veio - redeVeio) * 1000 / t) + "\n↑ " + ritmo((foi - redeFoi) * 1000 / t));
        else texto(R.id.rede, "↓ …\n↑ …");
        redeQuando = agora; redeVeio = veio; redeFoi = foi;
    }
    private static String ritmo(long b) { b = Math.max(0, b); return b < 1000000 ? b / 1000 + " KB/s" : String.format(new java.util.Locale("pt", "BR"), "%.1f MB/s", b / 1e6); }
    private void extra(int id, PlaybackState.CustomAction a) {
        ImageButton b = painel.findViewById(id);
        android.graphics.drawable.Drawable d = a == null ? null : s.musica.icone(a);
        b.setVisibility(d == null ? INVISIBLE : VISIBLE); // guarda o lugar, para o play ficar no meio
        if (d == null) return;
        d.mutate().setTint(Color.WHITE);
        b.setImageDrawable(d);
        b.setContentDescription(a.getName());
        b.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); s.adia(); s.musica.extra(a); });
    }
    private void botao(int id, boolean anda, String pausa, String toca) {
        ImageButton b = painel.findViewById(id);
        b.setImageResource(anda ? R.drawable.pausar : R.drawable.tocar);
        b.setContentDescription(anda ? pausa : toca);
    }
    /** O que muda sozinho com o passar do tempo. */
    void relogios() {
        invalidate();
        if (estado != ABERTA) return;
        rede();
        hora();
        if (s.crono.tem()) texto(R.id.passando, Tempo.relogio(s.crono.passou(), false));
        if (s.tempo.tem()) texto(R.id.falta, Tempo.relogio(s.tempo.falta(), true));
        if (s.musica.tem() && s.musica.duracao > 0 && !arrasta) {
            long p = s.musica.posicao();
            onda.setProgress((int) (p * 1000 / s.musica.duracao));
            texto(R.id.passou, Tempo.relogio(p, false));
            texto(R.id.total, Tempo.relogio(s.musica.duracao, false));
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (estado != ABERTA) return true;
        s.adia();
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getRawX(); y0 = e.getRawY(); }
        return e.getActionMasked() == MotionEvent.ACTION_MOVE && !arrasta && y0 - e.getRawY() > 20 * dp && y0 - e.getRawY() > Math.abs(e.getRawX() - x0);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        int q = e.getActionMasked();
        if (q == MotionEvent.ACTION_OUTSIDE) { if (estado == ABERTA && !s.escreve) s.fecha(); /* digitando, o toque de fora é no teclado */ return true; }
        if (estado == ABERTA) {
            if (q == MotionEvent.ACTION_DOWN) { caixa(r, w, h); if (!r.contains(e.getX(), e.getY())) s.fecha(); return true; }
            if (q == MotionEvent.ACTION_MOVE && y0 - e.getRawY() > 20 * dp && y0 - e.getRawY() > Math.abs(e.getRawX() - x0)) s.fecha();
            return true;
        }
        return super.onTouchEvent(e);
    }

    private int telaLarga() { return getWidth(); }
    /** Para o teste automático: em que pé está e onde ficam os botões. */
    void conta(java.io.PrintWriter p) {
        p.println("ILHA estado=" + estado + " musica=" + s.musica.nome + " tocando=" + s.musica.tocando() + " timer=" + (s.tempo.tem() ? s.tempo.falta() / 1000 : -1) + " alarme=" + s.tocandoAlarme() + " carga=" + s.carga + " crono=" + (s.crono.tem() ? s.crono.passou() / 1000 : -1) + " lanterna=" + s.acesaLanterna + " aviso=" + s.avisoTipo + " acesa=" + s.telaAcesa() + " escreve=" + s.escreve + " ouve=" + voz.ouvindo() + " busca=" + busca.length() + " nota=" + nota.length() + " recados=" + Avisos.lista.size() + " player=" + s.musica.player() + " sinais=" + sinais.conta() + " escudo=" + s.escudo() + " chat=" + s.chat.estado() + " falou=" + s.chat.falou() + " escuta=" + s.escuta.anda() + " chamadas=" + s.escuta.vezes);
        p.println("ILHA pilula " + (int) meio + " " + (int) (topo + altura / 2) + " tamanho " + (int) w + "x" + (int) h);
        if (estado == ABERTA) aperto(painel, p);
        p.println("ILHA pagina=" + paginas.atual());
        int[] o = new int[2];
        for (int id : new int[]{R.id.tocar, R.id.proxima, R.id.anterior, R.id.m1, R.id.m5, R.id.mais, R.id.segura, R.id.cancela, R.id.para, R.id.lanterna, R.id.print, R.id.bloquear, R.id.cronometro, R.id.crono_segura, R.id.crono_zera, R.id.versao, R.id.extra1, R.id.extra2, R.id.outro, R.id.ajustar, R.id.acesa, R.id.rede, R.id.busca, R.id.pesquisar, R.id.claude, R.id.microfone, R.id.nota, R.id.copiar, R.id.limpar, R.id.recados, R.id.fone, R.id.resposta}) {
            View v = painel.findViewById(id);
            v.getLocationOnScreen(o);
            if (v.isShown() && o[0] >= 0 && o[0] < telaLarga()) p.println("ILHA " + getResources().getResourceEntryName(id) + " " + (o[0] + v.getWidth() / 2) + " " + (o[1] + v.getHeight() / 2));
        }
    }
    /** Aponta texto cortado e coisa em cima de coisa no painel aberto. */
    private void aperto(View v, java.io.PrintWriter p) {
        if (v.getVisibility() != VISIBLE) return;
        String n = v.getId() > 0 ? getResources().getResourceEntryName(v.getId()) : v.getClass().getSimpleName();
        if (v instanceof TextView x && x.getLayout() != null && v.getId() != R.id.nome && v.getId() != R.id.artista && v.getId() != R.id.recado_quem && v.getId() != R.id.recado_texto && v.getId() != R.id.fone && !(v instanceof EditText)
            && (x.getLayout().getEllipsisCount(0) > 0 || x.getLayout().getLineWidth(0) > x.getWidth() - x.getTotalPaddingLeft() - x.getTotalPaddingRight() + 1 || x.getLayout().getHeight() > x.getHeight() + 1)) p.println("ILHA APERTO cortado " + n + " " + x.getText());
        if (!(v instanceof ViewGroup g)) return;
        for (int i = 0; i < g.getChildCount(); i++) {
            View a = g.getChildAt(i);
            if (a.getVisibility() != VISIBLE || (v == paginas && i != paginas.atual())) continue;
            if (a.getRight() > g.getWidth() + 4 * dp || a.getBottom() > g.getHeight() + 1) p.println("ILHA APERTO fora " + n + " filho " + i);
            for (int j = i + 1; j < g.getChildCount(); j++) {
                View b = g.getChildAt(j);
                if (v != paginas && b.getVisibility() == VISIBLE && a.getLeft() < b.getRight() - 1 && b.getLeft() < a.getRight() - 1 && a.getTop() < b.getBottom() - 1 && b.getTop() < a.getBottom() - 1) p.println("ILHA APERTO sobreposto " + n + " filhos " + i + " e " + j);
            }
            aperto(a, p);
        }
    }
}
