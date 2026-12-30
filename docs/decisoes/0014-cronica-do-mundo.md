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
| Vila que acaba | sem moradores, raio, ou o chão que mudou |
| Terra tomada | a vila que deixou de segurá-la |
| Guerra | a primeira morte, com quem morreu e quem matou |
| Paz | dois minutos sem mortes em luta, e os mortos de cada lado |
| Reino que surge ou cai | o fundador, ou a última pessoa e do que morreu |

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

**O que é guerra, aqui.** Ninguém declara guerra neste jogo: a gente briga
quando se encontra. A crônica chama de guerra quando dois reinos somam três
mortes em luta sem dois minutos de sossego entre elas. É uma leitura do que
houve, não uma intenção de alguém.

**Medição.** Quatro sementes, 20 minutos: de 81 a 104 linhas de história e
de 3.613 a 5.916 de vidas. Nesse ritmo, o caderno das vidas lembra uns 20
minutos, e o da história, umas 6 horas.

**Alternativas.**
- Guardar o texto pronto: ocuparia bem mais, e uma frase mal escrita
  ficaria salva para sempre.
- Guardar tudo, sem limite: o save cresceria até não caber no celular.
- Guardar os pais em cada criatura: perderia quem já morreu.

**Consequências.**
- O save passa à versão 4 e cresce de uns 590 KB para 690 a 840 KB. Mundos
  das versões 1 a 3 abrem, e a crônica deles começa em branco.
- Um fato novo entra no fim de `Chronicle.Kind`; uma causa nova, no fim de
  `Chronicle.Cause`, e sobe `WorldSave.VERSION`.
- Dois nomes iguais podem existir ao mesmo tempo: são 4.704 nomes.
- O lugar de um fato longe de vila é o chão de hoje. Se alguém pintou por
  cima depois, a frase diz o terreno novo.

**Estado.** Em vigor.
