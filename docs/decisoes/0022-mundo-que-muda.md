# 0022 — Um mundo que muda: rios, estações, chuva, neve e noite

**Problema.** O mapa era sempre o mesmo. A comida voltava no mesmo ritmo em
todo lugar e em toda hora, e a chuva só existia no dedo do jogador.

**Decisão.**

- **Rios saem do relevo.** A água que cai em cada tile desce até o mar, e onde
  passa muita há um rio. Ele nasce no pé da montanha e nunca morre no meio do
  caminho. A margem é mais verde e não seca.
- **O rio se atravessa a pé, devagar.** Ninguém aqui contorna água, então um
  rio fundo cortaria os reinos ao meio. Onde muita gente passa, o caminho
  batido vira uma ponte de tábuas, e ali se anda no passo normal.
- **Quatro estações de 90 segundos.** No outono a folha da mata amena muda de
  cor. No inverno neva na terra fria e na amena, e nunca na quente.
- **Nuvens andam pelo mapa.** Onde passam, molham ou nevam, e apagam incêndio.
- **O ritmo da comida vem do céu.** Estação, umidade e neve multiplicam o
  crescimento do capim, da lavoura, da árvore e da fruta. Mata molhada quase
  não pega fogo, e na neve funda se anda mais devagar.
- **Um dia dura 60 segundos.** De noite quem está em casa dorme, sente menos
  fome e sara mais depressa. Acorda com o sol, com fome, com perigo ou quando
  está pronto para ter filho. Janelas e fogueiras acendem.

**Por que uma estação dura 45 anos?** O ano da placa vale dois segundos, e é
ele que faz a idade das pessoas parecer certa. Uma estação de meio segundo não
se veria. Entre mudar a idade de todos e ter estações longas, ficamos com as
estações longas, como invernos que uma geração inteira lembra.

**Como o mapa muda de cor sem ser pintado de novo?** Pintar o mapa inteiro
custa cerca de um segundo num aparelho fraco. Ele continua pintado uma vez só,
na cor de verão. Um programa na placa de vídeo põe a neve e a cor das folhas
na hora de desenhar, lendo uma imagem com um pixel por tile. Se o aparelho não
aceitar o programa, o jogo segue com o mapa na cor de sempre.

**Medição.** A primeira versão derrubou a população média de 442 para 259.
Desligamos uma peça de cada vez, em 8 sementes por 40 minutos:

| Versão | População média |
|---|---|
| Antes do clima | 442 |
| Primeira tentativa | 259 |
| sem os rios | 235 |
| sem o sono | 315 |
| sem o ritmo da comida | 373 |
| sem nenhum dos três | 438 |

O ritmo somava 0,79 na média, em vez de 1, e o sono fazia todo mundo voltar
para o mesmo capim. Com o ritmo um pouco acima de 1 e o sono perto de onde a
pessoa está, a média ficou em 460. Em 16 sementes que não usamos para ajustar
nada, 60 minutos cada:

| | Antes | Agora |
|---|---|---|
| População média | 438 | 447 |
| Menor população depois dos 10 minutos | 287 | 290 |
| Reinos no fim | 6,1 | 5,4 |
| Mortes de fome por hora | 735 | 833 |
| Mundos extintos | 0 | 0 |
| Um passo, com 4 mundos em paralelo | 160 µs | 177 µs |

**Consequências.**

- O save está na versão 12. Mundos antigos abrem com céu, mas sem rio: o mapa
  deles não muda.
- A mesma estação vale para o mapa inteiro, de norte a sul.
