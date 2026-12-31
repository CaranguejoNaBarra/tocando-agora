# grava as frases de teste e vê se o reconhecedor aceita som gravado
mkdir -p vozes; adb install -r -g ilha/tocador/build/outputs/apk/outro/debug/tocador-outro-debug.apk || exit 1
F=/sdcard/Android/data/teste.tocador/files
adb shell am start -W -n teste.tocador/.Vozes
for i in $(seq 100); do adb logcat -d -s Vozes | grep -q ACABOU && break; sleep 2; done
adb pull $F vozes/; ls vozes/files | wc -l
which ffmpeg > /dev/null || { sudo apt-get update -q; sudo apt-get install -yq ffmpeg; } > /dev/null 2>&1
for f in vozes/files/*.wav; do n=$(basename $f .wav); ffmpeg -loglevel error -y -i $f -ar 16000 -ac 1 -b:a 24k vozes/$n.ogg && echo "VOZ $n $(base64 -w0 vozes/$n.ogg)"; done
