# 0010 — Formato do save

**Problema.** Fechar o app apagava o mundo. Para guardá-lo, era preciso
decidir o que vai no arquivo e em que formato.

**Decisão.** Um arquivo binário só (`mundo.save`), escrito por
`WorldSave`: assinatura, versão, mundo, simulação e uma soma de
verificação (CRC32). O jogo salva sozinho quando sai da frente e carrega
ao abrir (`MundoVivoGame.pause` e `openWorld`).

- **Vai no arquivo** o que não dá para recalcular: terreno, altura,
  comida, criaturas com genoma, reinos, a posse da terra (desde a versão
  2), vilas (desde a 3), a crônica (desde a 4; na 5, cada fato aponta para o que o provocou), contadores e o estado do sorteador.
- **Não vai** o que sai do resto: os traços (do genoma).
- **A ordem do pool vai junto.** Ela decide quem age primeiro. Com ela, o
  mundo recarregado conta a mesma história, criatura por criatura.

**Alternativas.**
- Guardar só a semente e refazer a história: levaria minutos para abrir um
  mundo de uma hora, e o toque do jogador se perderia.
- JSON: legível, mas várias vezes maior e mais lento, com 49 mil tiles.
- A serialização do Java: quebra quando uma classe muda de campo.

**Consequências.**
- São de 700 a 890 KB, conforme a crônica. No PC sem placa de vídeo, salvar levou cerca de 20 ms.
- O arquivo é gravado ao lado e depois troca de nome. Se o celular
  desligar no meio, o save anterior continua inteiro.
- Um arquivo que não abre nunca derruba o jogo. Ele vira
  `mundo-que-nao-abriu.save`, e outro mundo começa.
- Mudou o que é salvo? Suba `WorldSave.VERSION`. A
  versão 2 ainda lê a 1: a terra é repartida de novo ao abrir.
- Tile, estado e espécie são gravados pela posição no enum: constante nova
  entra sempre no fim.
- Os números de `CreatureConfig` não vão no arquivo: um mundo antigo passa
  a usar o equilíbrio novo. O limite do pool é exceção: fica o do save.

**Estado.** Em vigor.
