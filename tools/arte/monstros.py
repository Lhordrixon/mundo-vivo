"""Os monstros e as lendárias. Cada função devolve um quadro: (gesto, i) -> Tela.

Monstros em 32x32, mais ou menos; lendárias, de 64 para cima. Todos olham para a direita.
"""
import math
from atelie import Tela, passo
from seres import QUADROS, sobe, trolho, cinzarra

FOGO = ('rubro2', 'rubro3', 'fogo1', 'fogo2')
GELO = ('mar2', 'mar3', 'mar4', 'branco')
CARNE = ('rubro1', 'rubro3', 'rosa', 'areia2')


# ------------------------------------------------------------------ monstros

def trolho_pedra(gesto, i):
    """O trolho de dia: um rochedo agachado, com musgo, e a cara ainda por adivinhar."""
    t = Tela(36, 36)
    t.bola(11, 27, 7, 6, ('ink', 'ink', 'cinza1', 'cinza2'))
    t.bola(25, 27.5, 6.4, 5.4, 'pedra')
    t.bola(17, 23, 10.4, 9.4, 'pedra')
    t.bola(21, 17, 6, 5.4, 'pedra')
    for x, y, r in ((10, 15.6, 3), (15, 13.4, 3.2), (24, 12.6, 2.6), (8, 21, 2.2)):
        t.bola(x, y, r + 0.8, r * 0.7, 'folha', linha=False)
    t.linha(13, 22, 16, 26, 'ink'); t.linha(16, 26, 15, 30, 'ink'); t.linha(22, 21, 25, 24, 'cinza1')
    t.linha(18, 16, 24, 16, 'ink'); t.linha(19, 19.6, 23, 19.6, 'ink')
    for x in (19, 22):
        t.px(x, 17.4, 'cinza1'); t.px(x + 1, 17.4, 'cinza1')
    if i == 1:
        t.px(27, 20, 'cinza3'); t.px(9, 26, 'cinza3')
    return t


def cova(gesto, i):
    """O minhocão por baixo da terra: só o monte, que racha e anda."""
    t = Tela(36, 40)
    k = i % 4
    for n, (x, y, r) in enumerate(((9, 35, 4.4), (16, 33.4, 5.6), (24, 34.6, 4.8), (29, 36, 3))):
        t.bola(x + (1 if (n + k) % 2 else 0), y - (1 if (n + k) % 4 == 0 else 0), r, r * 0.72, 'pelo')
    t.linha(12, 33, 15 + k % 2, 30, 'terra1'); t.linha(18, 31, 21, 33 + k % 2, 'terra1'); t.linha(24, 32, 26, 35, 'terra1')
    for n in range(3):
        a = (k * 3 + n * 5) % 9
        t.px(8 + n * 9 + a % 3, 28 - a % 4, 'terra3')
        t.px(10 + n * 8, 30 - (a + 2) % 3, 'areia1')
    return t


