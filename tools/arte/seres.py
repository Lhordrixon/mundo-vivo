"""Os seres. Cada função devolve um quadro: (gesto, i) -> Tela.

Gestos: parado (2), andar (4), agir (3), morrer (2). Todos olham para a direita.
"""
import math
import os
import miudos
from atelie import Tela, passo

QUADROS = {'parado': 2, 'andar': 4, 'agir': 3, 'morrer': 2}
# Gente faz mais coisas: trabalha, atira e come.
QUADROS_GENTE = dict(QUADROS, atira=2, come=2, corta=4, quebra=4, planta=5, colhe=4, ergue=3, forja=3, leva=4, fala=4, foge=4, danca=4, luto=2, aponta=2, dorme=2, susto=2, balde=3, varre=3, senta=4, prega=3)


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
    """Ar: ave pequena e clara, asas em V que batem."""
    t = Tela(13, 11)
    fase = i % 4 if gesto == 'andar' else 1 if gesto == 'parado' else (0, 3, 3)[i % 3]
    ponta = (-4, -2, 2, -1)[fase]
    y = 6
    d = 1 if gesto == 'agir' else 0
    for x0, x1, c in ((5, 1, 'cinza3'), (7, 10, 'branco')):
        for k in range(5):
            x, yy = x0 + (x1 - x0) * k / 4, y + ponta * k / 4
            t.px(x, yy, 'cinza2' if k == 4 else c); t.px(x, yy + 1, 'cinza3')
    for x in range(3, 9):
        t.px(x, y + 1, 'branco')
    t.px(8, y + d, 'branco'); t.px(9, y + d, 'branco'); t.px(9, y + d - 1, 'branco'); t.px(10, y + d, 'fogo2')
    return t


def rasante(gesto, i):
    """Ar: a ave de rapina, asas largas e dedos abertos, garras à frente no bote."""
    t = Tela(26, 20)
    fase = i % 4 if gesto == 'andar' else (1, 2)[i % 2] if gesto == 'parado' else (0, 1, 1)[i % 3]
    ponta = (-7, -3, 4, 0)[fase]
    y = 11
    d = 3 if gesto == 'agir' else 0
    t.forma([(13, y - 1), (9, y - 3 + ponta * 0.4), (3, y + ponta), (1, y + ponta + 3), (6, y + 3 + ponta * 0.5), (13, y + 2)], 'escuro')
    t.forma([(9, y), (3, y - 1 + d * 0.4), (2, y + 2), (4, y + 4), (10, y + 2.6)], 'pelo')
    t.linha(3, y, 3, y + 3, 'areia2')
    t.bola(13, y + 1, 4.6, 2.7, 'pelo', gira=0.3 if d else 0.1)
    for x in (12, 14, 16):
        t.px(x, y + 2, 'areia2')
    t.forma([(13, y - 1), (15, y - 4 + ponta * 0.4), (21, y + ponta - 1), (23, y + ponta + 2), (18, y + 2 + ponta * 0.5), (14, y + 2)], 'pelo')
    for k in range(3):
        t.px(20 + k, y + ponta + 1 + k, 'terra1')
    t.bola(17.6, y - 0.4 + d * 0.6, 2.4, 2.1, 'la')
    t.px(20, y + d * 0.6, 'fogo2'); t.px(21, y + 1 + d * 0.6, 'fogo1'); t.px(18, y - 1 + d * 0.6, 'ink')
    if d:
        for x in (13, 16):
            t.linha(x, y + 4, x + 1, y + 6, 'fogo2'); t.px(x + 2, y + 6, 'fogo1')
    return t


def saltico(gesto, i):
    """Miúdo: orelhas em pé, rabo de algodão; anda aos pulos."""
    t = Tela(16, 22, 0, 8)
    anda = gesto == 'andar'
    ar = (0, -3, -5, -2)[i] if anda else 0
    # Agachado, empurra com as de trás, esticado no ar, pousa nas da frente.
    tras = ((6, 12), (2.2, 12.4), (2.6, 10.6), (5, 11))[i] if anda else (6, 12)
    frente = ((9, 12), (10.4, 11.4), (12.6, 10.6), (11.4, 12.6))[i] if anda else (9, 12)
    estica = anda and i in (1, 2)
    come = gesto == 'agir'
    t.bola(2.6, 9.6 + ar, 1.6, 1.6, 'la')
    t.membro([(5, 10 + ar), (tras[0], tras[1] + ar)], [2.6, 1.6], 'pelo')
    t.bola(6, 9 + ar, 3.6 + estica * 0.6, 3 - estica * 0.5, 'mel')
    t.membro([(9, 9.4 + ar), (frente[0], frente[1] + ar)], [1.8, 1.4], 'mel')
    hy = 6 + ar + (2 + i % 2 if come else (0, 1)[i % 2] if gesto == 'parado' else (0, 0, -1, 1)[i] if anda else 0)
    deita = (0, 1, 1.6, 0.4)[i] if anda else 0
    t.membro([(9, hy - 1), (8.4 - deita, hy - 6.4 + deita * 0.5)], [1.9, 1.3], 'mel')
    t.membro([(11, hy - 1), (11.4 - deita * 1.2, hy - 6 + deita * 0.5)], [1.9, 1.3], 'mel')
    t.px(11, hy - 4, 'rosa'); t.px(11, hy - 3, 'rosa')
    t.bola(10.6, hy, 2.5, 2.1, 'mel')
    t.px(11, hy, 'ink'); t.px(13, hy + 1, 'rosa')
    return t


