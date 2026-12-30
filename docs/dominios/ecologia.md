# 🌱 Ecologia

- **O que é:** a comida de cada tile, as plantas e pedras, e os bichos.
- **Classes principais:** `sim/ecology/FoodMap`, `sim/ecology/FloraMap` e
  `sim/Wildlife`.
- **Quem depende:** `Simulation`. `ecology` depende só de `world`.
- **Testes que cobrem:** a parte de comida do `tools/SimSelfTest` e, no
  JUnit, `SimulationTest` ("a comida cai quando há bocas e volta a
  crescer", "morte por terreno vira comida no tile"), `FloraMapTest` e
  `WildlifeTest`. O `FoodMap` não tem classe de teste JUnit própria.

---

## Como a comida funciona?

Cada tile tem uma quantidade de comida e um teto. O teto vem da
fertilidade do tipo de tile: selva sustenta muito, deserto quase nada,
água nada.

- A cada passo, `FoodMap.regrow` faz a comida crescer de volta, sem passar
  do teto.
- Uma criatura comendo tira comida do tile com `FoodMap.consume`. Ninguém
  come o que não existe.
- Quem morre vira comida no tile onde caiu, com `FoodMap.deposit`.

<details>
<summary>Um afogado não deixa cadáver</summary>

Quem morre num tile de água não deixa comida. O `FoodMap` respeita o teto
do tile, e água tem teto zero. O corpo afunda.

É uma regra antiga do `FoodMap`. Ela só ficou alcançável quando o dano de
terreno apareceu.

</details>

---

## E as plantas e os bichos?

- Cada tile tem no máximo uma coisa: árvore, arbusto, pedra ou minério. Um
  décimo do mapa é visitado por segundo: planta cresce, morre de velha e brota
  perto de outra igual. Pedra não volta.
- O arbusto maduro dá fruta. Quem tem fome a colhe, e ela leva dois minutos
  para voltar.
- O cervo come do mesmo `FoodMap` que a gente. O lobo come cervo. Quem morre
  vira comida no tile, bicho ou gente.

Os números e o que deu errado no caminho estão na
[decisão 0018](../decisoes/0018-natureza-viva.md).

---

## O que limita a população?

A comida, mas pela **natalidade**, não pela mortalidade. Quem está com
fome acima do limite simplesmente não reproduz.

> [!TIP]
> Antes de mexer nos números: baixar a rebrota não mata mais criaturas.
> Faz nascerem menos.

<details>
<summary>O limite de "tile comestível" precisa ser baixo</summary>

Esse número foi descoberto medindo. Com o limite alto, a escassez virava
um precipício: um tile com comida logo abaixo do limite era invisível,
então a comida acabava para todo mundo ao mesmo tempo, e a população
despencava junto.

Com o limite baixo, a escassez chega devagar, e a população oscila em vez
de despencar.

</details>

---

## O que ainda não existe?

- A rebrota percorre o mapa inteiro a cada passo. Veja a
  [dívida técnica](../divida-tecnica.md).
- `FoodMap.regrowthPerSecond(float)` permite ajustar a rebrota, mas nada no
  jogo o chama.
- Ninguém corta árvore nem quebra pedra, e a mata não pega fogo. Veja o
  [roadmap](../roadmap.md).
