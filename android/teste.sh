#!/bin/bash
# Abre o app, bloqueia com senha, acende a tela e confere se ele está por cima do bloqueio.
set -x
P=io.github.caranguejonabarra.tocando; mkdir -p fotos
adb install -r tocando-agora.apk || exit 1
# avisos de "nao esta respondendo" ficam escondidos para nao taparem a tela, mas se o travado for o nosso app o teste reprova
adb shell settings put global hide_error_dialogs 1
travou() { c=$?; A=$(adb shell dumpsys dropbox --print data_app_anr | tr -d '\r'); if echo "$A" | grep -q "Process: $P"; then echo "$A" | grep -A400 "Process: $P" | grep -E "^(Subject|CPU usage|Load)|TOTAL|\"main\"|^  at " | head -30 | tr '\n' '~' | sed 's/^/::error::o app travou: /'; echo; c=1; fi; exit $c; }
trap travou EXIT
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell cmd deviceidle whitelist +$P
adb logcat -c; adb shell am start -W -n $P/.Tela
for i in $(seq 30); do adb logcat -d -s Tocando:V | grep -q "pagina pronta" && break; sleep 3; done
echo "::notice::pagina: $(adb logcat -d -s Tocando:V | grep Tocando | tail -6 | tr '\n' '~')"
adb logcat -d -s Tocando:V | grep -q "pagina pronta" || { echo "::error::a pagina nao carregou"; adb exec-out screencap -p > fotos/1-aberto.png; exit 1; }
sleep 5
adb exec-out screencap -p > fotos/1-aberto.png
adb shell locksettings set-pin 1234; adb shell input keyevent 26; sleep 4; adb shell input keyevent 224; sleep 6
adb exec-out screencap -p > fotos/2-bloqueado.png
adb shell dumpsys window > fotos/janela.txt; adb shell dumpsys activity activities > fotos/ativ.txt; adb logcat -d > fotos/log.txt
echo "::notice::$(grep -hE "mCurrentFocus|mFocusedApp|KeyguardShowing|[oO]ccluded|mAwake|topResumedActivity|mWakefulness|showWhenLocked|mShowWhenLocked" fotos/janela.txt fotos/ativ.txt | sort -u | head -30 | sed 's/^ *//' | tr '\n' '~')"
grep -E "mCurrentFocus|KeyguardShowing|showing=" fotos/janela.txt fotos/ativ.txt | head
if grep -q "FATAL EXCEPTION" fotos/log.txt; then grep -A15 "FATAL EXCEPTION" fotos/log.txt; echo "::error::o app fechou sozinho"; exit 1; fi
{ grep -q "mFocusedApp=.*$P" fotos/janela.txt && grep -q "mKeyguardOccluded=true" fotos/janela.txt; } || { echo "::error::app nao esta na frente do bloqueio"; exit 1; }
grep -qE "mKeyguardShowing=true|KeyguardShowing=true" fotos/ativ.txt fotos/janela.txt || { echo "::error::celular nao estava bloqueado"; exit 1; }
echo "::notice::app visivel por cima da tela bloqueada"
# Sem rede ao abrir pela primeira vez: tem de carregar sozinho quando a rede volta.
adb shell am force-stop $P; adb shell pm clear $P; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell cmd connectivity airplane-mode enable; sleep 4; adb logcat -c
adb shell input keyevent 224; adb shell am start -n $P/.Tela; sleep 6; adb shell cmd connectivity airplane-mode disable
for i in $(seq 25); do adb logcat -d -s Tocando:V | grep -q "pagina pronta" && break; sleep 3; done
echo "::notice::sem rede e depois com rede: $(adb logcat -d -s Tocando:V | grep Tocando | cut -c34- | tail -6 | tr '\n' '~')"
adb logcat -d -s Tocando:V | grep -q "pagina falhou" || echo "::warning::o teste sem rede nao chegou a falhar"
adb logcat -d -s Tocando:V | grep -q "pagina pronta" || { echo "::error::nao se recuperou quando a rede voltou"; exit 1; }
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
adb shell input swipe 540 700 540 1700 250; sleep 4; adb exec-out screencap -p > fotos/6-puxou-para-baixo.png
adb shell dumpsys window | grep -q "mKeyguardOccluded=false" || { echo "::error::puxar para baixo nao mostrou o bloqueio normal"; exit 1; }
adb shell input keyevent 26; sleep 5; adb shell input keyevent 224; sleep 3; adb exec-out screencap -p > fotos/7-voltou.png
adb shell dumpsys window | grep -q "mKeyguardOccluded=true" || { echo "::error::a musica nao voltou depois de ver o bloqueio normal"; exit 1; }
echo "::notice::puxar para baixo mostra o bloqueio normal e a musica volta depois"
adb shell "screenrecord --time-limit 18 --size 540x1200 /sdcard/d.mp4" & sleep 3
sobe() { adb shell input swipe 540 1800 540 900 300; sleep 3; }; sobe
adb shell dumpsys window | grep mCurrentFocus | grep -q Bloqueio && { echo "::warning::o primeiro deslize nao abriu a senha; tentando mais uma vez"; sobe; }
adb exec-out screencap -p > fotos/7b-senha.png
echo "::notice::com a senha na tela: $(adb shell dumpsys window | grep -E 'mCurrentFocus|mKeyguardOccluded=' | tr -s ' ' | tr '\n' '~')"
adb shell input text 1234; adb shell input keyevent 66; wait; adb pull /sdcard/d.mp4 fotos/puxando.mp4; adb shell dumpsys window | grep mFocusedApp > fotos/depois.txt; echo "::notice::ao desbloquear: $(cat fotos/depois.txt)"
grep -q "com.android.settings" fotos/depois.txt || { echo "::error::nao voltou para o app de antes"; exit 1; }
adb logcat -d | grep -A12 "FATAL EXCEPTION" | sed 's/^/::error::/'
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $P/.Tela; sleep 4
echo "::notice::tempo ate mostrar ao acender: $(adb logcat -d -s Tocando:V | grep -o 'mostrou em.*' | tr '\n' '~')"
adb shell dumpsys window | grep -q "mFocusedApp=.*$P" || { echo "::error::abrir pelo icone nao ficou aberto"; exit 1; }
# segunda vez, depois de abrir o app normal: nao pode piscar os botoes
adb shell am start -a android.settings.SETTINGS; sleep 4; adb shell input keyevent 26; sleep 5; adb shell input keyevent 224; adb exec-out screencap -p > fotos/8-segunda-vez.png
sleep 3; adb shell "screenrecord --time-limit 12 --size 540x1200 /sdcard/e.mp4" & sleep 3
destranca; wait; adb pull /sdcard/e.mp4 fotos/direto.mp4
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $P/.Tela; sleep 4
# Desliga "Aparecer na tela de bloqueio" no menu e confere se some. As posições dependem do layout, então aqui só avisa.
adb shell input tap 951 173; sleep 3; adb exec-out screencap -p > fotos/3-menu.png; adb shell input tap 540 1950; sleep 2
adb shell input keyevent 26; sleep 4; adb shell input keyevent 224; sleep 5; adb exec-out screencap -p > fotos/4-desligado.png
if adb shell dumpsys window | grep -q "mKeyguardOccluded=false"; then echo "::notice::com a chave desligada, some do bloqueio"; else echo "::warning::nao confirmei a chave desligada"; fi
exit 0
