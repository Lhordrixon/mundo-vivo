# 0023 — Força da natureza e ruínas

**Problema.** O jogador só tinha raio e fogo para mexer com o mundo. E uma casa
que caía sumia sem deixar marca, como se nunca tivesse existido.

**Decisão.**

- **Meteoro.** Leva 1,8 segundo para cair, com uma sombra que cresce no
  chão. Quem vê, corre. Ele abre uma cratera, acende o que há em volta e às
  vezes deixa minério.
- **Tornado.** Anda sozinho por 22 segundos. Arranca árvore, leva gente e bicho
  e derruba casa: tenda quase sempre, pedra quase nunca.
- **Terremoto.** Seis segundos. O contrário do tornado: a tenda aguenta, e a
  casa de pedra cai. O chão racha, e a casa que cai fere quem está encostado.
- **Vulcão.** Ergue uma montanha que solta lava por 26 segundos. A lava desce
  pelo ponto mais baixo, queima, acende a mata e esfria em pedra. Dois minutos
  depois a pedra vira terra boa. No mar, ela faz chão novo. A chuva a esfria na
  hora. O vulcão dorme de 7 a 15 minutos e acorda sozinho; um toque o acorda
  antes.
- **Chuva de cura.** Quatorze segundos que saram aos poucos gente e bicho.
- **Ruínas.** Casa de madeira ou pedra que cai deixa paredes quebradas por dez
  minutos. A vila constrói primeiro em cima delas e gasta metade do material
  até a casa voltar ao que era. Quem se junta entre as ruínas de uma vila morta
  a reergue com o nome antigo.

**Por que tornado e terremoto escolhem casas diferentes?** Se os dois
derrubassem tudo, seriam o mesmo botão com outro desenho. Assim o jogador pode
prever o que vai acontecer, e descobrir que casa melhor não é melhor em tudo.

**A crônica soma na mesma linha.** Um desastre escreve uma linha quando começa
e atualiza nela os mortos e as casas. Cada morte e cada vila que acaba apontam
para essa linha. O incêndio que a lava ou o meteoro acende diz isso, e não que
foi você.

**O que deixamos de fora.** Nenhum desastre vem sozinho, fora o vulcão que já
existe. Isso pede uma chave para ligar e desligar, que chega com as leis do
mundo. Nenhum clarão cobre a tela: faz mal a quem tem epilepsia
fotossensível. O terremoto treme pouco pelo mesmo cuidado, com o enjoo.

**Medição.** Dezesseis sementes que não usamos para ajustar, 60 minutos cada,
sem o jogador tocar em nada. Só as ruínas podem mudar o resultado:

| | Antes | Agora |
|---|---|---|
| População média | 447 | 440 |
| Menor população depois dos 10 minutos | 290 | 283 |
| Reinos no fim | 5,4 | 5,8 |
| Mortes de fome por hora | 833 | 799 |
| Mundos extintos | 0 | 0 |
| Um passo, com 4 mundos em paralelo | 177 µs | 185 µs |

A diferença na população é menor que a variação de uma semente para outra. No
PC, o custo de um quadro sem desastre não mudou.
