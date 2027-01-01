#!/bin/bash
# Roda dentro do emulador (apk-emulador.yml, fora da main): joga o APK deste
# ramo por um minuto e grava a tela. Nada é escolhido: o mundo é sorteado, e os
# quadros são os do minuto inteiro, um depois do outro.
#
# As posições dos botões são as do jogo numa tela de 1600x720 com densidade 2.
set -u
PACOTE=com.emannuel.mundovivo.debug
ATIVIDADE=com.emannuel.mundovivo.android.AndroidLauncher
CRESCER=${CRESCER:-150}

espera() { # o texto que o jogo escreve no logcat, quantos segundos
  for _ in $(seq 1 "$2"); do
    adb logcat -d | grep -a "MundoVivo" | grep -aq "$1" && return 0
    sleep 1
  done
  echo "::error title=Gravação::esperei $2 s por '$1'"
  exit 1
}

adb shell wm size 720x1600
adb shell wm density 320
adb shell settings put system pointer_location 0
adb install -r mundo-vivo.apk
adb logcat -c
adb shell am start -n "$PACOTE/$ATIVIDADE"
espera "abertura:" 60
sleep 3
adb shell input tap 800 660 # o botão da tela de novidades
espera "novidades fechadas" 20

# O mundo novo cresce a 10x, e depois o jogo fecha e abre de novo: ele abre
# sempre onde há mais gente, e é ali que a gravação fica.
adb shell input tap 1441 55; sleep 1
adb shell input tap 1441 55; sleep 1
adb exec-out screencap -p > comeco.png
sleep "$CRESCER"
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell am force-stop "$PACOTE"
adb logcat -c
adb shell am start -n "$PACOTE/$ATIVIDADE"
espera "mundo carregado" 60
sleep 4

adb shell screenrecord --time-limit 62 --bit-rate 16000000 /sdcard/partida.mp4 &
gravacao=$!
sleep 14
adb shell input tap 1537 664   # Poderes
sleep 2
adb shell input tap 1113 664   # Perigo
sleep 2
adb shell input tap 748 664    # Meteoro
sleep 1
adb shell input tap 930 300    # a vila, um pouco ao lado do meio
sleep 2
adb shell input tap 1427 664   # Soltar: mão livre
wait "$gravacao"
sleep 2
adb pull /sdcard/partida.mp4 partida.mp4
adb logcat -d | grep -a "MundoVivo" > partida.txt
grep -a "quadros:" partida.txt | tail -n 2
if [ -z "$(adb shell pidof "$PACOTE" | tr -d '\r')" ] || ! grep -aq "METEOR" partida.txt; then
  echo "::error title=Gravação::o jogo caiu, ou o meteoro não foi escolhido"
  tail -n 30 partida.txt
  exit 1
fi