def minhocao(gesto, i):
    """Verme de anéis, saído do chão: boca redonda de dentes, sem olho nenhum."""
    if gesto == 'andar':
        return cova(gesto, i)
    t = Tela(36, 40)
    b = sobe(gesto, i)
    bote = gesto == 'agir'
    # o monte de onde sai
    for x, y, r in ((8, 36, 4), (27, 36, 4.4)):
        t.bola(x, y, r, r * 0.7, 'pelo')
    if bote:
        topo = ((17, 12), (22, 5), (27, 20))[i]
        meio = ((15, 24), (15, 18), (20, 14))[i]
    else:
        topo = (20 + b, 8 + b)
        meio = (14 - b, 20)
    base = (17, 35)
    pts = []
    for n in range(9):
        u = n / 8
        x = (1 - u) ** 2 * base[0] + 2 * u * (1 - u) * meio[0] + u * u * topo[0]
        y = (1 - u) ** 2 * base[1] + 2 * u * (1 - u) * meio[1] + u * u * topo[1]
        pts.append((x, y))
    for n, (x, y) in enumerate(pts):
        r = 6.4 - n * 0.22
        t.bola(x, y, r, r * 0.86, CARNE, linha=n % 2 == 0)
    for n in range(1, 8, 2):
        x, y = pts[n]
        t.linha(x - 4, y + 1, x + 3, y + 2, 'rubro3')
    hx, hy = pts[-1]
    dx, dy = topo[0] - meio[0], topo[1] - meio[1]
    m = math.hypot(dx, dy) or 1
    dx, dy = dx / m, dy / m
    bx, by = hx + dx * 3.4, hy + dy * 3.4
    t.bola(bx, by, 4.6, 4.6, ('ink', 'ink', 'rubro1', 'rubro1'))
    for n in range(8):
        a = n * math.pi / 4 + (0.4 if bote and i == 1 else 0)
        t.px(bx + math.cos(a) * 3.4, by + math.sin(a) * 3.4, 'branco')
    t.px(bx, by, 'rubro2')
    t.bola(21, 36, 5.2, 3.2, 'pelo')
    t.bola(13, 36.4, 4.6, 3, 'pelo')
    t.px(11, 32, 'terra3'); t.px(24, 31, 'areia1')
    return t


def brasido(gesto, i):
    """Carvão que anda: corpo rachado de brasa, cabeça de labareda."""
    t = Tela(30, 34)
    b = sobe(gesto, i)
    a = passo(i / 4, 2.4, 2) if gesto == 'andar' else (0, 0)
    c = passo(i / 4 + 0.5, 2.4, 2) if gesto == 'andar' else (0, 0)
    ergue = gesto == 'agir'
    t.membro([(18, 23), (19 + c[0], 31 + c[1])], [4.6, 4.4], ('ink', 'ink', 'rubro1', 'rubro1'))
    if ergue:
        t.membro([(8, 15), (4, 9 - i)], [4, 3.4], ('ink', 'ink', 'rubro1', 'rubro2'))
    else:
        t.membro([(8, 15 + b), (5 - a[0] * 0.5, 23 + b)], [4, 3.4], ('ink', 'ink', 'rubro1', 'rubro2'))
    t.membro([(12, 23), (11 + a[0], 31 + a[1])], [5, 4.6], 'brasa')
    t.bola(15, 18 + b, 7.4, 7.4, 'brasa')
    # as rachaduras por onde se vê o fogo
    for (x0, y0, x1, y1) in ((11, 14, 14, 18), (14, 18, 12, 22), (16, 15, 19, 19), (19, 19, 17, 23), (9, 19, 11, 21)):
        t.linha(x0, y0 + b, x1, y1 + b, 'fogo1' if (x0 + i) % 2 else 'fogo2')
    t.px(14, 18 + b, 'fogo3'); t.px(19, 19 + b, 'fogo3')
    if ergue:
        t.membro([(21, 15), (26, 8 - i)], [4.2, 3.6], 'brasa')
        t.bola(27, 5 - i, 2.6 + i * 0.4, 2.6 + i * 0.4, 'luz', linha=False)
    else:
        t.membro([(21, 15 + b), (25 + a[0] * 0.5, 23 + b)], [4.2, 3.6], 'brasa')
    # a cabeça: labareda que muda a cada quadro
    f = (i + (2 if gesto == 'parado' else 0)) % 4
    pontas = ((11, 2), (15, -1), (19, 3))
    alt = ((0, 2, 1), (2, 0, 2), (1, 3, 0), (3, 1, 2))[f]
    t.bola(15, 9.4 + b, 5, 4.4, FOGO)
    for (x, y), d in zip(pontas, alt):
        t.forma([(x - 2.6, 8 + b), (x + (d - 1), y + d + b), (x + 2.6, 8 + b)], FOGO, linha=False)
    t.bola(15, 9.6 + b, 3, 2.6, 'luz', linha=False)
    t.px(13, 9 + b, 'ink'); t.px(17, 9 + b, 'ink'); t.linha(13, 11.4 + b, 17, 11.4 + b, 'rubro1')
    if ergue and i == 2:
        for x, y in ((3, 3), (24, 0), (8, 0), (21, 12)):
            t.px(x, y, 'fogo3'); t.px(x + 1, y + 1, 'fogo1')
    return t