def javardo(gesto, i):
    """Mata: baixo, cerdas no lombo, focinho de pá e presas curvas."""
    t = Tela(27, 18, 1, 1)
    b = sobe(gesto, i)
    perto = quatro_patas(t, gesto, i, 6, 13, 15, 2, 'escuro', ('ink', 'ink', 'terra1', 'terra1'), 2.4, 1.6)
    dx, dy = ((-1, 1), (3, 2), (1, 0))[i] if gesto == 'agir' else (0, 0)
    t.linha(2 + dx, 7 + b, 1 + dx, 5 + b, 'terra3')
    t.bola(8 + dx, 8.6 + b, 6, 4.2, 'escuro')
    for k in range(6):
        t.linha(5 + k * 2 + dx, 5 + b, 4 + k * 2 + dx, 2 + b + (k % 2), 'terra1' if k % 2 else 'terra3')
    t.bola(14 + dx, 9 + b + dy, 4, 3.6, 'escuro')
    perto()
    t.membro([(16 + dx, 10 + b + dy), (20 + dx, 11 + b + dy)], [4, 3], 'pelo')
    t.px(21 + dx, 10 + b + dy, 'rosa'); t.px(21 + dx, 11 + b + dy, 'rosa'); t.px(21 + dx, 12 + b + dy, 'rubro2')
    t.linha(18 + dx, 11 + b + dy, 19 + dx, 8 + b + dy, 'branco'); t.px(20 + dx, 7 + b + dy, 'branco')
    t.px(12 + dx, 5 + b + dy, 'terra2'); t.px(12 + dx, 4 + b + dy, 'terra2'); t.px(16 + dx, 8 + b + dy, 'fogo2')
    return t


def cascudo(gesto, i):
    """Praia e água: casco de gomos, cabeça que se encolhe, nadadeiras."""
    t = Tela(24, 15)
    b = 0
    dentro = gesto == 'agir'
    a = (-1.4, 0, 1.4, 0)[i % 4] if gesto == 'andar' else 0
    if not dentro:
        t.membro([(7, 10), (4 - a, 13)], [3, 1.8], 'lago'); t.membro([(15, 10), (17 + a, 13)], [3, 1.8], 'lago')
        t.membro([(16, 9), (19, 8 + (i % 2 if gesto == 'parado' else 0))], [2.6, 2.4], 'lago')
        t.bola(20, 7 + (i % 2 if gesto == 'parado' else 0), 2.3, 2, 'lago')
        t.px(21, 6 + (i % 2 if gesto == 'parado' else 0), 'ink')
        t.membro([(4, 10), (2, 11)], [1.6, 0.8], 'lago')
    t.forma([(3, 11 + b), (4, 6 + b), (8, 2.4 + b), (13, 2.4 + b), (17, 6 + b), (18.4, 11 + b)], 'folha')
    for x0, y0, x1, y1 in ((8, 3, 7, 10), (13, 3, 14, 10), (4, 7, 17, 7)):
        t.linha(x0, y0 + b, x1, y1 + b, 'mata1')
    t.linha(3, 11 + b, 18, 11 + b, 'areia1'); t.linha(4, 12 + b, 17, 12 + b, 'terra3')
    if dentro:
        t.px(17, 9 + (i % 2), 'fogo3'); t.px(15, 9 + (i % 2), 'fogo3')
    return t


def espuma(t, y, meios, i):
    """A tona da água: esconde a barriga de quem nada e abre um risco de espuma. Vai por cima do contorno."""
    for (px, py) in [q for q in t.p if q[1] > y * t.k]:
        del t.p[(px, py)]
    t.tona = int(round(y * t.k))
    t.espuma = []
    for meio, raio in meios:
        for k in range(-raio, raio + 1):
            x = int(meio) + k
            if abs(k) == raio or (k + i) % 5:
                t.espuma.append((x, y + (1 if abs(k) < raio - 1 else 0), 'branco' if (k + i) % 3 else 'mar4'))


