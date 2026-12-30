#!/bin/bash
# Instala a versão antiga, toca em "Atualizar" dentro do app e confere se ele virou a versão nova, mantendo os dados.
set -x
P=io.github.caranguejonabarra.tocando; mkdir -p fotos
versao() { adb shell dumpsys package $P | grep -m1 -o 'versionCode=[0-9]*' | cut -d= -f2; }
# acha um texto na tela e toca nele
toca() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"($1)\"" | tail -1 | grep -oE 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' '); set -- $b; [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); }
adb install antigo.apk || exit 1
[ "$(versao)" = 1 ] || exit 1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P REQUEST_INSTALL_PACKAGES allow; adb shell cmd deviceidle whitelist +$P
adb shell settings put global tocando_versao $VERSAO; adb logcat -c
adb shell am start -W -n $P/.Tela
for i in $(seq 25); do sleep 4; toca Atualizar && break; done
sleep 2; adb exec-out screencap -p > fotos/a1-tocou.png
for i in $(seq 25); do sleep 3; [ "$(versao)" = "$VERSAO" ] && break; [ -f fotos/a2-confirma.png ] || adb exec-out screencap -p > fotos/a2-confirma.png; toca "Update|UPDATE|Install" && echo "::notice::o Android pediu confirmacao"; done
echo "::notice::versao depois: $(versao), esperada $VERSAO; $(adb logcat -d -s Tocando:V | grep -E 'atualiza|procura' | tail -4 | tr '\n' '~')"
[ "$(versao)" = "$VERSAO" ] || { adb exec-out screencap -p > fotos/a3-final.png; echo "::error::nao se atualizou"; exit 1; }
sleep 12; adb exec-out screencap -p > fotos/a3-final.png
adb shell dumpsys window | grep -q "mFocusedApp=.*$P" && echo "::notice::reabriu sozinho" || echo "::warning::nao reabriu sozinho"
adb logcat -d | grep -A12 "FATAL EXCEPTION" | sed 's/^/::error::/'
exit 0
