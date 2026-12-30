# 0017 — A escala do mundo

**Problema.** Lado a lado com o que se espera de um jogo de deus, o mapa não
parecia um lugar. Uma pessoa era maior que uma árvore e quase do tamanho de
uma casa. No mapa inteiro, gente e casas paravam de encolher e viravam um
amontoado por cima do terreno.

**Hipótese.** A escala é a causa principal, mais que a cor ou o traço. Se for,
com a mesma arte e só o tamanho mudando, a diferença tem de aparecer.

**Experimento.** O mesmo mundo, no mesmo segundo e com a arte nova, em tela de
celular. A árvore tem de 14 a 27 pixels de altura nos três casos.

![Três escalas lado a lado, em três distâncias: perto, médio e mapa inteiro](../img/escala.png)

<sub>Colunas: A, B e C. Linhas: perto, médio e mapa inteiro.</sub>

| | A | B | C |
|---|---|---|---|
| Altura da pessoa, em pixels do mapa | 13 | 8 | 5 |
| Pessoa e casa param de encolher | como antes | quase nada | quase nada |
| Perto | tapa a casa | cabe na porta | não se vê a espécie |
| Mapa inteiro | amontoado | vilas e mata | vilas e mata |

**Decisão.** A escala B. A hipótese se confirmou: em A, com toda a arte nova, o
amontoado continua. C perde a orelha e o chifre, que dizem a espécie sem
depender de cor.

- **Tamanhos.** Pessoa 8, casa 13 a 17, árvore 14 a 27, prédio principal 30 a
  38 pixels. Um tile tem 8.
- **De longe** a pessoa vira um ponto. Quem diz onde há vida é a vila, a divisa
  e o nome do reino.
- **Atrás da copa** a pessoa aparece através dela: o mapa redesenha, meio
  transparente, só a árvore que está na frente de alguém.
- **Castelo é só da capital.** Vila grande tem uma casa de pedra com torre.
- **Cor do reino só em pano**: bandeira, cortina, faixa e roupa. Telhado tem
  cor de palha, tábua, barro ou ardósia.
- **A luz vem do alto, à esquerda**, e toda sombra cai para a direita.
- **Casa abre quintal.** Não há árvore nela, dos lados nem na frente.

**A beirada do mapa.** Num mundo novo a terra afunda antes do fim
(`WorldConfig.coastMargin`), e nenhum tile da beirada é terra. Um mundo salvo
antes disso não muda: em volta dele o desenho ganha uma faixa de praia e mar,
onde ninguém anda.

**Medição.** Uma hora de mundo nas 16 sementes de sempre, só com a costa nova:

| | Antes | Depois |
|---|---|---|
| População média, nas oito do ajuste | 451 | 425 |
| População média, nas oito de prova | 450 | 441 |
| Reinos vivos em 60 minutos, de 64 | 54 | 47 |
| Mundos com um reino só em 60 minutos, de 16 | 3 | 3 |

Há um pouco menos de terra, e um pouco menos de gente. Nenhum parâmetro de
população mudou.

Custo do desenho em Java, por quadro, com cerca de 720 pessoas, no PC:

| | Antes | Depois |
|---|---|---|
| Mapa afastado | 0,95 ms | 1,02 ms |
| Médio | 0,46 ms | 0,68 ms |
| Perto | 0,34 ms | 0,44 ms |
| Pintar o mapa todo, uma vez ao abrir | 0,16 s | 0,26 s |

**Limites conhecidos.** A comparação das três escalas foi feita a olho, por
quem fez a arte. O tempo na placa de vídeo de um celular não foi medido aqui.

**Estado.** Em vigor.