def geadao(gesto, i):
    """Fera do frio, de quatro patas: lombo de pontas de gelo, chifres, rabo de cristal e sopro que gela."""
    t = Tela(42, 34)
    b = sobe(gesto, i)
    anda = gesto == 'andar'
    sopra = gesto == 'agir'
    longe = ('mar1', 'mar2', 'mar3', 'mar3')

    def pata(x, fase, rampa, larga):
        dx, dy = passo(i / 4 + fase, 2.6, 2) if anda else (0, 0)
        t.membro([(x, 22 + b), (x + dx * 0.5, 27), (x + dx, 31 + dy)], [larga, larga - 0.8, larga + 0.4], rampa)
        t.px(x + dx - 1, 32 + dy, 'mar2'); t.px(x + dx + 1, 32 + dy, 'mar2')

    pata(11, 0.5, longe, 4.4)
    pata(26, 0.0, longe, 4.4)
    # o rabo de cristal
    t.forma([(6, 15 + b), (0, 9 + b), (3, 18 + b)], GELO)
    t.forma([(5, 19 + b), (-1, 20 + b), (5, 22 + b)], GELO)
    # as pontas de gelo no lombo: altas, de longe é o que se vê
    for n, (x, h) in enumerate(((9, 9), (14, 13), (19, 15), (24, 11))):
        t.forma([(x - 3, 15 + b), (x - 1 + (n % 2) * 2, 15 - h + b), (x + 3, 15 + b)], GELO)
    t.bola(16, 19 + b, 11.4, 6.6, 'la')
    t.bola(15, 22 + b, 7, 3.4, ('cinza3', 'cinza3', 'branco', 'branco'), linha=False)
    for x, y in ((8, 17), (13, 16), (19, 17), (11, 21), (22, 20), (17, 23)):
        t.px(x, y + b, 'mar4'); t.px(x + 1, y + 1 + b, 'cinza3')
    pata(8, 0.0, 'la', 5)
    pata(23, 0.5, 'la', 5)
    # pescoço e cabeça, à frente e baixa quando sopra
    hx, hy = 33, (16 if sopra else 13) + b
    t.membro([(25, 17 + b), (hx - 2, hy + 1)], [6.6, 5.4], 'la')
    t.bola(hx, hy, 5, 4.4, 'la')
    t.forma([(hx - 4, hy - 2), (hx - 6, hy - 9), (hx - 1, hy - 4)], GELO)
    t.forma([(hx, hy - 4), (hx + 1, hy - 10), (hx + 3, hy - 3)], GELO)
    t.bola(hx + 4, hy + 1.4, 3.2, 2.6, ('mar1', 'mar2', 'mar3', 'mar4'), linha=False)
    t.px(hx + 1, hy - 1, 'ink'); t.px(hx + 2, hy - 1, 'mar4')
    t.px(hx + 6, hy, 'ink')
    if sopra:
        t.linha(hx + 3, hy + 3, hx + 6, hy + 3, 'ink'); t.px(hx + 5, hy + 4, 'branco')
        for n in range(2 + i * 2):
            x = hx + 8 + n
            if x < 42:
                t.px(x, hy + 3 + ((n * 7 + i) % 3) - 1, 'branco' if n % 2 else 'mar4')
    else:
        t.linha(hx + 3, hy + 3, hx + 6, hy + 3, 'mar1')
        t.px(hx + 4, hy + 4, 'branco'); t.px(hx + 6, hy + 4, 'branco')
    return t


