# 🐾 Criaturas

- **O que é:** os seres que vivem no mundo, com fome, vida, idade, espécie,
  reino e genoma. Aqui também estão o combate e o poder do jogador, que
  ainda não têm pacote próprio.
- **Classes principais:** `sim/creature/Creature`, `CreatureState`,
  `CreaturePool`, `CreatureConfig`, `Species`; `sim/Simulation` (passo,
  combate e golpe do jogador).
- **Quem depende:** `faction`, `genetics`, `Simulation`, `render/` e
  `MundoVivoGame`. `creature` depende de `genetics` (ciclo conhecido).
- **Testes que cobrem:** `CreatureTest`, `CreaturePoolTest`,
  `SimulationTest` e a parte de criaturas do `tools/SimSelfTest`.

---

## 🐾 Como uma criatura vive?

Cada criatura tem fome, vida, idade e um **estado**: vagando, procurando
comida, comendo ou procurando parceiro.

- A fome sobe o tempo todo.
- Acima de um limite, a criatura larga tudo e vai atrás de comida.
- Com a fome no máximo, ela começa a perder vida.
- Saciada, a vida se recupera devagar.
- Saciada, adulta e fora do período de espera, ela procura parceiro.
- Reproduzir custa fome aos dois pais.
- Passando da idade máxima, ela morre de velhice.

Na tela, o gesto mostra o que cada uma faz: andar, **comer** com a fruta na
mão, **lutar** com a lança ou a clava, **atirar** com o arco, **trabalhar** com a ferramenta e
**carregar** no ombro. Quando a pessoa muda do que faz, um **balão** mostra o
que é: folha para semear, espiga para colher, coração para procurar par. A
**tigela vazia** fica enquanto houver fome. Quem leva o golpe do jogador pisca
em vermelho. A roupa tem a cor do reino, e as crianças são menores.

![Uma briga, alguém comendo e uma criança atingida](../img/gestos.png)

> [!TIP]
> O custo de fome da reprodução é o que prende a população à comida. Sem
> ele, a população cresceria até o limite do pool.

<details>
<summary>Três números que foram descobertos medindo, não escolhendo</summary>

**O raio de busca por parceiro é cinco vezes o da comida.** São 70 tiles
contra 14 (`mateSearchRadiusTiles`, `searchRadiusTiles`). Com os dois
iguais, uma população pequena deixava de se encontrar e se extinguia com
comida sobrando. Um terço das sementes testadas morria assim.

Ampliar o raio de parceiro é de graça: essa busca já percorre a lista de
criaturas vivas, e o raio só filtra o resultado. Ampliar o de comida
custaria varrer mais tiles.

**O limite de "tile comestível" precisa ser baixo.** Veja
[ecologia](ecologia.md).

**A espera entre reproduções decide a estabilidade.** Com espera curta, a
população multiplicava antes de a comida responder, estourava o mapa e
morria de fome inteira. O ciclo de explosão e colapso sumiu ao dobrar a
espera.

</details>

### Onde as criaturas moram na memória?

No `CreaturePool`. Ele cria todas as criaturas (até 3.000) uma vez, no
começo, e recicla os espaços: morrer devolve o slot, nascer pega um livre.
Por isso a simulação não aloca memória durante o jogo.

### Como elas andam?

Em linha reta até o alvo. Se o próximo passo cairia na água, a criatura
escolhe outro destino. Não há busca de caminho, então contornar uma baía
pode demorar. Está na [dívida técnica](../divida-tecnica.md).

---

## 🐾 Com quem uma criatura pode ter filhos?

Com quem é da mesma **espécie**. Existem duas: os
orelhudos (`EARED`) e os chifrudos (`HORNED`).

- Cada reino nasce de um povo só, e os dois sempre estão no mundo.
- Todo filho herda a espécie dos pais, sem sorteio, porque os pais têm
  sempre a mesma.
- Duas criaturas de espécies diferentes nunca formam par, por mais perto
  que estejam.

Cada uma vive do seu jeito. Os orelhudos moram em casas altas de madeira,
plantam depressa e atiram com arco. Os chifrudos erguem casas de pedra,
quebram pedra depressa e lutam melhor de perto. O porquê e as medições:
[povos diferentes](../decisoes/0025-povos-diferentes.md). Veja também
[nomes secos de espécie](../decisoes/0009-nomes-secos-de-especie.md) e
[240 fundadores](../decisoes/0007-240-fundadores.md).

O que o filho herda além da espécie está em [genética](genetica.md).

---

## 🐾 Como uma criatura perde vida e morre?

Existe uma porta só para perder vida: `Creature.applyDamage(quanto,
causa)`. O método tira vida, para em zero, anota a causa e devolve `true`
só se **aquele** golpe foi o fatal.

`applyDamage` não mata ninguém. Toda morte termina em `Simulation.die()`:

1. O corpo vira comida no tile.
2. A criatura sai do reino.
3. O slot volta ao pool.

A causa só decide em qual contador a morte entra. Veja
[porta única de dano](../decisoes/0008-porta-unica-de-dano.md).

