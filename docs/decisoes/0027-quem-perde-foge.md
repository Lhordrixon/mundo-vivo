# 0027 — Quem perde a vila foge, e a partida que se compara

**Problema.** Num campo de teste com 60 pessoas contra 16, o reino fraco
acabava extinto antes da paz em 3 de 40 sementes. Depois da
[0019](0019-vila-que-trabalha.md) passaram a ser 9, e a causa ficou escrita
como desconhecida. O teste de hoje dizia 40 pazes em 40, mas com os dois
reinos do mesmo povo. Com povos diferentes, que é o que o mundo tem, eram 33
extintos em 40.

**A causa.** As mesmas 40 sementes, em cada versão desde a guerra:

| Versão | Soldados na partida | Paz | Extinto |
|---|---|---|---|
| Antes da vila que trabalha | 9,6 | 37 | 3 |
| Vila que trabalha | 16,9 | 31 | 9 |
| Rios e estações | 20,9 | 15 | 25 |
| Povos diferentes, os dois do mesmo povo | 20,9 | 40 | 0 |
| Povos diferentes, um de cada | 21,1 | 7 | 33 |

Quem trabalha perto de casa deixa de morrer em briga de divisa, então o
exército parte com o dobro de gente. Isso é justo. O que não era: a vila
chamava os seus para a defesa **até o último**, mesmo com o cerco já perdido.
A tomada leva 12 segundos, e nesses 12 segundos todos morriam.

**Decisão.** Com o cerco apertando há 4 segundos, quem não é soldado larga a
vila e corre até ficar a 11 tiles dela. A chamada para defender também para.
A vila cai do mesmo jeito; a gente dela, não. Quem escapou pode fundar outra.

**O experimento.** Só o número de segundos mudou:

| Foge aos | Paz, de 40 | Mortos do lado fraco, somando as 40 |
|---|---|---|
| nunca | 7 | 633 |
| 6 s | 38 | 461 |
| **4 s** | **40** | **288** |
| 2 s | 40 | 141 |
| 1 s | 40 | 97 |

Fugir no primeiro segundo também daria 40, mas aí ninguém defende a casa.
Quatro é o maior tempo de luta sem nenhum reino extinto.

**Em mundos inteiros.** Uma hora, 16 sementes:

| | Antes | Depois |
|---|---|---|
| População média | 545 | 568 |
| Reinos vivos no fim | 7,0 | 7,5 |
| Reinos caídos | 3,3 | 3,1 |
| Vilas tomadas | 45 | 52 |
| Mortos em luta | 795 | 822 |

**O que piorou.** Vilas trocam mais de mão: com os de casa fugindo, o cerco
quase não falha depois de apertar.

## A ruína que não voltava

O teste das ruínas teve as sementes trocadas antes de entrar. Com as antigas
(4, 9 e 16) voltam 2 de 3, e com as outras (2, 5 e 9) também; hoje ele roda
as duas. Medido em 90 mundos, porém, a vila voltava com o nome em 51. A busca
olhava só a ruína mais perto e, se ela estava encostada em outra vila ou no
meio do que não serve, desistia e fundava com nome novo. Agora ela procura a
mais perto **que sirva**: 61 de 90, e 64 com a fuga junto. As que faltam quase
todas têm menos de 12 pessoas por perto, e sem gente ninguém reergue nada.

O teste do terremoto também tinha ganhado sementes. Voltou às três antigas (3, 8
e 21) com a mesma exigência: caem 19 casas e 6 ruínas são reerguidas.

## A partida escrita

`partida.txt` é uma partida em texto: andar tanto tempo, pintar aqui, mudar
uma lei, soltar um raio. Entre dois "andar" o mundo está parado, então é ali
que o terreno se mexe em pausa. `Replay` a joga e tira fotos: terreno, vida,
reinos, leis, crônica e a soma do save. `fotografia.txt` guarda as de hoje, e
o teste diz a primeira linha que mudou.

**Já pagou o que custou.** Salvando e reabrindo antes de cada comando, a
partida saía outra. As árvores derrubadas para as primeiras casas viravam
lenha antes de o depósito conhecer a vila, e o save só leva depósito de vila
conhecida. Quem salvasse no primeiro segundo perdia essa lenha.

**O preço.** Toda mudança de comportamento, mesmo boa, obriga a refazer a
fotografia. É de propósito: a diferença aparece no PR.

## O custo com 3.000 pessoas

A queixa era justa: 0,95 ms por passo com 3.000 pessoas, contra 0,16 com 775.
Quatro vezes mais gente, seis vezes o custo. Um terço ia para procurar
inimigo entre vizinhos do próprio reino. Agora cada quadrado da grade sabe se
só passou um reino por ali, e quase todos são pulados. Outro décimo ia para
contar quem já trabalha em cada lugar, e essa pergunta passou a ser a última.
Ficou em cerca de 0,65 ms, e o mundo sai igual, byte a byte, em quatro sementes.
O que resta cresce um pouco mais que a população, por causa dessa contagem.

**Estado.** Em vigor.
