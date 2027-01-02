#!/bin/bash
# Roda dentro do emulador (apk-emulador.yml, fora da main): joga o APK deste
# ramo por um minuto e grava a tela. Nada é escolhido: o mundo é sorteado, e os
# quadros são os do minuto inteiro, um depois do outro.
#
# As posições dos botões são as do jogo numa tela de 1600x720 com densidade 2.
set -u
PACOTE=${PACOTE:-com.emannuel.mundovivo.debug}
ATIVIDADE=com.emannuel.mundovivo.android.AndroidLauncher
CRESCER=${CRESCER:-150}

espera() { # o texto que o jogo escreve no logcat, quantos segundos
  for _ in $(seq 1 "$2"); do
    adb logcat -d | grep -a "MundoVivo" | grep -aq "$1" && return 0
    sleep 1
  done
  echo "::error title=Gravação::esperei $2 s por '$1'"
  adb shell wm size
  adb logcat -d | grep -a "MundoVivo\|AndroidRuntime" | tail -n 20
  # O que se via na hora, para ler no registro: a imagem pequena, em texto.
  adb exec-out screencap -p > falhou.png
  convert falhou.png -resize 480x -quality 50 falhou.jpg 2> /dev/null && echo "IMAGEM $(base64 -w0 falhou.jpg) FIM"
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
adb exec-out screencap -p > abertura.png
file abertura.png
for altura in 660 640 620 680 600 700; do # o botão da tela de novidades
  adb shell input tap 800 $altura
  sleep 2
  adb logcat -d | grep -a "MundoVivo" | grep -aq "novidades fechadas" && break
done
espera "novidades fechadas" 5

# O mundo novo cresce a 10x, e depois o jogo fecha e abre de novo: ele abre
# numa vila com gente e folga em volta, e é ali que a gravação fica.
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
# A partida gravada começa numa manhã com a estação ainda no começo: o dia cabe nela e a estação não vira no meio.
espera "dia claro" 280

adb shell screenrecord --time-limit 62 --bit-rate 16000000 /sdcard/partida.mp4 &
gravacao=$!
sleep 14
adb shell input tap 1537 664   # Poderes
sleep 2
adb shell input tap 1113 664   # Perigo
sleep 2
adb shell input tap 748 664    # Meteoro
sleep 1
adb shell input tap 1000 300   # mais abaixo na vila: com céu por cima, o meteoro se vê descendo
sleep 2
adb shell input tap 1427 664   # Soltar: mão livre
wait "$gravacao"
# O índice do vídeo só se escreve quando o gravador fecha o arquivo: copiado antes disso, ele não abre.
for _ in $(seq 1 30); do
  [ -z "$(adb shell pidof screenrecord | tr -d '\r')" ] && break
  sleep 1
done
sleep 3
adb pull /sdcard/partida.mp4 partida.mp4
grep -aq moov partida.mp4 || { sleep 10; adb pull /sdcard/partida.mp4 partida.mp4; }
adb logcat -d | grep -a "MundoVivo" > partida.txt
grep -a "quadros:" partida.txt | tail -n 2
if [ -z "$(adb shell pidof "$PACOTE" | tr -d '\r')" ] || ! grep -aq "METEOR" partida.txt; then
  echo "::error title=Gravação::o jogo caiu, ou o meteoro não foi escolhido"
  tail -n 30 partida.txt
  exit 1
fi
