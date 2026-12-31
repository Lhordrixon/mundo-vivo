# 👑 Facções

- **O que é:** o reino de cada criatura, e as vilas e a terra de cada reino.
- **Classes principais:** `sim/faction/FactionRegistry` (reinos, nome e
  cor), `sim/faction/Villages` (vilas e casas), `sim/faction/Territory` (de
  quem é cada tile);
  `Simulation.placeFactionCentres` (fundação).
- **Também aqui:** `sim/faction/Chronicle`, a [crônica do
  mundo](../decisoes/0014-cronica-do-mundo.md); `sim/faction/Wars`, as
  marchas; e `sim/faction/Relations`, as tréguas.
- **Quem depende:** `Simulation`, `render/TerritoryRenderer` e
  `render/VillageRenderer`. `faction` depende de `creature`,
  `world` e `util`.
- **Testes que cobrem:** `FactionRegistryTest`, `TerritoryTest`, `VillagesTest`,
  `WarsTest`, `SimulationTest` (fundação e território) e a parte de facções do
  `tools/SimSelfTest`.

**Em resumo:** o mundo funda 4 reinos vizinhos entre si. Cada criatura
pertence a um deles e passa o reino para os filhos. Criaturas de reinos
diferentes brigam quando se encontram (veja [combate](criaturas.md)).
A terra de um reino é a que fica em volta das vilas dele.

---

## 👑 Como os reinos nascem?

O mundo funda 4 reinos (`CreatureConfig.initialFactions`). Cada reino ocupa
uma região contínua do mapa.

1. `Simulation.placeFactionCentres` escolhe uma capital para cada reino,
   bem longe das outras.
2. Cada criatura fundadora entra no reino da capital mais próxima.

O resultado: 95 a 98% das criaturas nascem com o vizinho mais próximo no
mesmo reino. O teste `foundingKingdomsAreSpatiallyCoherent` garante isso.

> [!IMPORTANT]
> Antes, cada fundador fundava o próprio reino: eram 240 reinos de uma
> criatura, espalhados. Quase ninguém tinha um vizinho do mesmo reino.
> Quando o combate entrou, todo encontro virava luta, e as seis sementes
> testadas se extinguiram. Veja
> [poucos reinos contíguos](../decisoes/0006-poucos-reinos-contiguos.md).

<details>
<summary>Como as capitais são escolhidas</summary>

**Capitais bem espaçadas.** Para cada capital, o jogo sorteia 12 tiles de
terra. Fica o mais distante das capitais já escolhidas. É a "heurística do
melhor candidato", de Mitchell: barata, determinística e muito melhor que
sortear uma vez só.

**Fronteiras de graça.** Cada fundador no reino da capital mais próxima
forma regiões contínuas por construção. Na geometria, isso se chama
**células de Voronoi**.

A distância usada aqui é em linha reta. Um fundador do outro lado de uma
baía pode cair num reino que não alcança a pé. Tudo bem: é só o ponto de
partida. O território de verdade respeita o terreno (veja abaixo).

</details>

<details>
<summary>Por que 4 reinos: as medições</summary>

Medido em 6 sementes, 20 minutos simulados.

**Sem combate**, para saber se agrupar custa população:

| reinos | população média | extinções |
|---|---|---|
| 4 | 475 | 0 de 6 |
| 5 | 369 | 0 de 6 |
| 6 | 361 | 0 de 6 |

Não custa. O mundo antigo, com 240 reinos espalhados, dava 432.

**Com combate:**

| reinos | população média | pior semente | extinções |
|---|---|---|---|
| 3 | 166 | 38 | 0 de 6 |
| **4** | **158** | **33** | **0 de 6** |
| 5 | 143 | 23 | 0 de 6 |
| 6 | 164 | 24 | 0 de 6 |
| 8 | 77 | 4 | 0 de 6 |

Com os 240 reinos espalhados, eram 6 extinções em 6.

Quatro ganha nas duas medições: a maior população sem combate e a melhor
pior-semente com combate. A partir de 8, o mundo fica frágil.

