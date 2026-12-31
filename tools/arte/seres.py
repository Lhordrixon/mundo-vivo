"""Os seres. Cada função devolve um quadro: (gesto, i) -> Tela.

Gestos: parado (2), andar (4), agir (3), morrer (2). Todos olham para a direita.
"""
import math
from atelie import Tela, passo

QUADROS = {'parado': 2, 'andar': 4, 'agir': 3, 'morrer': 2}
# Gente faz mais coisas: trabalha, atira e come.
QUADROS_GENTE = dict(QUADROS, lida=2, atira=2, come=2)


def quatro_patas(t, gesto, i, atras, frente, chao, w, rampa, longe, passada=2.2, altura=1.8):
    """As pernas de longe, depois o corpo entra, depois as de perto. Devolve a função das de perto."""
    def pata(x, topo, f, r):
        if gesto == 'andar':
            dx, dy = passo(f + i / 4, passada, altura)
        else:
            dx, dy = 0, 0
        t.membro([(x, topo), (x + dx * 0.5, (topo + chao) / 2 + dy * 0.6), (x + dx, chao + dy)], [w, w * 0.85, w * 0.8], r)
    topo = chao - 5
    pata(atras + 1.6, topo, 0.5, longe)
    pata(frente + 1.6, topo, 0.0, longe)
    return lambda: (pata(atras, topo, 0.0, rampa), pata(frente, topo, 0.5, rampa))


def sobe(gesto, i):
    if gesto == 'andar':
        return (0, -1, 0, -1)[i]
    return (0, 1)[i] if gesto == 'parado' else 0


# ------------------------------------------------------------------- animais

def lanudo(gesto, i):
    """Rebanho: uma nuvem de lã com pernas finas e cara escura."""
    t = Tela(18, 16)
    b = sobe(gesto, i)
    pasta = gesto == 'agir'
    perto = quatro_patas(t, gesto, i, 5, 10, 14, 1.6, 'escuro', 'escuro', 1.6, 1.5)
    perto()
    for x, y, r in ((5, 7, 3.4), (9, 6, 3.6), (12, 7.5, 3), (7, 9, 3.6), (11, 9, 3)):
        t.bola(x, y + b, r, r * 0.9, 'la', linha=False)
    for x, y in ((6, 6), (10, 5), (8, 9), (12, 9), (4, 8)):
        t.px(x, y + b, 'cinza3')
        t.px(x + 1, y + b, 'cinza3')
    hy = 11 + (i % 2) if pasta else 7 + b
    t.bola(14.5, hy, 2.2, 2.0, 'escuro')
    t.px(12, hy - 2, 'terra2'); t.px(15, hy - 1, 'branco'); t.px(16, hy + 1, 'terra1')
    return t


def bisonho(gesto, i):
    """Rebanho: corcova enorme, juba escura, chifre curto e barba."""
    t = Tela(28, 20)
    b = sobe(gesto, i)
    ataca = gesto == 'agir'
    perto = quatro_patas(t, gesto, i, 5.5, 14, 18, 2.4, 'pelo', 'escuro', 2.2, 1.8)
    t.membro([(3, 9 + b), (1.5, 12 + b + i % 2)], [1.4, 1.2], 'escuro')
    t.bola(7.5, 10.5 + b, 5.2, 4.2, 'pelo')
    perto()
    t.bola(13, 8 + b, 6, 5.6, 'pelo', linha=False)
    t.bola(15, 9 + b, 4.4, 5.2, 'escuro', linha=False)
    dx, dy = ((1, 3), (3, 4), (0, 2))[i] if ataca else (0, 0)
    t.bola(18.5 + dx, 11 + b + dy, 3.2, 3.4, 'escuro')
    t.membro([(18 + dx, 8 + b + dy), (20.5 + dx, 7 + b + dy), (20.5 + dx, 5 + b + dy)], [1.8, 1.4, 0.9], 'chifre')
    t.px(19.5 + dx, 10.5 + b + dy, 'branco')
    t.membro([(18 + dx, 14 + b + dy), (18 + dx, 16 + b + dy)], [2, 1], 'escuro', linha=False)
    return t