def barbatao(gesto, i):
    """Água: barbatana cortando as ondas; no bote, salta de boca aberta."""
    t = Tela(34, 26)
    if gesto == 'agir' and i > 0:
        g = (0, -0.75, -0.2)[i]
        t.bola(16, 13, 11, 4.4, 'agua', gira=g)
        c, s = math.cos(g), math.sin(g)
        def p(x, y): return 16 + x * c - y * s, 13 + x * s + y * c
        t.bola(*p(1, 2.4), 8, 2, 'la', linha=False, gira=g)
        t.forma([p(-2, -3), p(-4, -9), p(3, -4)], 'agua')
        t.forma([p(-9, 0), p(-15, -5), p(-12, 0), p(-14, 5)], 'agua')
        t.forma([p(2, 3), p(-1, 8), p(5, 4)], 'agua')
        t.forma([p(6, 1), p(12, -1.6), p(9, 4)], 'brasa')
        for k in range(3):
            t.px(*p(7.4 + k * 1.6, 0.4 - k * 0.5), 'branco')
        t.px(*p(6, -2), 'ink')
        return t
    s = (0, 1, 0, -1)[i % 4]
    y = 19 + (i % 2 if gesto == 'parado' else 0)
    t.forma([(5, y), (0, y - 6 + s), (3, y - 1), (1, y + 3 + s)], 'agua')
    t.bola(16, y, 12, 4.6, 'agua')
    t.forma([(13, y - 3), (11, y - 12), (15, y - 9), (20, y - 3)], 'agua')
    t.px(24, y - 1, 'ink'); t.px(25, y - 1, 'branco')
    t.linha(20, y - 1, 20, y + 1, 'mar1'); t.linha(18, y - 1, 18, y + 1, 'mar1')
    espuma(t, y + 1, ((15, 13),), i)
    return t


def prateado(gesto, i):
    """Água: dois peixes que saltam em arco, um atrás do outro."""
    t = Tela(28, 24)

    def peixe(x, y, g, k):
        c, s = math.cos(g), math.sin(g)
        def p(a, b): return x + a * k * c - b * k * s, y + a * k * s + b * k * c
        t.forma([p(-3.4, 0), p(-7.4, -3.4), p(-6.2, 0), p(-7.4, 3.4)], 'fogo')
        t.forma([p(-2, -1.6), p(0, -4.2), p(2, -1.6)], 'fogo')
        t.bola(x, y, 4.8 * k, 2.5 * k, ('mar1', 'mar3', 'mar4', 'branco'), gira=g)
        t.px(*p(2.8, -0.6), 'ink')
    fase = i / {'andar': 4, 'agir': 3, 'parado': 2}[gesto]
    alto = {'agir': 13, 'andar': 9, 'parado': 1.5}[gesto]
    for x, atraso, k in ((9, 0.0, 1.0), (20, 0.5, 0.75)):
        f = (fase + atraso + 0.12) % 1
        peixe(x, 19 - alto * math.sin(math.pi * f), (f - 0.5) * 1.8 if alto > 2 else 0, k)
    espuma(t, 19, ((9, 6), (20, 5)), i)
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


