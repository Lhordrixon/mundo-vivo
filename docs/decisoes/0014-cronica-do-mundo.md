# 0014 — Crônica do mundo

**Problema.** O mundo vivia e morria sem deixar rastro. Quem olhava via um
reino sumir e não tinha como saber por quê.

**Decisão.** Tudo o que importa vira uma linha com quem, onde, quando, o
que houve e **por qual causa**. Quem escreve é o lugar onde o fato
acontece, na hora. A causa nunca é adivinhada depois.

| Fato | Causa anotada |
|---|---|
| Nascimento | os dois pais, ou o jogador |
| Morte | fome, velhice, luta (e o inimigo mais perto na hora), raio, água |
| Vila fundada | quantas pessoas viviam juntas ali |
| Vila tomada | cerco, com a terra que foi junto |
| Vila que esvazia | o último morador, e se ele morreu (de quê) ou foi embora |
| Vila que acaba | sem moradores, raio, ou o chão que mudou |
| Terra tomada | a vila que encolheu, acabou ou foi tomada |
| Guerra | o motivo de quem atacou, ou a primeira morte de uma briga |
| Marcha | o motivo, quantos partiram e, se recua, por quê |
| Paz | a vila tomada, o recuo, ou dois minutos sem mortes; e os mortos de cada lado |
| Reino que surge ou cai | o fundador, ou a última pessoa e do que morreu |

- **Um fato aponta para o que o provocou.** Cada linha tem número, e guarda
  o número da causa. Dá para seguir: alguém morre de velhice, a vila dele
  esvazia, as casas caem, o vizinho fica com a terra. Um nascimento aponta
  para o de um dos pais, até chegar a quem já estava aqui no começo.
- **Causa que ninguém mediu fica como desconhecida.** Nunca é inventada.
- **Números, não frases.** A crônica (`sim/faction/Chronicle`) guarda só
  números. As frases saem em `render/ChronicleText`, quando alguém lê.
- **Dois cadernos.** O das vidas guarda 6 mil linhas, e esquece as mais
  antigas. O da história guarda 2 mil. As somas por reino não se perdem.
- **A crônica só observa.** A simulação nunca a consulta para decidir. A
  mesma semente conta a mesma história com ou sem ela (conferido em duas).
- **Todo mundo tem nome.** Ele sai do número da pessoa e da semente, sem
  ocupar espaço no save. Dá para dizer o nome de quem já morreu.
- **Ler é tocar.** Sem poder na mão, tocar numa pessoa abre a vida dela; na
  terra de um reino, a do reino; no resto, a história do mundo.

**O que é guerra, aqui.** Há dois jeitos de começar. Um reino decide atacar
([0015](0015-guerra-que-marcha.md)), e a linha diz o motivo. Ou a gente briga
quando se encontra, e a crônica chama de guerra quando dois reinos somam três
mortes em luta sem dois minutos de sossego entre elas.

**Medição.** Em 20 minutos, um mundo escreve umas 120 linhas de história
(média de oito sementes) e de 3.613 a 5.916 de vidas (quatro sementes).
Nesse ritmo, o caderno das vidas lembra uns 20 minutos, e o da história,
umas 5 horas. As vilas nascem e somem por causa de gente: nas oito
sementes, 366 fundadas, 266 vezes alguma esvaziou, 114 acabaram e 12 foram
tomadas.

**O que falhou primeiro.** Na primeira versão, 90 de 97 trocas de terra
saíam sem causa (oito sementes, 20 minutos). A hipótese era que faltava
anotar quando a vila esvazia. Com isso anotado, as 97 têm causa, e os mundos
continuam iguais. De 266 vilas que esvaziaram, em 161 o último morador foi
embora; nas outras 105, ele morreu ali.

O teste segue cada corrente até a origem, em dois mundos de 15 minutos, e
compara com um observador que não lê a crônica: quem estava vivo e quantas
casas havia em cada segundo.

**Onde a corrente para.** Fome, velhice, cerco e gente reunida são origens:
a linha diz o que foi medido, sem apontar para um fato anterior. Um terreno
pintado que corta o caminho de uma vila até a terra dela, sem derrubar
casa, sai como causa desconhecida.

**Alternativas.**
- Guardar o texto pronto: ocuparia bem mais, e uma frase mal escrita
  ficaria salva para sempre.
- Guardar tudo, sem limite: o save cresceria até não caber no celular.
- Guardar os pais em cada criatura: perderia quem já morreu.

**Consequências.**
- O save passa à versão 5 e cresce de uns 590 KB para 700 a 890 KB. Mundos das
  versões 1 a 3 abrem, e a crônica deles começa em branco. Os da 4 abrem com
  a crônica que tinham, sem as ligações.
- Um fato novo entra no fim de `Chronicle.Kind`; uma causa nova, no fim de
  `Chronicle.Cause`, e sobe `WorldSave.VERSION`.
- Dois nomes iguais podem existir ao mesmo tempo: são 4.704 nomes.
- O lugar de um fato longe de vila é o chão de hoje. Se alguém pintou por
  cima depois, a frase diz o terreno novo.

**Estado.** Em vigor.
