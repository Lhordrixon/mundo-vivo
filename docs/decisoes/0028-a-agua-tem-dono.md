# 0028 — A água tem dono

**Problema.** O rio era só chão azul. Pintar terra por cima apagava um pedaço
dele, a água sumia e nada mais mudava. O moinho rodava sozinho, com rio ou sem.

**Decisão.** Todo rio é uma rede: cada tile sabe para qual vizinho a água
desce. A cada 5 segundos saem 40 de cada nascente, e a conta tem de fechar:

> o que nasceu = o que chegou ao mar + o que as vilas beberam + o que a terra
> bebeu + o que está guardado

O jogo faz essa soma e os testes a cobram a cada passo, com barragem,
desastre e pincel no meio.

**O que o jogador faz.** Com *Barragem* na mão, encostar o dedo num rio já
mostra o que aconteceria: ondas onde vira lago, setas no leito novo, X onde
seca, e uma frase com as construções no caminho e as rodas que param.

- Toque rápido deixa o plano à vista. O segundo toque ali ergue.
- Quem segura o dedo ergue ao soltar no rio.
- Soltar ou tocar fora do rio desiste.

Erguida, a barragem tem página: quanto chega, quanto segue e quanto vai pelo
leito novo; a comporta em quatro posições; e *Derrubar*.

## A conta da represa

O cenário pedido: entram 40, há 10 guardados, a vila de cima bebe 8, o canal
leva 2, cabem 60, e a roda precisa de 20.

| Retém | Solta | Fica guardado | Chega à roda | Ela |
|---|---|---|---|---|
| 24 | 0 | 26 | 14 | para |
| 24 | 6 | 20 | 20 | gira |
| 24 | 5 | 21 | 19 | para |

`Waters.settle` dá esses números, e `WatersTest.theScenarioAddsUp` os guarda.

## Escolhas, e por quê

- **Para onde a água vai.** Ela procura o caminho que menos sobe a partir da
  represa, até o mar ou outro rio, em no máximo 96 tiles. Se nada serve,
  passa por cima da barragem. Em 1.682 barragens tentadas, 80% abriram leito
  novo, com 14 tiles na metade dos casos.
- **Só a região tocada muda.** O mundo não é gerado de novo. Um teste compara
  tile por tile: fora do lago e do leito previstos, nada mudou.
- **Barragem derrubada, chão de volta.** O tile alagado lembra o que era. O
  leito novo seca em cerca de um minuto, da ponta para trás.
- **Terra jogada no rio é fraca.** Segura 20, e a água a leva. Para ficar, é
  preciso a barragem.
- **O moinho de roda é outro prédio.** A vila o faz quando há lugar à beira de
  um rio com força; sem isso, faz o de vento. Os moinhos já de pé nos mundos
  salvos continuam sendo de vento.
- **A roda parada não apaga a farinha.** As refeições prontas ficam. O grão se
  come sem moer e rende metade: ninguém morre de fome só porque há barragem.
- **Força e farinha se leem separadas.** A página do moinho diz primeiro se a
  roda gira e depois se sai farinha. A poeira branca só aparece moendo.
- **Fora daqui.** A nascente dá o mesmo o ano todo, com seca ou neve. A
  crônica ainda não conta a barragem: isso é a entrega seguinte.

## O que os testes acharam no caminho

- **A ruína, de novo.** Com o mundo tomando outro rumo, o teste das ruínas caiu.
  Eram dois buracos na regra, e não azar: quem estava entre as ruínas mas perto
  demais de outra vila não podia recomeçar, embora a ruína estivesse longe
  dela; e a vila que nascia ao lado das ruínas perdia o nome. Em 90 mundos, a
  vila volta com o nome em 78, contra 64. Com oito pessoas ou mais por
  perto, em 65 de 66. O teste passou a exigir 3 de 3, e não mais 2 de 3, com
  os dois grupos de sementes; em troca, põe oito pessoas entre as ruínas,
  porque às vezes a vila toda está longe, na guerra.
- **Um save que seguia outro rumo.** Quando um povo reformava a casa que outro
  ergueu, o quintal mudava e o jogo não notava; reaberto, notava. Vinha da
  [0025](0025-povos-diferentes.md). Corrigido.
- **Rio que não chega ao mar** nascia seco. Agora corre até o ponto mais baixo
  dele, e ali a terra bebe.

## Medidas

Uma hora de mundo, 32 sementes (201 a 232), antes e depois:

| | Antes | Depois |
|---|---|---|
| População média | 584 | 589 |
| Mortes por fome | 1.353 | 1.357 |
| Mortes em luta | 847 | 828 |
| Reinos vivos no fim | 7,6 | 7,8 |

As vilas bebem de 5% a 18% da água. Um passo custa o mesmo, salvar e abrir
também, e o save cresce 0,7%. O quadro com o mapa inteiro à vista ficou
0,1 ms mais caro no computador (1,37 para 1,49), pelo desenho da correnteza;
de perto, igual.

No estresse, 24 mundos com 50 barragens cada, comportas, pincel, meteoro e
terremoto ao acaso: a conta da água fechou em todos os passos, e reabrir o
save em 12 momentos de cada um deu a mesma continuação.