def raizudo(gesto, i):
    """Árvore que anda: tronco com cara, copa por cabelo, raízes por pés."""
    t = Tela(36, 42)
    b = sobe(gesto, i)
    a = passo(i / 4, 2.4, 1.8) if gesto == 'andar' else (0, 0)
    c = passo(i / 4 + 0.5, 2.4, 1.8) if gesto == 'andar' else (0, 0)
    bate = gesto == 'agir'
    escuro = ('ink', 'terra1', 'terra1', 'terra2')
    # raízes de longe e de perto
    t.membro([(20, 30), (22 + c[0], 36 + c[1]), (26 + c[0], 39 + c[1])], [5, 4, 2], escuro)
    t.membro([(20, 30), (19 + c[0], 39 + c[1])], [4, 2], escuro)
    # galho de longe
    t.membro([(11, 22 + b), (5, 20 + b - a[0] * 0.4), (2, 15 + b - a[0] * 0.4)], [4, 3, 1.6], escuro)
    t.bola(3, 13.6 + b - a[0] * 0.4, 3, 2.4, 'folha')
    # tronco
    t.membro([(16, 33), (16.6, 24 + b), (17, 16 + b)], [10, 9, 8], 'madeira')
    t.linha(13, 20 + b, 14, 31, 'terra1'); t.linha(20, 19 + b, 19, 30, 'terra2'); t.linha(16, 26 + b, 17, 32, 'terra1')
    t.membro([(14, 31), (11 + a[0], 37 + a[1]), (6 + a[0], 39 + a[1])], [5.4, 4.4, 2], 'madeira')
    t.membro([(15, 32), (15 + a[0], 39 + a[1])], [4.4, 2], 'madeira')
    # cara: dois olhos de luz e um oco por boca
    t.px(14, 21 + b, 'mata4'); t.px(15, 21 + b, 'fogo3'); t.px(19, 21 + b, 'mata4'); t.px(20, 21 + b, 'fogo3')
    t.linha(13, 19.4 + b, 16, 20 + b, 'ink'); t.linha(18, 20 + b, 21, 19.4 + b, 'ink')
    t.bola(17, 25.4 + b, 2.2, 1.6 + (1 if bate else 0), ('ink', 'ink', 'ink', 'terra1'), linha=False)
    # copa
    for x, y, r in ((9, 11, 5), (17, 7, 6.4), (25, 10, 5.4), (13, 13.6, 4.6), (21, 14, 4.6)):
        t.bola(x, y + b, r, r * 0.84, 'folha', linha=False)
    for x, y in ((8, 9), (15, 4), (19, 9), (25, 8), (12, 13), (23, 13)):
        t.px(x, y + b, 'mata4'); t.px(x + 1, y + b, 'mata4')
    t.px(11, 6 + b, 'rubro3'); t.px(22, 5 + b, 'rubro3'); t.px(27, 12 + b, 'rubro3')
    # galho de perto: o braço que bate
    if bate:
        m = ((27, 6), (31, 12), (32, 30))[i]
        t.membro([(22, 22), ((22 + m[0]) / 2 + 3, (22 + m[1]) / 2 - 1), m], [4.6, 3.6, 2.4], 'madeira')
        t.bola(m[0], m[1] - 1, 3.2, 2.6, 'folha')
    else:
        t.membro([(22, 22 + b), (28, 21 + b + a[0] * 0.4), (32, 26 + b + a[0] * 0.4)], [4.6, 3.6, 2], 'madeira')
        t.bola(32, 27.6 + b + a[0] * 0.4, 3, 2.4, 'folha')
    return t


