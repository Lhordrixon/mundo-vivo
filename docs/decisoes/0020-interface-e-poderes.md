# 0020 — Interface e mais poderes

**Problema.** A barra tinha cinco poderes numa fileira só, e não cabia mais.
O jogo não dizia que ano era nem como ia o mundo. E a página da crônica
mostrava abas com "-", que não faziam nada.

**Decisão.**

- **Quatro grupos embaixo:** Gente, Natureza, Terreno e Perigo. Tocar num
  grupo abre os poderes dele na fileira de cima; tocar de novo fecha.
- **Uma placa no alto** diz o ano, a era e quanta gente há. Um toque nela abre
  a página "Números".
- **Um ano são 2 segundos de mundo.** Quem morre de velho passa dos oitenta, e
  se é adulto aos onze. A crônica e as idades passaram a usar anos: dois
  relógios na mesma tela confundiam. O tempo de jogo continua na página.
- **A era sai do que está de pé**, e não do relógio: é o material de pelo menos
  metade das casas. Um incêndio pode fazer o mundo voltar atrás.
- **Aba que não serve não aparece.**
- **Curar** fecha feridas de gente e de bicho, e não mata a fome.
- **Plantar** espalha mudas onde o chão segura árvore. No campo, a árvore
  plantada vive até ser cortada ou morrer de velha.
- **Bicho criado** conta no mesmo limite dos que nascem sozinhos.

**O fogo** é da simulação, e não só um desenho. Passa de tile em tile conforme
o que há para queimar: capim, arbusto, lavoura, árvore e casa que não seja de
pedra. Fagulha alcança telhado a três tiles. Quem está perto foge, a chuva
apaga, e fica cinza no chão.

**Experimentos.** 36 incêndios na mata e 36 em vilas, em mundos de 10 minutos.
O mapa tem 49 mil tiles.

| Tentativa | Mata, tiles queimados | Vila, tiles queimados |
|---|---|---|
| Só passa encostado | metade até 36, o maior 421 | 26 dos 36 ficaram numa casa só |
| Fagulha em telhado a três tiles (em vigor) | metade até 62, o maior 633 | metade até 7, o maior 76 |

Na vila as casas não se encostam, e o capim em volta já foi comido: por isso a
primeira tentativa não chegava à casa vizinha.

**Medição.**

- Sem fogo, o mundo é idêntico ao de antes: mesma gente, mesmos nascimentos e
  mesmas posições depois de 25 minutos, em 4 sementes. Por isso não houve nova
  medição de população.
- Em 12 incêndios de mata caíram 510 árvores. Voltaram 330 em 10 minutos e 452
  em 25.
- Com o mapa inteiro aceso de uma vez, 13 mil tiles, o pior passo levou 17 ms
  no PC, e tudo se apagou em 31 segundos.
- O quadro custa o mesmo que antes, no PC: 1,55 ms de longe, 0,95 no meio e
  0,69 de perto.

**O que aprendemos.** Quase ninguém morre queimado: a gente foge a tempo. Nos
72 incêndios medidos não morreu ninguém. O que mata é o depois. Com o mapa
inteiro queimado, um mundo de 412 pessoas caiu para 45 em cinco minutos: 7
mortes no fogo, 130 de fome, 34 em luta e 284 de velhice, contra só 88
nascimentos. Quem tem fome não tem filhos, e os velhos não foram repostos.

**Limites.** O raio não acende a mata. Ninguém combate o fogo. Falta o gráfico
da população ao longo do tempo: exige guardar o passado no save.

**Estado.** Em vigor.
