# Entrega 23 — o que as entregas 14 a 22 ensinaram

31/12/2026. Só relatório; nenhum código mudou por causa dele.
O jogo: [baixar o APK](https://github.com/Lhordrixon/mundo-vivo/releases/download/ultima-versao/mundo-vivo.apk).
Um relato anterior trazia o link errado; este é o certo.

## O que entrou

| Entrega | Para quem joga |
|---|---|
| 14, [PR 45](https://github.com/Lhordrixon/mundo-vivo/pull/45) | Gente com nome, família e história |
| 15, [PR 46](https://github.com/Lhordrixon/mundo-vivo/pull/46) | Estações, noite, chuva e neve |
| 16, [PR 47](https://github.com/Lhordrixon/mundo-vivo/pull/47) | Meteoro, tornado, terremoto, vulcão e ruínas |
| 17, [PR 48](https://github.com/Lhordrixon/mundo-vivo/pull/48) | Leis, mundos salvos, borracha, guerra e paz a pedido |
| 18, [PR 49](https://github.com/Lhordrixon/mundo-vivo/pull/49) | Dois povos com jeito próprio |
| 19, [PR 50](https://github.com/Lhordrixon/mundo-vivo/pull/50) e [PR 51](https://github.com/Lhordrixon/mundo-vivo/pull/51) | Som, e a medida dele |
| 20, [PR 52](https://github.com/Lhordrixon/mundo-vivo/pull/52) | Quem perde a vila foge; partidas que se comparam |
| 21, [PR 53](https://github.com/Lhordrixon/mundo-vivo/pull/53) | Rio em rede, barragem e moinho de roda |
| 22, [PR 54](https://github.com/Lhordrixon/mundo-vivo/pull/54) | Viagens, estrada, marca da cheia e o que cada vila conta |

O porquê de cada uma está nas [decisões 0021 a 0029](../decisoes/README.md).

## As duas perguntas que estavam abertas

- **Por que o reino fraco sumia antes da paz.** O exército do atacante
  cresceu (de 9,6 para 20,9 soldados), e a vila cercada chamava gente para
  defender até a última pessoa. Agora quem perde a vila foge. O reino fraco
  some em 0 de 40 mundos. A conta de 9 era de reinos do mesmo povo; com povos
  diferentes, que é o que o mundo tem, eram 33.
- **As sementes antigas das ruínas.** A regra não estava mesmo pronta. Com ela
  corrigida, as antigas e as novas passam em 3 de 3, com oito pessoas postas
  entre as ruínas. Sem essa ajuda, a vila volta em 78 de 90 mundos.

## O que a cadeia da água ensinou

1. **Funciona de ponta a ponta.** Barragem, roda parada, grão levado a outra
   vila, estrada, e a história que liga tudo pela causa.
2. **Sem o jogador, a água quase não pesa.** Em 32 mundos de uma hora, uma
   roda parou por falta de água em só 2. A nascente dá o mesmo o ano todo.
3. **O que mais mudou o mundo foi a viagem, e não a água.** Por hora: 35
   mudanças de família, 21 acordos de troca e 19 estradas. As mortes por fome
   caíram de 1.357 para 1.289.
4. **Toda causa nova achou erro velho.** Obrigar a crônica a dizer por quê
   revelou vilas que não deixavam ninguém sair e rodas que paravam "à toa".

## Quanto custou

O mesmo mundo, no computador, antes da água (entrega 20) e agora. Média de duas
rodadas:

| | Antes | Agora |
|---|---|---|
| Quadro a 1 vez | 1,18 ms | 1,17 ms |
| Quadro a 2 vezes | 1,55 ms | 1,68 ms |
| Quadro a 5 vezes | 2,52 ms | 2,82 ms |
| Memória | 18,8 MB | 25,5 MB |
| Salvar | 15 ms | 15 ms |
| Tamanho do save | 1.624 KB | 1.648 KB |

Parte da alta a 5 vezes é gente: o mundo de agora tinha 586 pessoas, contra
553. A memória foi o que mais piorou: 4,2 MB da água e 2,6 MB das viagens.

No emulador, a última leitura: abre em 1,7 segundo, 49 quadros por segundo,
o mais lento em 103 ms. A máquina muda a cada vez (já deu de 34 a 58
quadros), então só diferença grande quer dizer algo.

## O que piorou

- Vilas tomadas por hora subiram de 45 para 52 na entrega 20; agora são 50.
- Fome e luta matam mais desde a entrega 18, dos dois povos. A fome já caiu
  em parte.
- Memória, como acima.

## Os três assuntos seguintes

A fila já tem cinco entregas marcadas, da 24 à 28. Pelo que a medida mostra, eu poria
na frente:

1. **Ofício e ferramenta (M09).** Só 5% dos adultos têm ferro, e só comida
   viaja. É o que falta para uma vila precisar da outra.
2. **O aliado que chega tarde (M16).** O caminho a pé já existe, e hoje o aliado só
   ajuda quem está ao lado.
3. **A carga com dono (M10).** Estrada, ponte e viagem já existem; falta o que
   levar além de comida.

E uma proposta fora da lista: **a nascente seguir a chuva, a seca e a neve**.
Sem isso, a água só tem história quando o jogador mexe nela.

## O que ninguém testou

- O jogo num celular de verdade, desde o começo.
- Os sons: foram medidos, e ninguém os ouviu.

## Limites que ficam

Não há música. A lealdade de uma vila não olha o povo dela. A estação é a mesma no mapa inteiro.
