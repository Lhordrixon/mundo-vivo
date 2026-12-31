# 0025 — Povos diferentes: casa, arco, ferro e estranhamento

**Problema.** Orelhudos e chifrudos só se distinguiam no desenho. Moravam nas
mesmas casas, trabalhavam igual e lutavam igual. E os reinos nasciam
misturados, então nenhum tinha a cara de um povo.

**Decisão.**

| | Orelhudos | Chifrudos |
|---|---|---|
| Casa grande | alta, de madeira; pega fogo | baixa, de pedra; não pega |
| Quintal | derruba só a árvore que atrapalha, e planta outra no lugar da que corta | abre espaço em volta |
| Trabalho | cortam lenha e plantam uma vez e meia mais depressa | quebram pedra e constroem uma vez e meia mais depressa |
| Luta | arco: fere a até 5 tiles; de perto bate menos | clava: de perto bate mais e aguenta mais |

- **Cada reino nasce de um povo só,** um sim e outro não. Assim os dois povos
  sempre começam no mundo. Quem toma uma vila fica com as casas que achou.
- **Ferro.** A vila que acha minério ergue uma forja. Quem leva ferro trabalha
  um quarto mais depressa, bate mais e aguenta mais. Quem mata toma o ferro de
  quem morreu. Quem morre em casa o devolve ao depósito.
- **Povos se estranham.** Sem guerra, gente do mesmo povo passa uma pela outra
  em paz. Gente de povos diferentes briga ao se encontrar. O rancor entre eles
  vira guerra mais cedo, e aliança só sai com o dobro do motivo. Uma lei no
  menu desliga isso.

**A flecha é de verdade.** Ela voa até onde o alvo estava quando saiu do arco.
Quem anda escapa, e quem está parado leva. Só há flecha entre reinos em
guerra. O chifrudo ferido de longe vai atrás de quem atirou.

## O que medimos

Dezesseis sementes, 60 minutos cada:

| | Antes | Agora |
|---|---|---|
| População média | 436 | 586 |
| Menor população depois dos 10 minutos | 280 | 450 |
| Reinos no fim | 5,4 | 9,0 |
| Mortes em luta por hora | 641 | 959 |
| Mortes de fome por hora | 785 | 1.295 |
| Mundos extintos | 0 | 0 |

**Por que há mais gente?** Testamos uma mudança por vez. Com fundadores
misturados, a população volta a 457. Com todos trabalhando igual, fica em 565.
Então a causa é o reino de um povo só: ninguém tem filho com outro povo, e
agora todo vizinho serve de par.

Tentamos frear, aumentando a espera entre filhos de 55 para 65 segundos. A
população caiu quase à metade. Desfizemos: preferimos o mundo mais cheio.

**Um povo é mais forte que o outro?** No fim da hora, 61% da gente era de
orelhudos. Para separar o povo do lugar onde ele nasce, repetimos as mesmas
sementes com os dois trocados de lugar:

| | Parte dos orelhudos | Mundos em que um povo quase some |
|---|---|---|
| Como nasce | 61% | 6 de 16 |
| Trocados de lugar | 51% | 5 de 16 |
| Orelhudos sem mão boa para lenha e lavoura | 51% | 4 de 16 |
| Antes desta entrega | 47% | 5 de 16 |

O jeito do povo dá uns 6 pontos aos orelhudos, e o resto é o lugar. Deixamos
assim: a diferença é pequena, e qual povo vence muda de um mundo para outro.
"Quase some" quer dizer menos de 10% da gente.

## O que falhou no caminho

- **Quase ninguém tinha ferro.** Eram 2% dos adultos. Os veios ficam na beira
  da montanha, e a gente só ia aonde dava para pisar. Agora ela trabalha ao
  lado do veio, e o número foi a 5%. Ainda é pouco: só um terço das vilas tem
  minério perto, e poucas juntam pedra para a forja.
- **O balão tapava o arco.** Quem atirava estava, ao mesmo tempo, pensando na
  lenha. Agora o balão some enquanto a pessoa luta.
- **Reino sem ninguém aparecia no mapa como "(0)".** A terra ainda é dele até
  as casas caírem. Agora o nome diz "sem ninguém".

**Custo.** O quadro ficou igual, dentro do ruído da medida. Um passo de vida
foi de 186 para uns 240 µs no PC, quase na proporção da gente a mais.

**Mundos antigos.** Um mundo salvo antes disto abre. As casas ficam sendo do
povo que mora nelas, então uma vila de orelhudos amanhece de madeira.

**Alternativas.** Dar a cada povo só números diferentes, sem casa nem arma
próprias: ninguém veria. Proibir povos de se unirem: tiraria a aliança contra
um inimigo comum, que é das melhores histórias da crônica.
