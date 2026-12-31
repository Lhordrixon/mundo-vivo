# Roadmap

As funcionalidades planejadas para o Mundo Vivo, uma por linha, com o
estado de cada uma e a evidência no código: arquivo, classe e linha.

Este é o **único lugar** com números de progresso do projeto. Os outros
documentos apontam para cá.

**Levantamento inicial:** 17/09/2026, commit `093b09a`.
**Atualizado até:** 31/12/2026. Veja o [histórico de entregas](#histórico-de-entregas).
**Referências de linha:** conferidas contra `e35143b`; as entregas de
dezembro de 2026 em diante citam o método, que não muda de lugar. O histórico mantém as
linhas da época em que cada registro foi escrito.

---

## Como ler o estado de cada item?

| Estado | Quer dizer |
|---|---|
| 🟢 implementado e testado | funciona em toda partida e tem teste |
| 🔵 implementado, sem consumidor na tela | o código existe e tem teste, mas nada no jogo o usa ou mostra |
| 🟡 parcial | existe uma parte relevante e falta outra parte relevante |
| ⚪ planejado | ainda não existe |
| 🔴 problema conhecido | existe, mas tem um defeito conhecido |

**Como a evidência é conferida.** Cada item cita onde está no código. Onde
um método existe, confere-se quem o chama: código chamado só por testes
fica em 🔵, nunca em 🟢. Buscas por palavra foram conferidas uma a uma para
separar ocorrência real de falso positivo — "war" aparece dentro de
`moveToward`, "city" dentro de `capacity`, "gene" dentro de `WorldGenerator`.

**O que entra na lista.** Funcionalidade que o jogador faz ou vê. Decisões
internas de engenharia (pool de objetos, alocação, nomes de classe) não
entram, mesmo quando são boas decisões. Elas estão em
[decisões](decisoes/README.md).

---

## Quanto já existe?

| Estado | Itens | Parcela |
|---|---|---|
| 🟢 implementado e testado | 111 | 51,2% |
| 🔵 implementado, sem consumidor na tela | 0 | 0,0% |
| 🟡 parcial | 19 | 8,8% |
| ⚪ planejado | 87 | 40,1% |
| 🔴 problema conhecido | 0 | 0,0% |
| **Total** | **217** | |

**Progresso: ~55,5%**, contando 🟢 e 🔵 inteiros e 🟡 pela metade:
(111 + 0 + 9,5) ÷ 217.

---

## 🌍 1. Mundo e terreno

**1. Geração procedural de terreno** — 🟢 implementado e testado. Ruído fractal (fBm: várias camadas de ruído somadas). Evidência: `WorldGenerator.generate()`, `FractalNoise.java`, classificação em `WorldGenerator.java:125`. Testado em `WorldGeneratorTest`.

**2. Determinismo por semente** — 🟢 implementado e testado. Mesma semente produz mundo idêntico. Evidência: `WorldConfig.seed:18`, `Rng.java`, `Simulation.java:106`.

**3. Biomas distintos** — 🟢 implementado e testado. 16 tipos de terreno. Evidência: `TileType.java:27-42`. Falta: biomas fantásticos (cogumelo, mágico, corrompido, cristal).

**4. Água em profundidades diferentes** — 🟢 implementado e testado. `DEEP_OCEAN`, `OCEAN`, `SHALLOW_WATER`, com cor própria e intransponíveis. Evidência: `TileType.java:27-29`.

**5. Montanhas e cordilheiras** — 🟢 implementado e testado. `MOUNTAIN` e `SNOW_PEAK` não caminháveis; ruído de cristas produz cordilheiras alongadas em vez de manchas. Evidência: `WorldConfig.mountainRidges:49`.

**6. Ilhas e arquipélagos** — 🟢 implementado e testado. Afundamento de borda isola massas de terra, e uma faixa de costa garante que nenhuma chegue ao fim do mapa. Evidência: `WorldConfig.islandFalloff`, `WorldConfig.coastMargin`, `WorldGenerator.shore()`; `WorldGeneratorTest.noLandTouchesTheEdge`.

**7. Temperatura como variável de geração** — 🟢 implementado e testado. Evidência: `WorldConfig.temperatureFrequency:36`, `altitudeCooling:61`, consumidas em `WorldGenerator.java:125`. Falta: não é estado vivo — não muda depois da geração, e não há array de temperatura no mundo.

**8. Umidade como variável de geração** — 🟢 implementado e testado. Evidência: `WorldConfig.moistureFrequency:33`.

**9. Tamanho de mundo variável** — 🟡 parcial. Existem os presets `small()` 128x96, `medium()` 256x192 e `large()` 384x288 em `WorldConfig.java:73-85`, mas o jogo chama `medium` fixo em `MundoVivoGame.java:72`. Falta: o jogador escolher o tamanho. Depende de: interface.

**10. Tipos/presets de mundo** — ⚪ planejado. Formatos de mundo escolhíveis (continente, arquipélago, anel, xadrez). Hoje há um único algoritmo.

**11. Rios** — 🟢 implementado e testado. A água de cada tile desce pelo relevo até o mar, e onde passa muita há um rio. A gente o atravessa devagar, e o caminho batido vira ponte. Cada trecho sabe quanta água passa e para onde ela segue, e nenhuma gota some. Evidência: `Rivers.carve()`, `Waters.balance()`, `Simulation.paceAt()`, `TerrainPainter.river()`; `RiversTest`, `WatersTest`, `ClimateTest.riversSlowPeopleUntilThereIsABridge`.

**12. Lagos como entidade** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* A represa é um lago: enche, cobre o chão, dá de beber e, vazia, devolve o que estava embaixo. Falta o lago natural. Evidência: `Waters.fitPond()`; `WatersTest.thePreviewTellsTheTruth`, `WatersTest.theRiverComesBack`.

**13. Vegetação como entidade** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Árvore, arbusto, pedra e minério existem um a um, por tile: crescem, dão fruta, acabam e vão no save.. Evidência: `FloraMap`, `TerrainPainter.thingIndexAt()`; `FloraMapTest`, `TerrainPainterTest.agesLookDifferent`.

**14. Crescimento e propagação de vegetação** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* A planta brota de semente vizinha e cresce de broto a adulta: um corte se fecha da borda para o meio. A comida rebrota à parte. Evidência: `FloraMap.update()`, `FoodMap.regrow()`; `FloraMapTest.aClearedForestGrowsBackFromItsEdge`.

**15. Recursos de terreno** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* A gente quebra a pedra e a usa nas casas e nas ferramentas; ela não volta. O minério e a lenha viram ferro na oficina, na mão de quem sabe. Evidência: `Labour`, `Crafts`; `PeoplesTest.ironGoesFromTheRockToSomeone`, `CraftsTest`.

**16. Estradas** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* Caminhos nascem onde passa muita gente e somem sem uso. O que muita viagem com carga usa, de uma vila a outra, vira estrada calçada e fica; no rio, quem leva a carga ergue uma ponte. Evidência: `TrailMap.carry()`, `Journeys.raiseBridge()`, `TerrainPainter.isOnRoad()`; `JourneysTest`, `TrailMapTest`, `TerrainPainterTest.aRoadIsOneUnbrokenBand`.

**17. Terreno cultivado** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* As vilas marcam lavouras, e a gente semeia e colhe. Falta o pincel do jogador. Evidência: `Works.plotOf()`, `Labour`; `LabourTest.villagesBuildThemselves`.

**18. Erosão** — ⚪ planejado. O terreno se desgasta com o tempo, como regra do mundo.

**19. Propagação ambiental** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* O fogo passa de tile em tile conforme o que há para queimar. Faltam lava e ácido. Evidência: `Fire.update()`; `FireTest`.

**20. Transformação de bioma em cadeia** — ⚪ planejado. Biomas que se espalham e transformam os vizinhos (corrupção, congelamento).

**21. Alteração de terreno em tempo de execução** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* O jogador pinta o mapa durante o jogo: muda o tile, a comida que cabe nele e o desenho da vizinhança. Quem fica na água ou na montanha sai andando ou nadando. Evidência: `PlayerPowers.paintAt()`, `Simulation.escape()`, `WorldRenderer.terrainChanged()`; `PlayerPowersTest`.

**22. Ilhas identificadas como entidade** — ⚪ planejado. Contar as ilhas e mostrar o número nas estatísticas.

**23. Camadas de visualização do mapa** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* O botão "Reinos" liga e desliga a camada de território por cima do bioma. Falta a de população. Evidência: `MundoVivoGame.onTap()`, `TerritoryRenderer.render()`.

**24. Minimapa** — ⚪ planejado.

---

## ⚙️ 2. Clima, eras e tempo

**25. Estações do ano** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Quatro estações de 90 segundos mudam o ritmo da comida, da lavoura e da mata, a cor das folhas e a neve no chão. Evidência: `Climate.season()`, `Climate.growthAt()`, `SkyRenderer`; `ClimateTest.winterSnowsAndSlowsFood`, `ScreenTest.seasonsAndNightAreDrawn`.

**26. Clima dinâmico** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Nuvens andam pelo mapa e, conforme o lugar e a estação, molham ou nevam. Terra molhada dá mais, e a chuva apaga incêndio. Evidência: `Climate.update()`, `SkyRenderer.renderWeather()`; `ClimateTest.cloudsAndRiversWetTheLand`, `FireTest.rainPutsTheFireOut`.

**27. Ciclo dia/noite** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Um dia dura um minuto. De noite o mapa escurece, janelas e fogueiras acendem, e quem está em casa dorme. Evidência: `Climate.daylight()`, `Simulation.stepSleeping()`, `SkyRenderer.renderNight()`; `ClimateTest.peopleSleepAtNight`.

**28. Eras do Mundo** — ⚪ planejado. Eras que mudam biomas e criaturas por um período. Hoje há só `Simulation.elapsedSeconds:140` como relógio cru.

**29. Progressão histórica com efeito global** — ⚪ planejado.

**30. Tempo em segundos, independente de quadros** — 🟢 implementado e testado. Entra na lista porque tem efeito observável: a simulação se comporta igual a 30 e a 60 quadros por segundo. Evidência: `Simulation.step(float):188`, `MAX_STEP_SECONDS:45`.

**31. Controle de velocidade da simulação** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Botão que alterna 1×, 2× e 5×. Acelera com mais passos do mesmo tamanho por quadro, para não mudar o equilíbrio; com gente demais, anda menos em vez de travar. Evidência: `GameSpeed`, `MundoVivoGame.advance()`; `GameSpeedTest`.

**32. Pausa** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Botão "Pausar" / "Continuar". Pausado, a câmera e o toque continuam. Evidência: `GameSpeed.togglePause()`; `GameSpeedTest`.

**33. Eventos aleatórios do mundo** — ⚪ planejado.

**34. Invasões** — ⚪ planejado.

**35. Histórico de acontecimentos** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Tudo o que importa fica escrito com quem, onde, quando e por qual causa, e vai no save. Cada fato aponta para o que o provocou, até a origem. Evidência: `Chronicle.Entry.because`, `Chronicle.find()`, `ChronicleText`; `ChronicleTest.chainsOfCausesMatchTheWorld`, `ChronicleTextTest`.

---

## 🐾 3. Criaturas — ciclo de vida

**36. Criaturas autônomas** — 🟢 implementado e testado. Evidência: `Simulation.stepCreature():214`, máquina de estados em `CreatureState.java`.

**37. Fome como necessidade** — 🟢 implementado e testado. Evidência: `Creature.hunger:36`, `config.hungerPerSecond` aplicado em `Simulation:221`.

**38. Busca de comida** — 🟢 implementado e testado. Busca em anéis quadrados crescentes, que termina no primeiro acerto. Evidência: `Simulation.findFoodNear():659`.

**39. Alimentação e saciedade** — 🟢 implementado e testado. Evidência: `Simulation.stepEating():301`, `FoodMap.consume():85`.

**40. Morte por inanição** — 🟢 implementado e testado. A fome no máximo tira vida por `Creature.applyDamage` com a causa `CAUSE_STARVATION`, em `Simulation:223-228`; a morte é resolvida no caminho único `Simulation.resolveDeathFromDamage():441`, contador `deathsByStarvation`.

**41. Envelhecimento** — 🟢 implementado e testado. Evidência: `Creature.age:33`, limite individual `c.maxAgeSeconds` — herdado, ver item 66 — com `config.maxAgeSeconds` como base, em `Simulation:257`.

**42. Morte por velhice** — 🟢 implementado e testado. Com contador próprio. Evidência: `Simulation:257-261`.

**43. Vida e regeneração** — 🟢 implementado e testado. Evidência: `Creature.health:39`, regeneração quando saciada em `Simulation:226-228`.

**44. Maturidade** — 🟢 implementado e testado. Evidência: `Creature.isAdult():229`, `config.adultAgeSeconds`.

**45. Reprodução sexuada** — 🟢 implementado e testado. Exige dois adultos próximos. Evidência: `Simulation.reproduce(a, b):345`, `resolveMate():542`.

**46. Custo biológico da reprodução** — 🟢 implementado e testado. Ambos os pais pagam fome e entram em espera. Evidência: `Simulation:346-349`.

**47. Cadáver vira alimento** — 🟢 implementado e testado. Evidência: `Simulation.die():456` chama `foodMap.deposit(..., config.corpseFoodValue)`.

**48. Teto populacional** — 🟢 implementado e testado. Pool cheio não gera filho. Evidência: `Simulation:368`.

**49. Bloqueio de terreno intransponível** — 🟢 implementado e testado. Evidência: `Simulation.moveTo():611` rejeita tile não caminhável.

**50. Reprodução assexuada e partenogênese** — ⚪ planejado. Mais de um jeito de reproduzir.

**51. Dieta e cadeia alimentar** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* O cervo come capim, o lobo come cervo, e a gente come capim e fruta. Morrer por predação tem causa própria na crônica. Evidência: `Wildlife`, `Simulation.berriesNear()`; `WildlifeTest.aHungryWolfHunts`, `WildlifeTest.aStarvingWolfAttacksPeople`.

**52. Sede** — ⚪ planejado.

**53. Sono e descanso** — ⚪ planejado.

**54. Pathfinding real** — ⚪ planejado. Contornar obstáculos em vez de andar em linha reta. Hoje, quando o passo bate em água, o alvo é descartado e outro é sorteado. Evidência: `Simulation.moveTo():611-622`, com o comentário explicando a decisão. Registrado na dívida técnica.

**55. Nível e progressão individual** — ⚪ planejado.

---

## 🧬 4. Genética, traits e condições

**56. Genes e herança genética** — 🟢 implementado e testado. *Entregue em 19/09/2026, commit `e35143b`. Antes: ⚪ planejado.* Cada criatura carrega um genoma de 8 blocos de 32 bits (`Creature.genome:88`, `Genome.BLOCKS:36`); cada bloco se expande em genes por hash puro (`Genome.gene():94`). O filho recebe blocos inteiros de cada pai por moeda justa (`Inheritance.cross():46`), chamado em todo nascimento em `Simulation:364`; fundadores recebem genoma sorteado em `Simulation:738`. Herdabilidade medida em `HeritabilityTest`: inclinação 1,008 da regressão filho × média dos pais, contra 0,020 do esquema ingênuo `filho = hash(pai, mãe)`. **Ressalva:** o jogador não vê genes — não há painel nem editor (editor é o item 58). A herança é exercitada em toda partida e se manifesta em comportamento (itens 65 e 66).

**57. Traits** — ⚪ planejado. Catálogo de traços com nome, visíveis e editáveis pelo jogador (de combate, de sobrevivência, de comportamento). Hoje há quatro traços contínuos e ocultos derivados do genoma — velocidade, visão, metabolismo e longevidade, em `Phenotype.apply():88` —, mas não esse catálogo.

**58. Editor de traits** — ⚪ planejado.

**59. Mutações** — 🟢 implementado e testado. *Entregue em 19/09/2026, commit `e35143b`. Antes: ⚪ planejado.* A cada nascimento, cada bloco do genoma tem `CreatureConfig.mutationRatePerBlock:103` (2%) de chance de ter um bit invertido (`Inheritance.mutate():69`), chamado em `Simulation:365`. Testado em `InheritanceTest`: um bit por bloco mutado, na taxa pedida. **Ressalva:** mutação não é visível; aparece só como variação nos traços.

**60. Metamorfose** — ⚪ planejado.

**61. Subespécies emergentes** — ⚪ planejado.

**62. Doenças e epidemias** — ⚪ planejado. Doenças, epidemias e contagem de mortes por doença. Busca por "disease/plague/doença": nada.

**63. Status effects temporários** — ⚪ planejado. Bênção, maldição, loucura, escudo, aceleração.

**64. Imunidades** — ⚪ planejado. Fogo, veneno, vida eterna.

**65. Herança de características dos pais** — 🟢 implementado e testado. *Entregue em 18–19/09/2026, commit `a95c4d3` e `e35143b`. Antes: ⚪ planejado.* O filho herda a espécie (`Simulation:385`) e o genoma (`Simulation:364`), e seus traços são recalculados do genoma herdado (`Phenotype.apply()`, chamado em `Simulation:371`). A inclinação de 1,008 em `HeritabilityTest` mostra que o traço do filho acompanha a média dos pais.

**66. Variação individual** — 🟢 implementado e testado. *Entregue em 19/09/2026, commit `e35143b`. Antes: ⚪ planejado.* Cada criatura tem velocidade, visão, metabolismo e idade máxima próprios (`Creature.speedTilesPerSecond:96` a `Creature.maxAgeSeconds:105`), entre 0,7× e 1,3× da base do `CreatureConfig`. Os quatro são lidos pela simulação: velocidade em `Simulation:592`, visão em `Simulation.visionOf():654`, metabolismo em `Simulation:221`, idade máxima em `Simulation:257`. **Ressalva:** a variação existe e muda comportamento, mas não é exibida. `Creature.size` é calculado e ainda não é lido por nada.

**67. Nomes individuais** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cada pessoa tem nome, que sai da semente e do número dela e vale também depois da morte. Evidência: `FactionRegistry.personName()`; `ChronicleTextTest.everyLivingPersonHasAPage`.

**68. Favoritar criatura** — ⚪ planejado. Marcar uma criatura como favorita para acompanhá-la.

---

## 🐾 5. Espécies, raças e monstros

**69. Múltiplas espécies** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* Dois povos que não têm filhos um com o outro. Cada um tem aparência, casa, arma e trabalho em que é melhor. Evidência: `Species`; `PeoplesTest.hornedWinUpCloseAndIronTurnsIt`, `SimulationTest`.

**70. Raças civilizáveis** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cada reino nasce de um povo só, e o jeito dele aparece no mapa. Orelhudos erguem casas altas de madeira entre as árvores e plantam outra no lugar da que cortam. Chifrudos erguem casas baixas de pedra. Evidência: `Peoples`, `Villages.builtBy()`, `HouseArt.house()`; `PeoplesTest.kingdomsStartWithOnePeople`, `PeoplesTest.bigHousesFollowTheBuilders`.

**71. Atributos raciais e hostilidade entre raças** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cada povo tem força, resistência e ritmo de trabalho próprios. Povos diferentes brigam ao se encontrar mesmo sem guerra, perdoam menos e se aliam menos. Uma lei desliga isso. Evidência: `Species`, `Relations.wary()`, `Laws.Law.WARINESS`; `PeoplesTest.onlyStrangersQuarrelInPeace`.

**72. Animais não civilizados** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Cervos e lobos não formam reino e têm contagem própria, que aparece na página do mundo. A crônica conta quando uma espécie acaba. Evidência: `Wildlife.count()`, `AnimalRenderer`; `WildlifeTest.huntersAndPreyLiveTogether`, `WildlifeTest.extinctionIsTold`.

**73. Criação de espécie pelo jogador** — ⚪ planejado.

**74. Mortos-vivos** — ⚪ planejado. Zumbis, esqueletos, fantasmas.

**75. Demônios** — ⚪ planejado.

**76. Dragões** — ⚪ planejado.

**77. Slimes, ratos, vermes** — ⚪ planejado.

**78. Alienígenas e UFO** — ⚪ planejado.

**79. Chefes colossais** — ⚪ planejado.

**80. Bandidos e unidades hostis sem reino** — ⚪ planejado.

---

## ⚔️ 6. Combate e exércitos

**81. Combate corpo a corpo** — 🟢 implementado e testado. *Entregue em 18/09/2026, commit `d997dc8`. Antes: ⚪ planejado.* Criaturas de facções diferentes a até `CreatureConfig.combatRangeTiles:146` (1,5 tile) se ferem a cada passo, pela mesma `Creature.applyDamage`, com causa `Creature.CAUSE_COMBAT:128`. O dano é `CreatureConfig.combatDamagePerSecond:166` multiplicado pelo número de inimigos ao alcance, então estar em menor número mata mais rápido. Evidência: `Simulation.hostileNeighbours():499`, aplicado em `Simulation:249`, contador `Simulation.deathsByCombat():176`. Medido na entrega: 538 mortes em combate em 6 sementes de 20 minutos, sem extinção. **Ressalva:** o combate é reação a proximidade, sem perseguição — escopo definido assim de propósito. Não há representação visível: o jogador vê criaturas morrendo, não vê a luta nem de que lado cada uma está. Quem procura parceiro não luta nem apanha (`Simulation:500`).

**82. Combate à distância e projéteis** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Na guerra, orelhudos atiram a até 5 tiles. A flecha voa até onde o alvo estava, e quem anda escapa. A crônica diz de quem ela era. Evidência: `Arrows`, `VillageRenderer.renderArrows()`; `PeoplesTest.onlyTheEaredReachFar`, `PeoplesTest.whoMovesDodges`.

**83. Exércitos e unidades militares** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Um reino chama de 7 a 26 pessoas, que marcham juntas com as armas do povo delas e o estandarte. Faltam unidades de tipos diferentes no mesmo exército. Evidência: `Wars.depart()`, `VillageRenderer.renderArmies()`; `WarsTest`.

**84. Treinamento militar por conhecimento** — ⚪ planejado.

**85. Equipamento e materiais** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Ferramenta de pedra e de ferro, feitas na oficina: quem leva trabalha mais depressa, e ela gasta até quebrar. O ferro também bate mais, aguenta mais e dá elmo; quem mata o toma. Faltam outros materiais e peças separadas. Evidência: `Tool`, `Crafts`, `Labour.takeTool()`; `CraftsTest.oneBladeServesOneTask`, `PeoplesTest.ironIsTakenFromTheFallen`.

**86. Moral e lealdade em batalha** — 🟡 parcial. Com mais de 60% dos soldados mortos, o exército recua. Com o cerco apertando há 4 segundos, quem mora na vila foge em vez de morrer ali. Falta a moral de cada um. Evidência: `Wars.advance()`, `Simulation.isLosingHome()`; `WarsTest.heavyLossesTurnTheMarchBack`, `WarsTest.theBeatenRunAndLive`.

**87. Cerco a assentamentos** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* O exército marcha, cerca a vila e a toma em 12 segundos com mais gente que os defensores, que são chamados ao ver o inimigo. Evidência: `Villages.pressSiege()`, `Wars.isThreatened()`; `VillagesTest.undefendedVillageIsTaken`, `WarsTest.theStrongMarchAndTakeTheVillage`.

**88. Magia usada por unidades** — ⚪ planejado. Ritos e feitiços lançados pelas próprias criaturas.

---

## 👑 7. Assentamentos e construção

**89. Vilas como entidade** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Nascem onde a gente se junta, têm nome, crescem com os moradores e somem quando esvaziam. Evidência: `Villages.update()`, `VillageRenderer`; `VillagesTest`.

**90. Cidades** — ⚪ planejado.

**91. Capitais** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* A capital não muda porque outra vila cresceu: só quando é tomada ou acaba. Ela nunca se revolta, e perdê-la abala as outras. Evidência: `Villages.capitalOf()`, `Crowns.noticeCapital()`; `CrownsTest.theCapitalStays`.

**92. Fundação de assentamento por colonos** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Gente do reino que se junta longe das vilas funda outra. Falta a intenção: ninguém parte para colonizar. Evidência: `Villages.foundWherePeopleGather()`; `VillagesTest.gatheringFoundsOneVillage`.

**93. Casas com níveis de evolução** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Tenda, casa de madeira e casa de pedra: cada casa sobe com material do depósito e trabalho de alguém. Evidência: `Villages.raiseHouse()`, `Works.hammer()`, `VillageRenderer`; `LabourTest.nothingBuildsItself`.

**94. Prefeitura com tiers** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* A casa principal é maior, tem a bandeira do reino e muda com o tamanho da vila. O castelo é só da capital. Evidência: `Villages.centerOf()`, `VillageRenderer.hallOf()`; `VillagesTest.losingHouses`.

**95. Estruturas militares** — ⚪ planejado. Quartel, torre de vigia.

**96. Infraestrutura econômica** — 🟡 parcial. O moinho faz o grão render o dobro, e a lavoura o abastece. À beira do rio ele é de roda, e só mói com água que chegue. O jogador ergue barragem e regula a comporta. Faltam mina, poço e porto. Evidência: `Works.millStateOf()`, `Waters.settle()`, `WorkArt.wheel()`; `WatersTest.theWheelNeedsWater`, `WatersTest.theScenarioAddsUp`.

**97. Monumentos e estátuas** — ⚪ planejado.

**98. Fogueira como primeiro estágio** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Toda vila começa com uma fogueira. Acesa, gasta lenha e cura mais depressa quem está perto. Evidência: `Works.isLit()`, `WorkArt`; `LabourTest.villagesBuildThemselves`.

**99. Destruição de construções** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Raio, água e montanha derrubam a casa atingida. Falta gente que destrua. Evidência: `Villages.destroyHouse()`, `PlayerPowers.lightningAt()`; `VillagesTest`, `PlayerPowersTest`.

**100. Ruínas e reconstrução** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Casa de madeira ou pedra que cai deixa paredes quebradas, que o mato toma em dez minutos. A vila reergue por cima com metade do material, e quem se junta entre as ruínas de uma vila morta a refunda com o nome antigo. Evidência: `Ruins`, `Villages.foundAgain()`, `VillageRenderer.drawRuin()`; `ForcesTest.aQuakeLeavesRuinsThatAreRaisedAgain`, `ForcesTest.aDeadVillageIsFoundedAgain`.

**101. Estoque de recursos por assentamento** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Cada vila guarda madeira, pedra, grão e comida, que alguém trouxe no ombro. O depósito mostra o que tem, e quem tem fome come dele. Evidência: `Works.stockOf()`; `LabourTest.woodComesFromATree`, `LabourTest.theHungryEatFromTheStore`.

---

## 👑 8. Reinos e governo

**102. Grupos/facções como entidade** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* O reino tem nome, cor, bandeira, terra, capital guardada e quem reine. Evidência: `FactionRegistry`, `Territory`, `Villages.capitalOf()`, `Crowns`; `CrownsTest`.

**103. Território de facção** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🔵 sem consumidor na tela.* A terra de um reino é a que cerca as vilas dele, e só muda de dono quando uma vila muda. Desenhada com a divisa na cor do reino. Evidência: `Territory.update()`, `TerritoryRenderer.render()`. Testes: `TerritoryTest`, `SimulationTest.landOnlyMovesWhenVillagesDo`, `ScreenTest.territoryTintsExactlyTheOwnedLand`.

**104. Nomes de reino gerados** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🔵 sem consumidor na tela.* Cada reino recebe um nome sorteado da semente (`FactionRegistry.create()`), escrito no meio da terra dele com a população ao lado: `TerritoryRenderer.renderNames()`, `Territory.centralTileOf()`.

**105. Bandeiras e símbolos** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Faixa, tinta e emblema, com 480 combinações. Um toque na bandeira, na página do reino, troca por outra. Aparece no nome do reino, na capital e no exército. Evidência: `FactionRegistry.flagOf()`, `Flags`; `FlagsTest`.

**106. Cor de reino** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🔵 sem consumidor na tela.* A cor de `FactionRegistry.colorOf()` pinta a terra, a fronteira e a faixa embaixo do nome, em `TerritoryRenderer`. A roupa da criatura também tem essa cor.

**107. Reis e líderes** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cada reino tem um rei com liderança, diplomacia e guerra, de 1 a 10, tiradas do genoma. Cada nota muda uma regra. Evidência: `Crowns`, `Phenotype.skill()`; `CrownsTest.theAblestIsChosen`, `CrownsTest.skillsRunInTheFamily`.

**108. Sucessão** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Herda o filho adulto mais novo, depois o irmão, depois a criança; sem família, quem melhor lidera. A troca abala a lealdade por um tempo. Evidência: `Crowns.succeed()`; `CrownsTest.theOrderOfSuccession`, `CrownsTest.theCrownShakesLoyalty`.

**109. Famílias e árvore genealógica** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* A pessoa guarda os pais, e a página leva de parente em parente com um toque. Falta o desenho da árvore inteira, e nascimentos muito antigos são esquecidos. Evidência: `Creature.firstParent`, `ChronicleText.addFamily()`; `ChronicleTextTest.familyAndCrown`.

**110. Linhagem e dinastia** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* A coroa que passa na família segue na mesma casa, com o nome de quem a começou; um estranho começa outra. Evidência: `Crowns.houseOf()`; `CrownsTest.theOrderOfSuccession`.

**111. Federação de vilas em reino** — ⚪ planejado.

**112. Lealdade de assentamento** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* De 0 a 100 por vila, com barra na página do reino. Entram fome, soldados perdidos, distância da capital, liderança do rei e coroa recente. Falta a cultura, que ainda não existe. Evidência: `Politics.weighLoyalty()`; `CrownsTest.theCrownShakesLoyalty`, `PoliticsTest`.

**113. Expansão territorial ativa** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* Reinos crescem com casas e vilas novas, e marcham para tomar terra quando falta. Evidência: `Villages.update()`, `Wars.consider()`; `WarsTest`.

**114. Queda de reino com consequência** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* A queda fica na crônica, com a última pessoa e a causa, vira aviso na tela e encerra as guerras e alianças do reino. Evidência: `Simulation.die()`, `Politics.endAlliances()`; `ChronicleTest.fallOfAKingdomIsWritten`, `PoliticsTest.theAllianceEndsWithTheThreat`.

---

## 👑 9. Sociedade profunda

**115. Clãs** — ⚪ planejado. Clãs com chefes e árvore familiar.

**116. Chefes de clã** — ⚪ planejado.

**117. Culturas** — ⚪ planejado. Culturas que se propagam, se substituem e se difundem em velocidades diferentes.

**118. Línguas com falantes** — ⚪ planejado.

**119. Religiões com sacerdotes e seguidores** — ⚪ planejado.

**120. Conversão religiosa** — ⚪ planejado.

**121. Conhecimento e tecnologia por cultura** — ⚪ planejado. Conhecimento compartilhado entre membros, que destrava construções, materiais e forças militares.

**122. Difusão cultural entre grupos** — ⚪ planejado.

**123. Opiniões e relações entre indivíduos** — ⚪ planejado. Hoje a única relação entre duas criaturas é o alvo temporário de acasalamento: `Creature.targetMateSlot:47`.

**124. Identidade coletiva com efeito mecânico** — ⚪ planejado. A facção não altera comportamento nenhum: duas criaturas de facções diferentes se reproduzem normalmente. Evidência: `Simulation.resolveMate():542-572` não filtra por `factionId`.

**125. Onomástica** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* Pessoas, vilas e reinos têm nome gerado da semente. Evidência: `FactionRegistry.personName()`, `FactionRegistry.villageName()`; `ChronicleTextTest.namesAreStable`.

---

## ⚔️ 10. Diplomacia e guerra

**126. Relações diplomáticas entre reinos** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Cada reino guarda mágoa de quem matou os seus ou tomou vilas, e ela passa com o tempo. A mágoa contra o mesmo vizinho une dois reinos. Faltam cultura e líder. Evidência: `Wars.resent()`, `Politics.fears()`; `WarsTest`, `PoliticsTest`.

**127. Alianças** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Dois reinos feridos pelo mesmo vizinho mais forte se aliam, não se ferem, se defendem e atacam juntos. Faltam níveis de aliança. Evidência: `Politics.makeAlliances()`, `Relations`, `Wars.callAllies()`; `PoliticsTest.aCommonEnemyMakesAllies`, `AlliesTest`.

**128. Guerras de conquista** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Um reino ataca por vingança, fome, falta de terra ou força, e a crônica diz qual. Em oito sementes, 12,1 vilas tomadas por hora de mundo. Evidência: `Wars`; `WarsTest.theStrongMarchAndTakeTheVillage`, `WarsTest.warsComeToAnEnd`.

**129. Rebeliões** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Uma vila se revolta pela fome ou pelos soldados que não voltaram, e funda um reino com as vizinhas; e um reino grande se divide pela distância. Em 16 sementes, 5,2 reinos nascem por hora de mundo. Evidência: `Politics.weighLoyalty()`, `Politics.breakAway()`; `PoliticsTest.hungerMakesAVillageRevolt`, `PoliticsTest.largeKingdomsDivide`.

**130. Tréguas e tratados de paz** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* Guerra que acaba com os dois reinos vivos vira tratado de 150 anos do mundo. Quem matou mais devolve comida, levada a pé, salvo quando uma vila foi tomada. Um terceiro reino em paz com os dois garante, quando há. Sem pagamento no prazo, ele cai. Passa de um rei ao herdeiro. Evidência: `Treaties`, `Journeys.payDebt()`, `Wars.guarantorOf()`; `TreatiesTest.endingTwiceOwesOnce`, `TreatiesTest.aFallenGuarantorStaysFallen`.

**131. Guerra por aliança** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* O aliado de quem ataca e o de quem defende são chamados. Cada um olha a própria casa, o tempo da viagem, a gente e a comida, e vai ou diz por que não vai. Pode chegar tarde. A paz do jogador desfaz a ajuda na mesma hora. Evidência: `Aid.judge()`, `Wars.callAllies()`, `Wars.dismiss()`; `AlliesTest.oneSoldierOneMarch`, `AlliesTest.peaceUndoesTheHelp`, `AidTest`.

**132. Fronteiras disputadas** — ⚪ planejado. Hoje as fronteiras existem no dado, mas não geram atrito — ver item 103. Criaturas lutam por proximidade, não por fronteira.

**133. Pilhagem de fronteira** — ⚪ planejado.

**134. Histórico de guerras** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Cada guerra tem começo, com a primeira morte, e fim, com os mortos de cada lado. Evidência: `Chronicle.countCombatDeath()`, `Chronicle.closeWars()`; `ChronicleTest.warBeginsAndEnds`.

**135. Multidões revoltadas** — ⚪ planejado.

**136. Conspirações** — ⚪ planejado.

---

## ✋ 11. Poderes do jogador — terreno e criação

**137. Pincel de terreno** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Um dedo pinta, dois movem o mapa. Seis pincéis: mar, areia, campo, floresta, montanha e neve. Evidência: `MundoVivoGame.onDrag()`, `PlayerPowers.paintAt()`; `PlayerPowersTest`, `CameraControllerTest`.

**138. Sementes de bioma** — ⚪ planejado.

**139. Ferramenta de cópia** — ⚪ planejado.

**140. Ferramenta de embaralhar terreno** — ⚪ planejado.

**141. Borracha** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Arrastar devolve o chão que o mundo tinha quando nasceu, sem cinza, caminho nem ruína. Mundo salvo antes da versão 14 volta ao chão de quando foi aberto pela primeira vez. Evidência: `PlayerPowers.eraseGroundAt()`, `World.rememberGround()`; `PlayerPowersTest.theEraserBringsTheFirstGroundBack`.

**142. Remoção de água e lava** — ⚪ planejado.

**143. Ferramentas de corte e escavação** — ⚪ planejado.

**144. Demolidor de construções** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Arrastar tira casas, moinhos, depósitos, lavouras e ruínas, sem ferir ninguém. Evidência: `PlayerPowers.demolishAt()`; `PlayerPowersTest.demolishingHurtsNobody`.

**145. Apagador de vida** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Arrastar tira gente e bicho que estão embaixo do pincel. A crônica diz que foi por sua mão. Evidência: `PlayerPowers.removeLifeAt()`; `PlayerPowersTest.removingLifeTakesOnlyWhoIsUnder`.

**146. Tamanho de pincel ajustável** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Quatro tamanhos: 1, 5, 9 e 15 tiles, num botão que só aparece com um pincel na mão. Vale para pintar, plantar e apagar. Evidência: `PlayerPowers.Size`, `ControlBar.showSize()`; `PlayerPowersTest.theBrushIsAsWideAsItSays`.

**147. Conversão toque para tile** — 🟢 implementado e testado. *Entregue em 17/09/2026, commit `5b03519`. Antes: classificação incerta.* A conversão foi extraída para `TileMapping.tileX():42` e `TileMapping.tileY():53`, que já compensam a inversão vertical do desenho, e agora é chamada em todo toque: `CameraController.tap()` → `MundoVivoGame.usePower()` → `PlayerPowers`. Testado em `TileMappingTest`, incluindo a ida e volta: onde a criatura é desenhada é onde o toque a encontra.

---

## ✋ 12. Poderes — destruição

**148. Explosivo básico** — ⚪ planejado.

**149. Bomba atômica** — ⚪ planejado.

**150. Bomba de grande área** — ⚪ planejado.

**151. Bomba-relógio** — ⚪ planejado.

**152. Minas e granadas** — ⚪ planejado.

**153. Napalm** — ⚪ planejado.

**154. Bomba d'água** — ⚪ planejado.

**155. Poderes cômicos** — ⚪ planejado.

**156. Dano a criaturas por fonte externa** — 🟢 implementado e testado. *Entregue em 17/09/2026, commit `15dd0f8`. Antes: ⚪ planejado.* Existe `Creature.applyDamage(float amount, String cause)`, genérico por desenho: não mata por conta própria, devolve se o golpe foi fatal e deixa `Simulation` tratar a morte no mesmo ponto que já tratava a inanição, preservando um único caminho de morte (cadáver vira comida, sai da facção, slot volta ao pool). A inanição passou a rotear por ele, então a via é exercitada em toda partida. Primeiro consumidor externo: terreno perigoso (`DEEP_OCEAN`, escolhido porque não existe lava no enum), com taxa em `CreatureConfig.hazardDamagePerSecond`. Verificação: 68/68 na suíte JUnit, 65/65 no `SimSelfTest`, CI verde, e populações finais das sementes de regressão idênticas às de antes (610 / 268 / 394). **Ressalva:** o gatilho de terreno fica ocioso em partida normal, porque o movimento recusa terreno não caminhável — nenhuma criatura pisa na água por vontade própria. A via existe e está testada; o jogador ainda não a sente. Ela acorda quando existir poder de deus (itens 137–147) ou desastre (157–165).

---

## ✋ 13. Poderes — natureza e desastres

**157. Raio** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Mata quem está no tile, fere quem está encostado e queima a mata e a comida em cruz. Evidência: `PlayerPowers.lightningAt()`, `EffectRenderer`; `PlayerPowersTest.lightningKillsAndBurns`.

**158. Meteoro** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cai em 1,8 segundo, com a sombra mostrando onde. Quem vê corre. Abre cratera, acende em volta e às vezes deixa minério. Evidência: `Forces.strike()`, `ForceRenderer.drawMeteor()`; `ForcesTest.aMeteorLeavesACrater`, `ForcesTest.peopleRunFromAMeteor`.

**159. Tornado** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Anda sozinho por 22 segundos, arranca árvore, leva gente e derruba casa, mais tenda que pedra. Evidência: `Forces.blow()`, `Forces.wreck()`; `ForcesTest.aTornadoWandersAndEnds`.

**160. Terremoto** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Racha o chão e derruba casa, mais pedra que tenda. A casa que cai fere quem está encostado. Evidência: `Forces.crack()`, `Forces.shake()`; `ForcesTest.aQuakeLeavesRuinsThatAreRaisedAgain`.

**161. Vulcão e lava** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* O vulcão sobe onde se toca e solta lava, que desce o relevo, queima, esfria em pedra e depois vira terra boa. Ele dorme e volta a acordar. Evidência: `Forces.pour()`, `Forces.cool()`, `TerrainPainter`; `ForcesTest.lavaFlowsAndCools`, `ForcesTest.lavaBurnsAndWaterStopsIt`, `ForcesTest.volcanoesSleepAndWake`.

**162. Chuva ácida** — ⚪ planejado.

**163. Fogo que alastra** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Um toque acende mata, capim, lavoura ou casa. O fogo se espalha, fere, deixa cinza e se apaga sozinho ou com chuva; casa de pedra não pega. Evidência: `Fire`, `PlayerPowers.igniteAt()`, `VillageRenderer.renderFire()`; `FireTest.aFireEndsAndIsTold`, `FireTest.stoneHousesStand`.

**164. Onda de choque** — ⚪ planejado.

**165. Manipulação de temperatura** — ⚪ planejado. A temperatura do Mundo Vivo existe só como variável de geração; não há array de temperatura vivo no mundo — ver item 7.

---

## ✋ 14. Poderes — efeitos e condições

**166. Chuva de cura** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Uma nuvem sara aos poucos gente e bicho que ficam embaixo. Evidência: `Forces.heal()`, `ForceRenderer.drawHealing()`; `ForcesTest.healingRainHeals`.

**167. Chuva de loucura** — ⚪ planejado.

**168. Bênçãos e maldições** — ⚪ planejado.

**169. Epidemia como poder** — ⚪ planejado.

**170. Infecção zumbi** — ⚪ planejado.

**171. Esporos de cogumelo** — ⚪ planejado.

**172. Estruturas mágicas do jogador** — ⚪ planejado.

---

## ✋ 15. Poderes — civilização e unidades

**173. Spawn de criatura pelo jogador** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Dois botões, um por povo. Quem é criado entra no reino dono da terra; sem dono, no do vizinho mais próximo; sem ninguém por perto, funda um reino. Evidência: `PlayerPowers.createAt()`; `PlayerPowersTest`.

**174. Remoção de unidade** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Com o pincel de 1, o apagador de vida tira só a pessoa ou o bicho tocado. Evidência: `PlayerPowers.remove()`, `MundoVivoGame.eraseOne()`; `PlayerPowersTest.removingLifeTakesOnlyWhoIsUnder`.

**175. Declarar guerra** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Tocar num reino e depois no outro. O primeiro junta um exército ou, sem gente livre, marcha assim que puder. Evidência: `PlayerPowers.declareWar()`, `Wars.order()`; `WarsTest.thePlayerSendsAnArmy`, `WarsTest.anOrderWithoutAPath`.

**176. Forçar paz** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Acaba a guerra na hora, manda o exército voltar e põe os dois em trégua por 150 anos do mundo. Evidência: `PlayerPowers.makePeace()`, `Wars.imposePeace()`; `WarsTest.thePlayerImposesPeace`.

**177. Separar reino** — ⚪ planejado.

**178. Instigar guerra entre reinos** — ⚪ planejado.

**179. Possessão de unidade** — ⚪ planejado.

**180. Alterar raça de uma unidade** — ⚪ planejado.

---

## ⚙️ 16. Leis do mundo

**181. Painel de leis do mundo** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Nove leis no menu, cada uma com a chave, a palavra e uma frase que diz o que acontece agora. Valem só naquele mundo e vão no save. Evidência: `Laws`, `ChronicleText.lawsPage()`; `LawsTest.lawsAreSaved`.

**182. Desligar fome** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Ninguém fica com mais fome, nem morre dela. Evidência: `Laws.Law.HUNGER`; `LawsTest.withoutHungerNobodyStarves`.

**183. Desligar envelhecimento** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Adulto para na idade que tem, e criança ainda cresce. Evidência: `Laws.Law.AGEING`; `LawsTest.withoutAgeingChildrenStillGrow`.

**184. Desligar diplomacia, rebelião e expansão** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Quatro chaves: guerra, revoltas e divisões, alianças e vilas novas. Evidência: `Laws.Law.WAR`, `REVOLT`, `ALLIANCE` e `EXPANSION`; `LawsTest.withoutWarNobodyFights`, `LawsTest.withoutExpansionKingdomsStayPut`.

**185. Ligar e desligar desastres** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Com a lei ligada, a natureza solta uma força de vez em quando, em média uma a cada dez minutos. Desligada, só acontece o que o jogador soltar. Evidência: `Forces.happenByItself()`; `LawsTest.disastersComeOnTheirOwn`.

**186. Ligar e desligar spawn de animais** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Desligada, nenhum cervo ou lobo nasce. Evidência: `Laws.Law.ANIMAL_BIRTHS`; `LawsTest.withoutAnimalBirths`.

**187. Regras de crescimento da natureza** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Capim e mata parados, na metade, no ritmo de sempre ou no dobro. Evidência: `Laws.growthPace()`; `LawsTest.growthHasFourPaces`.

---

## 🎨 17. Interface, inspeção e estatísticas

**188. Interface de usuário** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* Botões com desenho e nome, avisos, dicas, nomes no mapa, a placa do mundo, as páginas da crônica e dos números, e o menu, com os mundos e as leis. Evidência: `ControlBar`, `WorldPlate`, `ChroniclePanel`, `WorldMenu`; `ScreenTest.buttonsFitAndAreFound`.

**189. Barra de poderes com categorias** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* Quatro grupos: gente, natureza, terreno e perigo. Tocar num deles abre os poderes numa fileira acima. Evidência: `ControlBar.Button.group()`, `MundoVivoGame.onTap()`; `ScreenTest.buttonsFitAndAreFound`.

**190. Inspeção de criatura** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Tocar numa pessoa mostra povo, reino, idade, o que faz, fome, saúde, pais, filhos e o que houve com ela. Faltam os traços herdados. Evidência: `ChronicleText.personPage()`, `ChroniclePanel`; `ChronicleTextTest.everyLivingPersonHasAPage`.

**191. Janela de vila e reino** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* Tocar na terra de um reino mostra gente, vilas, guerras e a história dele. Tocar numa casa ou no depósito abre a vila: o que há guardado, quem está na estrada, com quem troca, a marca da cheia e o que ali se conta. Evidência: `ChronicleText.kingdomPage()`, `ChronicleText.villagePage()`; `ChronicleTextTest.villagesAndTravellersReadWell`.

**192. Estatísticas de mundo em jogo** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* A placa mostra ano, era e população. A página "Números" traz nascimentos, mortes por causa, reinos, construções, árvores e bichos. Evidência: `WorldNumbers`, `ChronicleText.numbersPage()`; `ChronicleTextTest.numbersAddUp`, `ChronicleTextTest.eraFollowsTheHouses`.

**193. Gráficos de população ao longo do tempo** — ⚪ planejado. Existem no relatório de terminal, não no jogo.

**194. Log de acontecimentos na tela** — ⚪ planejado.

**195. Notificações de evento** — ⚪ planejado.

**196. Seleção de unidade** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Tocar escolhe uma pessoa, que ganha uma seta em cima enquanto a página está aberta. Evidência: `MundoVivoGame.personAt()`, `ChroniclePanel.renderMarker()`.

**197. Filtros e modos de visualização** — ⚪ planejado.

**198. Conquistas** — ⚪ planejado.

**199. Câmera com arraste, pinça e roda do mouse** — 🟢 implementado e testado. Com limites corretos — o zoom máximo é recalculado a cada redimensionamento para o mundo caber na tela. Evidência: `CameraController.pan():132`, `zoom():142`, `scrolled():194`, `resize():73`.

---

## ⚙️ 18. Persistência, editor e compartilhamento

**200. Salvar mundo** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* O mundo inteiro vai para `mundo.save` quando o app sai da frente ou a janela fecha: terreno, comida, criaturas com genoma, reinos e estado do sorteador. Evidência: `WorldSave.toBytes()`, `Simulation.writeTo()`, `WorldStorage.save()`, chamado em `MundoVivoGame.pause()`. Testes: `WorldSaveTest`, `WorldStorageTest`. Formato: [decisão 0010](decisoes/0010-formato-do-save.md).

**201. Carregar mundo** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Ao abrir, o jogo continua o mundo salvo; em três sementes, ele segue idêntico, byte a byte, ao que nunca fechou. Arquivo estragado é posto de lado e outro mundo começa. Evidência: `WorldSave.fromBytes()`, `MundoVivoGame.openWorld()`; `WorldSaveTest.reloadedWorldContinuesTheSameHistory`.

**202. Fundação para serialização** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: 🟡 parcial.* Os acessos brutos que esperavam uso (`World.rawTiles()`, `FoodMap.rawAmount()`, `Rng.state()`) agora são lidos pelo salvamento, num formato com versão e soma de verificação. Evidência: `WorldSave`.

**203. Múltiplos slots de save** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Cabem seis mundos. Criar outro não apaga nenhum, e o último apagado pode voltar. Evidência: `WorldStorage`, `WorldMenu`; `WorldStorageTest.eachWorldHasItsPlace`, `WorldStorageTest.aDeletedWorldComesBack`.

**204. Autosave** — 🟢 implementado e testado. *Entregue em 31/12/2026. Antes: 🟡 parcial.* O jogo salva ao sair da frente, ao trocar de mundo e de tempos em tempos: depois de 90 segundos, na primeira pausa ou página aberta, e com 5 minutos de qualquer jeito. Evidência: `MundoVivoGame.saveFromTimeToTime()`.

**205. Editor de mapa** — ⚪ planejado.

**206. Compartilhamento de mapas** — ⚪ planejado.

**207. Importação e exportação de mundo** — ⚪ planejado.

**208. Mods** — ⚪ planejado.

**209. Regenerar mundo** — 🟢 implementado e testado. "Criar um mundo novo", no menu. O mundo aberto fica salvo no lugar dele. Evidência: `MundoVivoGame.startAnotherWorld()`.

---

## 🎨 19. Apresentação

**210. Sprites de criatura** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Dois povos em pixel art original, adultos e crianças, com a roupa na cor do reino. Desenhados em código, sem arquivo de imagem. Evidência: `CreatureSprites`, `CreatureRenderer.draw()`; `CreatureSpritesTest`.

**211. Animação** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Criaturas andam, comem, lutam e piscam ao levar o golpe. O mar tem ondas. Falta animar nascimento e morte. Evidência: `CreatureRenderer.poseOf()`, `WaterRenderer.render()`.

**212. Sombreamento e relevo visual** — 🟢 implementado e testado. *Entregue em 30/12/2026. Antes: ⚪ planejado.* O terreno é pixel art, com 8 × 8 pixels por tile: costa curva com espuma, montanha em degraus, manchas de terra, flores, pedras e minério à vista, mata com clareira e miolo, e toda sombra para o mesmo lado. É só desenho: não muda regra nenhuma. Evidência: `TerrainPainter`, `FloraArt`, `HouseArt`; `TerrainPainterTest`, `ScreenTest.terrainIsDrawnWhereTouchFindsIt`.

**213. Efeitos visuais** — 🟡 parcial. *Entregue em 30/12/2026. Antes: ⚪ planejado.* Raio, chuva, cura, chamas com fumaça, cinza no chão e o brilho de quem é criado, sem clarão na tela inteira. Faltam explosão e poeira. Evidência: `EffectRenderer`, `VillageRenderer.renderFire()`.

**214. Som e música** — 🟡 parcial. *Entregue em 31/12/2026. Antes: ⚪ planejado.* Vinte e cinco sons feitos por código, sem arquivo de terceiros: mar, vento, chuva, fogo, grilos, tremor, pássaros, uivo, trabalho, luta, trompa e os poderes. Só soa o que está na tela, do lado em que acontece. O botão Som desliga tudo, e a escolha fica guardada. Falta música. Evidência: `Synth`, `Ear`, `SoundPlayer`; `SynthTest`, `EarTest`.

**215. Menu de opções** — ⚪ planejado.

**216. Localização** — ⚪ planejado. Textos fixos em português no código.

**217. Distinção visual de estado da criatura** — 🟢 implementado e testado. O gesto e um ícone mostram o estado: fruta na mão, arma em punho, coração, tigela vazia. Desde 30/12/2026 é forma, e não cor. Evidência: `CreatureRenderer.poseOf()` e `drawIcon()`; `CreatureSpritesTest.adultFramesAreAllDifferent`.

---

---

## O que falta de mais importante?

1. **Interação do jogador** (itens 137 a 180): há criar, pintar, apagar,
   destruir, curar, guerra, paz e leis. Faltam bênção, maldição e possessão.
2. **Interface** (188): há botões, menu, nomes no mapa e páginas de pessoa,
   reino, vila e mundo; faltam gráficos.
3. **Espécies** (73 a 80): há dois povos com jeito próprio, cervos e lobos.
   Faltam monstros, dietas diferentes e espécies criadas pelo jogador.
4. **Assentamentos** (89 a 101): parcial. As vilas guardam, produzem e levam
   comida umas às outras, e têm ofício de ferramenta, mas não têm preço. Isso
   segura economia e colonização.

**Pronto e sem uso na tela:**

- **Genética** (56, 59, 65, 66): muda velocidade, visão, metabolismo e
  longevidade, sem nenhuma forma de o jogador ver.

---

## Em que ordem as coisas dependem umas das outras?

**Conteúdo puro**, que cabe na arquitetura atual sem sistema novo: biomas
adicionais, tipos de terreno, parâmetros de mundo, cores.

**Conteúdo com sistema pequeno:** povos novos, com os mesmos
campos de `Species`.

**Sistemas novos independentes**, que podem ser feitos em qualquer ordem:

| Sistema | Depende de | Destrava |
|---|---|---|
| Interação do jogador | item 147, que já existe | 44 funcionalidades |
| Interface | nada, tecnicamente | acesso a tudo que já existe |
| Desenho do terreno | arte, não arquitetura | apresentação |
| Busca de caminho | nada | tudo que se move |

**Cadeias de dependência**, que não adianta fazer fora de ordem:

- Exércitos → combate (pronto) → dano (pronto).
- Guerra → exércitos e reinos com identidade.
- Economia de vila → vilas (prontas) e recursos.
- Oficinas, quartéis e muralhas → vilas (prontas) e recursos.
- Cultura, língua e religião → grupos com identidade que dura (pronto: o
  território tem memória).
- Diplomacia → reinos com identidade e fronteira com consequência.
- Rebelião → diplomacia e lealdade.
- Sucessão e dinastia → famílias → `Creature` guardar os pais, o que hoje
  `reset():146-177` não faz.

---

## Histórico de entregas

Cada linha diz o item, o commit e o que passou a existir. Toda entrega
nova acrescenta uma linha aqui e atualiza o item e a contagem acima.

| Data | Item | Antes → depois | Commit | Evidência |
|---|---|---|---|---|
| 17/09/2026 | 156 — Dano por fonte externa | ⚪ planejado → 🟢 implementado e testado | `15dd0f8` | `Creature.applyDamage`, `CreatureConfig.hazardDamagePerSecond`, `TileType.hazardous()`, checagem no passo de `Simulation`; 68/68 JUnit, 65/65 `SimSelfTest`, CI verde |
| 17/09/2026 | 147 — Conversão toque para tile | incerto → 🟢 implementado e testado | `5b03519` | `TileMapping.tileX():42`, `tileY():53`, chamada em todo toque por `MundoVivoGame:66` → `Simulation.strikeAt():416`; `TileMappingTest` |
| 17/09/2026 | 145 — Apagador de vida | ⚪ planejado, marcado como incerto | `5b03519` | Toque que fere (3 toques matam) em `Simulation.strikeAt():416`; incerto se atende o escopo do item, que age em área |
| 18/09/2026 | 69 — Múltiplas espécies | ⚪ planejado → 🟡 parcial | `a95c4d3` | `Creature.species:74`, `Species:28`, filtro de par em `Simulation:546` e `:559`; espécies sem aparência nem atributos próprios |
| 18/09/2026 | 104 — Nomes de reino | ⚪ planejado → 🔵 implementado, sem consumidor na tela | `a971dbd` | `FactionRegistry.nameOf():141`, com teste; só os testes chamam |
| 18/09/2026 | 106 — Cor de reino | ⚪ planejado → 🔵 implementado, sem consumidor na tela | `a971dbd` | `FactionRegistry.colorOf():150`, com teste; só os testes chamam |
| 18/09/2026 | 81 — Combate corpo a corpo | ⚪ planejado → 🟢 implementado e testado | `d997dc8` | `Simulation.hostileNeighbours():499`, aplicado em `Simulation:249`, `Creature.CAUSE_COMBAT:128`; 538 mortes em combate e 0/6 extinções na medição da entrega |
| 18/09/2026 | 102 — Facções como entidade | 🟡 parcial, sem mudança | `589df6a` | Reinos contíguos em `Simulation.placeFactionCentres():788`; falta capital guardada e líder |
| 19/09/2026 | 56 — Genes e herança genética | ⚪ planejado → 🟢 implementado e testado | `e35143b` | `Genome:36`, `Inheritance.cross():46` chamado em `Simulation:364`; inclinação 1,008 em `HeritabilityTest` |
| 19/09/2026 | 59 — Mutações | ⚪ planejado → 🟢 implementado e testado | `e35143b` | `Inheritance.mutate():69` chamado em `Simulation:365`, taxa `CreatureConfig.mutationRatePerBlock:103`; `InheritanceTest` |
| 19/09/2026 | 65 — Herança de características | ⚪ planejado → 🟢 implementado e testado | `a95c4d3`, `e35143b` | Espécie herdada em `Simulation:385`, genoma em `:364`, traços recalculados em `:371` |
| 19/09/2026 | 66 — Variação individual | ⚪ planejado → 🟢 implementado e testado | `e35143b` | Quatro traços por criatura (`Creature:96-105`) lidos em `Simulation:221`, `:257`, `:592` e `visionOf():654` |
| 22/09/2026 | 103 — Território de facção | 🟡 parcial → 🔵 implementado, sem consumidor na tela | — | Mudança de legenda: `Territory.recompute():87-117` está pronto; o que faltava era consumidor, e 🔵 diz isso com exatidão |
| 30/12/2026 | 147 — Conversão toque para tile | 🟢 sem mudança, defeito corrigido no desenho | — | O terreno era desenhado com um `flipY` a mais, de cabeça para baixo em relação às criaturas e ao toque. Corrigido em `WorldRenderer.render()`; `ScreenTest` lê os pixels e reprova o código antigo. Criaturas ganharam contorno escuro (`CreatureRenderer.COLOR_OUTLINE`) |
| 30/12/2026 | 200, 201, 202 — Salvar, carregar e fundação | ⚪, ⚪ e 🟡 → 🟢 implementado e testado | — | `WorldSave`, `WorldStorage`, `MundoVivoGame.pause()` e `openWorld()`; `WorldSaveTest` e `WorldStorageTest`; fechar e reabrir conferido no jogo de PC |
| 30/12/2026 | 204 — Autosave | ⚪ planejado → 🟡 parcial | — | Salva ao sair da frente; falta o periódico |
| 30/12/2026 | 209 — Regenerar mundo | 🟡 parcial, sem mudança | — | Agora pede confirmação na tela: `MundoVivoGame.askToRegenerate()` |
| 30/12/2026 | 103, 104, 106 — Território, nome e cor de reino | 🔵 sem consumidor na tela → 🟢 implementado e testado | — | `TerritoryRenderer`, chamado em `MundoVivoGame.render()`; `ScreenTest` confere que a cor cobre a terra do reino, e só ela |
| 30/12/2026 | 31, 32 — Velocidade e pausa | ⚪ planejado → 🟢 implementado e testado | — | `GameSpeed`, `MundoVivoGame.advance()`; `GameSpeedTest`; medido no jogo: pausado anda 0 s, a 5× anda 10 s em 2 s |
| 30/12/2026 | 23, 188 — Camadas do mapa e interface | ⚪ planejado → 🟡 parcial | — | `ControlBar`; `ScreenTest.buttonsFitAndAreFound` em quatro tamanhos de tela |
| 30/12/2026 | 209 — Regenerar mundo | 🟡 parcial → 🟢 implementado e testado | — | Botão com confirmação, no lugar do toque longo |
| 30/12/2026 | 103, 113 — Território com memória e expansão | 🟢 sem mudança; ⚪ planejado → 🟡 parcial | — | `Territory.update()`; trocas de dono por minuto caem de 14–49 mil para 0,4–1,2 mil em seis sementes; save na versão 2, que ainda abre a 1 |
| 30/12/2026 | 210, 211 — Sprites e animação de criatura | ⚪ planejado → 🟢 implementado e testado; ⚪ → 🟡 parcial | — | `CreatureSprites`, `CreatureRenderer`; `CreatureSpritesTest`; espécies passam a se chamar `EARED` e `HORNED` |
| 30/12/2026 | 212 — Sombreamento e relevo visual | ⚪ planejado → 🟢 implementado e testado | — | `TerrainPainter`, `WorldRenderer`; `TerrainPainterTest`; o mapa todo é pintado em cerca de 0,13 s no PC, sem placa de vídeo |
| 30/12/2026 | 211 — Animação | 🟡 parcial, sem mudança | — | O mar ganhou ondas: `WaterRenderer` |
| 30/12/2026 | 106 — Cor de reino | 🟢 sem mudança | — | A cor deixa de cobrir o bioma e vira uma linha na divisa: `TerritoryRenderer.drawBorders()` |
| 30/12/2026 | 21, 137 — Alterar e pintar terreno | 🟡 parcial e ⚪ planejado → 🟢 implementado e testado | — | `PlayerPowers.paintAt()`, `Simulation.escape()`; tocado de verdade em tela de 2400×1080: 144 tiles num arraste, e a câmera parada |
| 30/12/2026 | 157 — Raio | ⚪ planejado → 🟢 implementado e testado | — | `PlayerPowers.lightningAt()`; toma o lugar do toque que feria |
| 30/12/2026 | 173 — Criar criatura | ⚪ planejado → 🟢 implementado e testado | — | `PlayerPowers.createAt()`; antes, criatura sem reino deixou de quebrar o jogo ao ter filho ou morrer |
| 30/12/2026 | 189, 213 — Barra de poderes e efeitos | ⚪ planejado → 🟡 parcial | — | `ControlBar`, `Icons`, `EffectRenderer`. Há também um poder de chuva, que não tinha item próprio |
| 30/12/2026 | 89, 93, 94 — Vilas e casas | ⚪ planejado → 🟢 implementado e testado | — | `Villages`, `VillageRenderer`; `VillagesTest`; em oito sementes a população média foi de 260 para 388 |
| 30/12/2026 | 87, 92, 99, 125 — Cerco, colonos, casa destruída, nomes | ⚪ planejado → 🟡 parcial | — | `Villages.pressSiege()`, `Villages.destroyHouse()` |
| 30/12/2026 | 103, 113 — Território preso às vilas | 🟢 e 🟡 sem mudança | — | `Territory.update(Villages)`; save na versão 3, que ainda abre as 1 e 2 |
| 30/12/2026 | 35, 134 — Crônica do mundo e das guerras | ⚪ planejado → 🟢 implementado e testado | — | `Chronicle`; `ChronicleTest` confere cada linha com os contadores da simulação; save na versão 4, que ainda abre as 1, 2 e 3 |
| 30/12/2026 | 125, 196 — Nome de gente e tocar para escolher | 🟡 parcial e ⚪ planejado → 🟢 implementado e testado | — | `FactionRegistry.personName()`, `MundoVivoGame.personAt()`; tocado de verdade em tela de 2400×1080 |
| 30/12/2026 | 109, 114, 190, 191, 192 — Família, queda de reino e páginas | ⚪ planejado → 🟡 parcial | — | `ChronicleText`, `ChroniclePanel` |
| 30/12/2026 | 35 — Cada fato aponta para o que o provocou | 🟢 implementado e testado | — | `Chronicle.Entry.because`; trocas de terra sem causa: de 90 em 97 para nenhuma, em oito sementes; save na versão 5 |
| 30/12/2026 | 87, 113, 128 — Guerra que marcha | 🟡 parcial e ⚪ planejado → 🟢 implementado e testado | — | `Wars`; vilas tomadas por hora de mundo sobem de 5,9 para 12,1 em oito sementes, com a mesma população; save na versão 6, que ainda abre as 1 a 5 |
| 30/12/2026 | 83, 86, 126, 130 — Exércitos, recuo, mágoas e tréguas | ⚪ planejado → 🟡 parcial | — | `Wars`, `Relations`; `WarsTest` |
| 30/12/2026 | 81, 192 — Desempenho com o mundo cheio | 🟢 e 🟡 sem mudança | — | `CreatureGrid`: com 775 pessoas o passo cai de 1,05 para 0,10 ms, e com 3.000, de 15,4 para 0,48, com o mundo igual byte a byte; idas à placa por quadro de 247 para 39; `CreatureGridTest` |
| 30/12/2026 | 114, 129 — Reinos que nascem e acabam | 🟡 parcial e ⚪ planejado → 🟢 implementado e testado | — | `Politics`; de 64 reinos, os vivos em 60 minutos sobem de 29 para 54 em 16 sementes, com 8% menos gente; save na versão 7, que ainda abre as 1 a 6 |
| 30/12/2026 | 127, 131 — Alianças | ⚪ planejado → 🟡 parcial | — | `Relations`; `PoliticsTest` |
| 30/12/2026 | 212, 94, 106 — Escala e arte | 🟢 sem mudança | — | Pessoa de 8 pixels, árvore de 14 a 27, prédio principal de 30 a 38; escolhida entre três escalas em três distâncias ([decisão 0017](decisoes/0017-escala-do-mundo.md)). Cor do reino só em pano |
| 30/12/2026 | 6 — Ilhas e arquipélagos | 🟢 sem mudança | — | Nenhuma terra encosta na beirada: `WorldConfig.coastMargin`; em 16 sementes de uma hora, a gente média vai de 451 para 433 |
| 30/12/2026 | 13, 14, 51, 72 — Natureza viva | ⚪ planejado → 🟢 implementado e testado | — | `FloraMap` e `Wildlife`: mata que cresce, fruta, cervos e lobos; vivos em 16 de 16 mundos depois de uma hora ([decisão 0018](decisoes/0018-natureza-viva.md)). Save na versão 8, que ainda abre as antigas |
| 30/12/2026 | 15 — Recursos de terreno | ⚪ planejado → 🟡 parcial | — | Pedra e minério contados por tile em `FloraMap`; ninguém os colhe ainda |
| 30/12/2026 | Vilas e crônica — três consertos | 🟢 sem mudança | — | A vila que se separa leva o chão das casas dela (`Territory.share()`); a vaga de uma guerra antiga não deixa resto no save (`Chronicle.warBetween()`); o cenário de revolta dos testes não depende mais de sorte |
| 30/12/2026 | 93, 98, 101 — Vila que trabalha | ⚪ planejado → 🟢 implementado e testado | — | `Works` e `Labour`: a gente corta, carrega, planta e constrói; um terço a menos de mortes por fome em 16 mundos ([decisão 0019](decisoes/0019-vila-que-trabalha.md)). O 93 já estava pronto e mudou de regra. Save na versão 9, que ainda abre as antigas |
| 30/12/2026 | 16, 17, 96 — Caminhos, lavoura e moinho | ⚪ planejado → 🟡 parcial | — | `TrailMap` e `Works`; faltam estrada feita de propósito, pincel de lavoura, mina, poço e porto |
| 30/12/2026 | 189, 192 — Grupos de poderes e números do mundo | 🟡 parcial → 🟢 implementado e testado | — | `ControlBar`, `WorldPlate` e `WorldNumbers`; anos no lugar do relógio, e abas sem uso escondidas ([decisão 0020](decisoes/0020-interface-e-poderes.md)) |
| 30/12/2026 | 163 — Fogo que alastra | ⚪ planejado → 🟢 implementado e testado | — | `Fire`: metade dos incêndios de mata queima até 62 tiles, e o maior de 36, 633. Save na versão 10, que ainda abre as antigas. Também entram três poderes: curar, plantar e criar bichos |
| 30/12/2026 | 19 — Propagação ambiental | ⚪ planejado → 🟡 parcial | — | o fogo se espalha; faltam lava e ácido |
| 31/12/2026 | 67, 91, 102, 105, 107, 108 e 110 — Gente com nome e história | ⚪ planejado e 🟡 parcial → 🟢 implementado e testado | — | `Crowns` e `Flags`: reis com notas herdadas, sucessão, casas, capital fixa e bandeira ([decisão 0021](decisoes/0021-gente-com-historia.md)). Save na versão 11, que ainda abre as antigas |
| 31/12/2026 | 112 — Lealdade de assentamento | ⚪ planejado → 🟡 parcial | — | a conta que decidia as revoltas virou uma nota por vila, à vista; falta a cultura |
| 31/12/2026 | Salvar — um conserto | 🟢 sem mudança | — | o reino criado pelo jogador no instante de salvar entrava um passo adiantado (`Politics.writeTo()`); `WorldSaveTest.aKingdomBornBetweenSecondsIsSaved` |
| 31/12/2026 | 11, 25, 26 e 27 — Rios, estações, clima, dia e noite | ⚪ planejado → 🟢 implementado e testado | — | `Climate`, `Rivers` e `SkyRenderer` ([decisão 0022](decisoes/0022-mundo-que-muda.md)). Save na versão 12, que ainda abre as antigas; população média de 438 para 447 em 16 sementes |
| 31/12/2026 | Desempenho — abertura | 🟢 sem mudança | — | medido no emulador depois da entrega anterior: 60 quadros por segundo, e o mais lento em 23 ms, contra 1.249 |
| 31/12/2026 | 100, 158 a 161 e 166 — Força da natureza e ruínas | ⚪ planejado → 🟢 implementado e testado | — | `Forces`, `Ruins` e `ForceRenderer` ([decisão 0023](decisoes/0023-forca-da-natureza.md)). Save na versão 13, que ainda abre as antigas; população média de 447 para 440 em 16 sementes |
| 31/12/2026 | Desempenho — abertura | 🟡 a conferir | — | emulador depois da entrega do clima: 44 quadros por segundo, o mais lento em 51 ms e a simulação em 0,97 ms por quadro, contra 60, 23 e 0,46. No PC a simulação custou só 10% a mais, então parte pode ser a máquina do emulador; a próxima medida diz |
| 31/12/2026 | 141, 144 a 146, 174 a 176, 181 a 188, 203 e 204 — A mão do jogador | ⚪ planejado e 🟡 parcial → 🟢 implementado e testado | — | `PlayerPowers`, `Laws`, `WorldMenu` e `WorldStorage` ([decisão 0024](decisoes/0024-mao-do-jogador.md)). Save na versão 14, que ainda abre as antigas; com desastres sozinhos, a população média foi de 440 para 436 em 16 sementes |
| 31/12/2026 | Desempenho — abertura | 🟡 a conferir → 🟢 conferido | — | a medida seguinte do emulador voltou a 53 quadros por segundo e 0,8 ms de simulação, com o mais lento em 52 ms. A queda para 44 não se repetiu; a causa dela não foi encontrada |
| 31/12/2026 | 15, 69 a 71, 82 e 85 — Povos diferentes | ⚪ planejado e 🟡 parcial → 🟢 implementado e testado; 85: ⚪ → 🟡 parcial | — | `Species`, `Peoples`, `Arrows`, `Works` ([decisão 0025](decisoes/0025-povos-diferentes.md)). Save na versão 15, que ainda abre as antigas. População média de 436 para 586 em 16 sementes, por cada reino ter um povo só |
| 31/12/2026 | 214 — Som | ⚪ planejado → 🟡 parcial | — | `Synth`, `Ear`, `SoundPlayer` ([decisão 0026](decisoes/0026-som.md)). Efeitos e ambiente prontos; falta música. Gravado do jogo rodando no PC e conferido por medida, não de ouvido |
| 31/12/2026 | 86 — Quem perde a vila foge | 🟡 sem mudança | — | Reino fraco extinto antes da paz: de 33 em 40 sementes para nenhuma ([decisão 0027](decisoes/0027-quem-perde-foge.md)). A vila em ruínas volta com o nome em 64 de 90 mundos, contra 51 |
| 31/12/2026 | Base de comparação | 🟢 sem mudança | — | `Replay`, `partida.txt` e `fotografia.txt`: a mesma partida em duas versões. Achou e corrigiu a lenha perdida ao salvar no primeiro segundo. Passo com 3.000 pessoas de 0,95 para cerca de 0,65 ms |
| 31/12/2026 | 11, 12 e 96 — A água tem dono | 🟢 e 🟡 sem mudança; 12: ⚪ planejado → 🟡 parcial | — | Rio em rede com vazão que se conserva, barragem com prévia e comporta, moinho de roda ([decisão 0028](decisoes/0028-a-agua-tem-dono.md)). Save na versão 16; as antigas abrem |
| 31/12/2026 | Vilas — a ruína volta com o nome | 🟢 sem mudança | — | 78 de 90 mundos, contra 64: recomeça-se onde a ruína cabe, e quem nasce ao lado dela herda o nome. Corrigido também o save que seguia outro rumo quando um povo reformava a casa de outro |
| 31/12/2026 | 16 e 191 — A consequência que fica | 🟡 parcial → 🟢 implementado e testado | — | Viagens entre vilas, ponte, estrada, família que se muda ou vila que poupa, marca da cheia e o que cada vila conta ([decisão 0029](decisoes/0029-a-consequencia-que-fica.md)). Save na versão 17; as antigas abrem |
| 31/12/2026 | 15 e 85 — O ofício e a ferramenta que gasta | sem mudança de estado | — | Oficina com mestre e aprendiz, ferramenta de pedra e de ferro que gasta, e ofício que se perde com quem sabia ([decisão 0030](decisoes/0030-oficio-e-ferramenta.md)). Save na versão 18; as antigas abrem |
| 31/12/2026 | 131 — O aliado que calcula | 🟡 parcial → 🟢 implementado e testado | — | O aliado chamado vai, recusa ou chega tarde, com a causa na crônica ([decisão 0031](decisoes/0031-o-aliado-que-calcula.md)). Save na versão 19; as antigas abrem |
| 31/12/2026 | 130 — A paz que os netos herdam | 🟡 parcial → 🟢 implementado e testado | — | Tratado com prazo, dívida em comida e fiador ([decisão 0032](decisoes/0032-a-paz-que-os-netos-herdam.md)). Save na versão 20; as antigas abrem |

**Reclassificação de 22/09/2026.** As linhas de 18 e 19/09 foram
registradas numa revisão única, item a item, depois das entregas. A mesma
revisão trocou a legenda: o antigo "ausente" virou ⚪ planejado, e surgiu o
🔵 para código pronto que nada usa. Por isso 104, 106 e 103 mudaram de
estado sem mudar de código.

Todas as referências de linha foram conferidas contra `e35143b`. Quatro
estavam imprecisas desde o levantamento inicial e foram corrigidas: o
método em `World` se chama `rawTiles`, não `rawTypes`, e três campos
(`moistureFrequency`, `hunger`, `health`) apontavam para a linha do
javadoc em vez da declaração.

<details>
<summary>Contagens anteriores, na legenda antiga</summary>

A legenda antiga tinha quatro estados: implementado, parcial, ausente e
incerto.

| Momento | Implementados | Parciais | Ausentes | Incertos |
|---|---|---|---|---|
| Levantamento inicial (`093b09a`) | 25 | 6 | 185 | 1 |
| Depois do item 156 (`15dd0f8`) | 26 | 6 | 184 | 1 |

**Registro de 17/09/2026, sobre o item 156.** Era o item mais barato e o de
maior retorno: atrás dele estavam 36 itens que não podiam existir sem um
jeito de tirar vida — combate (81–88), poderes de destruição (148–155),
desastres (157–165) e guerra (126–136). Na época, a conversão de toque em
tile estava escrita em `WorldRenderer.tileX():107` e não tinha chamador;
isso foi resolvido no mesmo dia pelo item 147.

</details>
