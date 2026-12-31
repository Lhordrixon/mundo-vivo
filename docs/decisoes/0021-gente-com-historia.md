# 0021 — Gente com história: família, rei, lealdade e bandeira

**Problema.** As pessoas já tinham nome, mas não família: a página dizia só
quantos filhos. Os reinos não tinham quem mandasse, a capital mudava sempre
que outra vila crescia mais, e uma revolta chegava sem aviso.

**Decisão.**

- **Cada pessoa sabe de quem nasceu.** A página mostra pais, avós, irmãos e
  filhos, e um toque num nome abre a página dele, viva ou não. Mostra também o
  que o reino passou enquanto a pessoa vivia.
- **Um rei é uma pessoa comum com a coroa.** Come, trabalha, luta e morre como
  os outros, e a coroa aparece na cabeça dele.
- **Três notas, de 1 a 10, saem do genoma**, então filho puxa aos pais. Cada
  uma muda uma regra:

| Nota | O que muda, por ponto acima ou abaixo do meio |
|---|---|
| Liderança | 3 de lealdade em toda vila |
| Diplomacia | 8% na mágoa que o reino aguenta antes de se vingar, e na facilidade de achar aliado |
| Guerra | 3,5% no dano que o reino leva em luta |

- **Herda o filho adulto mais novo;** sem ele, o irmão adulto mais novo; sem
  irmão, um filho ainda criança. Sem família, reina quem melhor lidera na
  capital, e começa outra casa.
- **A capital fica onde está** até ser tomada ou acabar.
- **Cada vila tem uma lealdade, de 0 a 100.** Tiram dela a fome, os soldados
  que não voltaram, a distância da capital em reino grande e a coroa que mudou
  há pouco. Com 30 ou menos a vila rompe. É a mesma conta que já decidia as
  revoltas, agora à vista e somada: antes cada causa agia sozinha.
- **A bandeira junta oito faixas, dez emblemas e seis tintas.** Um toque nela,
  na página do reino, passa para a próxima. Está no nome do reino, na capital
  e na frente do exército. Quem vê mal as cores tem a faixa e o emblema.

**Por que o filho mais novo?** Aqui se tem filho cedo. O mais velho herdaria
já perto do fim da vida, e o reino trocaria de rei sem parar. É uma hipótese:
não medimos a outra ordem.

**Medição.** 16 sementes que não usamos para ajustar nada, 60 minutos cada,
contra a versão anterior:

| Por mundo | Antes | Agora |
|---|---|---|
| População média | 448 | 436 |
| Menor população, depois dos 10 min | 317 | 314 |
| Reinos vivos no fim | 5,6 | 5,7 |
| Reinos nascidos de outros | 4,6 | 5,2 |
| Desses, por distância | 0,4 | 1,7 |
| Vilas tomadas | 36 | 37 |

- Nenhum mundo acabou, nem antes nem agora.
- Por hora de mundo há 174 coroações: 139 de filho, 10 de irmão e 25 de
  estranho, contando a primeira de cada reino.
- Em 4 sementes, metade dos reinados passa de 53 anos.
- O passo foi de 153 para 167 microssegundos no PC, medindo quatro mundos ao
  mesmo tempo. O quadro custa o mesmo.

**O que falhou.** Uma prova com poderes ao acaso mostrou que um mundo salvo e
reaberto podia seguir um pouco diferente. O defeito era anterior: o reino que o
jogador cria entrava um passo adiantado na conta do tempo. A primeira suspeita,
a ordem dos bichos na grade de vizinhos, estava errada, e a mudança foi
desfeita. Depois do conserto, 300 reaberturas seguiram iguais.

**Limites.** Cultura não entra na lealdade, porque ainda não existe. Quem
morreu há muito tempo perde a página: a crônica guarda os últimos 6 mil
nascimentos e mortes. O jogador não escolhe o rei.