def ursao(gesto, i):
    """Predador: ombro alto, cabeça larga; para atacar, fica de pé."""
    t = Tela(24, 22)
    if gesto == 'agir':
        t.membro([(9, 15), (8, 20)], [4, 3.4], 'escuro')
        t.membro([(13, 15), (14, 20)], [4, 3.4], 'pelo')
        t.bola(11, 12, 5, 6.5, 'pelo')
        t.bola(12, 13.5, 2.8, 4, 'mel', linha=False)
        s = (0, -2, 2)[i]
        t.membro([(8, 9), (5, 8 + s)], [3, 2.6], 'pelo')
        t.membro([(14, 9), (18, 7 + s), (19, 9 + s)], [3.2, 3, 2.4], 'pelo')
        for k in range(3):
            t.px(19 + k * 0.7, 10 + s + (k % 2), 'branco')
        t.bola(12.5, 5, 3.8, 3.4, 'pelo')
        t.px(9, 2, 'terra3'); t.px(10, 2, 'terra2'); t.px(14, 1.6, 'terra3'); t.px(15, 2, 'terra2')
        t.bola(15.5, 6, 2, 1.6, 'mel')
        t.px(17, 5, 'ink'); t.px(13, 4, 'ink'); t.px(16, 7.4, 'rubro2')
        return t
    b = sobe(gesto, i)
    perto = quatro_patas(t, gesto, i, 5.5, 14, 20, 3.4, 'pelo', 'escuro', 2.4, 1.6)
    t.bola(8, 12 + b, 5.8, 4.8, 'pelo')
    t.bola(13, 11 + b, 5.2, 5.2, 'pelo', linha=False)
    perto()
    t.bola(18, 11.5 + b, 3.6, 3.3, 'pelo')
    t.bola(16, 8 + b, 1.3, 1.3, 'escuro'); t.bola(19, 8 + b, 1.2, 1.2, 'escuro')
    t.bola(20.6, 12.6 + b, 1.9, 1.5, 'mel')
    t.px(22, 12 + b, 'ink'); t.px(19, 11 + b, 'ink')
    return t


def gaivao(gesto, i):
    """Ar: asas compridas em M, corpo claro, ponta escura."""
    t = Tela(22, 16)
    fase = i % 4 if gesto == 'andar' else (1, 2)[i % 2] if gesto == 'parado' else (0, 3, 3)[i % 3]
    ponta = (-6, -2, 3, -1)[fase]
    meio = (-4, -2, 1, -2)[fase]
    y = 9 - (0, 1, 2, 1)[fase] * 0.5
    d = 2 if gesto == 'agir' else 0
    t.forma([(10, y - 1), (6, y + meio), (0, y + ponta), (3, y + ponta + 2.6), (7, y + meio + 3), (11, y + 1.6)], 'pano')
    t.px(1, y + ponta + 1, 'ink'); t.px(2, y + ponta + 1, 'cinza1')
    t.bola(11, y + 0.6, 4.4, 2, 'la', gira=0.25 if d else 0)
    t.forma([(6, y), (3, y - 0.4), (3, y + 2.4), (7, y + 1.8)], 'la')
    t.forma([(12, y - 1), (13, y + meio - 1), (17, y + ponta - 1), (17, y + ponta + 2), (14, y + meio + 3), (11, y + 1.6)], 'la')
    t.px(17, y + ponta, 'cinza1'); t.px(17, y + ponta + 1, 'cinza1')
    t.bola(15.4, y + d, 2, 1.8, 'la')
    t.px(18, y + d, 'fogo1'); t.px(19, y + 0.6 + d, 'fogo1'); t.px(16, y - 0.4 + d, 'ink')
    return t


def cervo(gesto, i):
    """Pernas longas, pescoço erguido, rabo branco; o macho tem galhada."""
    return _cervo(gesto, i, False)


def galhudo(gesto, i):
    return _cervo(gesto, i, True)


