# 0003 — Mundo desenhado como textura

**Problema.** O mundo padrão tem 49 mil tiles. Desenhar cada um como um
sprite seria dezenas de milhares de chamadas de desenho por quadro.

**Decisão.** O mapa inteiro vive numa textura só, desenhada como um único
retângulo (`WorldRenderer`). Desde 30/12/2026 cada tile ocupa 8 × 8 pixels
dela, pintados por código em `TerrainPainter`: chão, costa, relevo, árvores
e picos. Antes era um pixel por tile, de cor lisa.

**Alternativas.** Um sprite por tile, ou um mapa de tiles do libGDX. Mais
flexível para arte, muito mais caro para uma grade que muda pouco.

**Consequências.**
- Uma chamada de desenho por quadro para o terreno inteiro, árvores
  incluídas. Em troca, árvore fica sempre atrás das criaturas.
- O desenho sai só da semente e do mapa. Pintar um pedaço dá os mesmos
  pixels que pintar tudo, então mudar um tile repinta só a vizinhança.
- A textura do mapa padrão ocupa 2048 × 2048, cerca de 21 MB na placa de
  vídeo com as cópias reduzidas. O lado é potência de 2 porque, em celular
  com OpenGL ES 2, outro tamanho com cópias reduzidas pode sair todo preto.
- De longe a tela usa as cópias reduzidas, para as árvores não cintilarem.
  De perto o filtro é `Nearest`, e os pixels continuam quadrados.
- A linha 0 do mundo é o topo, mas o Y do desenho cresce para cima.
  `TileMapping` faz essa inversão para o toque, com teste de ida e volta.
  O `SpriteBatch` já põe a linha 0 da textura no topo: ela é desenhada
  **sem** `flipY`. Até 30/12/2026 havia um `flipY` a mais, e o terreno
  saía de cabeça para baixo; o `ScreenTest` agora lê os pixels e confere.

**Estado.** Em vigor.
