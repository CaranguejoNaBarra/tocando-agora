package io.github.caranguejonabarra.ilha;

import android.content.Context;
import android.graphics.*;
import android.media.AudioManager;
import android.net.*;
import android.telephony.*;
import android.util.AttributeSet;
import android.view.View;

/** Os ícones da barra de cima do Android, redesenhados: som desligado ou vibrando, Wi-Fi e sinal do chip. */
public class Sinais extends View {
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private int som = AudioManager.RINGER_MODE_NORMAL, wifi = -1, chip = -1; // -1: não tem

    public Sinais(Context c, AttributeSet a) { super(c, a); }

    void olha() {
        int s = getContext().getSystemService(AudioManager.class).getRingerMode(), w = -1, k = -1;
        ConnectivityManager c = getContext().getSystemService(ConnectivityManager.class);
        NetworkCapabilities n = c.getNetworkCapabilities(c.getActiveNetwork());
        if (n != null && n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            int f = n.getSignalStrength(); // em dBm; sem medida, mostra cheio
            w = f == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED || f >= -60 ? 3 : f >= -72 ? 2 : 1;
        }
        TelephonyManager m = getContext().getSystemService(TelephonyManager.class);
        if (m != null && m.getSimState() == TelephonyManager.SIM_STATE_READY) { SignalStrength f = m.getSignalStrength(); k = f == null ? 0 : f.getLevel(); }
        if (s == som && w == wifi && k == chip) return;
        som = s; wifi = w; chip = k;
        setContentDescription((s == AudioManager.RINGER_MODE_SILENT ? "Sem som. " : s == AudioManager.RINGER_MODE_VIBRATE ? "Vibrando. " : "") + (w > 0 ? "Wi-Fi " + w + " de 3. " : "") + (k >= 0 ? "Sinal " + k + " de 4" : "Sem chip"));
        requestLayout();
        invalidate();
    }
    String conta() { return som + "/" + wifi + "/" + chip; }
    private int quantos() { return (som != AudioManager.RINGER_MODE_NORMAL ? 1 : 0) + (wifi >= 0 ? 1 : 0) + (chip >= 0 ? 1 : 0); }
    @Override protected void onMeasure(int a, int b) { int n = quantos(); setMeasuredDimension((int) (n == 0 ? 0 : (n * 16 + (n - 1) * 5) * dp), (int) (16 * dp)); }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(dp, dp);
        t.setColor(Color.WHITE);
        if (som != AudioManager.RINGER_MODE_NORMAL) { if (som == AudioManager.RINGER_MODE_SILENT) mudo(c); else vibra(c); c.translate(21, 0); }
        if (wifi >= 0) { wifi(c); c.translate(21, 0); }
        if (chip >= 0) for (int i = 0; i < 4; i++) {
            t.setStyle(Paint.Style.FILL);
            t.setAlpha(i < chip ? 255 : 80);
            c.drawRoundRect(1 + i * 3.8f, 10.5f - i * 2.8f, 3.6f + i * 3.8f, 14, 1, 1, t);
        }
        c.restore();
    }
    private void falante(Canvas c) {
        t.setAlpha(255);
        t.setStyle(Paint.Style.FILL);
        p.rewind();
        p.moveTo(1, 5.5f); p.lineTo(4, 5.5f); p.lineTo(8, 2); p.lineTo(8, 14); p.lineTo(4, 10.5f); p.lineTo(1, 10.5f); p.close();
        c.drawPath(p, t);
    }
    private void traco(float l) { t.setStyle(Paint.Style.STROKE); t.setStrokeWidth(l); t.setStrokeCap(Paint.Cap.ROUND); }
    private void mudo(Canvas c) {
        falante(c);
        traco(1.7f);
        c.drawLine(10.5f, 5.8f, 14.8f, 10.2f, t);
        c.drawLine(14.8f, 5.8f, 10.5f, 10.2f, t);
    }
    private void vibra(Canvas c) {
        t.setAlpha(255);
        traco(1.6f);
        c.drawRoundRect(5, 2, 11, 14, 1.5f, 1.5f, t);
        c.drawLine(2.6f, 5, 2.6f, 11, t);
        c.drawLine(13.4f, 5, 13.4f, 11, t);
    }
    private void wifi(Canvas c) {
        t.setAlpha(255);
        t.setStyle(Paint.Style.FILL);
        c.drawCircle(8, 12.6f, 1.6f, t);
        traco(1.8f);
        for (int i = 1; i <= 2; i++) {
            t.setAlpha(i < wifi ? 255 : 80);
            float r = 1 + i * 4.3f;
            c.drawArc(8 - r, 12.6f - r, 8 + r, 12.6f + r, -135, 90, false, t);
        }
    }
}
