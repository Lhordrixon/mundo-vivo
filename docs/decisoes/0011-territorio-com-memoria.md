# 0011 — Território com memória

**Problema.** A cada segundo o jogo apagava o território e dava cada tile à
criatura mais próxima. Bastava alguém dar dois passos para a fronteira
pular. O dono do projeto viu isso assim que o mapa passou a mostrar os
reinos: "as fronteiras ficam mudando sozinhas, e bem rápido".

**Decisão.** A terra é do reino, não de quem está perto. A partilha por
proximidade (`Territory.divide`) acontece só na fundação. Depois, uma vez
por segundo, `Territory.update` muda um dono em três casos:

| Caso | Condição | Prazo |
|---|---|---|
| Ocupar terra vazia | gente do reino a até 5 passos | 15 s seguidos |
| Tomar terra de outro | na divisa, sem ninguém do dono a até 12 passos | 10 s por tile |
| Abandonar | ninguém do dono a até 12 passos | 120 s |

Enquanto houver um defensor, a terra não muda de mãos. É preciso matá-lo,
ou que ele vá embora.

**Medição.** Tiles que trocam de dono por minuto, em 10 minutos simulados
(`tools/SimulationReport.java`):

| semente | antes | depois |
|---|---|---|
| 12345 | 15.766 | 572 |
| 2026 | 23.646 | 940 |
| 7 | 48.820 | 1.179 |
| 42 | 25.238 | 806 |
| 99 | 36.754 | 1.025 |
| 5 | 14.124 | 389 |

Um mapa tem uns 20 mil tiles de terra: antes, ele inteiro trocava de mãos a
cada minuto. O que sobra é quase todo abandono, quando um povo some de uma
região. A população não muda: o território não usa o sorteador nem mexe em
ninguém.

**Alternativas.**
- Só atrasar o recálculo: a fronteira pularia menos vezes, e mais longe.
- Vilas com raio fixo: é o caminho dos assentamentos, que ainda não existem.

**Consequências.**
- O save passou à versão 2, com a posse da terra.
- Aparece terra sem dono, e um reino morto ainda ocupa o mapa por até dois
  minutos.
- Guerra, cultura e diplomacia deixam de esbarrar na falta de memória.

**Estado.** Substituída pela [0013](0013-vilas-seguram-a-terra.md). A terra
continua com memória; o que mudou é quem a segura.