def gosmao(gesto, i):
    """Gosma roxa que treme: dois olhos boiando, bolhas por dentro, e nada de osso."""
    t = Tela(32, 28)
    if gesto == 'andar':
        rx, ry = ((11, 8), (12.4, 6.4), (10, 9.6), (11.6, 7.4))[i]
        cx = 15 + (0, 1, 2, 1)[i]
    elif gesto == 'agir':
        rx, ry = ((12, 7), (8.6, 11.6), (13, 6))[i]
        cx = 15 + (0, 2, 4)[i]
    else:
        rx, ry = ((11.4, 8), (11.8, 7.4))[i]
        cx = 15
    chao = 25
    cy = chao - ry
    t.bola(cx, cy, rx, ry, 'magia')
    t.membro([(cx - rx + 1, chao - 1.4), (cx + rx - 1, chao - 1.4)], [3.4, 3.4], 'magia', linha=False)
    # poças e pingos
    t.bola(cx - rx - 1.6, chao - 0.6, 2, 1.2, 'magia'); t.bola(cx + rx + 1, chao - 0.4, 1.6, 1, 'magia')
    # brilho e bolhas
    t.linha(cx - rx * 0.55, cy - ry * 0.55, cx - rx * 0.2, cy - ry * 0.78, 'branco')
    for n, (u, v) in enumerate(((-0.4, 0.3), (0.1, 0.5), (0.5, 0.1), (-0.1, -0.1))):
        x, y = cx + u * rx, cy + v * ry + ((n + i) % 2)
        t.px(x, y, 'rosa'); t.px(x + 1, y, 'roxo3')
    ex, ey = cx + rx * 0.28, cy - ry * 0.18
    for d in (-3, 3):
        t.bola(ex + d, ey, 2.2, 2.4, ('ink', 'cinza3', 'branco', 'branco'), linha=False)
        t.px(ex + d + 1, ey + (1 if gesto == 'agir' else 0), 'ink')
    if gesto == 'agir':
        t.bola(ex, ey + 4.4, 2.4 + i * 0.6, 1.6 + i * 0.5, ('ink', 'ink', 'roxo1', 'roxo1'), linha=False)
    else:
        t.linha(ex - 2, ey + 4, ex + 2, ey + 4, 'roxo1')
    return t


def gosmao_derrete(i):
    """A gosma se desfaz em poça."""
    t = Tela(32, 28)
    rx, ry = ((13, 4.6), (14, 2.4))[i]
    t.bola(15, 25 - ry, rx, ry, 'magia')
    t.linha(8, 24 - ry, 12, 23 - ry, 'branco')
    for d in (-3, 3):
        t.px(17 + d, 24 - ry * 0.6, 'branco'); t.px(18 + d, 24 - ry * 0.6, 'ink')
    return t


# ----------------------------------------------------------------- lendárias

