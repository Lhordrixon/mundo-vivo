# 0016 — Reinos que nascem e acabam

**Problema.** Os reinos só diminuíam. Em 16 mundos de uma hora, de 64 reinos
sobravam 29, e em cinco deles restava um só, sem ninguém com quem guerrear.

**Decisão.** Um reino pode nascer de outro, e dois podem se juntar. Sempre há
uma causa que se mede no mundo, e ela vai para a crônica.

| Fato | Causa | O que é medido |
|---|---|---|
| Revolta | fome | 10 mortos de fome na mesma vila há pouco, e 30% de quem mora nela |
| Revolta | guerra | 6 soldados da mesma vila que não voltaram de uma marcha que recuou, e 15% de quem mora nela |
| Divisão | distância | 14 vilas ou mais, e uma a 90 passos ou mais da capital, ou sem caminho a pé |
| Aliança | inimigo comum | o mesmo reino matou gente dos dois (mágoa de 3 ou mais) e tem ao menos 1,5 vez a gente de cada um |

- **A raiva passa.** Um morto a menos na conta a cada 45 segundos.
- **Quem parte.** A vila que rompe leva as que estão mais perto dela que da
  capital, com a gente de cada uma. O reino novo precisa de 50 pessoas (60 na
  divisão) e nunca leva mais da metade.
- **A capital** é a vila com mais casas. Ela não se revolta.
- **Depois.** Vem uma trégua de 8 minutos na revolta e de 15 na divisão. Nenhum
  dos dois se parte de novo por 15 minutos. Reino com marcha na rua não se
  parte, para o exército não ficar sem casa.
- **O que a aliança faz.** Aliados não se ferem nem se atacam. Quem está a até
  24 passos de uma vila do aliado sob ataque corre para lá e conta como
  defensor. Cada reino tem um aliado por vez.
- **Quando ela acaba.** Um dos três reinos deixa de existir, ou os dois juntos
  já têm mais de 1,5 vez a gente do inimigo. Vem uma trégua de 2 minutos.
- **Nada disso sorteia**, a não ser o nome e a cor do reino novo, que saem do
  sorteador do mundo.

**Medição.** Uma hora de mundo em 16 sementes. Os números foram ajustados
olhando só as oito primeiras; as outras oito serviram de prova.

| | Antes | Depois |
|---|---|---|
| Reinos vivos em 60 minutos, nas oito do ajuste | 17 | 31 |
| Reinos vivos em 60 minutos, nas oito de prova | 12 | 23 |
| Mundos com um reino só em 60 minutos, de 16 | 5 | 3 |
| Reinos que nascem de outro, por hora | 0 | 4,5 |
| Reinos que acabam, por hora | 2,2 | 5,2 |
| Alianças, por hora | 0 | 1,4 |
| Vilas tomadas, por hora | 11,1 | 23,1 |
| Terra que passa de um reino a outro, em tiles por hora | 389 | 1.124 |
| População média | 488 | 451 |

Em quatro mundos de três horas, há sempre de dois a sete reinos vivos.

**O preço.** Mais reinos dão mais divisa, e mais divisa dá mais luta: a
população média cai 8%, e as vilas mudam de dono o dobro das vezes. A terra
que troca de mãos sobe, mas é perto de 5% da terra firme por hora, e toda
troca tem causa escrita.

**O que falhou primeiro.**
- *Primeira versão:* bastavam 4 mortos e 16 pessoas. Nasciam 14 reinos por
  hora, a população caía de 511 para 273, e a divisa mudava o tempo todo.
- *Segunda:* com 30 pessoas e o dobro de espera, a população ainda parava em
  355.
- *Terceira:* o que mais ajudou foi exigir um motivo maior e dar uma trégua
  longa. Reino pequeno que nasce em guerra morre em minutos.
- *Um erro de regra:* com a capital numa ponta do mapa, a metade que partiria
  passava da metade do reino, e ninguém partia. Agora a vila leva só as bem
  mais perto dela.

**O que continua aberto.**
- Três mundos ainda têm um reino só aos 60 minutos. São mundos com pouca gente
  (de 130 a 280 pessoas em média): neles é raro haver 100 pessoas para dois
  reinos, ou mortos bastante para uma revolta.
- A revolta por guerra é rara: 3 em cada 10 horas de mundo.
- A aliança só defende. Dois reinos ainda não marcham juntos.

**Alternativas.**
- Sortear revoltas: daria reino novo sem motivo.
- Partir o reino sempre que ele ficasse grande: seguraria o mapa equilibrado,
  mas ninguém entenderia por quê.

**Consequências.**
- O save passa à versão 7. Mundos das versões 1 a 6 abrem, e há um gravado por
  cada código antigo nos testes.
- `Politics` decide quem se parte e quem se alia. `Relations` guarda tréguas e
  alianças, e combate e cerco continuam perguntando só a ela.
- O número de um reino nunca é reaproveitado: a crônica fala dos que acabaram.

**Estado.** Em vigor.
