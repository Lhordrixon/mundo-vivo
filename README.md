👉 Quer aprender e contribuir? [Comece aqui](aprender/COMECE-AQUI.md)

# Mundo Vivo

[![CI](https://github.com/Lhordrixon/mundo-vivo/actions/workflows/build.yml/badge.svg)](https://github.com/Lhordrixon/mundo-vivo/actions/workflows/build.yml) ![Java 17](https://img.shields.io/badge/Java-17-orange) ![libGDX 1.14.2](https://img.shields.io/badge/libGDX-1.14.2-e74a45) ![Android 8+](https://img.shields.io/badge/Android-8%2B-3ddc84)

![Um mundo visto de cima: reinos com nome, cor e população, e a gente andando](docs/img/capa.png)
<sub>Um mundo gerado por semente: mata, savana, tundra e montanha, vilas e a
divisa dos reinos. O número é a população de cada um.</sub>

Um jogo de deus para Android: um mundo inteiro nasce de um número, e
criaturas vivem nele sozinhas, comem, têm filhos e brigam entre reinos.

---

## O que existe hoje?

🟢 implementado e testado · 🔵 implementado, sem consumidor na tela ·
🟡 parcial · ⚪ planejado · 🔴 problema conhecido

- 🌍 **Mundo** — 🟢 implementado e testado. Continentes, montanhas e rios
  que descem até o mar. A mesma semente gera sempre o mesmo mundo.
- 🌦️ **Clima** — 🟢 implementado e testado. Quatro estações, nuvens que molham
  ou nevam, dia e noite. O inverno segura a comida, a chuva apaga incêndio, e
  de noite a gente dorme.
- 🌱 **Ecologia** — 🟢 implementado e testado. A comida cresce de volta
  conforme a fertilidade de cada terreno. Árvores e arbustos brotam, crescem
  e dão fruta. Cervos pastam em bando, e lobos os caçam.
- 🐾 **Criaturas** — 🟢 implementado e testado. Procuram comida e
  parceiro, se reproduzem, envelhecem e morrem.
- 🧬 **Genética** — 🟢 implementado e testado. Filhos herdam dos pais a
  velocidade, a visão, o metabolismo e a longevidade.
- 👑 **Reinos** — 🟢 implementado e testado. Cada um tem terra, capital,
  bandeira e um rei, que passa a coroa e o talento aos filhos. Vila longe,
  com fome ou de luto perde a lealdade e rompe.
- 🏠 **Vilas** — 🟡 parcial. Nascem onde a gente se junta e seguram a terra do
  reino. A gente corta, carrega, planta e constrói: a tenda só vira casa com
  madeira e trabalho. Uma leva comida à outra, e na oficina um mestre faz
  ferramentas e ensina. Ainda não há preço.
- ⚔️ **Combate** — 🟢 implementado e testado. Criaturas de reinos
  diferentes se ferem quando ficam perto.
- 🚩 **Guerra** — 🟡 parcial. Um reino marcha por vingança, fome, terra ou
  força, cerca uma vila e a toma ou recua. Reinos também se revoltam, se
  dividem e se aliam, e o aliado chamado à guerra faz as contas e diz se vai.
  A paz é um tratado, com dívida, prazo e quem o garanta. Falta marchar por mar.
- 📜 **Crônica** — 🟢 implementado e testado. Toque numa pessoa e veja de quem
  ela nasceu e o que viveu; toque numa casa e veja o que a vila guarda, com
  quem troca e o que conta; toque na terra e leia a história do reino. Tudo
  diz quem, onde e por quê.
- ✋ **Jogador** — 🟡 parcial. Cinco grupos de poderes: criar gente e
  bichos, curar, plantar, fazer chover, pintar o terreno com o dedo, erguer
  barragem e soltar raio, fogo, meteoro, tornado, terremoto e vulcão. Dá para mandar um reino
  atacar outro, impor a paz e apagar chão, construção ou vida, com pincel de
  quatro tamanhos. Também pausa e acelera até 5 vezes.
- ⚖️ **Leis do mundo** — 🟢 implementado e testado. Dez chaves no menu: fome,
  velhice, guerra, estranhamento entre povos, revoltas, alianças, vilas novas,
  desastres, filhotes de bicho e o ritmo da mata.
- 📊 **Números** — 🟢 implementado e testado. A placa do alto diz o ano, a era
  e quanta gente há; um toque nela abre mortes por causa, reinos,
  construções e bichos.
- 🔊 **Som** — 🟡 parcial. Mar, vento, chuva, fogo, pássaros, trabalho e luta,
  feitos por código, sem arquivo gravado. Só soa o que está na tela, e um
  botão desliga tudo. Falta música.
- 🎨 **Desenho** — 🟡 parcial. Reinos, botões e dois povos em pixel
  art, que andam, comem e lutam. O terreno tem mata, montanha em degraus,
  sombra e mar com ondas. Faltam mais efeitos.
- ⚙️ **Salvar e carregar** — 🟢 pronto: cabem seis mundos, e cada um volta de
  onde parou. O jogo salva sozinho.

![Uma vila de perto: casas em volta de um castelo com bandeira, e gente pequena entre as árvores da mata](docs/img/criaturas.png)
<sub>De perto. Há dois povos, os orelhudos e os chifrudos. A roupa e as
bandeiras têm a cor do reino, e o gesto mostra o que cada um faz.</sub>

![Quatro cenas: casas altas de madeira dos orelhudos, casas baixas de pedra dos chifrudos, uma forja e arqueiros diante de um exército](docs/img/povos.png)
<sub>Cada povo tem o seu jeito. Os orelhudos moram em casas altas de madeira e
atiram com arco. Os chifrudos erguem pedra e lutam de perto. Quem acha minério
forja ferro.</sub>

![A mesma vila à beira do rio na primavera, no outono, no inverno com neve e à noite com as janelas acesas](docs/img/estacoes.png)
<sub>A mesma vila na primavera, no outono, no inverno e à noite.</sub>

![Um exército em fila sai da vila, com lanças e o estandarte do reino na frente, rumo à divisa](docs/img/guerra.png)
<sub>Um exército parte. As armas mostram quem é soldado, e o estandarte vai
com quem está na frente.</sub>

![A mesma terra em dois momentos: as vilas trocam a bandeira vermelha pela azul e ganham divisa e nome próprios](docs/img/divisao.png)
<sub>Um reino nasce de outro: vilas do reino vermelho se revoltam pela fome e
formam o azul. Um aviso conta na hora, e a crônica guarda o porquê.</sub>

![Duas páginas: os números do mundo, com barras para cada causa de morte, e a história, com a causa de cada fato](docs/img/cronica.png)
<sub>Os números do mundo e a crônica, abertos com um toque. Cada fato diz
quem, onde e por quê.</sub>

![Duas páginas: a de um rei, com as três notas e os pais dele, e a do reino, com bandeira e herdeiro](docs/img/familia.png)
<sub>Um toque num nome abre a página dele, de parente em parente. A bandeira se
troca com um toque.</sub>

![Um incêndio passa da mata para as casas de uma vila e deixa o chão preto](docs/img/incendio.png)
<sub>O fogo passa de árvore em árvore e chega às casas. Quem está perto foge, a
chuva apaga, casa de pedra não pega, e a mata volta aos poucos.</sub>

![Um meteoro cai, um tornado cruza a vila, um vulcão solta lava e um terremoto deixa casas em ruínas](docs/img/forcas.png)
<sub>Meteoro, tornado, vulcão e terremoto. A lava vira pedra, e a pedra vira
terra boa. A vila reergue as casas por cima das ruínas.</sub>

![Quatro telas: a página das leis com chaves, a dos mundos salvos, o pincel grande pintando mar e a guerra pedida pelo jogador](docs/img/mao.png)
<sub>As leis do mundo, os mundos salvos, o pincel e a guerra que você manda.</sub>

![O mesmo rio antes, com o aviso do que a barragem faria, represado com um leito novo, e de volta depois de derrubada](docs/img/agua.png)
<sub>A água tem dono. Encoste a barragem no rio e veja antes para onde ele vai.
Sem água que chegue, a roda do moinho para.</sub>

![Antes e depois do mesmo lugar, agora com estradas calçadas entre as vilas; uma pessoa que leva comida a outra vila; e a página de uma vila com a marca da cheia e o que ali se conta](docs/img/consequencia.png)
<sub>O que acontece fica. Muita viagem vira estrada, a cheia marca a parede, e
cada vila conta do rio o que viu ou ouviu.</sub>

![A forja antes, trabalhando sem ninguém; agora, com o mestre e o aprendiz na frente do fogo; e as páginas de quem aprende e de quem ensina](docs/img/oficio.png)
<sub>O ofício: antes a forja trabalhava sozinha. Agora um mestre faz a
ferramenta, um aprendiz acompanha, e o que se sabe morre com quem sabia.</sub>

![O mesmo mundo no mesmo ano, antes e depois: antes o aliado não aparecia; agora marcha com as duas bandeiras, e a página do reino diz quem vem e quem não vem](docs/img/aliado.png)
<sub>À esquerda, antes: o aliado não aparecia. À direita, ele marcha com a bandeira
dele e a de quem o chamou. Quando não vai, diz por quê.</sub>

![O mesmo lugar no mesmo ano, antes e depois: agora alguém leva comida a outro reino com uma bandeira branca, e a página do reino diz o que deve, a quem, até quando e quem garante](docs/img/tratado.png)
<sub>À direita, depois: a paz tem prazo, dívida e quem a garanta. Quem leva o que
se deve vai de bandeira branca, e o herdeiro cumpre o que o rei morto assinou.</sub>

![Cervos pastam em bando na beira da mata, e uma alcateia persegue um deles](docs/img/natureza.png)
<sub>O mato tem vida própria. Os cervos fogem dos lobos, e os mais rápidos
deixam mais filhos.</sub>

![Uma vila trabalhando: fogueira, depósito, lavouras, moinho e gente com balões que dizem o que faz](docs/img/vila.png)
<sub>A vila trabalha. O balão diz o que a pessoa vai fazer, o depósito mostra o
que há guardado, e o chão se gasta onde se passa muito.</sub>

O que falta, item por item, está no [roadmap](docs/roadmap.md).

---

## 🚀 Como eu experimento?

**No celular:** baixe o
[**mundo-vivo.apk** da última versão](https://github.com/Lhordrixon/mundo-vivo/releases/download/ultima-versao/mundo-vivo.apk),
sem precisar de login, e abra o arquivo. As versões anteriores ficam em
[Releases](https://github.com/Lhordrixon/mundo-vivo/releases).

**No computador:** precisa do JDK 17 e do Android Studio instalados.

```bash
./gradlew desktop:run
```

**Rodar os testes:**

```bash
./gradlew core:test
```

> [!TIP]
> Primeira vez aqui? Siga o **[COMECE-AQUI.md](COMECE-AQUI.md)**. Ele leva
> do zero até o seu primeiro pull request, passo a passo.

---

## ⚙️ Como o código se organiza?

Toda a simulação fica em `sim/`, em Java puro. O desenho fica em
`render/`, a única parte que usa o libGDX. As setas dizem quem usa quem:

```mermaid
flowchart TD
    game["MundoVivoGame"] --> render["render/"]
    game --> Simulation & creature & world
    render --> Simulation & creature & world
    subgraph simpkg ["sim/ — Java puro, sem libGDX"]
        Simulation --> creature & genetics & faction & ecology & world & util
        creature <-->|ciclo| genetics
        faction --> creature & world & util
        genetics --> util
        ecology --> world
        world --> noise
    end
```

`creature` e `genetics` dependem uma da outra: é um ciclo conhecido.
Combate e o poder do jogador ainda não têm pacote próprio. Moram dentro
de `Simulation.java`.

---

## Onde está o resto?

- **Começar do zero:** [COMECE-AQUI.md](COMECE-AQUI.md)
- **Enviar uma mudança:** [CONTRIBUTING.md](CONTRIBUTING.md)
- **Como as peças se encaixam:** [arquitetura](docs/arquitetura.md) e
  [decisões](docs/decisoes/README.md)
- **Cada domínio:** 🌍 [mundo](docs/dominios/mundo.md) ·
  🌱 [ecologia](docs/dominios/ecologia.md) ·
  🐾 [criaturas, combate e jogador](docs/dominios/criaturas.md) ·
  🧬 [genética](docs/dominios/genetica.md) ·
  👑 [facções](docs/dominios/faccoes.md)
- 🧪 **Testes, ferramentas e números:** [verificação](docs/verificacao.md)
- **O que está pendente:** [dívida técnica](docs/divida-tecnica.md)
- **O que existe e o que falta:** [roadmap](docs/roadmap.md)

---

Todos os direitos reservados. Veja o [CONTRIBUTING.md](CONTRIBUTING.md)
antes de contribuir.
