# 0003 — Mundo desenhado como textura

**Problema.** O mundo padrão tem 49 mil tiles. Desenhar cada um como um
sprite seria dezenas de milhares de chamadas de desenho por quadro.

**Decisão.** Cada tile vira um pixel de um `Pixmap`, enviado à placa de
vídeo como uma textura e desenhado como um único retângulo, com filtro
`Nearest` para os pixels continuarem quadrados (`WorldRenderer`).

**Alternativas.** Um sprite por tile, ou um mapa de tiles do libGDX. Mais
flexível para arte, muito mais caro para uma grade que muda pouco.

**Consequências.**
- Uma chamada de desenho por quadro para o terreno inteiro.
- Mudar um tile exige reenviar a textura. Um controle de "sujo" faz o
  envio acontecer só nos quadros em que algo mudou.
- Hoje o envio é da textura inteira (196 KB), não só da parte que mudou.
  Está na [dívida técnica](../divida-tecnica.md).
- A linha 0 do mundo é o topo, mas o Y do desenho cresce para cima.
  `TileMapping` faz essa inversão para o toque, com teste de ida e volta.
  O `SpriteBatch` já põe a linha 0 da textura no topo: ela é desenhada
  **sem** `flipY`. Até 30/12/2026 havia um `flipY` a mais, e o terreno
  saía de cabeça para baixo; o `ScreenTest` agora lê os pixels e confere.

**Estado.** Em vigor.
