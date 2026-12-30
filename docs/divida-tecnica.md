# Dívida técnica

Só o que está em aberto: o que já se sabe que está incompleto, lento ou
provisório. Está escrito aqui de propósito, para não virar surpresa.

**Em resumo:** o jogo funciona, com quatro tipos de pendência. Há um bug
que ainda não acontece em jogo normal. Há código lento que só pesa com
muitas criaturas. Há código pronto que ainda não aparece na tela. E há
propostas de mudança estrutural que esperam aprovação.

> [!TIP]
> Procurando algo para fazer? Os itens marcados como **bom para começar**
> são pequenos, isolados e fáceis de testar.

---

## Que bugs conhecidos existem?

### 🔴 problema conhecido — reproduzir com uma criatura sem reino quebra o jogo

Se um dos pais não tiver reino (`factionId == -1`), o filho pode herdar o
`-1`. Aí `FactionRegistry.join(-1)` lança `IndexOutOfBoundsException`.

- **Onde:** `Simulation.reproduce`, na linha `factions.join(childFaction)`.
  A morte tem o mesmo problema: `Simulation.die` chama
  `factions.leave(c.factionId)`, e `leave(-1)` também lança a exceção.
- **Quando acontece:** ainda não, em jogo normal. Todo fundador recebe
  reino, e todo filho herda um válido.
- **Quando vai acontecer:** no dia em que algo criar uma criatura sem
  reino. Um poder de "criar criatura", por exemplo.

---

## O que fica lento com muita criatura?

- **A busca de inimigos compara cada criatura com todas as outras.** Com
  288 criaturas, um passo custa 0,165 ms. Com o pool cheio (2.999), custa
  **8,9 ms**, mais da metade de um quadro. O conserto é guardar as
  criaturas numa grade por região. O lugar é `Simulation.hostileNeighbours`.
- **A busca por parceiro também percorre todas as criaturas.** Hoje é
  barato, porque só quem procura parceiro faz a busca. A mesma grade
  resolveria. O lugar é `Simulation.resolveMate`.
- **A rebrota de comida percorre o mapa inteiro a cada passo.** São 49 mil
  tiles por passo. Daria para crescer uma fatia do mapa por quadro, com o
  `dt` multiplicado.
- **O território percorre o mundo inteiro**, uma vez por segundo, mesmo
  sem ninguém ter se mexido. A mesma correção da rebrota serviria:
  atualizar uma fatia por vez.
- **Mudar um tile refaz as cópias reduzidas do mapa todo.** O repinte é só
  da vizinhança, mas as cópias que a tela usa de longe são refeitas
  inteiras: cerca de 7 ms por quadro com mudança, no PC sem placa de vídeo.
  Só pesa enquanto alguém pinta terreno. Falta medir num celular.

---

## O que está pronto mas ainda não aparece?

- 🔵 **O tamanho da criatura.** `Creature.size` sai do genoma, como os
  outros traços, mas nada o lê. O uso natural seria no combate ou na
  comida. **Bom para começar.**
- 🔵 **O território não muda o comportamento de ninguém.** Cada reino
  guarda e perde a sua terra, mas ninguém marcha para tomar a do vizinho.
  As criaturas brigam por proximidade, não por território.
- 🔵 **O dano de terreno.** Funciona e tem teste, mas nada muda o chão
  debaixo de uma criatura durante o jogo. Espera um poder ou um desastre.
  Enquanto isso, custa uma consulta de tile por criatura por passo.
- 🔵 **Edição de terreno.** `World.setTile`, `WorldRenderer.tileChanged` e
  `FoodMap.retile` existem, mas nenhum código de jogo os chama.

---

## O que é simplificação provisória?

- **Criaturas andam em linha reta.** Não há busca de caminho. Se o
  próximo passo cairia na água, a criatura escolhe outro destino. Contornar
  uma baía pode demorar. O território não resolve isso: ele só decide de
  quem é cada tile, não guia ninguém.
- **O limite do pool não segura a população de forma saudável.** Batendo
  no limite, param os nascimentos, mas não as mortes. Medido: com o limite
  em 250, a população de uma semente que normalmente vive foi a zero. O
  limite existe por memória; quem deve limitar é a comida.
- **O filho de pais de reinos diferentes tira o reino na moeda.**
  Funciona porque é raro: vizinhos tendem a ser parentes. Com guerra de
  verdade, talvez esse casal nem devesse existir.
- **Temperatura e umidade são descartadas depois de gerar o mundo.** Só a
  altura fica guardada. Crescimento de vegetação ou migração por estação
  vão precisar delas.

---

## E no app Android?

- **O mundo só é salvo quando o app sai da frente.** Se o jogo travar no
  meio, volta o último save. A correção é salvar também de tempos em
  tempos, sem engasgar o quadro.
- **O toque longo não faz nada.** `CameraController.onLongPress` existe e
  tem teste, mas ninguém o usa desde que "Mundo novo" virou botão. Está
  livre para um poder.
- **O `minifyEnabled` está desligado na versão final.** As regras do
  ProGuard existem, mas ligar sem testar quebra o app ao abrir, não ao
  compilar.
- **O ícone é provisório.** Um desenho vetorial simples, sem identidade.

---

## Que mudanças estruturais estão propostas?

Nenhuma destas está aprovada. Refatoração estrutural só entra com a
aprovação do dono do projeto, e só se deixar a arquitetura mais
verdadeira, não só mais bonita.

| Proposta | Benefício | Custo |
|---|---|---|
| **Dividir `Simulation.java`** (869 linhas) em partes por assunto | arquivos menores; cada domínio com um lugar óbvio | mexe no arquivo mais central; risco de quebrar a ordem do passo, que decide a quem se credita cada morte |
| **Criar os pacotes `combat` e `player`** | combate e jogador passam a ter pacote, como os outros domínios | exige expor partes internas de `Simulation` (pool, reinos, `die()`); hoje `hostileNeighbours` e `strikeAt` somam cerca de 45 linhas |
| **Quebrar o ciclo `creature` ⇄ `genetics`** | dependências em uma direção só; `genetics` testável sem `creature` | `Phenotype` teria de devolver valores em vez de escrever na criatura, ou mudar de pacote; o ciclo hoje não causa bug |
| **Aposentar `tools/SimSelfTest`** | uma suíte de testes só, sem duplicação com o JUnit | perde o único jeito de testar sem Gradle e sem internet; as 95 verificações teriam de ser conferidas contra o JUnit antes |

---

## O que vem depois?

1. **Medir o FPS num celular.** No PC, com tela virtual, já foi medido:
   veja [verificação](verificacao.md).
2. **Dar poderes ao jogador** (itens 137 a 180 do roadmap). Criar
   uma criatura esbarra antes no bug da criatura sem reino.
