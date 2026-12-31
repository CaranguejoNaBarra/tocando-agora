package io.github.caranguejonabarra.ilha;

import android.service.notification.NotificationListenerService;

/** Existe só para o Android liberar o acesso à música que está tocando. Não olha notificação nenhuma. */
public class Ouvinte extends NotificationListenerService {
    @Override public void onListenerConnected() { if (Servico.eu != null) Servico.eu.musica.liga(); }
    @Override public void onListenerDisconnected() { if (Servico.eu != null) Servico.eu.musica.desliga(); }
}
