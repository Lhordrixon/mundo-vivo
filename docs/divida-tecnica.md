# Dívida técnica

Só o que está em aberto: o que já se sabe que está incompleto, lento ou
provisório. Está escrito aqui de propósito, para não virar surpresa.

**Em resumo:** o jogo funciona, com três tipos de pendência. Há código
que pode pesar num celular fraco. Há código pronto que ainda não
aparece na tela. E há propostas de mudança estrutural que esperam aprovação.

> [!TIP]
> Procurando algo para fazer? Os itens marcados como **bom para começar**
> são pequenos, isolados e fáceis de testar.

---

## Que bugs conhecidos existem?

Nenhum em aberto que a gente conheça.

---

## O que fica lento com muita criatura?

- **A busca por parceiro percorre todas as criaturas.** É barato, porque só
  quem procura parceiro faz a busca: 2% do passo com 1.500 pessoas. O lugar é
  `Simulation.resolveMate`.
- **A rebrota de comida percorre o mapa inteiro a cada passo.** São 49 mil
  tiles por passo. Daria para crescer uma fatia do mapa por quadro, com o
  `dt` multiplicado.
- **Mudar um tile refaz as cópias reduzidas do mapa todo.** O repinte é só
  da vizinhança, mas as cópias que a tela usa de longe são refeitas
  inteiras: cerca de 7 ms por quadro com mudança, no PC sem placa de vídeo.
  Só pesa enquanto alguém pinta terreno. Num celular quem faz isso é a placa
  de vídeo, então este número não diz nada sobre ele. Falta medir lá antes de
  mexer.

- **A página aberta refaz todas as frases** uma vez por segundo, mesmo sem
  fato novo, e isso aloca texto. Pesa pouco e só com a página aberta. Se
  engasgar num celular, basta refazer quando `Chronicle.version()` mudar.

---

## O que está pronto mas ainda não aparece?

- 🔵 **O tamanho da criatura.** `Creature.size` sai do genoma, como os
  outros traços, mas nada o lê. O uso natural seria no combate ou na
  comida. **Bom para começar.**

---

## O que é simplificação provisória?

- **A lealdade não olha cultura.** Ela ainda não existe no jogo. Entram fome,
  guerra, distância, rei e coroa recente.
- **Quem não está em marcha anda em linha reta.** Só o exército segue um
  caminho. Se o próximo passo cairia na água, a criatura escolhe outro
  destino. Contornar
  uma baía pode demorar. O território não resolve isso: ele só decide de
  quem é cada tile, não guia ninguém.
- **O limite do pool não segura a população de forma saudável.** Batendo
  no limite, param os nascimentos, mas não as mortes. Medido: com o limite
  em 250, a população de uma semente que normalmente vive foi a zero. O
  limite existe por memória; quem deve limitar é a comida.
- **O filho de pais de reinos diferentes tira o reino na moeda.**
  Funciona porque é raro: vizinhos tendem a ser parentes. Com guerra de
  verdade, talvez esse casal nem devesse existir.
- **Ferro é raro, e a pedra perto da vila acaba.** Só um terço das vilas tem
  minério perto, e 7% dos adultos levam ferro. Sem pedra, as casas dos
  chifrudos param na de madeira, e a oficina para. Falta ir buscar longe, ou
  uma mina.
- **A ferramenta devolvida volta nova.** O depósito conta quantas há, e não
  quanto cada uma já gastou. Só volta a que ainda aguenta metade ou mais; a
  outra vai fora.
- **Uma falha de teste sem explicação.** Em 31/12/2026,
  `ChronicleTextTest.numbersAddUp` contou 520 pessoas onde havia 661, uma vez,
  no computador da medição. A conta passa por cada pessoa e só tem dois
  caminhos: pela lógica do código, não teria como errar. Repeti o teste 24
  vezes, e a conta 16 mil, e não voltou. Causa desconhecida.
- **Um teste preso a uma semente rara.** `TalesTest.thirstUpstreamStopsTheWheelAndIsToldOnce`
  precisa de uma roda parada por sede, e só uma semente em 40 chega a isso.
  Toda entrega que muda o mundo pode pedir outra. O certo é montar o caso à mão.
- **O fiador não perde nada.** Quem garante um tratado e não aparece segue
  garantindo os outros, sem ninguém desconfiar.
- **Só há um ofício.** Quem faz ferramenta aprende e ensina; lavrador,
  pedreiro e lenhador continuam sem mestre.
- **Ninguém caça cervo.** Só o lobo.
- **O raio não acende a mata.** Nem o do jogador nem um natural: tempestade
  não solta raio.
- **Quem mora na casa que cai não foge do terremoto.** Não há aviso, e a
  gente segue o que fazia.
- **O jogador não pinta rio.** Só o gerador abre, e a barragem desvia. Onde
  um pincel ou desastre tapa a foz inteira, a água para ali e a terra bebe.
- **Só comida viaja, e só entre amigos.** Pedra, madeira e minério não saem da
  vila, e reino neutro não troca nada.
- **Quem viaja não foge nem é assaltado de propósito.** Lobo e soldado o
  ferem como a qualquer um, mas ninguém desvia de uma guerra no caminho.
- **A estrada não some.** Nem quando as duas vilas acabam; só a borracha, uma
  obra ou um desastre a tira.
- **A nascente dá o mesmo o ano todo.** Chuva, seca e neve não mudam a vazão.
- **Um mundo aguenta 24 barragens.** Passou disso, é preciso derrubar uma.
- **A estação é a mesma no mapa inteiro**, sem o sul trocado com o norte, e
  o rio não congela.
- **Ninguém combate o fogo.** A gente foge e depois reconstrói.
- **Tocar num bicho não abre página dele.** O toque acha só gente e reino.
- **Duas vilas do mesmo reino podem ter o mesmo nome.** Os nomes saem de um
  número, e dois números podem dar o mesmo. Na página, elas se confundem.
- **Temperatura e umidade são descartadas depois de gerar o mundo.** Só a
  altura fica guardada. Crescimento de vegetação ou migração por estação
  vão precisar delas.

---

## E no app Android?

- **Uma falha no meio do jogo perde até cinco minutos.** É o maior tempo entre
  dois salvamentos. Salvar copia o mundo inteiro na memória entre dois
  quadros, e isso segura o jogo por um instante.
- **O toque longo não faz nada.** `CameraController.onLongPress` existe e
  tem teste, mas ninguém o usa desde que criar um mundo virou botão. Está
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
| **Criar os pacotes `combat` e `player`** | combate e jogador passam a ter pacote, como os outros domínios | exige expor partes internas de `Simulation` (pool, reinos, `die()`); o jogador já tem classe própria, `sim/PlayerPowers`, que pega o que precisa por quatro métodos internos |
| **Quebrar o ciclo `creature` ⇄ `genetics`** | dependências em uma direção só; `genetics` testável sem `creature` | `Phenotype` teria de devolver valores em vez de escrever na criatura, ou mudar de pacote; o ciclo hoje não causa bug |
| **Aposentar `tools/SimSelfTest`** | uma suíte de testes só, sem duplicação com o JUnit | perde o único jeito de testar sem Gradle e sem internet; as 95 verificações teriam de ser conferidas contra o JUnit antes |

---

## O que vem depois?

1. **Medir o FPS num celular.** O jogo já mostra o número na página
   "Números": veja [verificação](verificacao.md).
2. **Mais poderes para o jogador** (itens 137 a 180 do roadmap).