def _cervo(gesto, i, galhada):
    t = Tela(26, 24, 2, 4)
    b = sobe(gesto, i)
    perto = quatro_patas(t, gesto, i, 5, 12, 18, 1.5, 'pelo', 'escuro', 3, 2.4)
    t.membro([(5, 13), (4.6, 16)], [2.4, 1.6], 'pelo', linha=False)
    t.bola(9, 10.6 + b, 5.6, 3, 'pelo')
    t.membro([(5, 12.6 + b), (13, 12.6 + b)], [1.6, 1.6], ('areia1', 'areia2', 'areia2', 'branco'), linha=False)
    perto()
    for x, y in ((7, 9), (9, 10), (11, 9)):
        t.px(x, y + b, 'areia2')
    t.bola(3, 9 + b, 1.2, 1.6, 'la')
    if gesto == 'agir':
        cx, cy = 18, 15 + (i % 2)
        t.membro([(12.6, 9), (16.4, 12), (cx - 1, cy - 1)], [3.4, 2.8, 2.4], 'pelo')
    else:
        cx, cy = 16.4, 3.4 + b
        t.membro([(12.8, 9.4 + b), (14.4, 6 + b), (15, 4 + b)], [3.6, 2.8, 2.6], 'pelo')
    t.bola(cx, cy, 2.4, 1.9, 'pelo')
    t.px(cx + 3, cy + 1, 'ink'); t.px(cx + 2, cy + 1, 'areia2'); t.px(cx + 1, cy, 'ink')
    t.membro([(cx - 1.6, cy - 1), (cx - 3.6, cy - 2)], [1.6, 0.8], 'pelo')
    if galhada:
        for d in (0, 2):
            t.linha(cx - 1 + d, cy - 2, cx - 2 + d, cy - 5, 'areia2'); t.linha(cx - 2 + d, cy - 5, cx - 1 + d, cy - 7, 'areia2')
            t.linha(cx - 2 + d, cy - 4, cx - 4 + d, cy - 6, 'areia1')
    return t


def lobo(gesto, i):
    """Baixo e comprido, juba em ponta, rabo cheio; ataca com a boca aberta."""
    t = Tela(28, 18, 2, 1)
    b = sobe(gesto, i)
    salto = ((0, 0), (3, -3), (2, 0))[i] if gesto == 'agir' else (0, 0)
    if salto[1]:
        t.membro([(8, 11), (4, 14)], [2, 1.6], ('ink', 'ink', 'cinza1', 'cinza2'))
        t.membro([(15, 9), (20, 12)], [2, 1.6], 'pedra')
        perto = lambda: None
    else:
        perto = quatro_patas(t, gesto, i, 6, 13.4, 15, 1.8, 'pedra', ('ink', 'ink', 'cinza1', 'cinza2'), 2.8, 2)
    dx, dy = salto[0], salto[1] + b
    t.membro([(5 + dx, 8 + dy), (2 + dx, 9 + dy), (0.4 + dx, 12 + dy)], [2.4, 3, 1.4], 'pedra')
    t.bola(8.5 + dx, 8.8 + dy, 4.6, 2.8, 'pedra')
    t.bola(13.4 + dx, 8.2 + dy, 3.8, 3.6, 'pano', linha=False)
    perto()
    t.forma([(10 + dx, 6 + dy), (11 + dx, 3 + dy), (13 + dx, 5 + dy), (15 + dx, 2.6 + dy), (16 + dx, 6 + dy)], 'pano', linha=False)
    hx, hy = 17.6 + dx, 6.6 + dy
    t.bola(hx, hy, 2.8, 2.4, 'pedra')
    t.px(hx - 2, hy - 3, 'cinza3'); t.px(hx - 2, hy - 2, 'cinza2'); t.px(hx, hy - 3, 'cinza3'); t.px(hx, hy - 2, 'cinza2')
    t.membro([(hx + 2, hy + 0.6), (hx + 4.4, hy + 0.8)], [2, 1.6], 'pano')
    t.px(hx + 5, hy, 'ink'); t.px(hx + 1, hy - 0.6, 'fogo2')
    if gesto == 'agir':
        t.linha(hx + 2, hy + 2, hx + 4, hy + 2, 'rubro2'); t.px(hx + 4, hy + 1.4, 'branco'); t.linha(hx + 2, hy + 3, hx + 4, hy + 3, 'cinza2')
    return t


# --------------------------------------------------------------------- povos

# Onde a mão segura a ferramenta, contado do pé: erguida e no fim do golpe.
MAO = ((4, -8), (6, -4))


