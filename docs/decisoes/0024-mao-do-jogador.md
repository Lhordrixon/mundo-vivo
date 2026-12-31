# 0024 — A mão do jogador: pincel, borracha, guerra, leis e mundos salvos

**Problema.** O jogador só sabia acrescentar e destruir. Um erro de pincel não
tinha volta, a guerra e a paz só aconteciam sozinhas, e as regras do mundo eram
fixas. Criar outro mundo apagava o anterior.

**Decisão.**

- **Pincel de quatro tamanhos:** 1, 5, 9 e 15 tiles. O botão dele só aparece
  com um poder de arrastar na mão.
- **Três jeitos de apagar.** A borracha devolve o chão do começo do mundo. A de
  construção tira casa, moinho e lavoura, sem ferir ninguém. A de vida tira
  gente e bicho; com o pincel de 1, só quem foi tocado.
- **Guerra e paz.** Toca-se num reino e depois no outro. A guerra pedida segue
  as mesmas regras das outras: precisa de gente e de caminho a pé. A paz
  imposta dura 150 anos do mundo, o que dá cinco minutos.
- **Nove leis no menu,** cada uma com uma frase que diz o que acontece agora.
- **Seis mundos salvos.** Criar outro ocupa um lugar vazio. O último apagado
  pode voltar.

**Por que a borracha volta ao começo do mundo, e não a um campo liso?** Porque
assim ela serve para desfazer. Guardamos só os tiles que mudaram. Um mundo
salvo antes desta versão não tem essa memória: nele, o começo é o momento em
que foi aberto pela primeira vez.

**Por que derrubar não deixa ruína?** Ruína chama a vila de volta. Quem apaga
quer o lugar vazio.

**Quem fez vai escrito.** A crônica diz "você mandou", "por sua mão" e "um
tornado seu". Mudar uma lei também entra nela, porque explica o que vem depois.

**Desastres sozinhos.** Com as leis, já dá para desligá-los. Então a natureza
passou a agir por conta própria, em média uma vez a cada dez minutos, e nunca
nos cinco primeiros. O tornado vem em campo aberto, o terremoto perto de
montanha, e o vulcão nasce longe das vilas. A régua, escrita antes de medir:
ficam ligados se a população mudar até 5% e nenhum mundo se extinguir.

Dezesseis sementes que não usamos para ajustar, 60 minutos cada:

| | Sem desastres | Com desastres |
|---|---|---|
| População média | 440 | 436 |
| Menor população depois dos 10 minutos | 283 | 280 |
| Reinos no fim | 5,8 | 5,4 |
| Mortes de fome por hora | 799 | 785 |
| Mundos extintos | 0 | 0 |

**O que cada lei faz com o mundo.** Três sementes, 40 minutos, uma mudança por
vez. Sem mexer em nada, estas três têm 320 pessoas em média:

| Lei mudada | População média | O que se vê |
|---|---|---|
| Fome desligada | 2.700 | enche até o limite de 3.000 pessoas |
| Velhice desligada | 840 | muito mais gente, e treze vezes mais mortes de fome |
| Guerra desligada | 400 | ninguém morre em luta |
| Revoltas desligadas | 330 | quase igual |
| Alianças desligadas | 320 | quase igual |
| Vilas novas desligadas | 100 | reinos de uma vila só, e alguns somem |
| Filhotes desligados | 360 | os bichos acabam |
| Mata depressa | 620 | quase o dobro de gente |
| Mata devagar | 160 | povos pequenos, mas vivos |
| Mata parada | 70 | o mundo se extingue |

**O erro que a medição pegou.** Na primeira versão, desligar a fome só a fazia
parar de subir. Esperávamos um mundo cheio. As três sementes se extinguiram:
quem nascia com fome demais para ter filhos ficava assim para sempre. Agora,
sem a lei, a fome passa.

**Quanto custa.** Com 3.000 pessoas, um passo leva 1,3 ms no PC, contra 0,2 ms
do mundo comum. Num celular fraco, em 5 vezes, isso pode engasgar. Não medimos.

**Salvar de tempos em tempos.** Copiar o mundo leva de 12 a 30 ms no PC, o que
pode custar um quadro ou dois. Por isso o jogo espera 90 segundos e aproveita a
primeira pausa ou página aberta. Aos cinco minutos, salva de qualquer jeito. A
gravação do arquivo acontece fora do desenho.
