# grava as frases de teste e vê se o reconhecedor aceita som gravado
mkdir -p vozes; adb install -r -g ilha/tocador/build/outputs/apk/outro/debug/tocador-outro-debug.apk || exit 1
F=/sdcard/Android/data/teste.tocador/files
adb shell am start -W -n teste.tocador/.Vozes
for i in $(seq 100); do adb logcat -d -s Vozes | grep -q ACABOU && break; sleep 2; done
adb pull $F vozes/; ls vozes/files | wc -l
for f in v0-f00 v1-f02 v1-f03; do adb shell am force-stop teste.tocador; adb logcat -c; adb shell am start -W -n teste.tocador/.Vozes --es ouve $f.wav; for i in $(seq 15); do adb logcat -d -s Vozes | grep -q OUVIU && break; sleep 1; done; adb logcat -d -s Vozes | tee -a vozes/ouviu.txt; done