def gente(t, gesto, i, pele, cabeca, arma=None, ferro=False, calca='escuro', largo=0.0):
    """O corpo comum dos povos: cabeça grande, túnica da cor do reino, pernas curtas."""
    b = sobe(gesto, i)
    pe = 14.4
    a = c = (0, 0)
    if gesto == 'andar':
        a, c = passo(i / 4, 2.2, 1.7), passo(i / 4 + 0.5, 2.2, 1.7)
    elif gesto in ('agir', 'atira') and i > 0:
        a, c = (-1, 0), (1.4, 0)
    elif gesto == 'come':
        b += 1
    t.membro([(9.4, 11), (9.6 + c[0], pe + c[1])], [2, 1.9], calca)
    t.membro([(6.8, 11), (6.6 + a[0], pe + a[1])], [2, 1.9], calca)
    mao = {'agir': ((11, 7), (15, 10), (14, 13)), 'lida': ((12, 7), (14, 11)),
           'atira': ((13, 9), (13.6, 8.4)), 'come': ((11.4, 8.4), (11, 6.6))}.get(gesto)
    mx, my = mao[i] if mao else (12.2 + a[0] * 0.8, 11 + b)
    t.membro([(5.6 - largo, 8.6 + b), (4.4 - largo - a[0] * 0.8, 11 + b)], [1.8, 1.6], 'roupa')
    t.forma([(5 - largo, 7 + b), (11 + largo, 7 + b), (12 + largo, 13 + b), (4.2 - largo, 13 + b)], 'roupa')
    t.linha(5 - largo, 11 + b, 11 + largo, 11 + b, 'terra1')
    t.px(8, 11 + b, 'fogo2')
    if gesto == 'agir' and i == 0 and arma:
        arma(t, mx, my, 0, ferro)
    cabeca(t, b, ferro)
    if gesto == 'agir' and i > 0 and arma:
        arma(t, mx, my, i, ferro)
    if gesto == 'atira':
        arco(t, mx, my, i)
    if gesto == 'come':
        t.bola(mx + 1.4, my, 1.3, 1.3, 'brasa')
    t.membro([(10.8 + largo, 8.8 + b), (mx, my)], [1.8, 1.7], 'roupa')
    t.px(mx, my, pele); t.px(mx, my + 1, pele)
    if gesto == 'atira':
        t.px(mx + 1, my, 'areia1')
    return t


def arco(t, x, y, i):
    """O arco, solto ou puxado."""
    puxa = 3 if i == 1 else 0
    t.linha(x + 1, y - 5, x + 3, y - 2, 'terra3'); t.linha(x + 3, y - 2, x + 3, y + 2, 'areia1'); t.linha(x + 3, y + 2, x + 1, y + 5, 'terra3')
    t.linha(x + 1, y - 5, x + 1 - puxa, y, 'branco'); t.linha(x + 1 - puxa, y, x + 1, y + 5, 'branco')
    if puxa:
        t.linha(x - 2, y, x + 5, y, 'areia2'); t.px(x + 5, y, 'cinza3')


def cabo(t, x, y, i, comprido, cabeca):
    """Uma arma de cabo: para trás, para a frente, no chão. ``cabeca(px, py, ux, uy)`` desenha a ponta."""
    g = math.radians((-115, -20, 35)[i])
    ux, uy = math.cos(g), math.sin(g)
    t.membro([(x - ux * 2, y - uy * 2), (x + ux * comprido, y + uy * comprido)], [1.1, 1.1], 'madeira')
    cabeca(x + ux * comprido, y + uy * comprido, ux, uy)


def lanca(t, x, y, i, ferro):
    cor = 'pano' if ferro else 'pedra'
    cabo(t, x, y, i, 7, lambda a, b, u, v: t.membro([(a, b), (a + u * 3, b + v * 3)], [2.6, 0.8], cor))


def clava(t, x, y, i, ferro):
    if ferro:
        cabo(t, x, y, i, 6, lambda a, b, u, v: (t.bola(a - v * 1.6, b + u * 1.6, 2.2, 2.2, 'pano'), t.bola(a + v * 1.4, b - u * 1.4, 1.6, 1.6, 'pano')))
    else:
        cabo(t, x, y, i, 5, lambda a, b, u, v: t.bola(a, b, 2.2, 2.4, 'pedra'))


def elmo(t, b, largo=0):
    t.bola(8, 2.4 + b, 4 + largo, 2.8, 'pano')
    t.linha(4 - largo, 4 + b, 12 + largo, 4 + b, 'cinza1')
    t.px(8, -0.4 + b, 'fogo2')


