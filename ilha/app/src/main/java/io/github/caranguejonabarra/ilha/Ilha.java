package io.github.caranguejonabarra.ilha;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

/** A pílula preta. A janela tem tamanho fixo; o que cresce e encolhe é o desenho, e só ele recebe toque. */
class Ilha extends FrameLayout {
    static final int ESCONDIDA = 0, PARADA = 1, ATIVA = 2, AVISO = 3, ABERTA = 4;
    private final Servico s;
    private final View painel;
    private final float dp;
    private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG), foto = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path borda = new Path();
    private final RectF r = new RectF(), q = new RectF();
    private final int[] ids = {R.id.m1, R.id.m5, R.id.m10, R.id.m15, R.id.m30}, minutos = {1, 5, 10, 15, 30};

    private int estado = ESCONDIDA;
    private float meio, topo, altura, vao, extra; // medidas da pílula, em pixels
    private float w, h, vw, vh, alvoW, alvoH;     // tamanho atual, velocidade e destino da mola
    private long antes;
    private boolean anda, arrasta;
    private Bitmap capaPronta;
    private float x0, y0;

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
        for (int i = 0; i < ids.length; i++) { int m = minutos[i]; clique(ids[i], () -> { s.tempo.comeca(m); s.fecha(); }); }
        clique(R.id.mais, () -> { s.tempo.mais(); s.atualiza(); });
        clique(R.id.segura, () -> { s.tempo.alterna(); s.atualiza(); });
        clique(R.id.cancela, () -> { s.tempo.cancela(); s.atualiza(); });
        clique(R.id.para, s::silencio);
        ((SeekBar) painel.findViewById(R.id.trilha)).setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean dedo) { if (dedo) texto(R.id.passou, Tempo.relogio(s.musica.duracao * p / 1000, false)); }
            @Override public void onStartTrackingTouch(SeekBar b) { arrasta = true; }
            @Override public void onStopTrackingTouch(SeekBar b) { arrasta = false; s.musica.vai(s.musica.duracao * b.getProgress() / 1000); }
        });
        setOnClickListener(v -> { if (estado != ABERTA) s.abre(); });
        setOnLongClickListener(v -> { if (estado == ABERTA) return false; s.ajustes(); return true; });
    }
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
        painel.setPadding(painel.getPaddingLeft(), (int) (altura + 6 * dp), painel.getPaddingRight(), painel.getPaddingBottom());
        mira();
    }

    void vai(int novo) {
        boolean mudou = novo != estado;
        if (mudou && estado == ESCONDIDA) { setVisibility(VISIBLE); w = vao; h = altura; vw = vh = 0; }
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
            case ATIVA -> vao + 2 * (s.tempo.tem() ? (s.tempo.falta() >= 3600000 ? 66 : 52) : 36) * dp;
            case AVISO -> vao + 2 * 96 * dp;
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
    private void assenta() {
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
        c.restore();
        // um fio claro para a ilha não sumir em fundo preto
        tinta.setStyle(Paint.Style.STROKE);
        tinta.setStrokeWidth(dp);
        tinta.setColor(0x24ffffff);
        r.inset(dp / 2, dp / 2);
        c.drawRoundRect(r, raio, raio, tinta);
    }

    private void fechada(Canvas c, int a) {
        float y = topo + altura / 2, folga = altura * .18f + 2 * dp, lado = altura - 2 * folga + 2 * dp;
        tinta.setStyle(Paint.Style.FILL);
        tinta.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tinta.setTextSize(Math.min(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()), altura * .56f));
        float base = y - (tinta.ascent() + tinta.descent()) / 2, esq = r.left + folga + 2 * dp, dir = r.right - folga - 3 * dp;
        if (estado == AVISO) {
            tinta.setColor(Color.WHITE); tinta.setAlpha(a);
            c.drawText("Carregando", esq + 4 * dp, base, tinta);
            // pilha com o nível dentro
            float bl = 25 * dp, ba = 12 * dp;
            q.set(dir - bl - 2 * dp, y - ba / 2, dir - 2 * dp, y + ba / 2);
            tinta.setColor(0xff3a3a40); tinta.setAlpha(a);
            c.drawRoundRect(q, 4 * dp, 4 * dp, tinta);
            c.drawRoundRect(q.right + dp, y - 2.5f * dp, q.right + 3 * dp, y + 2.5f * dp, dp, dp, tinta);
            tinta.setColor(0xff4be08a); tinta.setAlpha(a);
            q.right = q.left + Math.max(6 * dp, bl * s.carga / 100f);
            c.drawRoundRect(q, 4 * dp, 4 * dp, tinta);
            tinta.setTextAlign(Paint.Align.RIGHT);
            c.drawText(s.carga + "%", dir - bl - 8 * dp, base, tinta);
            tinta.setTextAlign(Paint.Align.LEFT);
            return;
        }
        if (estado != ATIVA && estado != ABERTA) return;
        boolean musica = s.musica.tem(), tempo = s.tempo.tem();
        if (musica) {
            if (s.musica.capa != null) {
                if (capaPronta == null) capaPronta = redonda(s.musica.capa, (int) lado);
                foto.setAlpha(a);
                c.drawBitmap(capaPronta, esq, y - lado / 2, foto);
            } else {
                android.graphics.drawable.Drawable n = getContext().getDrawable(R.drawable.nota);
                n.setBounds((int) esq, (int) (y - lado / 2), (int) (esq + lado), (int) (y + lado / 2));
                n.setAlpha(a);
                n.draw(c);
            }
        } else if (tempo) {
            tinta.setStyle(Paint.Style.STROKE);
            tinta.setStrokeWidth(2.5f * dp);
            tinta.setStrokeCap(Paint.Cap.ROUND);
            q.set(esq + 2 * dp, y - lado / 2 + 2 * dp, esq + lado - 2 * dp, y + lado / 2 - 2 * dp);
            tinta.setColor(0xff3a3a40); tinta.setAlpha(a);
            c.drawOval(q, tinta);
            tinta.setColor(0xffffc629); tinta.setAlpha(a);
            c.drawArc(q, -90, -360 * s.tempo.fracao(), false, tinta);
            tinta.setStyle(Paint.Style.FILL);
        }
        if (tempo) {
            tinta.setColor(0xffffc629); tinta.setAlpha(s.tempo.pausado() ? a * 6 / 10 : a);
            tinta.setFontFeatureSettings("tnum");
            tinta.setTextAlign(Paint.Align.RIGHT);
            c.drawText(Tempo.relogio(s.tempo.falta(), true), dir, base, tinta);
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
        setContentDescription(toca ? "Ilha: acabou o tempo" : (m.tem() ? "Ilha: " + m.nome + ", " + m.artista : t.tem() ? "Ilha: timer" : "Ilha") + ". Toque para abrir");
        if (estado != ABERTA) { invalidate(); return; }
        mostra(R.id.musica, m.tem() && !toca);
        mostra(R.id.correndo, t.tem() && !toca);
        mostra(R.id.escolher, !t.tem() && !toca);
        mostra(R.id.acabou, toca);
        if (m.tem()) {
            texto(R.id.nome, m.nome);
            texto(R.id.artista, m.artista);
            mostra(R.id.artista, !m.artista.isEmpty());
            ImageView c = painel.findViewById(R.id.capa);
            if (m.capa != null) { c.setScaleType(ImageView.ScaleType.CENTER_CROP); c.setImageBitmap(m.capa); } else { c.setScaleType(ImageView.ScaleType.CENTER); c.setImageResource(R.drawable.nota); }
            botao(R.id.tocar, m.tocando(), "Pausar", "Tocar");
            mostra(R.id.linha, m.duracao > 0);
        }
        botao(R.id.segura, !t.pausado(), "Pausar o timer", "Continuar o timer");
        relogios();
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
        if (s.tempo.tem()) texto(R.id.falta, Tempo.relogio(s.tempo.falta(), true));
        if (s.musica.tem() && s.musica.duracao > 0 && !arrasta) {
            long p = s.musica.posicao();
            SeekBar b = painel.findViewById(R.id.trilha);
            b.setMax(1000);
            b.setProgress((int) (p * 1000 / s.musica.duracao));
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
        if (q == MotionEvent.ACTION_OUTSIDE) { if (estado == ABERTA) s.fecha(); return true; }
        if (estado == ABERTA) {
            if (q == MotionEvent.ACTION_DOWN) return true;
            if (q == MotionEvent.ACTION_MOVE && y0 - e.getRawY() > 20 * dp && y0 - e.getRawY() > Math.abs(e.getRawX() - x0)) s.fecha();
            return true;
        }
        return super.onTouchEvent(e);
    }

    /** Para o teste automático: em que pé está e onde ficam os botões. */
    void conta(java.io.PrintWriter p) {
        p.println("ILHA estado=" + estado + " musica=" + s.musica.nome + " tocando=" + s.musica.tocando() + " timer=" + (s.tempo.tem() ? s.tempo.falta() / 1000 : -1) + " alarme=" + s.tocandoAlarme() + " carga=" + s.carga);
        p.println("ILHA pilula " + (int) meio + " " + (int) (topo + altura / 2) + " tamanho " + (int) w + "x" + (int) h);
        int[] o = new int[2];
        for (int id : new int[]{R.id.tocar, R.id.proxima, R.id.anterior, R.id.m1, R.id.m5, R.id.mais, R.id.segura, R.id.cancela, R.id.para}) {
            View v = painel.findViewById(id);
            v.getLocationOnScreen(o);
            if (v.isShown()) p.println("ILHA " + getResources().getResourceEntryName(id) + " " + (o[0] + v.getWidth() / 2) + " " + (o[1] + v.getHeight() / 2));
        }
    }
}