Essas medições são de antes da genética. Os números atuais estão em
[verificação](../verificacao.md).

</details>

---

## 👑 Como um filho escolhe o reino?

Ele herda o reino de um dos pais, por sorteio meio a meio.

Na prática, os pais quase sempre são do mesmo reino. Os vizinhos são
parentes, e agora nascem no mesmo reino. Mas nada impede um casal de reinos
diferentes.

Sozinho, o mundo não funda reino novo: o teste
`noNewFactionsAfterInitialFounding` garante isso. O jogador, sim: quem ele
cria longe de todos funda o seu.

---

## 👑 Como nasce e cresce uma vila?

Todo reino começa com uma vila de uma casa só, onde ele tem mais gente
junta. Uma vez por segundo, `Villages.update` olha quem está perto:

- **Fundar:** 5 pessoas do reino juntas, longe das outras vilas.
- **Crescer:** uma casa para cada 2 moradores, até 14. Cada obra leva 12
  segundos.
- **Esvaziar:** sem morador nenhum, some uma casa a cada 25 segundos.
- **Ser tomada:** com mais inimigos que defensores em volta durante 12
  segundos, a vila e a terra dela mudam de reino.

A casa nova é uma tenda. Ela vira casa e depois casa grande, quando há material
no depósito e alguém que trabalhe nela. A casa grande dos chifrudos é de pedra;
a dos orelhudos, de madeira alta ([povos
diferentes](../decisoes/0025-povos-diferentes.md)). A casa principal é maior e tem a bandeira do reino; na capital,
ela vira um castelo. O nome da vila aparece quando a câmera chega perto.

Cada vila tem ainda fogueira, depósito, lavouras e moinho. A que acha minério
ergue uma forja, e o ferro dela vira ferramenta e elmo. O que cada um faz,
e o que deu errado no caminho: [vila que
trabalha](../decisoes/0019-vila-que-trabalha.md).

Raio derruba a casa em que cai. Pintar água ou montanha embaixo de uma casa
também. Por quê, e as medições: [vilas seguram a
terra](../decisoes/0013-vilas-seguram-a-terra.md).

---

## 👑 De quem é cada tile?

Da vila mais próxima que o alcança **andando**. Uma vila de uma casa alcança
6 tiles; com 14 casas, quase 16. Terra longe de toda vila não tem dono, e a
água nunca tem.

Onde as terras de dois reinos se cruzam, vale quem chegou primeiro. Por
isso a divisa fica parada até uma vila crescer, nascer, cair ou acabar.

"Perto" é andando, e não em linha reta. Uma vila na beira de uma baía não
segura a outra margem.

<details>
<summary>Detalhes da busca em largura</summary>

`Territory.update` faz uma busca em largura por vila, que para no alcance
dela. A busca passa por cada tile uma vez, então a primeira chegada é a
mais curta.

A borda do alcance varia até um tile, sempre igual no mesmo pedaço de mapa.
Sem isso, a divisa sairia um círculo perfeito, com cara de compasso.

Os arrays de apoio são criados uma vez, no tamanho do mundo, e
reaproveitados. Atualizar não aloca memória. O custo está em
[verificação](../verificacao.md).

</details>

### O território muda o comportamento de alguém?

A vila muda: quem passeia longe dela toma o rumo de casa em metade das
vezes. A falta de terra também: ela é um dos motivos de guerra. Mas ninguém
evita a terra de outro reino.

As criaturas brigam por **proximidade**, não por território. Um inimigo
perto é atacado esteja onde estiver, a não ser durante uma trégua.

### Como ele aparece na tela?

O `TerritoryRenderer` pinta a terra com a cor do reino, de leve, para o
bioma continuar visível, e traça uma linha na divisa. No meio da terra fica
o nome, com a população entre parênteses. O nome existe para ninguém depender só da cor.

A pintura só acontece quando o território é atualizado
(`Territory.version()` muda).

---

## 👑 Por que um reino vai à guerra?