def orelhudo(gesto, i, ferro=False, arma=lanca):
    """Orelhas compridas para os lados, capuz de folha."""
    t = Tela(32, 24, 6, 7)

    def cabeca(t, b, ferro):
        t.membro([(5, 5 + b), (0.6, 3 + b)], [2.4, 0.9], 'pele')
        t.bola(8, 4.4 + b, 4, 3.6, 'pele')
        t.membro([(11, 5 + b), (14.6, 3 + b)], [2.2, 0.9], 'pele')
        if ferro:
            elmo(t, b - 0.6)
        else:
            t.forma([(3.6, 4 + b), (4.4, 1 + b), (8, -0.6 + b), (11.8, 1.6 + b), (12, 3 + b), (8, 2.6 + b), (5, 5 + b)], 'folha')
        t.px(9, 5 + b, 'ink'); t.px(11, 5 + b, 'ink')
    return gente(t, gesto, i, 'pele', cabeca, arma, ferro)


def chifrudo(gesto, i, ferro=False, arma=clava):
    """Largo, verde, dois chifres para cima e presas."""
    t = Tela(32, 24, 6, 7)

    def cabeca(t, b, ferro):
        t.bola(8, 5 + b, 4.6, 3.6, 'folha')
        if ferro:
            elmo(t, b, 0.6)
        t.membro([(4.6, 3 + b), (3, 1 + b), (3.4, -1.4 + b)], [2.4, 1.8, 0.8], 'chifre')
        t.membro([(11, 3 + b), (13, 1 + b), (12.6, -1.4 + b)], [2.4, 1.8, 0.8], 'chifre')
        if not ferro:
            t.linha(6, 3 + b, 10, 3 + b, 'mata1')
        t.px(7, 5 + b, 'fogo3'); t.px(10, 5 + b, 'fogo3')
        t.px(7, 7 + b, 'branco'); t.px(11, 7 + b, 'branco')
    return gente(t, gesto, i, 'mata3', cabeca, arma, ferro, largo=0.6)


# ------------------------------------------------------------------ monstros

def trolho(gesto, i):
    """Gigante de pedra: ombros de rochedo com musgo, braços até o chão, olhos de brasa."""
    t = Tela(36, 36)
    b = sobe(gesto, i)
    a = passo(i / 4, 3, 2.4) if gesto == 'andar' else (0, 0)
    c = passo(i / 4 + 0.5, 3, 2.4) if gesto == 'andar' else (0, 0)
    t.membro([(20, 23), (21 + c[0], 32 + c[1])], [6, 6.4], ('ink', 'ink', 'cinza1', 'cinza2'))
    t.membro([(9, 14 + b), (6 - a[0] * 0.6, 22 + b), (6 - a[0], 28 + b)], [6, 5, 7], ('ink', 'ink', 'cinza1', 'cinza2'))
    t.membro([(13, 23), (12 + a[0], 32 + a[1])], [6.4, 7], 'pedra')
    t.bola(16.5, 17 + b, 9.6, 9, 'pedra')
    t.bola(12, 10 + b, 6.4, 5, 'pedra', linha=False)
    t.bola(23, 11 + b, 6, 5, 'pedra')
    for x, y, r in ((9, 6.6, 2.6), (13, 5.4, 2.8), (24, 7.4, 2.8), (17, 8.4, 2.2)):
        t.bola(x, y + b, r + 0.8, r * 0.7, 'folha', linha=False)
    t.linha(13, 18 + b, 16, 21 + b, 'ink'); t.linha(16, 21 + b, 15, 24 + b, 'ink'); t.linha(20, 16 + b, 22, 19 + b, 'cinza1')
    t.bola(20, 11.5 + b, 5, 4.6, 'pedra')
    t.linha(17, 9.6 + b, 23, 9.6 + b, 'ink')
    for x in (19, 22):
        t.px(x, 11 + b, 'fogo2'); t.px(x + 1, 11 + b, 'fogo1')
    t.linha(18, 14 + b, 22, 14 + b, 'ink'); t.px(19, 13 + b, 'branco'); t.px(22, 13 + b, 'branco')
    if gesto == 'agir':
        m = ((22, 3), (27, 8), (29, 28))[i]
        t.membro([(25, 13), ((25 + m[0]) / 2 + 3, (13 + m[1]) / 2), m], [6.4, 5.4, 7.4], 'pedra')
        if i < 2:
            t.bola(m[0] + 1, m[1] - 1, 4.4, 4, ('ink', 'terra2', 'terra3', 'areia1'))
    else:
        t.membro([(25, 14 + b), (29 + a[0] * 0.6, 21 + b), (28.6 + a[0], 28 + b)], [6.4, 5.4, 7.4], 'pedra')
        t.linha(27 + a[0], 30 + b, 27 + a[0], 31 + b, 'ink'); t.linha(30 + a[0], 30 + b, 30 + a[0], 31 + b, 'ink')
    return t


