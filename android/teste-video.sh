#!/bin/bash
# Abre a letra animada, toca em "Colocar o vídeo", escolhe o arquivo e confere se ele toca e continua lá depois de fechar o app.
set -x
P=io.github.caranguejonabarra.tocando; mkdir -p fotos
adb install -r tocando-agora.apk || exit 1
# avisos de "nao esta respondendo" ficam escondidos para nao taparem a tela, mas se o travado for o nosso app o teste reprova
adb shell settings put global hide_error_dialogs 1
travou() { c=$?; A=$(adb shell dumpsys dropbox --print data_app_anr | tr -d '\r'); if echo "$A" | grep -q "Process: $P"; then echo "$A" | grep -A400 "Process: $P" | grep -E "^(Subject|CPU usage|Load)|TOTAL|\"main\"|^  at " | head -30 | tr '\n' '~' | sed 's/^/::error::o app travou: /'; echo; c=1; fi; exit $c; }
trap travou EXIT
adb push clipe.mp4 /sdcard/Download/clipe.mp4
adb shell content call --method scan_volume --uri content://media --arg external_primary
# sem avisos por cima: nem os do emulador lento, nem os pedidos do app
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell cmd deviceidle whitelist +$P
adb shell settings put global tocando_teste 1; adb logcat -c
abre() { adb shell am start -W -n $P/.Tela; for i in $(seq 30); do adb logcat -d -s Tocando:V | grep -q "pagina pronta" && break; sleep 3; done; sleep 4; S=$(adb shell cat /proc/net/unix | grep -o "webview_devtools_remote_[0-9]*" | head -1); adb forward tcp:9222 localabstract:$S; }
toca() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"[^\"]*($1)[^\"]*\"" | tail -1 | grep -oE 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' '); set -- $b; [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); }
foto() { adb exec-out screencap -p > fotos/$1.png; }
abre; node android/teste-video.js abre || { foto v0; exit 1; }
foto v1; node android/teste-video.js toca || exit 1
V=; for i in $(seq 14); do sleep 3; if toca "clipe.mp4"; then V=1; adb exec-out screencap -p > fotos/v2.png; elif [ -n "$V" ]; then break; fi; done # so segue quando a lista fecha
sleep 8; foto v3
node android/teste-video.js confere || { adb shell uiautomator dump /sdcard/u.xml; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | head -30 | tr '\n' ' ' | sed 's/^/::error::/'; exit 1; }
foto v4
adb shell am force-stop $P; adb logcat -c; abre; node android/teste-video.js abre || exit 1; sleep 3
node android/teste-video.js confere || { foto v5; exit 1; }
foto v5
adb logcat -d | grep -A12 "FATAL EXCEPTION" | sed 's/^/::error::/'
exit 0