# As poses dos ofícios. Tudo no corpo inteiro, e exagerado: de longe, quem conta
# o que a pessoa faz é a silhueta. Por quadro: quanto o tronco se inclina, quanto
# se abaixa, onde vão os pés e as mãos, e a ferramenta com o ângulo dela.
POSES = {
    'corta': [(-1.5, 0, (-1, 2), (4, 4), (3, 2), ('machado', -150)), (0, -1, (-1, 2), (8, 0), (10, -1), ('machado', -80)),
              (3, 1, (-2, 3), (13, 8), (15, 9), ('machado', 5)), (2, 1, (-2, 3), (12, 9), (14, 9), ('machado', -5))],
    'quebra': [(-1, 0, (-2, 2), (6, 0), (4, -2), ('picareta', -130)), (1, -1, (-2, 2), (10, -1), (12, -2), ('picareta', -60)),
               (3.5, 3, (-2, 3), (13, 10), (15, 11), ('picareta', 38)), (3, 2, (-2, 3), (12, 9), (14, 9), ('picareta', 15))],
    'planta': [(1, 0, (-1, 2), (9, 4), (12, 3), ('enxada', -50)), (3.5, 1.5, (-2, 3), (12, 7), (15, 8), ('enxada', 38)),
               (2.5, 1.5, (-2, 3), (9, 8), (12, 9), ('enxada', 42)), (1, 0, (-1, 2), (6, 11), (15, 7), ('semente', 0)),
               (1, 0, (-1, 2), (6, 11), (16, 9), ('semente', 1))],
    'colhe': [(3, 2, (-2, 3), (15, 10), (5, 7), ('foice', -140)), (4, 2, (-2, 3), (16, 9), (14, 11), ('foice', 5)),
              (0, 0, (-1, 2), (5, 11), (13, -1), ('feixe', 0)), (0, -1, (-1, 2), (5, 11), (13, -2), ('feixe', 0))],
    'ergue': [(-1, 0, (-2, 2), (13, 9), (6, 0), ('martelo', -125)), (2, 1, (-2, 2), (14, 10), (13, 7), ('martelo', 8)),
              (1, 0, (-2, 2), (14, 10), (11, 3), ('martelo', -45))],
    'fala': [(0, 0, (0, 0), (4, 11), (14, 7), None), (0, -1, (0, 0), (4, 11), (14, 3), None),
             (0, 0, (0, 0), (2, 8), (13, 9), None), (0.6, 0, (0, 0), (4, 11), (12, 11), None)],
    'danca': [(-1, 0, (-3, 0), (0, 2), (14, 9), None), (0, -3, (-2, 2), (1, -1), (15, -1), None),
              (1, 0, (0, 3), (2, 9), (16, 2), None), (0, 2, (-2, 2), (2, 8), (14, 8), None)],
    'luto': [(1, 1, (0, 0), (10, 11), (11, 11), None)],
    'aponta': [(-1, 0, (-1, 1), (4, 11), (14, -2), None), (-1, -1, (-1, 1), (4, 11), (15, -3), None)],
}
SO_ADULTO = {'corta', 'quebra', 'planta', 'colhe', 'ergue', 'forja', 'atira', 'varre', 'prega'}
LAMINA = {'machado', 'picareta', 'enxada', 'foice', 'martelo'}


def utensilio(t, x, y, nome, graus, ferro):
    """A ferramenta na mão, grande o bastante para se ver de longe."""
    if nome == 'semente':
        for k in range(3):
            t.px(x + 1.8 + 1.9 * k, y + 1 + (5 if graus else 2) + k * 1.8, 'fogo3')
        return
    if nome == 'feixe':
        t.forma([(x - 4, y - 6), (x + 5, y - 6), (x + 1.8, y), (x + 4, y + 3), (x - 3, y + 3), (x - 0.8, y)], 'luz')
        t.linha(x - 1, y, x + 2, y, 'terra2')
        return
    g = math.radians(graus)
    u, v = math.cos(g), math.sin(g)
    n = 6 if nome in ('martelo', 'foice') else 9
    a, b = x + u * n, y + v * n
    t.membro([(x - u * 3, y - v * 3), (a, b)], [1.6, 1.6], ('terra1', 'terra3', 'areia1', 'areia1'))
    cor = ('cinza1', 'cinza3', 'branco', 'branco') if ferro else ('ink', 'cinza2', 'cinza3', 'cinza3')
    if nome == 'machado':
        t.forma([(a - u * 4, b - v * 4), (a - v * 5 - u * 4, b + u * 5 - v * 4), (a - v * 5 + u * 3, b + u * 5 + v * 3), (a + u * 1.5, b + v * 1.5)], cor, luz=0.7)
    elif nome == 'picareta':
        t.membro([(a + v * 6 - u * 3, b - u * 6 - v * 3), (a + u, b + v), (a - v * 6 - u * 3, b + u * 6 - v * 3)], [1.6, 3, 1.6], cor)
    elif nome == 'martelo':
        t.membro([(a + v * 3, b - u * 3), (a - v * 3.4, b + u * 3.4)], [4, 4], cor)
    elif nome == 'enxada':
        t.membro([(a, b), (a - v * 5 - u * 1.5, b + u * 5 - v * 1.5)], [2.4, 3.4], cor)
    elif nome == 'foice':
        t.membro([(a, b), (a - v * 4 + u * 4, b + u * 4 + v * 4), (a - v * 8, b + u * 8)], [2, 2, 1.4], cor)