# ---------------------------------------------------------------- lendárias

def cinzarra(gesto, i):
    """A dragoa da cinza: pescoço em S, asas de brasa rasgadas, cauda com ponta de lança."""
    t = Tela(96, 72)
    fase = i % 4
    bate = (-1.0, -0.35, 0.75, 0.2)[fase]
    b = (2, 0, -2, 0)[fase]
    ox, oy = 44, 40 + b

    def asa(rx, ry, tam, rampa, membrana, longe):
        # ombro -> cotovelo -> três dedos; a membrana entre eles é recortada
        s = bate
        cot = (rx - 8 * tam, ry - 16 * tam * (0.55 - s * 0.6))
        dedos = [(rx - 4 * tam, ry + (-32 if s < 0 else -30 + 34 * s) * tam),
                 (rx - 22 * tam, ry + (-26 + 34 * max(s, -0.3)) * tam),
                 (rx - 34 * tam, ry + (-12 + 26 * max(s, -0.4)) * tam)]
        borda = [(rx, ry), cot, dedos[0]]
        for k in range(2):
            p, q = dedos[k], dedos[k + 1]
            borda += [((p[0] + q[0]) / 2 + 3 * tam, (p[1] + q[1]) / 2 + 5 * tam), q]
        borda += [(rx - 20 * tam, ry + 4 * tam + 6 * s), (rx - 8 * tam, ry + 6 * tam)]
        t.forma(borda, membrana)
        for d in dedos:
            t.membro([cot, d], [2.2 * tam, 1], rampa, linha=False)
        t.membro([(rx, ry), cot], [4.4 * tam, 3 * tam], rampa)
        t.membro([(cot[0], cot[1]), (cot[0] + 2, cot[1] - 3)], [1.6, 0.8], 'chifre')

    asa(ox + 8, oy - 6, 0.86, 'brasa', ('ink', 'ink', 'rubro1', 'rubro2'), True)
    # cauda
    t.membro([(ox - 10, oy + 4), (ox - 22, oy + 10), (ox - 32, oy + 8 - b), (ox - 40, oy + 1 - 2 * b)], [10, 7, 4.4, 2], 'brasa')
    px, py = ox - 40, oy + 1 - 2 * b
    t.forma([(px + 2, py + 3), (px - 5, py + 1), (px - 1, py - 6), (px + 3, py - 1)], 'fogo')
    # patas recolhidas
    t.membro([(ox - 6, oy + 6), (ox - 10, oy + 13), (ox - 5, oy + 16)], [6, 4, 2.4], ('ink', 'ink', 'rubro1', 'rubro2'))
    t.bola(ox, oy, 14, 8.6, 'brasa', gira=-0.12)
    t.bola(ox + 2, oy + 4.4, 10.5, 4.2, 'fogo', linha=False)
    for k in range(5):
        t.linha(ox - 6 + 4 * k, oy + 2.4 + (k == 0), ox - 7 + 4 * k, oy + 7.4 - (k > 3), 'rubro2')
    t.membro([(ox + 8, oy + 5), (ox + 7, oy + 13), (ox + 12, oy + 16)], [6, 4, 2.4], 'brasa')
    for k in range(3):
        t.px(ox + 11 + 2 * k, oy + 17, 'branco'); t.px(ox - 6 + 2 * k, oy + 17, 'cinza3')
    # pescoço em S e cabeça
    abre = gesto == 'agir'
    cx, cy = ox + 34, oy - 16 + (3 if abre else 0)
    t.membro([(ox + 10, oy - 3), (ox + 20, oy - 8), (ox + 22, oy - 17), (cx - 3, cy - 1)], [11, 8, 6.4, 6], 'brasa')
    for k, (x, y) in enumerate(((ox + 13, oy - 11), (ox + 17, oy - 16), (ox + 19, oy - 21), (ox + 24, oy - 23), (ox - 2, oy - 10), (ox - 8, oy - 9), (ox + 4, oy - 10))):
        t.forma([(x - 2, y + 2), (x - 1, y - 3), (x + 2.6, y + 2)], 'fogo')
    t.membro([(cx - 3, cy - 3), (cx - 9, cy - 7), (cx - 14, cy - 7)], [3, 2.2, 1], 'chifre')
    t.membro([(cx, cy - 4), (cx - 4, cy - 10), (cx - 9, cy - 12)], [3, 2.2, 1], 'chifre')
    if abre:
        t.forma([(cx, cy + 2), (cx + 12, cy + 7), (cx + 11, cy + 9), (cx - 2, cy + 6)], 'brasa')
        t.forma([(cx + 2, cy + 2), (cx + 13, cy + 1), (cx + 11, cy + 6)], 'luz', linha=False)
    t.bola(cx + 1, cy, 5.4, 4.4, 'brasa')
    t.forma([(cx + 1, cy - 3), (cx + 13, cy - 1), (cx + 14, cy + 2), (cx + 2, cy + 3.6)], 'brasa', linha=False)
    if not abre:
        t.forma([(cx, cy + 3), (cx + 12, cy + 2.6), (cx + 11, cy + 5), (cx, cy + 5.4)], ('ink', 'rubro1', 'rubro1', 'rubro2'))
    for k in range(3):
        t.px(cx + 6 + 3 * k, cy + 3, 'branco')
    t.px(cx + 12, cy - 1, 'ink')
    t.px(cx + 3, cy - 1, 'fogo3'); t.px(cx + 4, cy - 1, 'fogo3'); t.px(cx + 4, cy, 'ink'); t.linha(cx + 1, cy - 3, cx + 5, cy - 2, 'ink')
    # asa de perto, por cima de tudo
    asa(ox + 2, oy - 6, 1.0, 'brasa', ('rubro1', 'rubro2', 'rubro3', 'fogo1'), False)
    return t


