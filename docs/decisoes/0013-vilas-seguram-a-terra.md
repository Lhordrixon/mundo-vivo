# 0013 — Vilas seguram a terra

**Problema.** A terra tinha memória, mas nada no mapa explicava por que era
de alguém. E os reinos não construíam nada: a gente andava espalhada, sem
um lugar que fosse dela.

**Decisão.** Cada reino tem vilas, e a terra dele é a que fica em volta
delas. A divisa só anda quando uma vila muda, e isso se vê na tela. Tudo é
decidido uma vez por segundo, em `sim/faction/Villages`:

| O quê | Quando |
|---|---|
| Fundar | 5 pessoas do reino a até 8 tiles, longe 18 tiles de outra vila; a primeira vila de um reino pede só 2 |
| Erguer casa | uma para cada 2 moradores, até 14; uma obra leva 12 s |
| Perder casa | sem morador nenhum, uma a cada 25 s; na hora, com raio, água ou montanha |
| Ser tomada | 2 inimigos a mais que defensores, a até 7 tiles, por 12 s |

- **O alcance** de uma vila é de 6 tiles, mais 0,75 por casa, sempre a pé.
- **A memória continua.** Onde duas vilas de reinos diferentes alcançam o
  mesmo tile, ele é de quem chegou primeiro, enquanto a vila durar.
- **A gente volta para casa.** Quem passeia a mais de 12 tiles da vila toma
  o rumo dela em metade das vezes. Fome, briga e namoro vêm antes disso.
- **Na tela,** palhoça vira casa de madeira com 4 casas e de pedra com 9. A
  casa principal é maior e tem bandeira. Vila cercada mostra espadas.

**Medição.** Oito sementes (12345, 2026, 7, 42, 99, 5, 777 e 31337), 20
minutos cada, contando só depois dos 5 primeiros:

| Versão | população média | reinos vivos no fim, somados |
|---|---|---|
| Antes das vilas | 260 | 18 de 32 |
| Vilas, sem a volta para casa | 235 | 19 de 32 |
| Vilas, com a volta para casa | 389 | 23 de 32 |

A população sobe porque perto da vila é mais fácil achar parceiro e mais
raro topar com inimigo (é a hipótese; o que se mediu foi o efeito). Por
mundo, a cada 10 minutos são fundadas umas 6 vilas e somem umas 8.

A terra passa de um reino direto para outro em uns 30 tiles por minuto. No
total trocam de dono uns 970 por minuto, mais que os 700 de antes: quase
tudo é terra vazia que uma vila nova ocupa ou uma vila morta solta.

**O que não saiu como se queria.** Vila tomada é rara: menos de uma a cada
10 minutos. A primeira regra pedia vila sem nenhum defensor, e dava metade
disso. Afrouxar mais quase não mudou o número, porque falta quem ataque: ninguém
marcha contra a vila do vizinho. Isso é a guerra, que ainda não existe
(itens 126 a 136 do [roadmap](../roadmap.md)).

**Alternativas.**
- Vila sem a volta para casa: é a segunda linha da tabela.
- Vilas a 26 tiles umas das outras. O mapa ficava limpo, mas a população
  média caía bastante.
- Casa que dá comida ou protege. É economia: fica para quando houver
  recursos.

**Consequências.**
- O save passa à versão 3. Os mundos das versões 1 e 2 abrem, e cada reino
  vivo funda uma vila onde tem mais gente. A terra encolhe até as vilas
  crescerem.
- Os prazos de ocupação e abandono da [0011](0011-territorio-com-memoria.md)
  deixam de existir.
- Aparece mais terra sem dono entre os reinos.
- Cabem 64 vilas no mundo. Nas medições o máximo foi 39.

**Estado.** Em vigor. Os números são fáceis de mudar: são constantes no
topo de `Villages`.