def maregao(gesto, i):
    """A serpente do mar: três voltas fora d'água, crista de espinhos, cabeça de barbas."""
    t = Tela(104, 72)
    f = i % 4
    agua = 62
    ramp = 'lago'
    barriga = ('terra3', 'areia1', 'areia2', 'branco')

    def volta(cx, larg, alt, grosso, n):
        """Um arco do corpo saindo e voltando para a água."""
        pts = []
        for k in range(9):
            u = k / 8
            pts.append((cx - larg / 2 + larg * u, agua + 3 - math.sin(u * math.pi) * alt))
        t.membro(pts, [grosso] * 9, ramp)
        for k in range(1, 8):
            x, y = pts[k]
            t.px(x, y + grosso / 2 - 1.4, barriga[2]); t.px(x + 1, y + grosso / 2 - 1.4, barriga[1])
        for k in range(2, 7):
            x, y = pts[k]
            t.forma([(x - 2, y - grosso / 2 + 1), (x - 0.6, y - grosso / 2 - 3.4), (x + 2, y - grosso / 2 + 1)], ('lago1', 'mar2', 'mar3', 'mar4'))
        for sx in (cx - larg / 2, cx + larg / 2):
            for d in range(-5, 6):
                t.px(sx + d, agua + 2 - (abs(d) + n + f) % 2, 'branco')
                t.px(sx + d, agua + 3, 'mar4')

    sobe1 = (0, 2, 3, 1)[f]
    sobe2 = (3, 1, 0, 2)[f]
    # cauda, lá atrás
    t.membro([(8, agua + 3), (6, agua - 10 - sobe2), (2, agua - 16 - sobe2)], [5, 3.4, 1.6], ramp)
    t.forma([(2, agua - 15 - sobe2), (-3 + 6, agua - 24 - sobe2), (9, agua - 17 - sobe2)], ('lago1', 'mar2', 'mar3', 'mar4'))
    for d in range(-4, 5):
        t.px(8 + d, agua + 2 - (abs(d) + f) % 2, 'branco'); t.px(8 + d, agua + 3, 'mar4')
    volta(28, 20, 14 + sobe1, 8, 0)
    volta(52, 22, 18 + sobe2, 10, 1)
    # pescoço e cabeça
    bote = gesto == 'agir'
    if bote:
        hx, hy = ((84, 22), (90, 16), (95, 40))[i]
    else:
        hx, hy = 86 + (0, 1, 0, -1)[f], 20 + (0, 1, 2, 1)[f]
    base = (72, agua + 3)
    meio = (68, 30) if not bote else ((68, 30), (70, 24), (76, 30))[i]
    pts = []
    for k in range(9):
        u = k / 8
        pts.append(((1 - u) ** 2 * base[0] + 2 * u * (1 - u) * meio[0] + u * u * hx,
                    (1 - u) ** 2 * base[1] + 2 * u * (1 - u) * meio[1] + u * u * hy))
    t.membro(pts, [13, 12.6, 12, 11.4, 10.8, 10.2, 9.6, 9, 9], ramp)
    for k in range(1, 8):
        x, y = pts[k]
        t.px(x + 4, y + 1, barriga[2]); t.px(x + 5, y + 1, barriga[1]); t.px(x + 4, y + 2, barriga[1])
    for k in range(1, 8):
        x, y = pts[k]
        t.forma([(x - 5, y - 1), (x - 9.4, y - 3), (x - 5, y + 2.4)], ('lago1', 'mar2', 'mar3', 'mar4'))
    for d in range(-8, 9):
        t.px(base[0] + d, agua + 2 - (abs(d) + f) % 2, 'branco'); t.px(base[0] + d, agua + 3, 'mar4')
    # cabeça
    t.bola(hx, hy, 8, 6.4, ramp)
    t.forma([(hx + 2, hy - 5), (hx + 15, hy - 2), (hx + 15, hy + 1.6), (hx + 2, hy + 3)], ramp, linha=False)
    if bote:
        ab = (3, 7, 4)[i]
        t.forma([(hx - 2, hy + 3), (hx + 13, hy + 3 + ab), (hx + 11, hy + 5 + ab), (hx - 3, hy + 7)], ramp)
        t.forma([(hx + 1, hy + 2.6), (hx + 13, hy + 2), (hx + 11, hy + 2 + ab)], ('ink', 'rubro1', 'rubro2', 'rubro3'), linha=False)
        for k in range(4):
            t.px(hx + 4 + k * 3, hy + 2.6, 'branco'); t.px(hx + 4 + k * 3, hy + 3.6, 'branco')
    else:
        t.forma([(hx - 2, hy + 3), (hx + 14, hy + 2), (hx + 13, hy + 4.4), (hx - 2, hy + 6.4)], barriga)
        for k in range(4):
            t.px(hx + 4 + k * 3, hy + 2.4, 'branco')
    # olho, sobrancelha, barbas e crista
    t.bola(hx + 3, hy - 1.4, 2, 1.8, 'luz', linha=False); t.px(hx + 4, hy - 1, 'ink')
    t.linha(hx, hy - 4, hx + 6, hy - 3, 'ink')
    t.px(hx + 14, hy - 1, 'ink')
    for k, (dx, dy) in enumerate(((-6, -3), (-9, 1), (-7, 5))):
        t.forma([(hx - 3, hy - 3 + k * 3), (hx + dx - 4, hy + dy - 3), (hx + dx, hy + dy + 2), (hx - 2, hy + k * 3)], ('lago1', 'mar2', 'mar3', 'mar4'))
    t.membro([(hx + 12, hy + 4), (hx + 16, hy + 9 + f % 2), (hx + 14, hy + 13)], [1.6, 1.2, 0.8], barriga, linha=False)
    t.membro([(hx + 9, hy + 5), (hx + 11, hy + 11 - f % 2), (hx + 8, hy + 14)], [1.6, 1.2, 0.8], barriga, linha=False)
    return t


