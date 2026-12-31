# 🧪 Verificação

- **O que é:** como o projeto é testado, as ferramentas de `tools/` e os
  números de desempenho atuais.
- **Onde:** `core/src/test/` (JUnit) e `tools/` (Java puro).

**Em resumo:** o núcleo tem mais de 110 métodos de teste JUnit, que rodam na
CI a cada pull request. Há também 93 verificações que rodam só com o JDK,
sem baixar nada. O APK é gerado na CI e já abriu num celular.

---

## 🧪 Como eu rodo os testes?

Há dois jeitos. Os dois conferem a mesma lógica.

### Pelo Gradle (o oficial)

```bash
./gradlew core:test
```

O Gradle é a ferramenta que compila e testa o projeto. Na primeira vez ele
baixa as dependências, então precisa de internet. No fim, deve aparecer:

```
BUILD SUCCESSFUL
```

É esse comando que a CI roda em todo pull request. A CI também roda o
teste de tela (`./gradlew desktop:test`) numa tela virtual e gera o APK
com `./gradlew android:assembleDebug`. Uma tag `v*` roda os mesmos testes antes de publicar o APK
numa Release.

### Só com o JDK, sem Gradle

Útil quando não há internet, ou para conferir algo rápido:

```bash
javac -d build/sim $(find core/src/main/java/com/emannuel/mundovivo/sim -name '*.java')
javac -d build/tools -cp build/sim tools/*.java
java -cp build/sim:build/tools SimSelfTest
```

Demora cerca de um minuto e meio. No fim, deve aparecer:

```
=== 93 passaram, 0 falharam ===
```

> [!TIP]
> No Windows, rode esses comandos no **Git Bash**, que vem junto com o Git.
> O `$(find ...)` não funciona no Prompt de Comando.

---

## Que ferramentas existem em `tools/`?

Quatro, todas em Java puro. Depois de compilar como no bloco acima:

| Ferramenta | O que faz |
|---|---|
| `WorldPreview` | gera uma imagem PNG do mundo de uma semente |
| `SimulationPreview` | gera uma imagem do mundo com as criaturas em cima |
| `SimulationReport` | roda a simulação e mostra população, nascimentos e mortes |
| `SimSelfTest` | roda as 93 verificações |

```bash
# imagem do mundo da semente 12345, com 3 px por tile
java -cp build/sim:build/tools WorldPreview 12345 3 previa.png

# o mesmo mundo com as criaturas, depois de 2 minutos simulados
java -cp build/sim:build/tools SimulationPreview 12345 2 3 vivo.png

# população ao longo de 5 minutos simulados
java -cp build/sim:build/tools SimulationReport 12345 5
```

No Windows (também no Git Bash), o Java separa os caminhos com `;`:
`-cp "build/sim;build/tools"`.

O `WorldPreview` serve para ajustar `WorldConfig` em segundos. O
`SimulationReport` faz o mesmo para `CreatureConfig`.

---

## Como comparo duas versões do jogo?

A partida escrita em `core/src/test/resources/partida.txt` é jogada igual por
qualquer versão do código. O que está entre dois `andar` acontece com o mundo
parado.

```bash
mkdir -p build/partida
javac -d build/partida $(find core/src/main/java/com/emannuel/mundovivo/sim -name '*.java') \
  core/src/test/java/com/emannuel/mundovivo/sim/Replay.java
java -cp build/partida com.emannuel.mundovivo.sim.Replay core/src/test/resources/partida.txt
```

Faça isso nas duas versões e passe as saídas pelo `diff`: a primeira linha
diferente diz quando as partidas se separaram e em quê. Mudou de propósito?
Guarde a saída em `core/src/test/resources/fotografia.txt`, e a diferença
aparece no PR.

---

## 🧪 O que os testes garantem?

Cada item abaixo tem teste. Os nomes exatos estão em `core/src/test/` e em
`tools/SimSelfTest.java`.

