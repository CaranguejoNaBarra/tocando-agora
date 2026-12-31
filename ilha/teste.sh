#!/bin/bash
# Liga a ilha no emulador e confere uma parte por vez, cada uma no seu emulador:
#   musica   música, volume, carregamento, toque passando para o app de baixo (câmera no meio, tela do tamanho de um A06, letra grande)
#   timer    timer até o fim, cronômetro, lanterna, print, bloqueio
#   bloqueio some na tela de bloqueio, menos quando o timer acaba
#   players  dois players juntos: o Spotify ganha, o botão troca, vídeo pula 10 segundos
#   barra    fechar a ilha não toca no app de baixo; som, Wi-Fi, sinal e bateria com ela aberta
#   spotify  "toca Djavan": pede ao Spotify; o som do celular para enquanto a pessoa fala e o Claude responde
#   extras   Google, nota, mensagens, fone, tela acesa, bateria
#   atualiza instala a versão velha e deixa o app se atualizar, sem perder as permissões
P=io.github.caranguejonabarra.ilha; mkdir -p fotos
adb() { timeout 90 adb "$@"; local r=$?; [ $r = 124 ] && touch morreu; return $r; } # emulador travado: o adb nunca volta
foto() { adb exec-out screencap -p > fotos/$1.png # e uma versão pequena no log, para quem não consegue baixar o anexo
  echo "FOTO $1 $(ffmpeg -v error -i fotos/$1.png -vf "${2:-crop=iw:ih*0.5:0:0,scale=540:-1}" -q:v 5 -f mjpeg - | base64 -w0)"; }
T=scale=400:-1
estado() { adb shell dumpsys activity service $P/.Servico | grep -o 'ILHA .*' | tr -d '\r'; }
erro() { [ ! -f morreu ] && [ "$(timeout 10 adb get-state 2>/dev/null)" = device ] || { touch morreu; echo "::warning::o emulador morreu no meio: $1"; exit 1; } # sem isto o adb espera para sempre
  foto erro $T; estado; adb logcat -d > fotos/log.txt; grep -E " Ilha *:|Tocador|AndroidRuntime|ActivityTaskManager: START|am_|Killing" fotos/log.txt | tail -40; echo "::error::$1; $(estado | head -2 | tr '\n' '~')"; exit 1; }