def galhaflor(gesto, i):
    """O cervo-floresta: alto como uma casa, galhada que é árvore em flor, musgo no lombo."""
    t = Tela(76, 76)
    b = sobe(gesto, i)
    claro = 'osso'
    longe = ('cinza1', 'cinza2', 'cinza3', 'cinza3')
    chao = 72

    def pata(x, topo, fase, r, w):
        dx, dy = passo(fase + i / 4, 5, 4) if gesto == 'andar' else (0, 0)
        jx, jy = x + dx * 0.4 - 1, (topo + chao) / 2 + dy * 0.6
        t.membro([(x, topo), (jx, jy), (x + dx, chao + dy - 2)], [w + 2, w, w * 0.8], r)
        t.bola(x + dx + 0.6, chao + dy - 1, w * 0.62, 1.6, ('ink', 'terra1', 'terra2', 'terra2'), linha=False)

    pata(18, 48 + b, 0.5, longe, 4)
    pata(45, 48 + b, 0.0, longe, 4)
    # rabo
    t.bola(8, 39 + b, 3.4, 4, 'la')
    # corpo
    t.bola(22, 44 + b, 13, 9.4, claro)
    t.bola(38, 42 + b, 12, 10.4, claro, linha=False)
    t.bola(30, 49 + b, 13, 4, ('cinza3', 'areia2', 'branco', 'branco'), linha=False)
    pata(14, 48 + b, 0.0, claro, 4.6)
    pata(41, 48 + b, 0.5, claro, 4.6)
    # musgo e flores no lombo
    for x, y, r in ((14, 36, 4), (21, 34.6, 4.6), (29, 34, 4.4), (36, 33, 4)):
        t.bola(x, y + b, r, r * 0.6, 'folha', linha=False)
    for n, (x, y) in enumerate(((13, 35), (22, 33), (31, 33), (37, 32), (26, 36))):
        t.px(x, y + b, 'rosa' if n % 2 else 'fogo3'); t.px(x + 1, y + b, 'branco')
    # pescoço e cabeça
    pasta = gesto == 'agir'
    if pasta:
        hx, hy = 62, 52 + (0, 3, 1)[i]
        t.membro([(44, 38), (54, 42), (hx - 3, hy - 2)], [13, 9, 7], claro)
    else:
        hx, hy = 58, 27 + b
        t.membro([(44, 39 + b), (51, 33 + b), (hx - 4, hy + 3)], [15, 12, 9], claro)
        t.membro([(46, 42 + b), (50, 38 + b), (53, 33 + b)], [5, 6, 4], 'la', linha=False)
    t.bola(hx, hy, 6.4, 5.2, claro)
    t.membro([(hx + 3, hy + 1), (hx + 10, hy + 3)], [6.4, 4.4], claro, linha=False)
    t.bola(hx + 11, hy + 3, 2, 1.8, ('ink', 'terra1', 'terra2', 'terra2'), linha=False)
    t.membro([(hx - 4, hy - 2), (hx - 9, hy - 3)], [3.4, 1.4], claro)
    t.bola(hx + 1, hy - 1, 1.8, 1.8, ('mata1', 'mata3', 'mata4', 'fogo3'), linha=False); t.px(hx + 2, hy - 1, 'ink')
    # galhada: dois troncos que se abrem em galhos, com copa e flor
    pontas = []

    def galho(x, y, ang, comp, nivel):
        g = math.radians(ang)
        x1, y1 = x + math.cos(g) * comp, y - math.sin(g) * comp
        t.membro([(x, y), (x1, y1)], [1.4 + nivel * 1.1, 1 + nivel * 0.8], 'madeira', linha=nivel > 1)
        if nivel > 0:
            galho(x1, y1, ang + 36, comp * 0.74, nivel - 1)
            galho(x1, y1, ang - 28, comp * 0.74, nivel - 1)
        else:
            pontas.append((x1, y1))
    if pasta:
        galho(hx - 4, hy - 4, 150, 10, 2); galho(hx - 1, hy - 4, 105, 11, 2)
    else:
        galho(hx - 4, hy - 4, 130, 10, 2); galho(hx, hy - 4, 78, 11, 2)
    for n, (x, y) in enumerate(pontas):
        t.bola(x, y - 1, 4.4, 3.4, 'folha', linha=False)
    for n, (x, y) in enumerate(pontas):
        t.px(x - 2, y - 2, 'mata4'); t.px(x - 1, y - 3, 'mata4')
        t.px(x + 1, y - 1, 'rosa'); t.px(x + 2, y - 1, 'branco' if n % 2 else 'rosa'); t.px(x + 1, y, 'rubro3' if n % 3 == 0 else 'rosa')
    return t


