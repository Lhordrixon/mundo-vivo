#!/bin/bash
# Roda dentro do emulador (apk-emulador.yml): instala, abre, espera e
# confere se o jogo continua vivo e sem FATAL EXCEPTION.
set -u
PACOTE=com.emannuel.mundovivo.debug
ATIVIDADE=com.emannuel.mundovivo.android.AndroidLauncher

adb install -r mundo-vivo.apk
adb logcat -c
adb shell am start -n "$PACOTE/$ATIVIDADE"
sleep 20
pid=$(adb shell pidof "$PACOTE" | tr -d '\r')
adb logcat -d > logcat.txt
adb exec-out screencap -p > tela.png

if [ -z "$pid" ]; then
  echo "::error title=Emulador::o jogo não está rodando depois de 20 s"
  exit 1
fi
if grep -q "FATAL EXCEPTION" logcat.txt; then
  echo "::error title=Emulador::FATAL EXCEPTION no logcat"
  grep -A 20 "FATAL EXCEPTION" logcat.txt | head -n 40
  exit 1
fi
echo "::notice title=Emulador::o jogo abriu e continua vivo (pid $pid)"

# A fluidez que o jogo mediu. Só para ler: o emulador não tem placa de vídeo,
# e o número dele não vale para um celular.
quadros=$(grep -a "MundoVivo.*quadros:" logcat.txt | tail -n 1 | sed 's/.*quadros:/quadros:/')
echo "::notice title=Emulador::${quadros:-sem medida de quadros ainda}"
abertura=$(grep -a "MundoVivo.*abertura:" logcat.txt | tail -n 1 | sed 's/.*abertura:/abertura:/')
echo "::notice title=Emulador::${abertura:-sem medida da abertura}"

# O emulador roda sem alto-falante: isto só diz que os sons foram feitos e
# que o Android aceitou tocar, não como eles soam.
sons=$(grep -a "MundoVivo.*sons prontos:" logcat.txt | tail -n 1 | sed 's/.*sons prontos:/sons prontos:/')
tocando=$(grep -a "MundoVivo.*som tocando:" logcat.txt | head -n 1 | sed 's/.*som tocando:/som tocando:/')
echo "::notice title=Emulador::${sons:-os sons não ficaram prontos}; ${tocando:-nenhum som tocando}"

# A tela tem um mapa desenhado, e não só preto? screencap sem -p devolve
# largura, altura, formato e os pixels, quatro bytes cada.
adb exec-out screencap > tela.raw
medidas=$(python3 - <<'PY'
import struct
dados = open("tela.raw", "rb").read()
largura, altura = struct.unpack("<II", dados[:8])
pixels = dados[len(dados) - largura * altura * 4:]
cores = {}
for i in range(0, len(pixels), 4):
    cor = pixels[i:i + 3]
    cores[cor] = cores.get(cor, 0) + 1
print(largura, altura, len(cores), 100 * max(cores.values()) // (largura * altura))
PY
)
rm -f tela.raw
read -r largura altura cores dominante <<< "$medidas"
if [ "${cores:-0}" -lt 100 ] || [ "${dominante:-100}" -gt 90 ]; then
  echo "::error title=Emulador::a tela parece vazia: $medidas"
  exit 1
fi
echo "::notice title=Emulador::tela de ${largura}x$altura com $cores cores; a mais comum cobre $dominante%"

# Um toque de verdade no meio do mapa faz alguém nascer; outro, na placa
# do ano, abre a crônica; outro, na fileira de baixo, abre o grupo do terreno; e o seguinte, na
# fileira que apareceu, põe um pincel na mão.
dp=$(adb shell wm density | tail -n 1 | tr -dc '0-9')
# O texto procurado não tem acento: o logcat pode trocá-los.
toca() { # x, y, o que o jogo precisa responder, nome da captura
  adb shell input tap "$1" "$2"
  sleep 3
  adb exec-out screencap -p > "$4"
  if ! adb logcat -d | grep -a "MundoVivo" | grep -a "$3"; then
    echo "::error title=Emulador::toque em $1,$2 sem resposta: esperava '$3'"
    exit 1
  fi
  echo "::notice title=Emulador::toque em $1,$2 respondeu: $3"
}
# Na primeira abertura a tela de novidades está por cima; o botão dela fecha.
toca $((largura / 2)) $((altura - 30 * dp / 160)) "novidades fechadas" tela-novidades.png
# O mundo abre onde há mais gente, mas perto da borda do mapa a câmera não chega até ela, e o
# meio da tela pode ser mar ou pedra: medido, 12 em cada 100 mundos. Seis pontos do mapa, não um.
nasceu=""
for ponto in "4 4" "3 3" "5 3" "2 4" "6 4" "4 3"; do
  read -r a b <<< "$ponto"
  x=$((largura * a / 8))
  y=$((altura * b / 8))
  adb shell input tap "$x" "$y"
  sleep 3
  if adb logcat -d | grep -a "MundoVivo" | grep -a "nasceu pessoa"; then
    nasceu="$x,$y"
    break
  fi
done
adb exec-out screencap -p > tela-nasce.png
if [ -z "$nasceu" ]; then
  echo "::error title=Emulador::nenhum de seis toques no mapa fez alguém nascer"
  exit 1
fi
echo "::notice title=Emulador::toque em $nasceu respondeu: nasceu pessoa"
toca $((60 * dp / 160)) $((20 * dp / 160)) "nica aberta" tela-cronica.png
# A fileira de baixo tem nove grupos e o do terreno não fica mais no meio: procura da
# esquerda para a direita. Tocar num grupo abre; tocar de novo no mesmo fecha, e tudo isso é na barra.
achou=""
for parte in $(seq 1 31); do
  x=$((largura * parte / 32))
  adb shell input tap "$x" $((altura - 30 * dp / 160))
  sleep 2
  if adb logcat -d | grep -a "MundoVivo" | grep -aq "aberto: TERRAIN"; then
    achou=$x
    break
  fi
done
adb exec-out screencap -p > tela-poder.png
if [ -z "$achou" ]; then
  echo "::error title=Emulador::nenhum toque na fileira de baixo abriu o grupo do terreno"
  exit 1
fi
echo "::notice title=Emulador::toque em $achou,$((altura - 30 * dp / 160)) respondeu: aberto: TERRAIN"
toca $((largura / 2)) $((altura - 90 * dp / 160)) "o: FOREST" tela-pincel.png
if [ -z "$(adb shell pidof "$PACOTE" | tr -d '\r')" ]; then
  echo "::error title=Emulador::o jogo caiu depois dos toques"
  exit 1
fi

# O mundo volta? Sai do jogo (é quando ele salva), encerra e abre de novo.
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell am force-stop "$PACOTE"
adb logcat -c
adb shell am start -n "$PACOTE/$ATIVIDADE"
sleep 15
adb logcat -d > logcat-volta.txt
adb exec-out screencap -p > tela-volta.png
if ! grep -q "mundo carregado" logcat-volta.txt; then
  echo "::error title=Emulador::o mundo salvo não voltou ao reabrir"
  grep "MundoVivo" logcat-volta.txt | head -n 20
  exit 1
fi
echo "::notice title=Emulador::o mundo salvo voltou ao reabrir"
