# 0019 — Vila que trabalha

**Problema.** A vila só tinha casas, e elas surgiam prontas. Ninguém fazia
nada nela: a gente passeava em volta.

**Decisão.** O que se vê na vila é feito por alguém, e muda a vida de quem
mora ali.

- **As obras** ficam em `Works`: fogueira, depósito, lavouras e moinho, cada
  uma num tile, e o que a vila tem guardado.
- **O trabalho** fica em `Labour`. Um adulto sem fome pega uma tarefa perto:
  cortar, quebrar pedra, semear, colher ou construir. O que ele tira vai no
  ombro até o depósito, a pé. Se morre no caminho, a carga se perde.
- **A tenda vira casa** só com 6 de madeira e quem a construa, e a casa de
  madeira vira de pedra só com 6 de pedra. Antes contava só o número de casas.
- **A comida guardada** mata a fome de quem não acha capim. O moinho faz um
  grão virar duas porções; sem ele, uma.
- **A fogueira acesa** queima lenha e cura mais depressa quem está perto.
- **O caminho** é o chão que os pés gastaram, em `TrailMap`. Anda-se 20% mais
  depressa nele, e ele some se ninguém passa.
- **O balão** aparece por 2,5 segundos quando a pessoa muda do que faz.
- **Mundo salvo antes disto** abre com as casas como eram.

**Experimentos que falharam.** Medidos em 6 a 8 sementes, meia hora cada:

| Tentativa | O que aconteceu | Causa | Correção |
|---|---|---|---|
| 6 porções por colheita | A população chegou a cerca de mil | Comida demais | 1 por colheita |
| Roda em volta do fogo sempre | Mundos sem comida guardada iam acabando | A roda come todo o capim dali e ninguém fica saciado para ter filho | Só senta quem tem comida guardada |
| Trabalhar a qualquer hora | Nasciam poucos | O trabalho tomava o tempo de achar par | Perto de namorar, não se pega tarefa |
| Comer o capim antes do depósito | Metade da população | Não investigada | Desfeito |
| Desgaste do chão que some por igual | Quase todo o mapa virou caminho | Pouco uso bastava | Some em proporção ao gasto |
| Andar sem destino na vila | Só a praça se gastava | Cada um ia por um lado | Volta-se à própria casa, e o caminho batido atrai |

**Medição.** Uma hora de mundo, nas mesmas 16 sementes da
[decisão 0018](0018-natureza-viva.md), que não serviram para o ajuste:

| | Antes | Com trabalho |
|---|---|---|
| População média | 401 | 444 |
| Menor média entre os mundos | 146 | 269 |
| Mortos de fome por pessoa, por hora | 2,8 | 1,9 |
| Mundos com gente, cervos e lobos no fim | 16 de 16 | 16 de 16 |
| Custo do passo por 100 pessoas, no PC | 32 µs | 36 µs |

**O que piorou.**

- Num campo de teste com 60 contra 16 pessoas, a guerra acabava em paz em 37
  de 40 sementes. Agora são 31: nas outras 9 o reino fraco é extinto antes. A
  causa foi achada e corrigida depois, na [0027](0027-quem-perde-foge.md).
- Num campo fechado, onde ninguém tem filhos, uma multidão de 250 pessoas
  passa fome mais cedo e morre mais. A causa provável é que a lavoura e as
  casas tomam o lugar do capim. Isso não foi testado. No mundo gerado
  acontece o contrário, como mostra a tabela.

**Limites.** Minério não serve para nada. A pedra perto da vila acaba, e ela
não volta: muita casa fica de madeira. Ninguém caça cervo. Toda pessoa faz de
tudo, sem ofício.

**Estado.** Em vigor.
