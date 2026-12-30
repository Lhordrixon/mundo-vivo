# 0018 — Natureza viva

**Problema.** A árvore do mapa era só desenho: ninguém a contava, ela não
crescia e não acabava. E não havia bicho nenhum. O mundo fora das vilas não
tinha vida própria.

**Decisão.** O que se vê no mato existe na simulação.

- **Uma coisa por tile**, em `FloraMap`: árvore, arbusto, pedra ou minério.
  Árvore e arbusto brotam, crescem e voltam. Pedra e minério não voltam.
- **Cada tile tem uma vocação** fixa, sorteada pela semente do mundo. Por isso
  a mata tem miolo e clareira, e continua tendo depois de horas.
- **A semente vem de perto.** Um corte se fecha da borda para o meio.
- **Fruta é comida.** Quem tem fome colhe o arbusto maduro a até 4 tiles.
- **Cervo e lobo são criaturas**, com genoma, fome e velhice, mas moram num
  pool à parte (`Wildlife`). Quem conta gente, vila ou guerra não os vê.
- **O cervo** pasta o mesmo capim que a gente come, anda em bando e foge.
- **O lobo** caça cervo e evita vila. Só ataca gente quando passa muita fome e
  não acha cervo, e aí os adultos em volta batem nele.
- **Mundo salvo antes disto** ganha mata e bichos ao abrir. Um sorteador à
  parte cuida disso.

**Experimentos que falharam.**

| Tentativa | O que aconteceu | Causa | Correção |
|---|---|---|---|
| Lobo indiferente a gente | Cervos encheram o limite, lobos sumiram | Quem passava matava o lobo | O lobo foge de gente, até a fome apertar |
| Alcateia com pouco espaço | Quase tantos lobos quanto cervos | Nasciam lobos demais no mesmo lugar | Uma alcateia para cada 28 tiles |
| Alcateia em lugar sorteado | Em 1 de 8 mundos os lobos sumiram em 7 minutos | Começavam longe da caça | Começam perto de um bando |
| Limite de árvores por vizinhança | As clareiras se enchiam: 20% mais árvores em uma hora | O limite arredondava para cima | Vocação fixa por tile |

**Medição.** Uma hora de mundo, em 16 sementes que não serviram para o ajuste:

| | Sem bichos | Com bichos |
|---|---|---|
| População média | 429 | 401 |
| Mundos com cervos e lobos vivos no fim | — | 16 de 16 |
| Gente morta por lobo, por hora | 0 | de 1 a 84 |

Essa tabela é de antes da última mudança, que barateou a busca do lobo. Com
ela, as 8 sementes do ajuste foram repetidas: cervos e lobos vivos nas 8, e
população média de 420.

- Os cervos ficam mais rápidos com as gerações, em todas as sementes medidas:
  de cerca de 2,2 para 2,3 tiles por segundo. Ninguém programou isso.
- A mata deixada em paz fica de 91% a 93% ocupada. Um corte grande volta na
  borda em uns 15 minutos, e no meio em uns 30.
- O passo da simulação custa cerca de 40 µs a mais no PC, com 470 bichos.

**O que não se sabe.** Num ajuste intermediário, a gente de um mundo (semente
2026) caiu de 383 para 4 pessoas em uma hora. A causa não foi achada. Não se
repetiu nas medições seguintes, com ou sem bichos.

**Limites.** Ninguém corta árvore nem quebra pedra ainda; só a casa nova
derruba o que há no quintal. E tocar num bicho não abre página dele.

**Estado.** Em vigor.