confere() { for i in $(seq 50); do estado | grep -qE "$1" && return; sleep .5; done; erro "esperava $1"; }
toca() { xy=$(estado | grep "^ILHA $1 " | cut -d' ' -f3,4); [ -n "$xy" ] || erro "nao achei $1"; adb shell input tap $xy; sleep 1; }
folgado() { ! estado | grep APERTO || erro "tem coisa cortada ou sobreposta em $1"; }
log() { for i in $(seq 10); do adb logcat -d | grep -qE "$1" && return; sleep .5; done; erro "nao chegou $1"; }
adb shell settings put global hide_error_dialogs 1
if [ "$1" = musica ] || [ "$1" = extras ] || [ "$1" = players ] || [ "$1" = spotify ] || [ "$1" = barra ]; then adb shell cmd overlay enable com.android.internal.display.cutout.emulation.tall; adb shell wm size 720x1600; adb shell wm density 300; adb shell settings put system font_scale 1.3; sleep 4; fi
adb install -r ilha.apk && adb install -r tocador.apk || exit 1
adb shell dumpsys battery unplug
versao() { adb shell dumpsys package $P | grep -oE "versionCode=[0-9]+" | head -1 | cut -d= -f2; }
campo() { adb shell dumpsys activity $P/.Tela | tr -d "\r" | grep -o "CAMPO $1 .*" | cut -d" " -f3,4; }
desce() { for i in $(seq 12); do Y=$(campo $1 | cut -d" " -f2); [ -n "$Y" ] && [ "$Y" -lt 1500 ] && [ "$Y" -gt 250 ] && return; adb shell input swipe 500 1500 500 900 400; sleep 1; done; erro "nao achei $1"; }
if [ "$1" = atualiza ]; then A=$(versao); mkdir -p site; cp ilha-nova.apk site/ilha.apk; echo $((A + 1)) > site/versao.txt; python3 -m http.server 8099 -d site & trap 'kill $(jobs -p)' EXIT
adb shell settings put global ilha_casa http://10.0.2.2:8099/; adb shell appops set $P REQUEST_INSTALL_PACKAGES allow; sleep 1; fi
adb shell am start -W -n $P/.Tela; sleep 2; foto 1-passos-$1 $T
adb shell cmd notification allow_listener $P/$P.Ouvinte
adb shell settings put secure enabled_accessibility_services $P/$P.Servico; adb shell settings put secure accessibility_enabled 1
confere "estado=1 "; sleep 2; foto 2-ajustes-$1 $T
if [ "$1" = musica ]; then
adb shell input swipe 360 1400 360 300 300; sleep 1; foto 2b-ajustes $T; adb shell input swipe 360 1400 360 300 300; sleep 1; foto 2c-ajustes $T
adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar.*tocando=true"; sleep 1; foto 5-musica
adb shell dumpsys battery set level 47; adb shell dumpsys battery set ac 1; confere "estado=3 .*carga=47"; sleep 1; foto 4-carregando; confere "estado=2 "
# segurar não abre mais o app de ajustes
adb shell input swipe 360 33 360 33 1200; sleep 1; adb shell dumpsys window | grep mCurrentFocus | grep -q "$P" && erro "segurar abriu o app"
estado | grep -q "estado=4" || toca pilula; confere "estado=4"; sleep 1; foto 6-aberta; folgado musica
toca proxima; log "Tocador *: next"; confere "faixa 2"
toca tocar; log "Tocador *: pause"; confere "tocando=false"
toca tocar; log "Tocador *: play"; confere "tocando=true"
toca extra1; log "extra aleatorio"; toca extra2; log "extra curtir"
Y=$(estado | grep "^ILHA tocar " | cut -d' ' -f4); adb shell input tap 400 $((Y - 90)); log "Tocador *: foi para"
L=110; lado() { adb shell input swipe $1 $L $2 $L 150; sleep 1; }
lado 550 150; confere "pagina=1"; toca m5; confere "estado=2 .*timer=29[0-9]"; sleep 1; foto 7-musica-e-timer
toca pilula; confere "pagina=0"; lado 550 150; confere "pagina=1"; toca mais; confere "timer=3[45][0-9]"; toca segura; toca cronometro; confere "crono=[1-9]"; sleep 1; foto 8-timer-e-cronometro; folgado "timer"
A=$(estado | grep -o 'timer=[0-9]*'); sleep 2; [ "$A" = "$(estado | grep -o 'timer=[0-9]*')" ] || erro "o timer pausado andou"
toca cancela; toca crono_zera; confere "timer=-1 .*crono=-1"; lado 550 150; confere "pagina=2"; sleep 1; foto 8b-atalhos; folgado atalhos
lado 150 550; lado 150 550; confere "pagina=0"
# pausada continua na ilha, mesmo se o player fechar
toca tocar; confere "tocando=false"; adb shell input tap 360 1500; confere "estado=2 "; adb shell am force-stop teste.tocador; sleep 3; confere "estado=2 musica=Mar.*tocando=false"; foto 5b-pausada
adb shell am start -W -n teste.tocador/.Toca; confere "tocando=true"; toca pilula
adb shell input tap 360 1500; confere "estado=2 "; sleep 2 # tocar fora fecha
# puxar as notificações ao lado da pílula; se não abrir, repete sem a ilha para saber de quem é a culpa
puxa() { for x in 130 130 130; do adb shell input swipe $x 5 $x 1200 400; sleep 2; adb shell dumpsys window | grep -q "mCurrentFocus=.*NotificationShade" && { adb shell cmd statusbar collapse; sleep 1; return 0; }; done; return 1; }
if ! puxa; then adb shell dumpsys input | grep -A3 "Ilha" | grep -oE "(frame|touchableRegion)=[^ ]*" | head -4
  adb shell settings put secure enabled_accessibility_services '""'; sleep 2; puxa && { echo "::error::a ilha segurou o gesto de puxar as notificacoes"; exit 1; }
  echo "::warning::sem a ilha o gesto tambem nao abre neste emulador"; adb shell settings put secure enabled_accessibility_services $P/$P.Servico; confere "estado="; fi
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; confere "estado=0 "; adb shell settings put system user_rotation 0; confere "estado=2 "
elif [ "$1" = timer ]; then
toca pilula; confere "estado=4"; sleep 1; foto 9-aberta-vazia; folgado vazia
toca lanterna; sleep 1; echo "::notice::$(estado | grep -o 'lanterna=.*')"
L=160; lado() { adb shell input swipe $1 $L $2 $L 150; sleep 1; }; estado | grep -q "estado=4" || toca pilula; lado 250 850; confere "pagina=1"; toca m1; confere "estado=2 .*timer=5[0-9]"; sleep 1; foto 11-timer
toca pilula; lado 850 250; confere "pagina=2"; toca print; for i in $(seq 12); do adb shell "find /sdcard/Pictures /sdcard/DCIM -name '*creenshot*' 2>/dev/null" | grep -q . && break; sleep 1; done
adb shell "find /sdcard/Pictures /sdcard/DCIM -name '*creenshot*'" | grep . || erro "o botao de print nao salvou nada"
confere "estado=2 "; toca pilula; lado 850 250; toca bloquear; sleep 2; adb shell dumpsys power | grep -q "mWakefulness=Awake" && erro "o botao de bloquear nao apagou a tela"
for i in $(seq 75); do estado | grep -q "alarme=true" && break; sleep 1; done; confere "estado=4 .*alarme=true"; sleep 1; foto 12-acabou $T; folgado acabou
adb shell dumpsys power | grep -q "mWakefulness=Awake" || erro "a tela nao acendeu no fim do timer"
toca para; confere "estado=1 .*alarme=false"
elif [ "$1" = bloqueio ]; then
# na tela de bloqueio ela some; só o fim do timer aparece lá
L=160; lado() { adb shell input swipe $1 $L $2 $L 150; sleep 1; }; toca pilula; lado 250 850; confere "pagina=1"; toca m1; confere "estado=2 .*timer=5[0-9]"
adb shell locksettings set-disabled false; adb shell locksettings set-pin 1234; adb shell input keyevent 223; sleep 3; adb shell input keyevent 224; sleep 2
adb shell dumpsys window | grep -qE "mDreamingLockscreen=true|isKeyguardShowing=true|mShowingLockscreen=true|KeyguardShowing=true" || erro "o emulador nao mostrou a tela de bloqueio"
confere "estado=0 "; foto 16-bloqueio $T; sleep 3; estado | grep -q "estado=0 " || erro "voltou na tela de bloqueio"
for i in $(seq 75); do estado | grep -q "alarme=true" && break; sleep 1; done; confere "estado=4 .*alarme=true"; sleep 1; foto 17-acabou-bloqueado $T
toca para; confere "estado=0 .*alarme=false"
adb shell input keyevent 224; adb shell wm dismiss-keyguard; sleep 2; adb shell input text 1234; adb shell input keyevent 66; confere "estado=1 "; foto 18-desbloqueado $T
elif [ "$1" = players ]; then
adb install -r spotify.apk; S=com.spotify.music
adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar.*player=teste.tocador"
adb shell am start -W -n $S/teste.tocador.Toca; confere "musica=Concha.*player=$S"
toca pilula; toca tocar; confere "player=teste.tocador"; sleep 1; foto 40-dois-players; folgado "dois players"
toca outro; confere "tocando=false.*player=$S"; toca tocar; confere "tocando=true.*player=$S" # voltou a tocar: prioridade dele
toca outro; confere "player=teste.tocador"; toca outro; confere "player=$S"; toca tocar; confere "tocando=false"; toca outro; confere "player=teste.tocador"
adb shell input tap 360 1500; adb shell am start -W -n teste.tocador/.Toca --ez video true; confere "estado=2 musica=V.*deo.*player=teste.tocador"; sleep 1; foto 41-video-fechada
toca pilula; sleep 1; foto 42-video; folgado video; toca proxima; log "Tocador *: foi para [78]"; toca anterior; log "Tocador *: foi para [56]"
adb shell am start -W -n $S/teste.tocador.Toca; adb shell am force-stop teste.tocador; confere "player=$S"
adb logcat -d | grep -E "Tocador *: .*(toca=|chamado|fechou)"
elif [ "$1" = barra ]; then
dedos() { adb logcat -d | grep -c "Tocador *: dedo"; }
adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar.*escudo=false"; adb shell input tap 360 1000; log "dedo 360 1000"; N=$(dedos)
toca pilula; confere "estado=4 .*escudo=true"; adb shell input tap 360 900; confere "estado=2 .*escudo=false"; sleep 1; [ "$(dedos)" = "$N" ] || erro "o toque de fechar passou para o app de baixo"
toca pilula; confere "estado=4 .*escudo=true"; adb shell input swipe 360 300 360 60 150; confere "estado=2 .*escudo=false"; adb shell am start -W -n teste.tocador/.Toca; toca pilula; adb shell input swipe 360 1200 360 700 150; confere "estado=2 .*escudo=false"; sleep 1; [ "$(dedos)" = "$N" ] || erro "arrastar para cima passou para o app de baixo"
adb shell input tap 360 1000; sleep 1; [ "$(dedos)" -gt "$N" ] || erro "o celular continuou sem toque depois de fechar"
adb shell settings put global ilha_fone "'Galaxy Buds2 Pro'"; adb shell settings put global ilha_som 0; toca pilula; sleep 1; echo "::notice::$(estado | grep -o 'sinais=[^ ]*')"; foto 50-icones; folgado icones; adb shell input tap 360 1500; confere "estado=2 "
adb shell dumpsys battery unplug; adb shell dumpsys battery set level 22; adb shell settings put global ilha_som 1; sleep 1; toca pilula; confere "estado=4 .*carga=22"; sleep 1; foto 51-icones-22; folgado icones; adb shell input tap 360 1500; confere "estado=2 "
adb shell am start -W -n teste.tocador/.Toca; adb shell dumpsys battery set ac 1; adb shell dumpsys battery set level 64; sleep 6; toca pilula; confere "estado=4 .*carga=64"; sleep 1; foto 52-icones-carregando; adb shell input tap 360 1500; confere "estado=2 .*escudo=false"
elif [ "$1" = spotify ]; then
# "toca ..." vai para o Spotify, sem chave do Claude; o som para enquanto a pessoa fala e volta depois
adb install -r spotify.apk || exit 1; adb shell pm grant $P android.permission.RECORD_AUDIO; L=110; lado() { adb shell input swipe $1 $L $2 $L 150; sleep 1; }
fala() { adb shell settings put global ilha_voz "'$1'"; toca pilula; for i in 1 2 3; do lado 550 150; done; confere "pagina=3"; adb logcat -c; toca microfone; }
foco() { adb shell dumpsys window | grep mCurrentFocus | grep -q "$1" || erro "esperava na frente $1"; }
adb shell am start -W -n com.spotify.music/teste.tocador.Toca; confere "musica=Concha tocando=true"; adb shell am start -W -n com.android.settings/.Settings; sleep 1
fala "Claude, toca Oceano do Djavan no Spotify"; log "Tocador *: pause"; log "Tocador *: busca Oceano do Djavan"; confere "estado=2 musica=Oceano do Djavan tocando=true"; log "spotify: tocou"; foco com.android.settings; sleep 1; foto 70-tocou
fala "pausa a música"; confere "estado=2 .*tocando=false"; sleep 3; confere "estado=2 .*tocando=false"
fala "continua"; confere "estado=2 .*tocando=true"
fala "Claude, próxima música"; log "Tocador *: next"; confere "estado=2 .*tocando=true"
# se ele não obedece por dentro, ou está fechado, abre o app com a busca
adb shell am start -W -n com.spotify.music/teste.tocador.Toca --ez surdo true; adb shell am start -W -n com.android.settings/.Settings; sleep 1
fala "toca Natiruts"; log "Tocador *: aberto com Natiruts"; confere "musica=Natiruts tocando=true"; foco com.spotify.music
adb shell input keyevent 3; adb shell am force-stop com.spotify.music; sleep 2
fala "quero ouvir Tim Maia"; log "Tocador *: aberto com Tim Maia"; confere "musica=Tim Maia tocando=true"; foto 71-aberto
# outra coisa não é música: vai para o Claude, com o som parado, que depois volta sozinho
python3 -I ilha/claude_de_mentira.py > perguntas.txt 2>&1 & CLAUDE=$!; trap 'kill $CLAUDE' EXIT; adb shell settings put global ilha_api http://10.0.2.2:8098; sleep 1
fala "coloca um timer de cinco minutos"; log "Tocador *: pause"; confere "tocando=false .*chat=[123]"; for i in $(seq 40); do estado | grep -q "estado=2 .*chat=0" && break; sleep 1; done; confere "estado=2 .*tocando=true .*chat=0"; log "som: soltou, volta=true"; grep -q "pergunta: coloca um timer" perguntas.txt || erro "a pergunta nao chegou"
# quem já estava pausado continua pausado
adb shell cmd media_session dispatch pause; confere "tocando=false"; fala "que peixe tem nome de rei"; confere "chat=[123]"; for i in $(seq 40); do estado | grep -q "estado=2 .*chat=0" && break; sleep 1; done; sleep 3; confere "estado=2 .*tocando=false .*chat=0"
elif [ "$1" = chama ]; then
# "Claude" dito em voz alta: liga nos ajustes, baixa o reconhecedor e escuta com o microfone de verdade
python3 -I ilha/claude_de_mentira.py > perguntas.txt 2>&1 & CLAUDE=$!; trap 'kill $CLAUDE' EXIT; adb shell pm grant $P android.permission.RECORD_AUDIO; adb shell settings put global ilha_api http://10.0.2.2:8098; sleep 1
desce chama; foto 60-chama $T; adb shell input tap $(campo chama); for i in $(seq 60); do estado | grep -q "escuta=true" && break; sleep 1; done; confere "escuta=true"; log "escuta: no ar, calada=false"; sleep 1; foto 61-chama-ligada $T
adb shell am start -W -n teste.tocador/.Toca; sleep 3; estado | grep -q "escuta=true .*chamadas=0" || erro "parou de escutar em cima de outro app"
# apagar a tela solta o microfone; ao voltar, em vez do microfone vem uma gravação: "A Cláudia chegou..." e depois "Claude, que horas são agora em Tóquio?"
adb shell settings put global ilha_escuta http://10.0.2.2:8098/som; adb shell input keyevent 223; confere "escuta=false"; adb shell input keyevent 224; adb shell wm dismiss-keyguard; confere "escuta=true"
for i in $(seq 60); do estado | grep -q "chamadas=1" && break; sleep .5; done; confere "chamadas=1"; log "Tocador *: pause"; foto 62-chamou; for i in $(seq 40); do estado | grep -q "chat=[23]" && break; sleep .3; done; foto 63-respondeu
adb logcat -d -v epoch | grep -E "escuta: |voz: |voz da" | tail -12
D=$(adb logcat -d -v epoch | awk '/escuta: chamaram/{a=$1} /voz da resposta/{b=$1} END{print int(b-a)}'); echo "::notice::da chamada ate a resposta: $D s"; [ "$D" -ge 0 ] && [ "$D" -le 8 ] || erro "demorou $D s para responder"
 cat perguntas.txt; grep -qi "pergunta: .*t[oó]quio" perguntas.txt || erro "a pergunta nao chegou"