def gente(t, gesto, i, pele, cabeca, arma=None, ferro=False, calca='escuro', largo=0.0, atras=None, traje=None, outro=None):
    """O corpo comum dos povos: cabeça grande, túnica da cor do reino, pernas curtas.

    ``outro`` troca as cores da cabeça e alonga a túnica: outra pessoa do mesmo povo.
    """
    b = sobe(gesto, i)
    pe = 14.4
    a = c = (0, 0)
    pose = POSES.get(gesto)
    inclina = 0
    mao_atras = None
    coisa = None
    if gesto in ('andar', 'leva'):
        a, c = passo(i / 4, 2.6, 2), passo(i / 4 + 0.5, 2.6, 2)
        b = (0, -1, 0, -1)[i]
        if gesto == 'leva':
            mao_atras = (3.4 - largo, -0.6 + b)
    elif gesto == 'foge':
        a, c = passo(i / 4, 4.4, 3.4), passo(i / 4 + 0.5, 4.4, 3.4)
        b = (0, -2, 0, -2)[i]
        inclina = 2.4
        mao_atras = (1 - largo, (-2, 1, -2, 1)[i] + b)
    elif gesto in ('agir', 'atira') and i > 0:
        a, c = (-1, 0), (1.4, 0)
    elif gesto == 'come':
        b += 1
    elif pose:
        inclina, b, (pa, pc), mao_atras, frente, coisa = pose[i]
        a, c = (pa, 0), (pc, 0)
        if gesto == 'danca':
            a, c = (pa, -2.4 if i in (0, 1) else 0), (pc, -2.4 if i in (1, 2) else 0)
    if atras:
        atras(t, b)
    t.membro([(9.4, 11), (9.6 + c[0], pe + c[1])], [2, 1.9], calca)
    t.membro([(6.8, 11), (6.6 + a[0], pe + a[1])], [2, 1.9], calca)
    mao = {'agir': ((11, 7), (15, 10), (14, 13)), 'atira': ((13, 9), (13.6, 8.4)), 'come': ((11.4, 8.4), (11, 6.6))}.get(gesto)
    mx, my = mao[i] if mao else (12.2 + a[0] * 0.8, 11 + b)
    if gesto == 'leva':
        mx, my = 12.6 + largo, -0.6 + b
    elif gesto == 'foge':
        mx, my = 15 + largo, (1, -2, 1, -2)[i] + b
    elif pose:
        mx, my = frente
    grosso = 2.2 if pose or mao_atras else 1.8
    t.vai = (inclina * 0.5, 0)
    ombro = (5.6 - largo, 8.6 + b)
    if mao_atras:
        h = (mao_atras[0] - t.vai[0], mao_atras[1])
        t.membro([ombro, h], [grosso, 1.8], 'roupa')
        t.membro([h, (h[0], h[1] - 0.6)], [1.8, 1.8], (pele,) * 4, linha=False)
    else:
        t.membro([ombro, (4.4 - largo - a[0] * 0.8, 11 + b)], [1.8, 1.6], 'roupa')
    barra = 14.6 if outro else 13 + b
    t.forma([(5 - largo, 7 + b), (11 + largo, 7 + b), (12 + largo + (0.8 if outro else 0), barra), (4.2 - largo - (0.8 if outro else 0), barra)], 'roupa')
    if traje:
        traje(t, b)
    t.vai = (0, 0)
    if gesto == 'agir' and i == 0 and arma:
        arma(t, mx, my, 0, ferro)
    por_tras = coisa and coisa[0] in LAMINA and coisa[1] < -40
    if por_tras:
        utensilio(t, mx, my, *coisa, ferro=ferro)
    t.vai = (inclina + (1 if gesto == 'luto' else -0.8 if gesto == 'aponta' else 0), 1.6 if gesto == 'luto' else 0)
    t.troca = outro
    cabeca(t, b, ferro and not coisa)
    t.troca = None
    t.vai = (0, 0)
    if gesto == 'agir' and i > 0 and arma:
        arma(t, mx, my, i, ferro)
    if gesto == 'atira':
        arco(t, mx, my, i)
    if gesto == 'come':
        t.bola(mx + 1.4, my, 1.3, 1.3, 'brasa')
    if coisa and not por_tras:
        utensilio(t, mx, my, *coisa, ferro=ferro)
    t.membro([(10.8 + largo + inclina * 0.5, 8.8 + b), (mx, my)], [grosso, 1.9], 'roupa')
    t.px(mx, my, pele); t.px(mx, my + 1, pele)
    if pose or gesto in ('leva', 'foge'):
        t.px(mx + 1, my, pele)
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


def orelhudo(gesto, i, ferro=False, arma=lanca, outro=False):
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
    return gente(t, gesto, i, 'pele', cabeca, arma, ferro,
                 outro={'mata1': 'terra1', 'mata2': 'terra1', 'mata3': 'terra2', 'mata4': 'terra3'} if outro else None)


