# 0029 — A consequência que fica

**Problema.** Erguer uma barragem secava o rio, e derrubá-la desfazia tudo,
como se nada tivesse acontecido. Ninguém ia de uma vila a outra, então faltar
água numa só existia ali. E a crônica não contava nada disso.

**Decisão.** Três coisas novas, uma presa à outra.

**As viagens** (`Journeys`, `Paths`). Uma vila com comida de sobra manda alguém
levar 8 a uma vila amiga que tem pouco. Vila com a roda parada manda grão
para moer em outra. Família com fome se muda. Todo mundo vai a pé, por um
caminho de verdade, tile por tile.

**O que fica no chão** (`TrailMap`, `Tales`). Oito viagens firmam um tile, e ele
é estrada para sempre. Quem precisa cruzar um rio ergue uma ponte, com
madeira da vila. A água de uma represa que cai marca as casas da beira.

**O que se conta** (`Chronicle`, `Tales`). A crônica é do jogador e sabe tudo. A
vila só sabe o que alguém dela viu, ouviu de quem chegou vivo, ou achou.
Tocar numa casa abre a página da vila, com isso tudo.

## Escolhas, e por quê

- **Olhar antes de pisar.** Quem viaja confere o tile seguinte a cada passo. A
  ponte caiu: procura outro caminho; sem ele, volta para casa com a carga; sem
  casa, recua até terra firme, espera e tenta de novo. Ninguém com carga entra
  na água.
- **Mudar de vila é conta, e não regra.** Só sai família se houver vila amiga
  aonde se chega a pé, e se a vantagem (menos fome, mais comida por pessoa) for
  maior que os passos do caminho mais 4 por pessoa. Sai uma por minuto, no
  máximo, e a vila nunca fica com menos de quatro.
- **Quem não sai, poupa.** Sem destino, a vila larga lenha e obra e só cuida da
  lavoura. A página diz o motivo: ninguém tem mais, não há caminho, ou o
  caminho custa mais do que vale.
- **A água só leva a culpa com prova.** A roda parada aponta para a linha da
  barragem só se girava antes e se a barragem segura a água dela. Moinho já
  destruído não conta. A fome só aponta para a roda se havia grão à espera.
- **O jogo não diz o que aquilo quis dizer.** Uma vila conta que alguém viu a
  terra se erguer; a outra, que o rio secou sem ninguém ver por quê. As duas
  ficam escritas, e nenhuma é corrigida.
- **Derrubar não desfaz.** O rio volta. Estrada, acordo de troca, marca na
  parede e o que se conta ficam.

## O que os testes acharam no caminho

- **A família que nunca saía.** Só partia quem estivesse à toa, e em vila que
  trabalha ninguém está. Valia a pena ir, ninguém ia, e a tela não dizia nada.
  Agora quem se muda larga o serviço.
- **A roda que parava sem culpado.** Em 2 de 32 mundos sem barragem alguma, um
  moinho no limite parava e voltava dezenas de vezes, e a crônica escrevia que
  não se sabia por quê. Era a gente rio acima bebendo. Agora ela diz qual vila
  bebe, e uma vez só.
- **Um save com sobra.** Reaberto, o mundo seguia igual, mas o arquivo não: ia
  junto o que a viagem anterior tinha visto. Corrigido.

## Medidas

Uma hora de mundo, 32 sementes (201 a 232), sem barragem, antes e depois:

| | Antes | Depois |
|---|---|---|
| População média | 589 | 594 |
| Mortes por fome | 1.357 | 1.289 |
| Mortes em luta | 828 | 862 |
| Reinos vivos no fim | 7,9 | 7,7 |

As mortes em luta sobem 4%, menos do que varia de um mundo para outro. Por
mundo e por hora: 35 mudanças de família, 21 acordos de troca, 19 estradas
prontas, 6 pontes e 5 avisos de vila que poupa.

No estresse, 24 mundos com barragens e pontes erguidas e derrubadas ao acaso
por 12 minutos: ninguém fugiu em massa, e 288 vezes o mundo reaberto seguiu
igual ao que não fechou, byte a byte.

O passo, o quadro, abrir e salvar custam o mesmo, dentro do que a medida
varia. O save cresce 0,3%.