for i in $(seq 40); do estado | grep -q "estado=2 .*chat=0 .*escuta=true" && break; sleep 1; done; confere "estado=2 .*chat=0 .*escuta=true chamadas=1"; adb shell dumpsys window | grep mCurrentFocus | grep -q teste.tocador || erro "saiu do app que estava aberto"
confere "tocando=true"; log "som: soltou, volta=true"
echo "::notice::memoria $(adb shell dumpsys meminfo $P | grep -E "TOTAL PSS" | tr -s ' ' | cut -d' ' -f1-4) cpu $(adb shell top -b -n 2 -d 3 | grep barra.ilha | tail -1 | tr -s ' ')"
elif [ "$1" = extras ]; then
L=110; lado() { adb shell input swipe $1 $L $2 $L 150; sleep 1; }
adb shell cmd notification allow_listener $P/$P.Avisos; sleep 2
adb shell settings put global ilha_fone "'Galaxy Buds2 Pro'"; adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar"
toca pilula; confere "pagina=0"; sleep 1; estado | grep -q "ILHA fone" || erro "o fone nao apareceu"; foto 20-fone; folgado fone
lado 550 150; confere "pagina=1"; estado | grep -q "ILHA fone" && erro "o fone so devia aparecer na musica"
lado 550 150; confere "pagina=2"; toca acesa; confere "acesa=true"; adb shell dumpsys power | grep -qE "SCREEN_BRIGHT_WAKE_LOCK +.ilha:acesa" || erro "nao segurou a tela"; sleep 2; foto 21-atalhos; folgado atalhos
toca acesa; confere "acesa=false"; adb shell dumpsys power | grep -qE "SCREEN_BRIGHT_WAKE_LOCK +.ilha:acesa" && erro "nao soltou a tela"
lado 550 150; confere "pagina=3"; folgado google; toca busca; confere "escreve=true"; sleep 2; foto 22-google $T; adb shell dumpsys input_method | grep -q "mInputShown=true" || erro "o teclado nao abriu"
adb shell input text ondas; sleep 10; estado | grep -q "estado=4 .*escreve=true" || erro "fechou enquanto digitava"
adb shell input keyevent 66; log "act=android.intent.action.WEB_SEARCH"; confere "estado=2 .*escreve=false"; sleep 4; foto 23-pesquisou $T
adb shell am force-stop com.google.android.googlequicksearchbox; adb shell am force-stop com.android.chrome # a página aberta deixa o emulador lento até morrer
# voz: sem permissão pede; com ela, escuta de verdade; e uma frase pronta confere para onde vai
adb shell input keyevent 3; sleep 1; toca pilula; for i in 1 2 3; do lado 550 150; done; confere "pagina=3"; toca microfone; sleep 2; foto 29-pede-microfone $T
adb shell dumpsys window | grep mCurrentFocus | grep -qi permission || erro "nao pediu o microfone"
adb shell input keyevent 3; adb shell pm grant $P android.permission.RECORD_AUDIO; sleep 1; confere "estado="; toca pilula; for i in 1 2 3; do lado 550 150; done; confere "pagina=3"
toca microfone; foto 30-ouvindo; echo "::notice::microfone: $(estado | grep -o 'ouve=[a-z]*') $(adb logcat -d | grep -o 'voz: .*' | tail -2 | tr '\n' ' ')"; folgado perguntas; adb shell input tap 360 1500; confere "estado=2 .*ouve=false"
adb shell settings put global ilha_voz "'Claude, que peixe tem nome de rei?'"; toca pilula; for i in 1 2 3; do lado 550 150; done; toca microfone; log "START.*claude.ai"; confere "estado=2 "
adb shell am force-stop com.google.android.googlequicksearchbox; adb shell am force-stop com.android.chrome
# com a chave: responde na ilha, em voz alta quando há voz em português, e fecha sozinha sem sair do app
python3 -I ilha/claude_de_mentira.py & CLAUDE=$!; trap 'kill $CLAUDE' EXIT; adb shell settings put global ilha_api http://10.0.2.2:8098; sleep 1
adb shell am start -W -n teste.tocador/.Toca; toca pilula; for i in 1 2 3; do lado 550 150; done; toca microfone; confere "chat=[123]"; for i in $(seq 20); do estado | grep -q "chat=[23]" && break; sleep .5; done; sleep 1; foto 32-resposta; folgado resposta
echo "::notice::$(adb logcat -d | grep -o 'voz da resposta: .*' | tail -1) $(estado | grep -o 'chat=.*')"; sleep 9; for i in $(seq 40); do estado | grep -q "estado=2 .*chat=0" && break; sleep 1; done; confere "estado=2 .*chat=0"
adb shell dumpsys window | grep mCurrentFocus | grep -q teste.tocador || erro "saiu do app que estava aberto"
adb shell settings put global ilha_voz "'erro de credito'"; toca pilula; for i in 1 2 3; do lado 550 150; done; toca microfone; for i in $(seq 20); do estado | grep -q "chat=[23]" && break; sleep .5; done; sleep 1; foto 33-sem-credito; folgado "sem credito"
adb shell input tap 360 1500; confere "estado=2 .*chat=0"; adb shell settings delete global ilha_api
adb shell settings put global ilha_voz "'ondas grandes'"; adb shell input keyevent 3; sleep 1; toca pilula; for i in 1 2 3; do lado 550 150; done; toca microfone; confere "estado=4 .*busca=13"; sleep 1; foto 31-escolhe; adb shell input tap 360 1500; confere "estado=2 "
adb shell input keyevent 3; sleep 1; toca pilula; for i in 1 2 3 4; do lado 550 150; done; confere "pagina=4"; toca nota; confere "escreve=true"; sleep 2; adb shell input text "comprar%spao"; confere "nota=11 "; sleep 1; foto 24-nota $T
adb shell input tap 360 800; confere "estado=2 .*escreve=false" # tocar fora fecha, mesmo digitando
toca pilula; for i in 1 2 3 4; do lado 550 150; done; toca limpar; confere "nota=0 "; toca limpar; confere "nota=11 "; toca copiar; sleep 1; foto 25-nota; folgado nota
adb shell input tap 360 1500; confere "estado=2 "
adb shell "cmd notification post -t 'Ana Clara do trabalho novo' a1 'Oi, vai na praia hoje?'"; confere "estado=3 .*aviso=2.*recados=[1-9]"; sleep 1; foto 26-mensagem
toca pilula; confere "pagina=5"; sleep 1; foto 27-mensagens; folgado mensagens; adb shell input tap 360 1500; confere "estado=2 "
adb shell dumpsys battery unplug; adb shell dumpsys battery set level 25; sleep 6; for i in $(seq 12); do adb shell dumpsys battery set level 20 -f; sleep .5; estado | grep -q "aviso=1" && break; sleep 4; done; confere "estado=3 .*carga=20.*aviso=1"; sleep 1; foto 28-bateria; confere "estado=2 "
else
# colar a chave do Claude nos ajustes
adb shell settings put global ilha_api http://10.0.2.2:8098; python3 -I ilha/claude_de_mentira.py & sleep 1
desce salva_chave; foto 34-chave $T; adb shell input tap $(campo salva_chave); sleep 1; adb shell dumpsys activity $P/.Tela | grep -q guardada=true && erro "aceitou chave vazia"
desce chave; adb shell input tap $(campo chave); sleep 2; adb shell input text sk-ant-teste-1234567890; sleep 1; adb shell input keyevent 4; sleep 2; desce salva_chave; adb shell input tap $(campo salva_chave); sleep 3
adb shell dumpsys activity $P/.Tela | grep -q guardada=true || erro "nao guardou a chave"; foto 35-chave-guardada $T; adb shell settings delete global ilha_api
for i in 1 2 3 4 5 6; do adb shell input swipe 500 700 500 1700 200; done; sleep 1
botao() { for t in $(seq 12); do adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb shell cat /sdcard/u.xml > u.xml
  xy=$(python3 -I -c "
import re,sys
for n in re.findall(r'<node [^>]*>',open('u.xml',encoding='utf-8').read()):
    if re.search(r'text=\"(%s)\"'%sys.argv[1],n):
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups()); print((a+c)//2,(b+d)//2); break" "$1")
  [ -n "$xy" ] && { sleep 3; adb shell input tap $xy; return; }; [ -n "$2" ] && [ "$(versao)" != "$A" ] && return; sleep 1; done; erro "nao achei o botao $1"; }
echo "::notice::area parada: $(adb shell dumpsys input | grep Ilha | grep -oE "touchableRegion=[^ ]*( |,)?[^ ]*" | head -2 | tr "\n" " ")"; foto 13-tem-versao $T; tela() { adb shell dumpsys activity $P/.Tela | grep -o "TELA .*" | tr -d "\r"; }
for i in $(seq 20); do tela | grep -q "estado=2" && break; sleep 1; done; tela | grep -q "estado=2" || erro "nao viu a versao nova: $(tela)"
adb shell input tap $(tela | cut -d' ' -f3,4); sleep 4; echo "::notice::depois do toque: $(tela)"; foto 14-confirma $T; botao "Update|Install" talvez
for i in $(seq 30); do [ "$(versao)" = $((A + 1)) ] && break; sleep 1; done; [ "$(versao)" = $((A + 1)) ] || erro "nao atualizou, ficou na $(versao)"
confere "estado=1 " # voltou sozinha, com a acessibilidade ainda ligada
adb shell cmd notification get_approved_assistant > /dev/null; adb shell settings get secure enabled_notification_listeners | grep -q $P || erro "perdeu o acesso a musica"
adb shell am start -W -n teste.tocador/.Toca; confere "estado=2 musica=Mar"; adb shell am start -W -n $P/.Tela; sleep 2; foto 15-atualizada $T
fi
adb logcat -d > fotos/log.txt
grep -q "ANR in $P" fotos/log.txt && erro "o app travou"
grep -A3 "FATAL EXCEPTION" fotos/log.txt | grep -q "$P" && erro "o app fechou sozinho"
echo "::notice::parte $1 conferida"; exit 0
