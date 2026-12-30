#!/bin/bash
# Abre o app, bloqueia com senha, acende a tela e confere se ele está por cima do bloqueio.
set -x
P=io.github.caranguejonabarra.tocando; mkdir -p fotos
adb install -r tocando-agora.apk || exit 1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell cmd deviceidle whitelist +$P
adb logcat -c; adb shell am start -W -n $P/.Tela; sleep 25; adb exec-out screencap -p > fotos/1-aberto.png
adb shell locksettings set-pin 1234; adb shell input keyevent 26; sleep 4; adb shell input keyevent 224; sleep 6
adb exec-out screencap -p > fotos/2-bloqueado.png
adb shell dumpsys window > fotos/janela.txt; adb shell dumpsys activity activities > fotos/ativ.txt; adb logcat -d > fotos/log.txt
echo "::notice::$(grep -hE "mCurrentFocus|mFocusedApp|KeyguardShowing|[oO]ccluded|mAwake|topResumedActivity|mWakefulness|showWhenLocked|mShowWhenLocked" fotos/janela.txt fotos/ativ.txt | sort -u | head -30 | sed 's/^ *//' | tr '\n' '~')"
grep -E "mCurrentFocus|KeyguardShowing|showing=" fotos/janela.txt fotos/ativ.txt | head
if grep -q "FATAL EXCEPTION" fotos/log.txt; then grep -A15 "FATAL EXCEPTION" fotos/log.txt; echo "::error::o app fechou sozinho"; exit 1; fi
{ grep -q "mFocusedApp=.*$P" fotos/janela.txt && grep -q "mKeyguardOccluded=true" fotos/janela.txt; } || { echo "::error::app nao esta na frente do bloqueio"; exit 1; }
grep -qE "mKeyguardShowing=true|KeyguardShowing=true" fotos/ativ.txt fotos/janela.txt || { echo "::error::celular nao estava bloqueado"; exit 1; }
echo "::notice::app visivel por cima da tela bloqueada"
# Com outro app aberto: libera a sobreposicao, liga o vigia, vai para Configuracoes e bloqueia.
destranca() { adb shell input keyevent 224; adb shell wm dismiss-keyguard; sleep 2; adb shell input text 1234; adb shell input keyevent 66; sleep 4; }
destranca; adb shell settings put global tocando_teste 1
adb shell am start -n $P/.Tela; sleep 4; adb shell am start -a android.settings.SETTINGS; sleep 5
adb shell input keyevent 26; sleep 5
echo "::notice::ainda apagada: $(adb shell dumpsys window | grep -E 'mAwake=|mFocusedApp|mKeyguardOccluded=' | tr -s ' ' | tr '\n' '~')"
adb shell input keyevent 224; adb exec-out screencap -p > fotos/5a-assim-que-acende.png; sleep 5; adb exec-out screencap -p > fotos/5-outro-app.png
adb shell dumpsys window > fotos/janela2.txt
echo "::notice::outro app: $(grep -E "mCurrentFocus|mFocusedApp|mKeyguardOccluded=" fotos/janela2.txt | tr -s ' ' | tr '\n' '~')"
{ grep -q "mFocusedApp=.*$P" fotos/janela2.txt && grep -q "mKeyguardOccluded=true" fotos/janela2.txt; } || { adb logcat -d | grep -iE "$P|Background activity" | tail -8 | sed 's/^/::error::/'; exit 1; }
destranca; adb shell dumpsys window | grep mFocusedApp > fotos/depois.txt; echo "::notice::ao desbloquear: $(cat fotos/depois.txt)"
grep -q "com.android.settings" fotos/depois.txt || { echo "::error::nao voltou para o app de antes"; exit 1; }
adb logcat -d | grep -A12 "FATAL EXCEPTION" | sed 's/^/::error::/'
adb shell am start -n $P/.Tela; sleep 4
# Desliga "Aparecer na tela de bloqueio" no menu e confere se some. As posições dependem do layout, então aqui só avisa.
adb shell input tap 951 173; sleep 3; adb exec-out screencap -p > fotos/3-menu.png; adb shell input tap 540 1950; sleep 2
adb shell input keyevent 26; sleep 4; adb shell input keyevent 224; sleep 5; adb exec-out screencap -p > fotos/4-desligado.png
if adb shell dumpsys window | grep -q "mKeyguardOccluded=false"; then echo "::notice::com a chave desligada, some do bloqueio"; else echo "::warning::nao confirmei a chave desligada"; fi
exit 0
