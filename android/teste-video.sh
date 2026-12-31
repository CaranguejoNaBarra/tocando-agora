#!/bin/bash
# Abre a letra animada, toca em "Colocar o vídeo", escolhe o arquivo e confere se ele toca e continua lá depois de fechar o app.
set -x
P=io.github.caranguejonabarra.tocando; mkdir -p fotos
adb install -r tocando-agora.apk || exit 1
adb push clipe.mp4 /sdcard/Download/clipe.mp4
adb shell content call --method scan_volume --uri content://media --arg external_primary
# sem avisos por cima: nem os do emulador lento, nem os pedidos do app
adb shell settings put global hide_error_dialogs 1; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell cmd deviceidle whitelist +$P
adb shell settings put global tocando_teste 1; adb logcat -c
abre() { adb shell am start -W -n $P/.Tela; for i in $(seq 30); do adb logcat -d -s Tocando:V | grep -q "pagina pronta" && break; sleep 3; done; sleep 4; S=$(adb shell cat /proc/net/unix | grep -o "webview_devtools_remote_[0-9]*" | head -1); adb forward tcp:9222 localabstract:$S; }
toca() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"[^\"]*($1)[^\"]*\"" | tail -1 | grep -oE 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' '); set -- $b; [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); }
foto() { adb exec-out screencap -p > fotos/$1.png; }
abre; node android/teste-video.js abre || { foto v0; exit 1; }
foto v1; node android/teste-video.js toca || exit 1
for i in $(seq 8); do sleep 3; foto v2; toca "clipe.mp4" && break; toca Wait; done
sleep 8; foto v3
node android/teste-video.js confere || { adb shell uiautomator dump /sdcard/u.xml; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | head -30 | tr '\n' ' ' | sed 's/^/::error::/'; exit 1; }
foto v4
adb shell am force-stop $P; adb logcat -c; abre; node android/teste-video.js abre || exit 1; sleep 3
node android/teste-video.js confere || { foto v5; exit 1; }
foto v5
adb logcat -d | grep -A12 "FATAL EXCEPTION" | sed 's/^/::error::/'
exit 0
