#!/bin/bash
# Liga a ilha no emulador e confere música, timer, carregamento e se o toque fora dela passa para o app de baixo.
# Duas partes, cada uma no seu emulador: "musica" (com recorte de câmera no meio) e "timer" (sem recorte).
P=io.github.caranguejonabarra.ilha; mkdir -p fotos
foto() { adb exec-out screencap -p > fotos/$1.png # e uma versão pequena no log, para quem não consegue baixar o anexo
  echo "FOTO $1 $(ffmpeg -v error -i fotos/$1.png -vf "${2:-crop=iw:ih*0.45:0:0,scale=540:-1}" -q:v 5 -f mjpeg - | base64 -w0)"; }
estado() { adb shell dumpsys activity service $P/.Servico | grep -o 'ILHA .*' | tr -d '\r'; }
erro() { foto erro scale=400:-1; estado; adb logcat -d > fotos/log.txt; grep -E "Ilha|Tocador|AndroidRuntime" fotos/log.txt | tail -40; echo "::error::$1; $(estado | head -2 | tr '\n' '~')"; exit 1; }
confere() { for i in $(seq 20); do estado | grep -qE "$1" && return; sleep .5; done; erro "esperava $1"; }
toca() { xy=$(estado | grep "^ILHA $1 " | cut -d' ' -f3,4); [ -n "$xy" ] || erro "nao achei $1"; adb shell input tap $xy; sleep 1; }
log() { for i in $(seq 10); do adb logcat -d | grep -qE "$1" && return; sleep .5; done; erro "nao chegou $1"; }
adb shell settings put global hide_error_dialogs 1
adb install -r ilha.apk && adb install -r tocador.apk || exit 1
adb shell dumpsys battery unplug
[ "$1" = musica ] && adb shell cmd overlay enable com.android.internal.display.cutout.emulation.tall && sleep 3
adb shell am start -W -n $P/.Tela; sleep 2; foto 1-passos scale=400:-1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
# a mesma regra que fez o Play Protect bloquear a primeira versão
adb shell dumpsys package $P | grep -E "BIND_ACCESSIBILITY|BIND_NOTIFICATION_LISTENER|SMS" && erro "voltou uma permissao que o Play Protect bloqueia"
adb shell am start -W -a android.settings.SETTINGS; adb shell am start -W -n $P/.Tela; confere "estado=0 "; sleep 2; foto 2-ajustes scale=400:-1
adb shell am start -W -a android.settings.SETTINGS; sleep 1; foto 3-parada
if [ "$1" = musica ]; then
# carregamento
adb shell dumpsys battery set level 47; adb shell dumpsys battery set ac 1; date +%T
for i in $(seq 60); do estado | grep -q "estado=3" && break; sleep .5; done
estado | grep -q "estado=3 .*carga=47" || { adb shell dumpsys battery | tr '\n' ' '; adb shell dumpsys activity processes $P | grep -iE "curProcState|setAdj|frozen|isFrozen" ; adb shell dumpsys activity broadcasts | grep -B2 -A12 "$P" | head -60; adb shell dumpsys activity broadcasts | grep -iE "deferred|blocked|pending" | head -20; erro "nao avisou o carregamento"; }
sleep 1; foto 4-carregando
confere "estado=0 "
# app que não conta o nome da música
if [ "$1" = musica ]; then adb shell am start -W -n teste.tocador/.Toca --ez calado true; confere "estado=2 musica=Música tocando"; adb shell am force-stop teste.tocador; confere "tocando=false"; fi
# música com os mesmos avisos do Spotify
adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar.*tocando=true"; adb shell am start -W -a android.settings.SETTINGS; sleep 1; foto 5-musica
toca pilula; confere "estado=4"; sleep 1; foto 6-aberta
toca proxima; log "Tocador *: next"; confere "faixa 2"
toca tocar; log "Tocador *: pause"; confere "tocando=false"
toca tocar; log "Tocador *: play"; confere "tocando=true"
toca m5; confere "estado=2 .*timer=29[0-9]"; sleep 1; foto 7-musica-e-timer
toca pilula; confere "estado=4"; toca mais; confere "timer=3[45][0-9]"; toca segura; sleep 1; foto 8-timer-pausado
A=$(estado | grep -o 'timer=[0-9]*'); sleep 2; [ "$A" = "$(estado | grep -o 'timer=[0-9]*')" ] || erro "o timer pausado andou"
toca cancela; confere "timer=-1"
adb shell input tap 540 1700; confere "estado=2 " # tocar fora fecha
# ao lado da pílula o toque tem de passar: puxar dali abre as notificações
area() { adb shell dumpsys input | grep -E "name='?[^,]*Ilha'?[, ]" | grep -oE "(name|frame|touchableRegion|inputConfig)=[^,]*(,[0-9]+\]\[[0-9]+,[0-9]+\])?" | tr '\n' ' '; }
puxa() { adb shell input swipe 120 ${1:-10} 120 1200 300; sleep 2; adb shell dumpsys window | grep "mCurrentFocus="; }
echo "::notice::area de toque: $(area)"
abriu() { puxa $1 | grep -q NotificationShade; }
if ! abriu; then
  X="com a ilha, de y=40: $(puxa 40)"; adb shell cmd statusbar collapse; adb shell am force-stop $P; sleep 1; X="$X; sem a ilha: $(puxa)"
  echo "::error::$X"; exit 1
fi
foto 9-notificacoes; adb shell cmd statusbar collapse; sleep 1
# e o app de baixo recebe toque com a ilha à mostra
foco() { adb shell dumpsys window | grep -m1 "mCurrentFocus=" | tr -d '\r'; }
adb shell am start -W --activity-clear-task -n com.android.settings/.Settings; sleep 2; A=$(foco); adb shell input tap 540 800; sleep 3
[ "$A" = "$(foco)" ] && erro "o toque nao chegou no app de baixo"
# bloqueio e tela deitada
adb shell input keyevent 26; sleep 2; adb shell input keyevent 224; sleep 2; foto 10-bloqueio scale=400:-1; adb shell wm dismiss-keyguard; sleep 1
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; confere "estado=0 "; adb shell settings put system user_rotation 0; confere "estado=2 "
else
# timer de um minuto até o fim, com a tela apagada
adb shell am start -W -n $P/.Tela; adb shell uiautomator dump /sdcard/u.xml; XY=$(adb shell cat /sdcard/u.xml | grep -oE 'resource-id="[^"]*:id/t1"[^>]*' | grep -oE "[0-9]+,[0-9]+" | tr "," " " | awk '{x+=$1;y+=$2}END{print x/2,y/2}'); adb shell input tap ${XY//.5/}; confere "estado=2 .*timer=5[0-9]"; sleep 1; foto 11-timer
adb shell input keyevent 26
for i in $(seq 75); do estado | grep -q "alarme=true" && break; sleep 1; done; confere "estado=4 .*alarme=true"; sleep 1; foto 12-acabou scale=400:-1
adb shell dumpsys power | grep -q "mWakefulness=Awake" || erro "a tela nao acendeu no fim do timer"
toca para; confere "estado=0 .*alarme=false"
fi
adb logcat -d > fotos/log.txt
grep -q "ANR in $P" fotos/log.txt && erro "o app travou"
grep -A3 "FATAL EXCEPTION" fotos/log.txt | grep -q "$P" && erro "o app fechou sozinho"
echo "::notice::parte $1 conferida"; exit 0
