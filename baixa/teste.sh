#!/bin/bash
# Compartilha um link com o app no emulador e confere se o vídeo e o MP3 aparecem no celular.
P=io.github.caranguejonabarra.baixa; mkdir -p fotos
# imagem e som separados, como no YouTube, para testar também a junção
mkdir -p site; ffmpeg -v error -y -f lavfi -i testsrc2=s=640x360:r=25 -f lavfi -i sine=440 -t 12 -c:v libx264 -pix_fmt yuv420p -c:a aac -f dash site/teste.mpd || exit 1
python3 -m http.server 8099 -d site &
LINK=http://10.0.2.2:8099/teste.mpd
foto() { adb exec-out screencap -p > fotos/$1.png # e uma versão pequena no log, para quem não consegue baixar o anexo
  echo "FOTO $1 $(ffmpeg -v error -i fotos/$1.png -vf scale=400:-1 -q:v 6 -f mjpeg - | base64 -w0)"; }
erro() { foto erro; adb logcat -d > fotos/log.txt; grep -E "BaixaVideo|AndroidRuntime" fotos/log.txt | tail -40; echo "::error::$1; etapas: $(grep -o "I BaixaVideo.*" fotos/log.txt | tail -8 | tr "\n" "~")"; exit 1; }
acha() { # posição do elemento com esse id ou texto
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > u.xml
  python3 -c "
import sys,re
for n in re.findall(r'<node [^>]*>',open('u.xml',encoding='utf-8').read()):
    if 'text=\"%s\"'%sys.argv[1] in n or ':id/%s\"'%sys.argv[1] in n:
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups()); print((a+c)//2,(b+d)//2); break" "$1"; }
toca() { # o emulador recém-ligado às vezes põe um aviso do sistema na frente; insiste um pouco
  for t in $(seq 10); do
    xy=$(acha "$1"); [ -n "$xy" ] && { adb shell input tap $xy; sleep 1; return; }
    echo "::warning::procurando $1; na tela: $(grep -o 'text="[^"]\+"' u.xml | head -8 | tr '\n' ' ')"
    xy=$(acha Wait); [ -n "$xy" ] && adb shell input tap $xy
    sleep 3
  done
  erro "nao achei $1 na tela"; }
espera() { for i in $(seq 60); do adb shell "ls -l $1 2>/dev/null" | grep -q "$2" && return; sleep 5; done; erro "nao apareceu $2 em $1"; }
adb shell settings put global hide_error_dialogs 1 # avisos do launcher do emulador; travamento do nosso app e conferido no log
# uma atualização que nunca responde não pode segurar a busca
nc -dlk 8098 > /dev/null & trap 'kill $(jobs -p)' EXIT; adb shell settings put global baixa_casa https://10.0.2.2:8098/
adb install -r baixa-x86_64.apk || exit 1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
compartilha() { adb shell "am start -W -n $P/.Tela -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'Olha esse video $LINK'"; sleep 3; }
rola() { adb shell input swipe 540 1500 540 1300 300; sleep 1; }
compartilha; acha titulo > /dev/null; foto 1-procurando
for i in $(seq 40); do [ -n "$(acha 360p)" ] && break; sleep 2; done
adb logcat -d -s BaixaVideo:V | grep -q 'nao atualizou' && echo '::warning::a atualizacao desistiu antes da busca acabar'
toca 360p; foto 2-opcoes
espera "'/sdcard/Movies/Baixa Vídeo'" mp4; sleep 3; foto 3-video
adb pull "/sdcard/Movies/Baixa Vídeo/teste.mp4" v.mp4; [ "$(ffprobe -v error -show_entries stream=codec_name -of csv=p=0 v.mp4 | sort | xargs)" = "aac h264" ] || erro "o video veio sem imagem ou sem som"
toca aba_audio; toca MP3
espera "'/sdcard/Music/Baixa Vídeo'" mp3; sleep 3
toca baixados; foto 4-baixados; [ -n "$(acha teste.mp3)" ] && [ -n "$(acha teste.mp4)" ] || erro "a lista de baixados nao mostrou os arquivos"
adb shell input keyevent 4; sleep 1
LINK=http://10.0.2.2:8099/nao-existe; compartilha; sleep 12; foto 5-erro
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -q "não existe mais" || erro "nao explicou o erro"
adb shell settings delete global baixa_casa; adb shell am force-stop $P; sleep 1
# YouTube de verdade: aqui só informa, porque ele costuma recusar os servidores do GitHub
# este clipe so abre com o JavaScript funcionando
LINK='https://youtu.be/ztiMpjDmg_I?is=KWwMAc-rmnxcVCpF'; compartilha
for i in $(seq 40); do acha procurando > pos; [ -s pos ] || break; sleep 3; done; sleep 3; foto 5b-kebrada
[ -n "$(acha opcoes)" ] && echo "::notice::o clipe do Kebrada Boyz abriu"
LINK='https://www.youtube.com/watch?v=dQw4w9WgXcQ'; compartilha
for i in $(seq 25); do acha procurando > pos; [ -s pos ] || break; sleep 3; done; sleep 4; foto 6-youtube
[ -n "$(acha opcoes)" ] && { echo "::notice::o YouTube respondeu"; rola; toca aba_audio; foto 7-youtube; toca MP3; for i in $(seq 25); do adb shell "ls '/sdcard/Music/Baixa Vídeo'" | grep Rick | grep -qv pending && { echo "::notice::baixou o audio do YouTube"; break; }; sleep 3; done
  toca aba_video; toca 1080p; sleep 3; foto 8-baixando; for i in $(seq 40); do adb shell "ls -l '/sdcard/Movies/Baixa Vídeo'" | grep Rick | grep -v pending && { echo "::notice::baixou o video do YouTube"; break; }; sleep 3; done; foto 9-video; } || echo "::warning::o YouTube recusou este servidor"
adb logcat -d > fotos/log.txt
grep -q "ANR in $P" fotos/log.txt && erro "o app travou"
grep -q "FATAL EXCEPTION" fotos/log.txt && erro "o app fechou sozinho"
grep " [IW] BaixaVideo" fotos/log.txt | grep -v "at \(com\|io\|java\)"; echo "::notice::video e mp3 salvos"; exit 0
