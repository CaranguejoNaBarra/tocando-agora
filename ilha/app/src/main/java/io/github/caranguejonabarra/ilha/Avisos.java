package io.github.caranguejonabarra.ilha;

import android.app.*;
import android.graphics.drawable.*;
import android.os.*;
import android.service.notification.*;
import android.util.Log;
import java.util.*;

/** Mensagens na ilha. É um acesso separado do da música: quem não ligar este continua com a Ilha sem ler notificação nenhuma. Nada é guardado nem sai do celular. */
public class Avisos extends NotificationListenerService {
    static final class Msg { String chave, app, quem, texto; Drawable icone; PendingIntent abre; boolean some; long hora; }
    static final List<Msg> lista = new ArrayList<>(); // da mais nova para a mais velha
    static Avisos eu;

    @Override public void onListenerConnected() {
        eu = this;
        lista.clear();
        try { for (StatusBarNotification n : getActiveNotifications()) { Msg m = le(n, getCurrentRanking()); if (m != null) poe(m); } } catch (RuntimeException e) { Log.w("Ilha", "avisos: " + e); }
        muda();
    }
    @Override public void onListenerDisconnected() { eu = null; lista.clear(); muda(); }

    @Override public void onNotificationPosted(StatusBarNotification n, RankingMap r) {
        Msg m = le(n, r), velha = null;
        for (Msg x : lista) if (x.chave.equals(n.getKey())) velha = x;
        if (velha != null) lista.remove(velha);
        if (m != null) poe(m);
        muda();
        // a mesma notificação volta muitas vezes sem novidade; e o não perturbe vale aqui também
        Ranking k = new Ranking();
        boolean pode = r.getRanking(n.getKey(), k) && k.matchesInterruptionFilter();
        if (m != null && pode && (velha == null || !velha.texto.equals(m.texto)) && Servico.eu != null) Servico.eu.mensagem(m);
    }
    @Override public void onNotificationRemoved(StatusBarNotification n) { if (lista.removeIf(x -> x.chave.equals(n.getKey()))) muda(); }

    private static void poe(Msg m) {
        lista.add(m);
        lista.sort((a, b) -> Long.compare(b.hora, a.hora));
        while (lista.size() > 20) lista.remove(lista.size() - 1);
    }
    private static void muda() { if (Servico.eu != null) Servico.eu.atualiza(); }

    /** Só o que alguém mandou: fora música, download, resumo de grupo e o que chega em silêncio. */
    private Msg le(StatusBarNotification s, RankingMap r) {
        Notification n = s.getNotification();
        Ranking k = new Ranking();
        String c = String.valueOf(n.category);
        if (s.isOngoing() || s.getPackageName().equals(getPackageName()) || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0
            || c.equals(Notification.CATEGORY_TRANSPORT) || c.equals(Notification.CATEGORY_PROGRESS) || c.equals(Notification.CATEGORY_SERVICE)
            || (r.getRanking(s.getKey(), k) && k.getImportance() < NotificationManager.IMPORTANCE_DEFAULT)) return null;
        CharSequence quem = n.extras.getCharSequence(Notification.EXTRA_TITLE), texto = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (quem == null || quem.toString().isBlank()) return null;
        Msg m = new Msg();
        m.chave = s.getKey();
        m.quem = quem.toString().trim();
        m.texto = texto == null ? "" : texto.toString().replaceAll("\\s+", " ").trim();
        m.abre = n.contentIntent;
        m.some = (n.flags & Notification.FLAG_AUTO_CANCEL) != 0;
        m.hora = s.getPostTime();
        try {
            android.content.pm.PackageManager p = getPackageManager();
            m.icone = p.getApplicationIcon(s.getPackageName());
            m.app = p.getApplicationLabel(p.getApplicationInfo(s.getPackageName(), 0)).toString();
        } catch (Exception e) { m.icone = getDrawable(R.drawable.mensagem); m.app = ""; }
        return m;
    }
    static void abre(Msg m) {
        if (m.abre == null) return;
        try {
            ActivityOptions o = ActivityOptions.makeBasic();
            if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            m.abre.send(o.toBundle());
            if (m.some && eu != null) eu.cancelNotification(m.chave);
        } catch (PendingIntent.CanceledException | RuntimeException e) { Log.w("Ilha", "abrir aviso: " + e); }
    }
}