- 🌍 **Mundo:** a mesma semente dá o mesmo mundo, e sementes diferentes
  dão mundos diferentes. Há terra e mar em proporção jogável.
- 🌾 **Comida:** a rebrota respeita o teto, e ninguém come o que não
  existe.
- 🐾 **Criaturas:** o pool reaproveita espaços. Ninguém sai do mapa nem
  pisa na água. Fome e vida ficam sempre entre 0 e 1.
- 💔 **Dano e morte:** toda morte passa pelo mesmo caminho. Nenhuma morte é
  contada duas vezes.
- ⚔️ **Combate:** povos diferentes e reinos em guerra se ferem; o mesmo reino,
  não. A flecha acerta quem está parado e erra quem saiu do lugar. Estar em
  menor número mata mais rápido.
- 👆 **Toque:** onde a criatura é desenhada é onde o toque a encontra.
- ✋ **Poderes:** cada um muda o que promete e só no seu alcance. Os mesmos
  toques dão a mesma história, com o mundo salvo no meio ou não.
- 📜 **Crônica:** cada nascimento e cada morte viram uma linha, e a soma das
  linhas bate com os contadores. Todo fato e toda causa têm frase.
  Cada corrente de causas é seguida até a origem e comparada com o que um
  observador de fora viu.
- 🧬 **Genética:** o filho puxa a média dos pais, com herdabilidade de
  1,008. O esquema ingênuo, testado ao lado, dá 0,020.
- 👑 **Reinos:** o mundo funda 4 reinos contíguos. A mesma semente funda
  os mesmos reinos.
- 💾 **Salvar e carregar:** o mundo recarregado conta a mesma história,
  byte a byte. Arquivo cortado, de outra versão ou com um bit trocado é
  recusado sem derrubar o jogo.
- 🖥️ **Tela:** cada tile e cada criatura aparecem onde o toque os
  encontra (`ScreenTest`, que desenha de verdade e lê os pixels).
- 🔊 **Som:** nenhum estoura nem estala, e todos sobrevivem a um alto-falante
  sem graves. O mar só soa perto do mar. Ouvir não muda o mundo.
- 📈 **População:** três sementes sobrevivem 20 minutos sem extinguir e sem
  lotar o pool.

---

## Quais são os números atuais?

Medidos com o código de hoje: reinos contíguos, combate e genética.

**População**, em 12 sementes, 20 minutos simulados:

| Quadros por segundo | Média | Menor e maior | Extinções |
|---|---|---|---|
| 30 | 262 | 85 – 514 | 0 de 12 |
| 60 | 233 | 84 – 459 | 0 de 12 |
| 90 | 195 | 12 – 550 | 0 de 12 |

**Custo por passo do mundo.** Um quadro tem 16,6 ms, e na velocidade 5x
cabem 5 passos nele. Medido num PC, em 3.600 passos de um mundo de 20
minutos (semente 42):

| Pessoas | Antes da grade | Agora |
|---|---|---|
| 775 | 1,05 ms | **0,10 ms** |
| 1.500 | 6,3 ms | **0,30 ms** |
| 3.000, o máximo | 15,4 ms | **0,48 ms** |

Esses são os números do dia da grade. Com clima, obras e povos, o passo foi a
0,16, 0,43 e 0,95 ms, e depois da [0027](decisoes/0027-quem-perde-foge.md) está
em cerca de 0,14, 0,30 e 0,65 ms.

O passo mais lento de cada segundo, o que refaz vilas e guerras, custa 0,7 ms
com 775 pessoas e uns 2 ms com 1.500 ou mais. A memória não cresce durante o
jogo.

- **O que pesava.** Nove décimos do passo iam para cada pessoa procurar
  inimigo entre todas as outras. Agora ela olha só os quadrados vizinhos de
  uma grade (`CreatureGrid`).
