# CLAUDE.md

Guia para agentes e pessoas que vão mexer no código. O que o jogo é e
como rodá-lo está no [README](README.md); aqui ficam as regras.

## Pacotes

Tudo sob `core/src/main/java/com/emannuel/mundovivo/`.

| Pacote | Responsabilidade |
|---|---|
| `sim/Simulation` | o passo de vida: comida, criaturas, reprodução, morte, território e **combate** (`blowsAround`) |
| `sim/PlayerPowers` | os poderes do jogador: criar gente e bicho, curar, plantar, pintar terreno, chuva, raio, fogo, apagar, mandar à guerra, impor a paz, erguer e derrubar barragem e mudar as leis |
| `sim/Laws` | as leis do mundo: o que o jogador liga e desliga nele |
| `sim/Fire` | o incêndio: o que queima, como passa adiante, a cinza e a fuga |
| `sim/Forces` | o que dura e destrói: meteoro, tornado, terremoto, vulcão, a lava e o que ela vira; a chuva de cura; e quando a natureza age sozinha |
| `sim/Waters` | a água dos rios: para onde desce, quanto passa, quem bebe, a barragem, o lago e o leito novo. Nenhuma gota some: o que nasce é igual ao que chega, se bebe e se guarda |
| `sim/Paths` | o caminho a pé de um tile a outro: estrada custa menos, rio só com ponte |
| `sim/Journeys` | quem viaja de uma vila a outra: levar comida, moer fora, mudar-se, pagar o que um tratado manda; a ponte, o desvio, a volta, e por que uma vila poupa |
| `sim/Tales` | o que a água deixa: a marca da cheia nas casas, por que a roda parou, e o que cada vila viu, ouviu ou achou |
| `sim/Climate` | dia e noite, estações, nuvens, umidade e neve por tile, e o ritmo que isso dá às plantas |
| `sim/Arrows` | as flechas no ar: voam até onde o alvo estava, e só na guerra |
| `sim/WorldSave` | a simulação inteira em bytes, e de volta; mudou o que é salvo, sobe `VERSION` |
| `sim/Labour` | o trabalho: cortar, quebrar pedra e minério, plantar, colher, construir, carregar e pegar ferramenta |
| `sim/Crafts` | o ofício: a oficina, a peça na bancada, quem sabe fazer ferramenta e quem aprende |
| `sim/world` | tipos de tile, configuração, grade, gerador e rios (`Rivers`) |
| `sim/noise` | ruído fractal determinístico |
| `sim/Wildlife` | cervos e lobos: pastar, fugir, caçar, nascer |
| `sim/ecology` | comida por tile e rebrota (`FoodMap`); árvore, arbusto, pedra e minério (`FloraMap`); o chão gasto pelos pés (`TrailMap`) |
| `sim/creature` | criatura, estados, espécie, pool, grade de vizinhos (`CreatureGrid`) e parâmetros (`CreatureConfig`) |
| `sim/genetics` | genoma de blocos, herança e fenótipo |
| `sim/faction` | registro de reinos, vilas (`Villages`), as ruínas (`Ruins`), obras e estoque delas (`Works`), território, marchas de guerra (`Wars`), a conta do aliado chamado a uma delas (`Aid`), os tratados que as acabam (`Treaties`), lealdade das vilas, revoltas, divisões e alianças (`Politics`), rei, herdeiro e casa (`Crowns`), quem é hostil a quem (`Relations`), de que povo é cada reino (`Peoples`) e a crônica (`Chronicle`: quem, onde, o que houve e por qual causa) |
| `sim/util` | sorteador determinístico (`Rng`) |
| `render/` | desenho, câmera e toque; a única parte com libGDX (exceto `TileMapping`, aritmética pura, `DamTouch`, o que o dedo quer com a barragem, `ChronicleText`, as frases da crônica, e `WorldNumbers`, o ano, a era e as contas do mundo) |
| `MundoVivoGame` | junta simulação, desenho e câmera |
| `GameSpeed` | pausa e velocidade: mais passos por quadro, nunca passos maiores |
| `FrameMeter` | mede quadros por segundo no próprio aparelho |
| `WorldStorage` | grava e lê os arquivos dos mundos salvos |
| `WorldMenu` | a página dos mundos: abrir, criar, apagar e trazer de volta |
| `Synth` | faz os sons por conta, sem arquivo gravado nem libGDX; mudou uma receita, sobe `VERSION` |
| `Ear` | decide o que se ouve de onde a câmera está; só lê a simulação |
| `SoundPlayer` | guarda os sons no aparelho e os toca |