# ------------------------------------------------------------------ exportar

PE = {'cinzarra': (44, 57), 'maregao': (52, 64), 'galhaflor': (30, 72)}
MONSTROS = (trolho, minhocao, brasido, geadao, raizudo, gosmao)
LENDAS = (cinzarra, maregao, galhaflor)
TODOS = {f.__name__: f for f in MONSTROS + LENDAS}
TODOS['trolho.pedra'] = trolho_pedra
DE_LADO = {'trolho', 'brasido', 'geadao', 'raizudo'}


def quadro(nome, gesto, i, k=1.0):
    f = TODOS[nome]
    if gesto == 'morrer':
        if nome == 'gosmao':
            t = gosmao_derrete(i)
            return (t.menor(k) if k < 1 else t).contorno()
        if nome == 'minhocao':
            t = f('parado', 0).contorno()
            return t.deitado(-40 if i == 0 else -90)
        t = f('parado', 0).contorno()
        if nome in DE_LADO or nome == 'trolho.pedra':
            return t.deitado(-45 if i == 0 else -90)
        return t.deitado(-20) if i == 0 else t.deitado(-90 if nome == 'maregao' else 180) if nome != 'galhaflor' else t.deitado(-90)
    t = f(gesto, i)
    if k < 1:
        t = t.menor(k)
    return t.contorno()


def pe_de(nome, t):
    if nome in PE:
        return PE[nome]
    return t.w // 2, t.h - 2


def todos():
    """(nome, quadro, pé) de tudo o que vai para o jogo. O trolho e a cinzarra já saem de ``seres``."""
    for nome in TODOS:
        if nome in ('trolho', 'cinzarra'):
            continue
        gestos = {'parado': 2} if nome == 'trolho.pedra' else QUADROS
        for gesto, n in gestos.items():
            for i in range(n):
                t = quadro(nome, gesto, i)
                yield '%s/%s/%d' % (nome, gesto, i), t, pe_de(nome, t)
    # a gosma partida: a metade e o quarto
    for sufixo, k in (('.meio', 0.7), ('.miudo', 0.48)):
        for gesto, n in QUADROS.items():
            for i in range(n):
                t = quadro('gosmao', gesto, i, k)
                yield 'gosmao%s/%s/%d' % (sufixo, gesto, i), t, pe_de('gosmao', t)


if __name__ == '__main__':
    import sys
    from atelie import folha
    saida = sys.argv[1]
    for nome in (sys.argv[2:] or TODOS):
        gestos = {'parado': 2} if nome == 'trolho.pedra' else QUADROS
        qs = [quadro(nome, g, i) for g, n in gestos.items() for i in range(n)]
        if nome == 'gosmao':
            qs += [quadro(nome, 'parado', 0, 0.7), quadro(nome, 'parado', 0, 0.48)]
        grande = qs[0].w >= 60
        folha(qs, 3 if grande else 5, por_linha=4 if grande else 12).save('%s/%s.png' % (saida, nome.replace('.', '_')))