def chifrudo(gesto, i, ferro=False, arma=clava, outro=False):
    """Largo, roxo (verde, sumia na mata), dois chifres para cima e presas."""
    t = Tela(32, 24, 6, 7)

    def cabeca(t, b, ferro):
        t.bola(8, 5 + b, 4.6, 3.6, 'magia')
        if ferro:
            elmo(t, b, 0.6)
        t.membro([(4.6, 3 + b), (3, 1 + b), (3.4, -1.4 + b)], [2.4, 1.8, 0.8], 'chifre')
        t.membro([(11, 3 + b), (13, 1 + b), (12.6, -1.4 + b)], [2.4, 1.8, 0.8], 'chifre')
        if not ferro:
            t.linha(6, 3 + b, 10, 3 + b, 'roxo1')
        t.px(7, 5 + b, 'fogo3'); t.px(10, 5 + b, 'fogo3')
        t.px(7, 7 + b, 'branco'); t.px(11, 7 + b, 'branco')
    return gente(t, gesto, i, 'roxo3', cabeca, arma, ferro, largo=0.6,
                 outro={'roxo1': 'rubro1', 'roxo2': 'rubro2', 'roxo3': 'rosa', 'rosa': 'areia2'} if outro else None)


def tridente(t, x, y, i, ferro):
    cor = 'cinza3' if ferro else 'areia2'

    def ponta(a, b, u, v):
        for k in (-2, 0, 2):
            t.linha(a - v * k, b + u * k, a - v * k + u * 3, b + u * k + v * 3, cor)
        t.linha(a + v * 2, b - u * 2, a - v * 2, b + u * 2, cor)
    cabo(t, x, y, i, 6, ponta)


def garra(t, x, y, i, ferro):
    """Os toupeiros batem com as próprias unhas; de ferro, com luvas."""
    g = math.radians((-100, -10, 40)[i])
    for k in (-1, 0, 1):
        a = g + k * 0.45
        t.membro([(x + math.cos(a), y + math.sin(a)), (x + math.cos(a) * 5, y + math.sin(a) * 5)], [1.8, 0.8], 'pano' if ferro else 'osso')


def cajado(t, x, y, i, ferro):
    cabo(t, x, y, i, 6, lambda a, b, u, v: (t.bola(a, b, 2.6, 2, 'magia'), t.px(a + u * 4, b + v * 4, 'roxo3'), t.px(a + u * 3 - v * 3, b + v * 3 + u * 3, 'rosa')))


def guelrudo(gesto, i, ferro=False, arma=tridente, outro=False):
    """Gente da água: crista de barbatana, guelras, cauda de peixe e colar de concha."""
    t = Tela(32, 24, 6, 7)

    def cauda(t, b):
        s = (0, 1, 0, -1)[i % 4]
        t.membro([(5, 12 + b), (1.5, 13 + b), (-1, 11 + b + s)], [3.4, 2.4, 1.4], 'lago')
        t.forma([(-1, 11 + b + s), (-4.4, 7.6 + b + s), (-3.4, 11 + b + s), (-4.6, 14.4 + b + s)], 'agua')

    def traje(t, b):
        t.linha(5, 7 + b, 11, 7 + b, 'areia2'); t.px(6, 8 + b, 'branco'); t.px(8, 8 + b, 'rosa'); t.px(10, 8 + b, 'branco')

    def cabeca(t, b, ferro):
        t.forma([(2.4, 6 + b), (3, 0 + b), (6, -3.4 + b), (10, -4 + b), (9.6, -1 + b), (11, 1 + b), (6, 4 + b)], 'agua')
        t.linha(5, 0 + b, 7, 2 + b, 'mar2'); t.linha(7, -2.4 + b, 8, 1 + b, 'mar2')
        t.bola(8.4, 5 + b, 4.2, 3.4, 'lago')
        if ferro:
            t.linha(5, 3 + b, 12, 3 + b, 'cinza3'); t.linha(5, 2 + b, 11, 2 + b, 'branco')
        t.px(9, 4.6 + b, 'branco'); t.px(10, 4.6 + b, 'ink'); t.px(12, 4.6 + b, 'ink')
        t.px(5, 5 + b, 'rubro3'); t.px(5, 7 + b, 'rubro3')
        t.linha(10, 7 + b, 12, 7 + b, 'mata1')
    return gente(t, gesto, i, 'lago2', cabeca, arma, ferro, calca='lago', atras=cauda, traje=traje,
                 outro={'mar1': 'roxo1', 'mar2': 'roxo2', 'mar3': 'roxo3', 'mar4': 'rosa'} if outro else None)


