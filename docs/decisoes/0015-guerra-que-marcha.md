# 0015 — Guerra que marcha

**Problema.** Vila tomada era rara e quase sempre por acaso: dois reinos se
encostavam, brigavam, e às vezes sobrava gente em volta de uma vila. Nenhum
reino queria nada.

**Decisão.** Uma vez por segundo, um quinto dos reinos olha para si. Com um
motivo no mundo e força para isso, o reino escolhe uma vila, junta gente e
marcha.

| Motivo, nesta ordem | O que é medido |
|---|---|
| Vingança | mortos em luta contra aquele vizinho (1 cada) e vilas perdidas para ele (6 cada), somando 5 ou mais; perde 1 a cada 40 segundos |
| Fome | ao menos 3 mortos de fome há pouco, e 4% do reino |
| Terra | 45 pessoas ou mais para cada mil tiles |
| Força | ao menos 2,5 vezes a gente do vizinho |

- **O alvo** é a vila inimiga mais perto e menos defendida, a até 75 passos
  **a pé**. Sem caminho, não há marcha.
- **O exército** é de 7 a 26 pessoas, seis a mais que os defensores, e nunca
  passa de 45% dos adultos. Se não houver gente para isso, o reino espera.
- **A marcha** junta gente por até 30 segundos e segue por até 2 minutos.
  Cada soldado desce um campo de distâncias a pé até o destino. Soldado com
  fome para, come e volta.
- **A defesa.** A vila que vê o exército a 18 passos chama quem é dela e está
  por perto.
- **A tomada** é a mesma do cerco: 12 segundos com mais inimigos que
  defensores. Não há um segundo jeito de a terra mudar de dono.
- **A paz tem causa.** A vila foi tomada, o exército perdeu mais de 60%, a
  marcha demorou, ou o alvo já não existe. Vem então uma trégua de 90
  segundos, em que os dois reinos não se ferem, e um descanso de 2 a 3
  minutos, mais 20 segundos por vila.
- **Nada disso sorteia.** A mesma semente conta a mesma guerra.

**Medição.** Oito sementes, uma hora de mundo cada:

| Por hora de mundo | Antes | Depois |
|---|---|---|
| Vilas tomadas | 5,9 | 12,1 |
| Marchas | 0 | 15,2 |
| Marchas que recuam | — | 7,8 |
| População média | 503 | 511 |
| Reinos vivos aos 20 minutos, de 32 | 23 | 22 |
| Reinos vivos em 60 minutos, de 32 | 20 | 17 |
| Mundos com um reino só em 60 minutos, de 8 | 0 | 1 |

O mundo que ficou com um reino só chegou a isso entre 20 e 30 minutos. A
divisa continua parada enquanto nenhuma vila muda, porque a regra da terra é
a mesma ([0013](0013-vilas-seguram-a-terra.md)).

**O que falhou primeiro.**
- *Primeira versão:* 18,4 vilas tomadas por hora, e em três das oito
  sementes um reino só engoliu o mapa. A fome bastava como motivo o tempo
  todo, e quem ganhava emendava uma guerra na outra.
- *Segunda:* a fome passou a contar pelo tamanho do reino, e o descanso
  passou a crescer com o número de vilas. Caiu para 12,1 por hora, mas dois
  mundos ainda acabavam com um reino só.
- *Terceira, a atual:* a hipótese era que a vila caía sem que os donos
  soubessem. Com a defesa chamando gente, sobrou um mundo.

**O que ficou aberto aqui.** Os reinos só diminuíam: nenhum nascia depois do
começo, a não ser pela mão do jogador. Isso mudou na
[0016](0016-reinos-que-nascem-e-acabam.md), que também tem os números de
hoje.

**Alternativas.**
- Sortear quando atacar: daria guerra sem motivo, e a crônica teria de
  inventar um.
- Um caminho por soldado: custa uma busca para cada um, e o exército se
  espalharia.
- Teletransportar ou tomar a vila por conta: seria rápido, e ninguém
  entenderia o que viu.

**Consequências.**
- O save passa à versão 6. Mundos das versões 1 a 5 abrem em paz, e há um
  gravado por cada código antigo nos testes.
- `Relations` responde se dois reinos se ferem. Combate e cerco perguntam a
  ela.
- A demora como fim de marcha não aconteceu nenhuma vez nas oito horas
  medidas. A regra fica como trava, para um exército preso não marchar para
  sempre.

**Estado.** Em vigor.