Por vingança, fome, falta de terra ou força de sobra, nessa ordem. O reino
escolhe uma vila aonde se chega a pé, junta de 7 a 26 pessoas e marcha.

1. **Junta gente** numa vila sua.
2. **Marcha** em fila até o alvo. Quem vai leva a arma do seu povo, e o primeiro leva
   o estandarte do reino, que aparece até de longe.
3. **Cerca.** A vila que vê o exército chama quem é dela.
4. **Toma ou recua.** Se morre gente demais, a marcha volta para casa.
5. **Trégua.** Por 90 segundos os dois reinos não se ferem.

A página do reino mostra as guerras, as tréguas e os soldados. A crônica diz
o motivo de cada guerra e a causa de cada paz. As medições e o que falhou:
[guerra que marcha](../decisoes/0015-guerra-que-marcha.md).

---

## 👑 Um reino pode nascer de outro?

Pode, de dois jeitos.

- **Revolta.** A fome matou gente demais numa vila, ou o exército que saiu
  dela não voltou. Ela rompe e leva as vizinhas.
- **Divisão.** O reino ficou grande, e há vilas longe demais da capital.

As casas e a roupa mudam de cor na hora, e um aviso conta quem nasceu de quem.
Os dois lados ficam um tempo em trégua.

### E podem se juntar?

Dois reinos feridos pelo mesmo vizinho mais forte se aliam. Aliados não se
ferem, e quem está perto ajuda a defender a vila do outro. Quando o perigo
passa, a aliança acaba.

Os números e o que falhou:
[reinos que nascem e acabam](../decisoes/0016-reinos-que-nascem-e-acabam.md).

---

## 👑 Os reinos têm nome e cor?

Têm, e os dois aparecem no mapa.

- **Nome:** `FactionRegistry.nameOf` devolve nomes inventados, montados
  com duas tabelas de sílabas. O mundo da semente 12345 tem Dundor, Aelrok,
  Dunholm e Breholm.
- **Cor:** `FactionRegistry.colorOf` devolve uma cor por reino.

Os dois vêm da semente do mundo. A mesma semente dá sempre os mesmos nomes
e as mesmas cores.

A roupa de cada criatura também tem a cor do reino.

<details>
<summary>Como as cores ficam diferentes entre si</summary>

A cor não é sorteada: é calculada a partir do número do reino. Cada reino
gira cerca de 137,5° no círculo de cores em relação ao anterior: o número
do reino multiplicado pelo inverso da razão áurea (0,618…). É o giro que
espalha as cores o máximo possível, para qualquer quantidade de reinos.

Sortear seria pior: sorteios agrupam, e dois reinos vizinhos poderiam ficar
com o mesmo tom. O sorteio decide só a saturação e o brilho, entre quatro
opções claras. O fundo do jogo é quase preto, e cores escuras sumiriam.

A cor é um `int` no formato RGBA, não um `Color` do libGDX. Nada em `sim/`
pode depender do libGDX. O formato é o mesmo de `TileType.colorRgba8888()`,
então a camada de desenho vai consumir os dois do mesmo jeito.

**O que o esquema não garante.** A separação é entre números de reino, não
no mapa. Dois reinos vizinhos no terreno podem ter números distantes e,
com azar, cores parecidas. Escolher a cor olhando o território resolveria,
mas o território muda a cada segundo, e a cor mudaria junto, o que é pior.

</details>

<details>
<summary>Como os nomes são sorteados</summary>

Os nomes saem de duas tabelas de sílabas inventadas: 24 inícios × 16
finais, 384 combinações. Com 4 reinos a repetição é rara, e mesmo quando
acontece incomoda menos que "Reino 37".

Nome e cor saem de um único `nextLong()` do `Rng` por reino, lido em
faixas de bits diferentes. Um sorteio em vez de três mexe o mínimo
possível na sequência que o resto da simulação usa.

A semente 2026 funda Garvik, Tyrdor, Ashrok e Ornnen.

</details>