def toupeiro(gesto, i, ferro=False, arma=garra, outro=False):
    """Gente de baixo da terra: focinho rosa em estrela, óculos, mãos de pá e avental."""
    t = Tela(32, 24, 6, 7)

    def traje(t, b):
        t.forma([(6, 10 + b), (10, 10 + b), (10.6, 14 + b), (5.6, 14 + b)], 'madeira')
        t.linha(5, 11 + b, 11, 11 + b, 'terra1'); t.px(8, 11 + b, 'fogo2')
        for x in (3, 4):
            t.px(x, 13 + b, 'branco'); t.px(x, 12 + b, 'rosa')

    def cabeca(t, b, ferro):
        t.bola(7.4, 5.6 + b, 5, 4.2, 'pelo')
        if ferro:
            t.bola(7, 2.6 + b, 4.6, 2.4, 'pano'); t.linha(2, 4 + b, 12, 4 + b, 'cinza1')
            t.px(11, 1.6 + b, 'fogo3'); t.px(12, 1.6 + b, 'fogo2')
        else:
            t.linha(3, 4 + b, 12, 4 + b, 'terra1')
        for x in (8, 11):
            t.px(x, 4 + b, 'fogo2'); t.px(x + 1, 4 + b, 'fogo3'); t.px(x, 5 + b, 'fogo1'); t.px(x + 1, 5 + b, 'fogo2')
        t.bola(13, 7.6 + b, 1.8, 1.6, 'rosa')
        t.px(15, 6 + b, 'rosa'); t.px(15, 9 + b, 'rosa'); t.px(12, 9.6 + b, 'branco')
    return gente(t, gesto, i, 'rosa', cabeca, arma, ferro, calca=('ink', 'terra1', 'terra2', 'terra2'), largo=1.2, traje=traje,
                 outro={'terra1': 'ink', 'terra2': 'cinza1', 'terra3': 'cinza2', 'areia1': 'cinza3'} if outro else None)


def plumado(gesto, i, ferro=False, arma=lanca, outro=False):
    """Gente das penas: bico, penacho de fogo, cauda em leque e pernas finas."""
    t = Tela(32, 24, 6, 7)

    def cauda(t, b):
        for k, c in enumerate(('fogo', 'brasa', 'fogo')):
            t.forma([(5, 10 + b), (5, 13 + b), (-3 + k, 16 + b - 3 * k), (-4 + k, 14 + b - 3 * k)], c)

    def traje(t, b):
        for x in range(4, 13):
            t.px(x, 13 + b + (x % 2), 'roupa2' if x % 2 else 'roupa3')

    def cabeca(t, b, ferro):
        for k, (x, y, c) in enumerate(((1.6, 0.6, 'brasa'), (3.4, -3, 'fogo'), (7.4, -5.6, 'luz'))):
            t.forma([(6, 3 + b), (x - 1, y + b), (x + 1.4, y - 0.6 + b), (9, 2.4 + b)], c)
        t.bola(8.4, 4.8 + b, 3.6, 3.4, 'la')
        if ferro:
            t.linha(5, 3 + b, 11, 3 + b, 'cinza2'); t.linha(5, 2 + b, 11, 2 + b, 'cinza3')
        t.forma([(11, 3.6 + b), (16.4, 6 + b), (15.4, 7.6 + b), (11, 7.4 + b)], 'fogo')
        t.px(10, 4.6 + b, 'ink'); t.px(9, 4.6 + b, 'fogo1')
    return gente(t, gesto, i, 'branco', cabeca, arma, ferro, calca=('terra2', 'fogo1', 'fogo1', 'fogo2'), atras=cauda, traje=traje,
                 outro={'rubro1': 'mar1', 'rubro2': 'mar1', 'rubro3': 'mar2', 'fogo1': 'mar3', 'fogo2': 'mar4', 'fogo3': 'branco'} if outro else None)


def chapeludo(gesto, i, ferro=False, arma=cajado, outro=False):
    """Gente do cogumelo: chapéu enorme com pintas, corpo claro e poncho."""
    t = Tela(32, 24, 6, 7)

    def cabeca(t, b, ferro):
        t.bola(8, 6 + b, 3.4, 3, 'osso')
        t.px(9, 6 + b, 'ink'); t.px(11, 6 + b, 'ink'); t.px(10, 8 + b, 'rubro3')
        cor = 'magia' if ferro else 'brasa'
        t.forma([(-1.4, 4.4 + b), (0, 0.6 + b), (4, -3 + b), (9, -3.6 + b), (14, -1.6 + b), (17, 2 + b), (17.4, 4.4 + b)], cor)
        t.linha(0, 4 + b, 16, 4 + b, 'areia2'); t.linha(3, 5 + b, 13, 5 + b, 'areia1')
        for x, y in ((4, 0), (9, -2), (13, 1), (8, 2), (2, 2)):
            t.px(x, y + b, 'branco'); t.px(x + 1, y + b, 'branco')
        t.px(9, -1 + b, 'branco'); t.px(10, -1 + b, 'areia2')
    return gente(t, gesto, i, 'areia2', cabeca, arma, ferro, calca='osso', largo=0.2,
                 outro={'ink': 'ink', 'rubro1': 'terra1', 'rubro2': 'terra3', 'rubro3': 'areia1'} if outro else None)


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
GENTE = (orelhudo, chifrudo, guelrudo, toupeiro, plumado, chapeludo)
BICHOS = (cervo, galhudo, lobo, lanudo, bisonho, ursao, gaivao, rasante, saltico, javardo, cascudo, barbatao, prateado)
BRAVOS = {'lobo', 'ursao', 'barbatao', 'rasante', 'trolho', 'cinzarra'}
SERES = {f.__name__: f for f in GENTE + BICHOS + (trolho, cinzarra)}
# Quem cai de lado; os de quatro patas ficam de patas para cima.
DE_LADO = {f.__name__ for f in GENTE + (trolho, rasante, saltico)}


