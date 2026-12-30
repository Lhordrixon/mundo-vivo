# 0012 — Poderes do jogador

**Problema.** O jogador só feria uma criatura por toque. Um jogo de deus
pede criar, destruir e mudar o mundo, e cada poder precisa caber na tela de
um celular e respeitar as regras que já existem.

**Decisão.** Os poderes moram em `sim/PlayerPowers`, fora do passo da
simulação, e nenhum tem regra própria:

- **Criar.** A pessoa criada entra no reino dono da terra. Sem dono, entra
  no reino de quem vive a até 12 tiles. Sem ninguém, funda um reino.
- **Terreno.** Pintar muda o tile e a comida que cabe nele. Quem fica na
  água ou na montanha vai, devagar, para a terra mais próxima. O mar
  pintado é fundo no meio e raso na beira: um lago pequeno assusta, um mar
  aberto afoga.
- **Raio.** Mata no ponto, fere em volta e queima mata e comida.
- **Chuva.** Enche a comida do lugar e esverdeia a terra seca.

Na tela: escolhe-se o poder, depois toca-se no mapa. Tocar de novo no botão
solta o poder. Com o terreno na mão, um dedo pinta e dois movem o mapa.

**Alternativas.**
- Um reino novo para cada pessoa criada. Um casal criado lado a lado seria
  de dois povos inimigos.
- Proibir pintar embaixo de alguém. Mais simples, e sem graça.
- Um clarão na tela inteira para o raio. Faz mal a quem tem epilepsia
  fotossensível.
- Manter o toque que fere, sem botão. Quem só quer mover o mapa feria sem
  querer.

**Consequências.**
- O número de reinos pode crescer durante o jogo.
- Os sorteios dos poderes saem do sorteador da simulação: os mesmos toques,
  nos mesmos momentos, dão a mesma história.
- A chuva e o raio valem na hora; a animação é só enfeite e corre mesmo com
  o jogo pausado.

**Escolhido sem o dono.** Ele pediu os quatro poderes, não estes detalhes.
A hipótese foi que ele prefere causa a proibição.

**Estado.** Em vigor.