PE = {'cinzarra': (44, 57)}
GENTE = (orelhudo, chifrudo)
BICHOS = (cervo, galhudo, lobo, lanudo, bisonho, ursao, gaivao)
SERES = {f.__name__: f for f in GENTE + BICHOS + (trolho, cinzarra)}
# Quem cai de lado; os de quatro patas ficam de patas para cima.
DE_LADO = {f.__name__ for f in GENTE + (trolho, gaivao)}


def pe_de(nome, t):
    """O ponto que fica na posição do ser no mapa, contado do canto da tela."""
    if nome in PE:
        return PE[nome]
    if t.ox == 6 and t.oy == 7:
        return 14, 22
    return t.w // 2, t.h - 2


def quadro(nome, gesto, i, cria=False, **mais):
    """Um quadro pronto, com contorno. ``cria`` é o filhote: menor, sem arma."""
    f = SERES[nome]
    if cria and nome in {g.__name__ for g in GENTE}:
        mais['arma'] = None
    if gesto == 'morrer':
        t = f('parado', 0, **mais)
        if cria:
            t = t.menor(0.62)
        t = t.contorno()
        if nome in DE_LADO:
            return t.deitado(-45 if i == 0 else -90)
        return t.deitado(-28) if i == 0 else t.virado()
    t = f(gesto, i, **mais)
    if cria:
        t = t.menor(0.62)
    return t.contorno()


def todos():
    """(nome, quadro, pé) de tudo o que vai para o jogo."""
    gente = {f.__name__ for f in GENTE}
    for nome in SERES:
        grupos = [('', {})]
        if nome != 'galhudo' and nome not in ('trolho', 'cinzarra'):
            grupos.append(('.cria', {'cria': True}))
        if nome in gente:
            grupos.append(('.ferro', {'ferro': True}))
        for sufixo, mais in grupos:
            for gesto, n in (QUADROS_GENTE if nome in gente else QUADROS).items():
                for i in range(n):
                    t = quadro(nome, gesto, i, **mais)
                    yield '%s%s/%s/%d' % (nome, sufixo, gesto, i), t, pe_de(nome, t)


if __name__ == '__main__':
    import sys
    from atelie import folha
    saida = sys.argv[1]
    for nome in (sys.argv[2:] or SERES):
        gestos = QUADROS_GENTE if SERES[nome] in GENTE else QUADROS
        qs = [quadro(nome, g, i) for g, n in gestos.items() for i in range(n)]
        if qs[0].w < 60:
            qs += [quadro(nome, g, i, cria=True) for g, i in (('parado', 0), ('andar', 0), ('morrer', 1))]
        folha(qs, 6 if qs[0].w < 30 else 5 if qs[0].w < 60 else 3, por_linha=20 if qs[0].w < 60 else 4).save('%s/%s.png' % (saida, nome))