def pe_de(nome, t):
    """O ponto que fica na posição do ser no mapa, contado do canto da tela."""
    if nome in PE:
        return PE[nome]
    if nome in miudos.CABECAS:
        return miudos.PE_X, miudos.PE_Y
    if nome in miudos.BICHOS:
        return 14, 20
    return t.w // 2, t.h - 2


# O tamanho do traço: a casa manda na cena, o bicho é menor que ela, e a gente, menor ainda.
TAMANHO_GENTE = float(os.environ.get('GENTE_K', 0.52))
TAMANHO_BICHO = float(os.environ.get('BICHO_K', 0.52))


def tamanho(nome):
    return 1.0 if nome in ('trolho', 'cinzarra') else 0.42 if nome == 'saltico' else TAMANHO_GENTE if SERES[nome] in GENTE else TAMANHO_BICHO


def cru(nome, gesto, i, mais, cria=False):
    """O desenho sem contorno, já no tamanho dele e pisando no lugar."""
    Tela.K = tamanho(nome) * (0.72 if cria else 1)
    try:
        t = SERES[nome](gesto, i, **mais)
    finally:
        Tela.K = 1.0
    if t.k != 1.0:
        x, y = pe_de(nome, t)
        t.assenta(x - t.ox, y - t.oy)
    return t


def quadro(nome, gesto, i, cria=False, **mais):
    """Um quadro pronto, com contorno. ``cria`` é o filhote: menor, sem arma."""
    if gesto == 'dorme':
        return miudos.contorno(miudos.dorme(nome, i, cria, **mais), True)
    vivo, n = ('parado', 0) if gesto == 'morrer' else (gesto, i)
    if nome in miudos.CABECAS:
        t = miudos.contorno(miudos.pessoa(nome, vivo, n, cria, **mais), True)
    elif nome in miudos.BICHOS:
        t = miudos.contorno(miudos.bicho(nome, vivo, n, cria))
    else:
        # Bicho pacato fica quieto na cena; quem morde e quem assusta guarda o fio preto.
        t = cru(nome, vivo, n, mais, cria).contorno(borda=None if nome in BRAVOS else miudos.BORDA)
    if gesto == 'morrer':
        if i == 1 and nome in miudos.CABECAS:
            return t.deitado(-90)  # de costas no chão; debaixo de um lençol ninguém entendia
        if nome in DE_LADO:
            return t.deitado(-45 if i == 0 else -90)
        return t.deitado(-28) if i == 0 else t.caido()
    return t


def todos():
    """(nome, quadro, pé) de tudo o que vai para o jogo."""
    gente = {f.__name__ for f in GENTE}
    for nome in SERES:
        grupos = [('', {})]
        if nome != 'galhudo' and nome not in ('trolho', 'cinzarra'):
            grupos.append(('.cria', {'cria': True}))
        if nome in gente:
            grupos += [('.ferro', {'ferro': True}), ('.outro', {'outro': True}), ('.velho', {'velho': True})]
            grupos += [('.' + traje, {'traje': traje}) for traje in miudos.TRAJES]
        for sufixo, mais in grupos:
            for gesto, n in (QUADROS_GENTE if nome in gente else QUADROS).items():
                if sufixo == '.cria' and gesto in SO_ADULTO:
                    continue
                if sufixo == '.velho' and gesto not in ('parado', 'andar', 'fala', 'come', 'luto', 'senta'):
                    continue
                if sufixo[1:] in miudos.TRAJES and gesto not in ('parado', 'andar', 'leva', 'fala', 'foge', 'balde', 'susto', 'aponta', 'come', 'senta'):
                    continue  # no trabalho, a roupa do ofício já está no desenho de todos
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