`creature` e `genetics` dependem uma da outra (ciclo conhecido). Combate e
jogador não têm pacote próprio.

## Invariantes

Cada um foi conferido no código. Não quebre sem discutir antes.

1. **`sim/` não importa libGDX.** Nenhum `com.badlogic` em `sim/`.
2. **Determinismo pela semente.** Todo sorteio passa por `sim/util/Rng.java`.
   Nada de `java.util.Random`, `Math.random()` ou relógio em `sim/`.
3. **Zero alocação por passo, criatura ou nascimento.** Em `sim/`, `new`
   só aparece em construtores, na fundação do mundo
   (`Simulation.spawnInitialPopulation`) e ao salvar e carregar
   (`WorldSave`, fora do passo). O pool
   (`sim/creature/CreaturePool.java`) recicla slots.
4. **Porta única de dano.** A vida só diminui em `Creature.applyDamage`
   (`sim/creature/Creature.java`). Fome, terreno, combate e golpe do
   jogador passam por ela.
5. **Caminho único de morte.** Toda morte termina em `Simulation.die()`:
   vira comida, sai do reino, devolve o slot.
6. **Vilas e território uma vez por segundo, e a terra com memória.**
   `Simulation.TERRITORY_RECOMPUTE_INTERVAL_SECONDS = 1f`. A
   terra só muda de dono quando uma vila muda (`Villages`).

## Regras de modificação

- Lógica nova de simulação vai em `sim/`, com teste em `core/src/test/`.
- Parâmetro de população (`CreatureConfig`) só muda com medição em várias
  sementes, feita com `tools/SimulationReport.java`. Registre os números.
- Toda entrega atualiza o [roadmap](docs/roadmap.md): estado do item,
  evidência com arquivo e linha, e uma linha no histórico.
- Mecanismo sem consumidor na tela vai para a
  [dívida técnica](docs/divida-tecnica.md).
- Números de progresso só no roadmap.
- Refatoração estrutural (dividir `Simulation`, criar pacotes, quebrar o
  ciclo) só com aprovação do dono do projeto.
- `aprender/` está parada: as aulas apontam para o código do commit
  `a66a58f`. Não as mantenha nem as apague.

## Regras para agentes

- Não pergunte ao dono: ele só tem celular e não programa. Decida pela
  ordem Correção > Aprendizagem > Usabilidade > Acessibilidade >
  Clareza > Performance > Manutenibilidade > Estética >
  Entretenimento, e escreva o porquê no PR.
- Nada de neurociência pop, estilos de aprendizagem ou gamificação
  (pontos, sequência, medalha, ranking, contagem regressiva).
- Documentos de agente ficam em `docs/clear-x/`, fora das aulas.

## Comandos

```bash
./gradlew core:test           # suíte JUnit, a mesma da CI
./gradlew desktop:run         # jogo no PC (precisa do SDK do Android)
./gradlew android:assembleDebug
python3 aprender/verificar.py # aulas de aprender/ (job "Aulas")
```

Sem Gradle, só com o JDK: `SimSelfTest` e as outras ferramentas de `tools/`
(passo a passo em [docs/verificacao.md](docs/verificacao.md)).

## Antes de criar algo novo, procure em

- `CreatureConfig` e `WorldConfig`: o parâmetro talvez já exista.
- `Creature.CAUSE_*`: causas de morte já definidas.
- O [roadmap](docs/roadmap.md): o item pode já ter evidência parcial.
- As [decisões](docs/decisoes/README.md) e a
  [arquitetura](docs/arquitetura.md): o porquê de cada escolha grande.
