# 0030 — O ofício e a ferramenta que gasta

**Problema.** O ferro saía da forja sozinho: havia minério e lenha no
depósito, a vila fazia uma ferramenta, e ninguém trabalhava nela. Quem a
pegava tinha ferro para sempre. Perder um ferreiro não mudava nada, porque
não havia ferreiro.

**Decisão.** A forja vira oficina (`Crafts`), e toda vila que já saiu das
tendas quer uma. Uma peça pede quatro coisas ao mesmo tempo:

- **a bancada**, onde só um trabalha por vez;
- **o material**: uma pedra, ou um minério e uma lenha;
- **a ferramenta na mão**: a de pedra se faz de mão vazia, a de ferro não;
- **quem saiba**, ou quem se disponha a errar até aprender.

O que se sabe mora na pessoa e morre com ela. Quem acompanha um mestre
aprende em 6 segundos de mundo; sozinho, em 18. A lição conta a cada
instante: quem viu meia peça guarda o que viu.

A ferramenta agora gasta. A de pedra faz o trabalho render 20% a mais e dura
30 segundos de serviço; a de ferro, 50% e dura 120.

## Escolhas, e por quê

- **Ensinar custa.** Com um aprendiz ao lado, a peça do mestre anda a 70% do
  passo. É o preço de não perder o ofício.
- **O aprendiz para onde o mestre para.** Ninguém ensina o que não sabe. O
  resto se aprende errando.
- **Quem herda é quem já viu mais.** Depois, um filho do mestre; depois, o mais
  novo. Quem começa do zero tem de ter vida pela frente.
- **Uma lâmina, uma mão.** A ferramenta sai do depósito quando alguém a pega, e
  não quando decide pegar. Dois podem ir atrás da mesma: um leva, o outro
  volta ao que fazia.
- **A peça espera.** Se o ferreiro morre, vai à guerra ou quebra a ferramenta, a
  peça fica na bancada como está, sem pedir material de novo.
- **A crônica só conta o que muda a vila**: o primeiro a saber o ofício inteiro,
  e a perda dele, com a morte ou a mudança que a causou. Fica na página da
  vila, e não na história do mundo, que ficaria cheia disso.
- **Sem ferramenta guardada, a oficina vem antes da lavoura; com uma, depois.**
  Ver abaixo.

## O que as medidas mudaram

- **Ninguém virava mestre.** Uma pessoa passa uns 20 segundos da vida
  trabalhando pela vila. Com as primeiras durações, em nenhum mundo alguém
  terminava de aprender. Encurtei os tempos e deixei o aprendiz continuar
  sozinho quando o mestre falta.
- **A oficina tirava gente do campo.** Com ela sempre na frente, a população
  média caía de 594 para 575. Com ela sempre depois, quase não havia mestre.
  Ficou o meio-termo.
- **Vila pequena não ajudava mais ninguém.** Com todos ocupados, o vizinho com
  fome esperava para sempre. Agora quem ainda está só a caminho do serviço
  pode largá-lo para levar comida.
- **Um mundo reaberto em pausa podia seguir outro rumo.** Defeito antigo, que
  esta entrega fez aparecer. O chão limpo em volta das casas se refazia uma
  vez por segundo; mexer no terreno em pausa, logo depois de uma obra, sorteava
  mudas diferentes conforme o mundo tivesse sido reaberto ou não. Agora ele se
  refaz a cada passo e antes de cada poder.

## Medidas

Uma hora de mundo, 32 sementes (201 a 232), antes e depois:

| | Antes | Depois |
|---|---|---|
| População média | 594 | 589 |
| Mortes por fome | 1.289 | 1.319 |
| Mortes em luta | 862 | 831 |
| Vilas tomadas | 50 | 56 |
| Reinos vivos no fim | 7,7 | 7,8 |

Só as vilas tomadas mudam mais do que varia de um mundo para outro: 11% a
mais. Não medi por quê. O palpite é o soldado com ferro, que ficou mais comum.

Em oito desses mundos: 65% das vilas têm oficina, e uma em cada dez oficinas
tem mestre. De cada três ofícios que a crônica conta, um foi ensinado e dois
foram aprendidos sozinho. Levam ferramenta de pedra 14% da gente adulta, e de
ferro, 7% (eram 5%).

Nos mesmos oito, seis em cada dez oficinas paradas esperam material, e não gente.
Pedra e minério não viajam de uma vila a outra.

Salvar e reabrir: 144 vezes, em 12 mundos com barragens, pontes e demolições ao
acaso, o mundo reaberto seguiu igual ao que não fechou, byte a byte.

O quadro custa o mesmo, dentro do que a medida varia (1,11 e 1,20 ms em 1x;
2,61 e 2,70 em 5x). O save cresce 1%.