- **O mundo não mudou.** O save sai igual, byte a byte, nos três casos da
  tabela e depois de 20 minutos. Em oito sementes de uma hora, os fatos da
  crônica são os mesmos.

**Custo do desenho.** Tela de 2400×1080, com 750 pessoas:

| Por quadro | Antes | Agora |
|---|---|---|
| Idas à placa de vídeo, de longe | 247 | **39** |
| Idas à placa de vídeo, de perto | 330 | **41** |
| Retângulos desenhados, de perto | 5.053 | **521** |
| Trabalho do processador, de perto, com o mundo andando | 2,0 ms | **0,35 ms** |

Casas e pessoas passaram a morar na mesma folha de desenho, e o que está
fora da tela não é desenhado. Em doze fotos comparadas ponto a ponto, mudam
só o número de habitantes, que agora atualiza na hora, e, com o mapa muito
longe, uma ou outra coluna de pontos nas casas, por arredondamento.

<details>
<summary>Por que esses números mudaram tantas vezes</summary>

Os números de população são uma referência de ordem de grandeza. Não são
constantes a defender.

Qualquer mudança que use o sorteador numa ordem diferente muda a história
de cada semente. Por isso eles já foram remedidos várias vezes:

| Momento | 30 / 60 / 90 quadros |
|---|---|
| depois das espécies, com 240 fundadores | 538 / 445 / 403 |
| depois do nome e da cor dos reinos | 532 / 479 / 458 |
| depois dos reinos contíguos e do combate | 218 / 176 / 200 |
| depois da genética (atual) | 262 / 233 / 195 |

A maior queda, entre a segunda e a terceira linha, não é sorteio. É o
combate: a fronteira entre reinos passou a custar vidas.

O custo de 0,090 ms por passo com o pool cheio, citado em versões antigas
deste documento, é de antes do combate.

</details>

---

## O que ainda não foi provado?

- **O APK já abriu num celular Android**, com o mapa e as criaturas na
  tela. Isso está provado. As capturas do README são da versão de PC.
- **A versão de PC já abriu**, num Linux com tela virtual e sem placa de
  vídeo (30/12/2026): 60 FPS, 3,4 ms por quadro em média e 8,3 ms no pior,
  em 780 quadros a 1280×720. Com o território desenhado: 60 FPS, 5,3 ms
  em média e 13,4 ms no pior. Com o terreno em pixel art: 61 FPS, 10,5 ms
  em média e 24,9 ms no pior. Com as vilas: 61 FPS, 13,2 ms
  em média e 27,8 ms no pior. Numa janela de 2400×1080: 24,8 ms em média, e
  27,6 ms com a crônica aberta. Falta rodar num PC de verdade, com monitor.
- **O mapa aparecia de cabeça para baixo** até 30/12/2026, com as
  criaturas no lugar certo: elas pareciam andar no mar. Está corrigido, e o
  `ScreenTest` lê os pixels a cada pull request para não voltar.
- **A fluidez num celular de verdade.** As medidas daqui são de um PC sem
  placa de vídeo, e o emulador da CI também não tem uma. Eles provam que o
  jogo abre, responde e não cai, e que o trabalho por quadro diminuiu. Não
  provam quantos quadros por segundo um celular faz, se ele esquenta, quanto
  gasta de bateria, nem o tempo que a placa dele leva para pintar a tela.
  Por isso o jogo mede no próprio aparelho: toque na placa do ano, no alto, e
  a página "Números" diz quantos quadros por segundo ele faz ali.
- **O "quadro mais lento" da CI até a entrega 13 era a abertura do jogo**, e
  não um engasgo. A libGDX põe no primeiro quadro o tempo de montar o mundo, e
  no segundo o do primeiro desenho, que prepara a placa de vídeo. A abertura
  subiu quando o mapa ganhou arte de 8 pixels por tile, porque nove décimos
  dela são pintar o mapa. Os dois quadros agora ficam fora da medida, e a CI
  mostra a abertura à parte.