| Causa | Constante | Quando |
|---|---|---|
| Fome | `CAUSE_STARVATION` | fome no máximo |
| Terreno perigoso | `CAUSE_HAZARDOUS_TERRAIN` | pisar no oceano profundo |
| Raio | `CAUSE_LIGHTNING` | poder do jogador |
| Combate | `CAUSE_COMBAT` | inimigo ao alcance |
| Flecha | `CAUSE_ARROW` | tiro de um orelhudo, só na guerra |
| Velhice | — | idade máxima; vai direto para `die()` |

Num mesmo passo, o dano vem na ordem fome, terreno, combate. Quem morre
com mais de um acontecendo é creditado ao mais recente.

> [!NOTE]
> Em jogo normal, o terreno nunca fere: o movimento recusa água, então
> ninguém entra andando no oceano profundo. Esse dano existe para quando o
> chão mudar debaixo de alguém, com um poder ou um desastre.

---

## ⚔️ Como funciona o combate?

Gente de reinos em guerra se fere quando fica perto. Sem guerra, só briga
quem é de povos diferentes, e uma lei no menu desliga isso.

- **Alcance:** 1,5 tile (`CreatureConfig.combatRangeTiles`).
- **Dano:** 0,18 de vida por segundo, **por inimigo** ao alcance
  (`CreatureConfig.combatDamagePerSecond`). O povo e o ferro mudam a conta
  para mais ou para menos.
- **De longe:** o orelhudo atira a até 5 tiles, uma flecha a cada 2 segundos
  (`Arrows`). Ela cai onde o alvo estava: quem anda escapa.
- **Quem não luta:** criatura sem reino (−1) e quem está procurando
  parceiro.
- **Onde fica:** `Simulation.blowsAround`, chamado a cada passo.

O dano se multiplica pelo número de inimigos. Assim, estar em menor número
mata mais rápido. Com dano fixo, uma criatura sozinha trocaria de igual
para igual com um reino inteiro.

Fora da guerra, combate é reação a proximidade. Na guerra há exércitos, que
marcham até uma vila (veja [reinos](faccoes.md)), e o chifrudo ferido por
flecha vai atrás de quem atirou.

> [!IMPORTANT]
> O combate só funciona porque o mundo nasce com poucos reinos contíguos.
> Com um reino por criatura, todo vizinho era inimigo, e o mundo se
> extinguia. Veja [poucos reinos contíguos](../decisoes/0006-poucos-reinos-contiguos.md).

<details>
<summary>Por que quem procura parceiro não luta</summary>

A busca por parceiro filtra por espécie, não por reino. Então dois
inimigos da mesma espécie podem se aproximar para ter filho.

Sem essa trégua, toda tentativa de reprodução entre reinos virava luta.
Medido, os nascimentos caíam de 15.864 para 277 em seis sementes.

A trégua sozinha não bastou: procurar parceiro ocupa só 9,4% do tempo de
uma criatura. O que resolveu de verdade foi fundar reinos contíguos.

</details>

### Quanto o combate custa à população?

Sem combate, a população média ficava perto de 430. Quando o combate
entrou, as medições ficavam entre 195 e 262, conforme a taxa de quadros, sem
extinção. É a fronteira cobrando, não um defeito. Os números estão em
[verificação](../verificacao.md).

---

## ✋ O que o jogador pode fazer?

Escolher um poder na barra de baixo e tocar no mapa:

| Poder | O que faz | Onde está |
|---|---|---|
| Orelhudo, Chifrudo | cria um adulto daquele povo | `PlayerPowers.createAt` |
| Terreno | pinta o chão com o dedo, em seis tipos | `PlayerPowers.paintAt` |
| Raio | mata no ponto, fere em volta, queima a mata | `PlayerPowers.lightningAt` |
| Chuva | enche a comida e esverdeia a terra seca | `PlayerPowers.rainAt` |
| Vida | tira gente e bicho embaixo do pincel | `PlayerPowers.removeLifeAt` |
| Guerra, Paz | põe dois reinos em guerra ou em trégua | `PlayerPowers.declareWar`, `makePeace` |

- O raio usa a mesma `applyDamage`, com a causa `CAUSE_LIGHTNING`, e a
  morte sai pelo mesmo `die()`.
- Quem é criado entra num reino ou funda o seu. Os detalhes estão em
  [poderes do jogador](../decisoes/0012-poderes-do-jogador.md).
- Se o chão vira água ou montanha, quem está em cima vai para a terra mais
  próxima (`Simulation.escape`).
- Com um poder na mão, tocar fora do mapa não faz nada, e não é erro.
- Sem poder, tocar numa pessoa abre a vida dela: nome, pais, filhos e o que
  houve ([crônica](../decisoes/0014-cronica-do-mundo.md)).

O caminho do dedo até a criatura está em
[arquitetura](../arquitetura.md#como-um-toque-chega-até-a-criatura).

Os **botões** no alto da tela pausam, mudam a velocidade, mostram ou
escondem os reinos e criam outro mundo. Este último pede confirmação.
