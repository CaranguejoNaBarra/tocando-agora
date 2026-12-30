#!/bin/bash
# Compartilha um link com o app no emulador e confere se o vídeo e o MP3 aparecem no celular.
P=io.github.caranguejonabarra.baixa; mkdir -p fotos
# imagem e som separados, como no YouTube, para testar também a junção
mkdir -p site; ffmpeg -v error -y -f lavfi -i testsrc2=s=640x360:r=25 -f lavfi -i sine=440 -t 12 -c:v libx264 -pix_fmt yuv420p -c:a aac -f dash site/teste.mpd || exit 1
python3 -m http.server 8099 -d site & trap "kill $!" EXIT
LINK=http://10.0.2.2:8099/teste.mpd
foto() { adb exec-out screencap -p > fotos/$1.png; }
erro() { foto erro; adb logcat -d > fotos/log.txt; grep -E "BaixaVideo|AndroidRuntime" fotos/log.txt | tail -40; echo "::error::$1"; exit 1; }
toca() { # toca no elemento com esse texto ou id
  adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml > u.xml
  xy=$(python3 -c "
import sys,re
for n in re.findall(r'<node [^>]*>',open('u.xml',encoding='utf-8').read()):
    if 'text=\"%s'%sys.argv[1] in n or ':id/%s\"'%sys.argv[1] in n:
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups()); print((a+c)//2,(b+d)//2); break" "$1")
  [ -n "$xy" ] || erro "nao achei $1 na tela"; adb shell input tap $xy; sleep 1; }
espera() { for i in $(seq 60); do adb shell "ls -l $1 2>/dev/null" | grep -q "$2" && return; sleep 5; done; erro "nao apareceu $2 em $1"; }
adb install -r baixa-x86_64.apk || exit 1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
compartilha() { adb shell "am start -W -n $P/.Tela -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'Olha esse video $LINK'"; sleep 3; }
compartilha; foto 1-link; toca baixar; sleep 2; foto 2-baixando
espera "'/sdcard/Movies/Baixa Vídeo'" mp4; sleep 3; foto 3-video
adb pull "/sdcard/Movies/Baixa Vídeo/teste.mp4" v.mp4; [ "$(ffprobe -v error -show_entries stream=codec_name -of csv=p=0 v.mp4 | sort | xargs)" = "aac h264" ] || erro "o video veio sem imagem ou sem som"
compartilha; toca som; toca baixar
espera "'/sdcard/Music/Baixa Vídeo'" mp3; sleep 3; foto 4-som
adb shell "ls -l '/sdcard/Movies/Baixa Vídeo' '/sdcard/Music/Baixa Vídeo'"
adb logcat -d > fotos/log.txt
LINK=http://10.0.2.2:8099/nao-existe; compartilha; toca baixar; sleep 15; foto 5-erro
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -q "não existe mais" || erro "nao explicou o erro"
adb logcat -d > fotos/log.txt
grep -q "FATAL EXCEPTION" fotos/log.txt && erro "o app fechou sozinho"
grep "BaixaVideo" fotos/log.txt; echo "::notice::video e mp3 salvos"; exit 0