- **Encurtar a abertura: duas tentativas sem ganho.** Pintar o mapa em várias
  linhas de execução e pular a conta de borda onde não há borda. As duas
  aceleram a pintura com o Java aquecido, mas a abertura inteira continuou
  igual, dentro do ruído: uns 600 ms num PC de 4 núcleos e 650 com 2. No
  emulador, 986 ms com a pintura em paralelo. As duas foram desfeitas.
- **`CameraController.resize()` não tem teste.** A conta de matriz do
  libGDX exige biblioteca nativa, que não carrega nos testes.

<details>
<summary>A lista completa das 93 verificações do <code>SimSelfTest</code></summary>

- Todo o código, incluindo `render/` e os dois launchers, compila com
  `-Xlint:all` sem um único aviso.
- As 93 verificações de `SimSelfTest` passam. Mundo: determinismo por
  semente, sementes diferentes divergindo, todo tile com tipo válido,
  elevação sempre em [0,1], proporção terra/mar jogável em 6 sementes,
  presença de oceano profundo e de montanha, geração em 18 ms. Comida:
  mundo novo na capacidade, rebrota respeitando o teto, consumo limitado ao
  que existe, água sem comida. Pool: contagens coerentes, mil nascimentos
  em dez slots, remoção do meio sem perder ninguém, morte dupla ignorada.
  Facções: ids sequenciais, fundador nasce com um membro, join/leave
  corretos, extinção sem ir negativo, id inexistente lança exceção, a mesma
  semente fundando os mesmos nomes e as mesmas cores, sementes diferentes
  divergindo, nome parecendo nome e não índice, cores opacas e espalhadas
  pelo círculo de matiz, `nameOf`/`colorOf` recusando id inexistente.
  Território: sem dono nenhum antes da fundação, a terra só muda de dono
  quando uma vila muda, as vilas crescem com o reino.
  Dano: vida cai e a causa fica registrada, golpe fatal se anuncia e a
  vida para em zero, cadáver não morre duas vezes, dano não positivo
  ignorado, causa não vaza entre duas vidas do mesmo slot, criatura em
  terreno perigoso definha e morre, criatura em terreno normal não, só o
  oceano profundo é perigoso, golpe do jogador fere quem está no tile,
  golpes repetidos matam pelo caminho de morte compartilhado, golpe em
  tile vazio e golpe fora do mundo não fazem nada nem estouram.
  Genética: herdabilidade medida em 5000 casais (inclinação 1,008 sem
  mutação, 1,001 com a mutação padrão), o esquema ingênuo
  `filho = hash(pai, mãe)` medido lado a lado e reprovado (0,020), todo
  bloco do filho vindo inteiro de um dos pais por moeda justa, mesmo par e
  mesmo estado de `Rng` dando o mesmo filho bit a bit, genes do mesmo bloco
  descorrelacionados, e traço aditivo concentrado no meio da faixa.
  Fundação de reinos: o mundo funda o número pedido de facções e não uma
  por fundador, ninguém nasce sem facção, a soma dos membros bate com a
  população, os reinos saem contíguos (mais de 80% com o vizinho mais
  próximo na mesma facção) e a mesma semente funda os mesmos reinos nos
  mesmos lugares.
  Simulação: mesma semente com a mesma história criatura por criatura
  (facção incluída), ninguém saindo do mundo nem pisando na água, fome e
  vida sempre em [0,1], passo gigante cortado, comida caindo com o
  pastoreio, toda facção nova nascida de outra, todo dono de
  território é uma facção que existe, território nunca reivindica água,
  mundo gerado normal sem nenhuma morte por dano de terreno.

- A saída visual do mundo foi conferida no `WorldPreview`: mapas em várias
  sementes, com continentes, cordilheiras com neve no cume, litoral e
  calota polar.

</details>
