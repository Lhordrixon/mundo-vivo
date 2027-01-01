"""As moradas: cada povo ergue as suas, e o contorno diz de quem são.

O (0, 0) é o chão no meio da porta. Níveis: 0, o abrigo de quem chega; 1, a
casa; 2, a casa grande. Salões: um por nível, e o castelo da capital.
"""
import math
from atelie import Tela

POVOS = ('orelhudo', 'chifrudo', 'guelrudo', 'toupeiro', 'plumado', 'chapeludo')
VARIAS = 2


def porta(t, x, y, w=3, h=6, redonda=False):
    """Vão escuro, com a cortina na cor do reino."""
    if redonda:
        t.bola(x, y - h / 2, w, h / 2 + 0.6, ('ink', 'ink', 'ink', 'ink'), linha=False)
    for i in range(int(-w / 2), int(-w / 2) + w):
        for j in range(h):
            t.px(x + i, y - j, 'ink')
    for i in range(int(-w / 2), int(-w / 2) + w):
        t.px(x + i, y - h, 'roupa4'); t.px(x + i, y - h + 1, 'roupa2' if i % 2 else 'roupa3')


def janela(t, x, y, w=2, h=2):
    for i in range(-1, w + 1):
        t.px(x + i, y - 1, 'terra1'); t.px(x + i, y + h, 'terra1')
    for i in range(w):
        for j in range(h):
            t.px(x + i, y + j, 'fogo3' if i + j == 0 else 'fogo2')


def mastro(t, x, y, h, vento=0):
    """A bandeira do reino no alto."""
    t.linha(x, y, x, y - h, 'terra1')
    t.forma([(x + 1, y - h), (x + 9, y - h + 1), (x + 7, y - h + 3), (x + 9, y - h + 6), (x + 1, y - h + 6)], 'roupa')
    t.px(x, y - h - 1, 'fogo2')


def riscos(t, x0, x1, y0, y1, cor, passo_=3, pe=0):
    """Emenda de tábua ou de pedra, só por cima do que já existe."""
    for y in range(int(y0), int(y1) + 1):
        for x in range(int(x0), int(x1) + 1):
            if (x + (y // 3) * pe) % passo_ == 0 and (x, y) in t.p:
                t.px(x, y, cor)


def barra(t, x0, x1, y, sobre):
    """Uma faixa na cor do reino, de dois pixels, só por cima do telhado."""
    for xx in range(int(x0), int(x1) + 1):
        for k, cor in ((0, 'roupa4'), (1, 'roupa3'), (2, 'roupa1')):
            if t.p.get((xx, int(y) + k)) in sobre:
                t.px(xx, int(y) + k, cor)


def orelhudo(t, x, y, w, parede, telhado, var):
    """Mata: tábua clara e telhado de palha em ponta, que desce quase ao chão, com faixas do reino."""
    m = w / 2
    t.forma([(x - m + 2, y + 1), (x - m + 2, y - parede), (x + m - 1, y - parede), (x + m - 1, y + 1)], ('terra2', 'terra3', 'areia1', 'areia2'))
    riscos(t, x - m + 2, x + m - 2, y - parede, y, 'terra3', 3)
    topo = y - parede - telhado
    t.forma([(x - m - 1, y - parede + 3), (x - m * 0.42, y - parede - telhado * 0.45), (x - 0.6, topo), (x + 0.8, topo),
             (x + m * 0.42, y - parede - telhado * 0.45), (x + m + 1.4, y - parede + 3)], 'mel')
    for k in range(1, 4):
        yy = topo + telhado * k / 4 + 1
        for xx in range(int(x - m), int(x + m) + 1):
            if (xx, int(yy) + (xx % 2)) in t.p and (xx + k) % 3:
                t.px(xx, int(yy) + (xx % 2), 'terra3')
    palha = ('terra3', 'areia1', 'areia2', 'terra1')
    barra(t, x - m - 1, x + m + 1, y - parede + 1, palha)
    barra(t, x - m, x + m, topo + telhado * 0.42, palha)
    t.linha(x - 2, topo - 2, x, topo + 1, 'terra3'); t.linha(x + 2, topo - 2, x, topo + 1, 'terra2')


def chifrudo(t, x, y, w, parede, telhado, var):
    """Pedra: parede de bloco, telhado de couro baixo e um par de chifres na cumeeira."""
    m = w / 2
    t.forma([(x - m + 1, y + 1), (x - m + 1, y - parede), (x + m, y - parede), (x + m, y + 1)], 'pedra')
    for j in range(0, int(parede), 3):
        for xx in range(int(x - m + 1), int(x + m)):
            t.px(xx, y - j, 'cinza1' if (xx + j) % 5 else 'cinza2')
        for xx in range(int(x - m + 2) + (j // 3 % 2) * 2, int(x + m), 4):
            t.px(xx, y - j - 1, 'cinza1'); t.px(xx, y - j - 2, 'cinza1')
    cor = 'pelo' if var % 2 == 0 else 'mel'
    t.forma([(x - m - 1.4, y - parede + 1), (x - m + 1.4, y - parede - telhado * 0.8), (x - m * 0.5, y - parede - telhado),
             (x + m * 0.5, y - parede - telhado), (x + m - 1, y - parede - telhado * 0.8), (x + m + 2, y - parede + 1)], cor)
    for xx in range(int(x - m), int(x + m), 4):
        t.linha(xx, y - parede - 1, xx + 1, y - parede - telhado * 0.5, 'terra2')
    barra(t, x - m - 2, x + m + 2, y - parede - 1, ('terra1', 'terra2', 'terra3', 'areia1', 'areia2'))
    ty = y - parede - telhado
    k = 1 if w < 20 else 1.5
    t.membro([(x - 1, ty + 1), (x - 4 * k, ty - 1), (x - 5 * k, ty - 5 * k)], [2.4 * k, 2 * k, 0.8], 'chifre')
    t.membro([(x + 1, ty + 1), (x + 4 * k, ty - 1), (x + 5 * k, ty - 5 * k)], [2.4 * k, 2 * k, 0.8], 'chifre')


def guelrudo(t, x, y, w, parede, telhado, var):
    """Água: palafita, chão de ripas sobre estacas, telhado de junco em sino e uma concha no alto."""
    m = w / 2
    alto = 5
    for xx in (x - m + 2, x - m * 0.3, x + m * 0.4, x + m - 2):
        t.linha(xx, y, xx, y - alto, 'terra2')
    t.linha(x - m + 2, y - 1, x - m * 0.3, y - alto, 'terra1'); t.linha(x + m - 2, y - 1, x + m * 0.4, y - alto, 'terra1')
    t.forma([(x - m, y - alto), (x - m, y - alto - 2), (x + m + 1, y - alto - 2), (x + m + 1, y - alto)], 'madeira')
    c = y - alto - 2
    t.forma([(x - m + 2, c + 1), (x - m + 2, c - parede), (x + m - 1, c - parede), (x + m - 1, c + 1)], ('terra3', 'areia1', 'areia2', 'branco'))
    riscos(t, x - m + 2, x + m - 2, c - parede, c, 'areia1', 3)
    t.forma([(x - m - 1.4, c - parede + 2.4), (x - m * 0.7, c - parede - telhado * 0.3), (x - m * 0.24, c - parede - telhado * 0.8), (x, c - parede - telhado),
             (x + m * 0.3, c - parede - telhado * 0.8), (x + m * 0.7, c - parede - telhado * 0.3), (x + m + 2, c - parede + 2.4)], 'mel' if var % 2 == 0 else ('mar1', 'mar1', 'mar2', 'mar3'))
    for xx in range(int(x - m), int(x + m) + 1, 2):
        t.px(xx, c - parede + 2, 'terra3' if var % 2 == 0 else 'mar2'); t.px(xx, c - parede + 1, 'terra3' if var % 2 == 0 else 'mar2')
    barra(t, x - m - 2, x + m + 2, c - parede - 1, ('terra1', 'terra3', 'areia1', 'areia2', 'mar1', 'mar2', 'mar3', 'mar4'))
    ty = c - parede - telhado
    t.bola(x, ty, 2, 1.7, 'rosa'); t.px(x, ty - 2, 'branco')
    return c


def toupeiro(t, x, y, w, parede, telhado, var):
    """Terra: um monte com capim por cima, porta redonda com aro e chaminé de barro."""
    m = w / 2
    h = parede + telhado
    t.membro([(x + m * 0.5, y - h * 0.6), (x + m * 0.5, y - h - 3)], [3, 3], 'pedra')
    t.linha(x + m * 0.5 - 2, y - h - 4, x + m * 0.5 + 2, y - h - 4, 'cinza3')
    t.forma([(x - m - 2, y + 1), (x - m, y - h * 0.4), (x - m * 0.6, y - h * 0.82), (x - 1, y - h), (x + m * 0.6, y - h * 0.8), (x + m, y - h * 0.4), (x + m + 2, y + 1)], 'pelo')
    for xx in range(int(x - m), int(x + m) + 1):
        ys = [q for (p, q) in t.p if p == xx and q > y - h - 1 and t.p[(p, q)] not in ('cinza1', 'cinza2', 'cinza3', 'ink')]
        if ys:
            topo = min(ys)
            for k in range(1 + (xx * 7 + var) % 3):
                t.px(xx, topo + k, ('mata4', 'mata3', 'mata2')[k])
    for k in range(4):
        t.px(x - m + 2 + (k * 5) % int(w), y - 2 - (k * 3) % 5, 'cinza3'); t.px(x - m + 3 + (k * 5) % int(w), y - 2 - (k * 3) % 5, 'cinza2')
    r = 5 if w < 21 else 6
    t.bola(x, y - r + 1, r + 0.6, r + 0.6, 'madeira')
    t.bola(x, y - r + 1, r - 1, r - 1, ('ink', 'ink', 'ink', 'ink'), linha=False)


def plumado(t, x, y, w, parede, telhado, var):
    """Alto: um ninho trançado, redondo e fechado, no topo de um tronco baixo, com escada e três penas na cumeeira."""
    m = w / 2
    pe = parede
    meio, ry = y - pe - telhado * 0.8, telhado * 0.95
    for k, rampa in ((-1, 'fogo'), (1, 'fogo'), (0, 'brasa')):
        t.membro([(x + k, meio - ry + 2), (x + k * 3.4, meio - ry - (3 if k else 5))], [2.4, 1.2], rampa)
    t.membro([(x, y), (x, y - pe - 1)], [5.5, 4.6], 'madeira')
    t.linha(x - m * 0.66, y - pe * 0.5 - 1, x - 2, y - 2, 'terra1'); t.linha(x + m * 0.66, y - pe * 0.5 - 1, x + 2, y - 2, 'terra1')
    palha = ('terra1', 'terra2', 'terra3', 'areia1') if var % 2 == 0 else ('terra2', 'terra3', 'areia1', 'areia2')
    t.bola(x, meio, m + 0.5, ry, palha)
    for (a, b) in [q for q in t.p if t.p[q] in palha and abs(q[0] - x) <= m + 1 and abs(q[1] - meio) <= ry]:
        if (a + 2 * b) % 7 == 0 and b % 2:  # o trançado, em voltas
            t.px(a, b, palha[1]); t.px(a + 1, b, palha[1])
    barra(t, x - m, x + m, meio - ry * 0.5, palha)
    c = y - pe - 1
    t.forma([(x - m * 0.9, c - 1), (x + m * 0.95, c - 1), (x + m * 0.8, c + 1), (x - m * 0.75, c + 1)], 'madeira')
    for j in range(0, int(pe) + 1, 2):
        t.linha(x - 1, y - j, x + 1, y - j, 'areia1')
    t.linha(x - 2, y, x - 2, c, 'terra3'); t.linha(x + 2, y, x + 2, c, 'terra1')


def chapeludo(t, x, y, w, parede, telhado, var):
    """Cogumelo: talo claro e gordo, chapéu com pintas."""
    m = w / 2
    t.forma([(x - m * 0.62, y + 1), (x - m * 0.5, y - parede * 0.6), (x - m * 0.46, y - parede - 2), (x + m * 0.5, y - parede - 2), (x + m * 0.54, y - parede * 0.6), (x + m * 0.7, y + 1)], 'osso')
    t.forma([(x - m - 2, y - parede + 1), (x - m - 1, y - parede - telhado * 0.4), (x - m * 0.5, y - parede - telhado * 0.9), (x, y - parede - telhado),
             (x + m * 0.55, y - parede - telhado * 0.88), (x + m + 1, y - parede - telhado * 0.4), (x + m + 3, y - parede + 1)], 'brasa' if var % 2 == 0 else 'magia')
    barra(t, x - m - 2, x + m + 3, y - parede - 1, ('ink', 'rubro1', 'rubro2', 'rubro3', 'roxo1', 'roxo2', 'roxo3', 'rosa'))
    for k in range(int(w / 3)):
        a = x - m * 0.8 + (k * 7.3) % (w * 0.8)
        b = y - parede - 3 - ((k * 3 + 1) % 4) / 3 * telhado * 0.55  # alternadas: em fila viravam costura
        if all((int(a) + dx, int(b) + dy) in t.p for dx, dy in ((-2, 0), (2, 0), (0, -3))):
            t.bola(a, b, 1.5, 1.2, 'la', linha=False)


# Por nível: largura, parede, telhado. A gente tem onze pixels: nenhuma casa tem menos do dobro, e por toda porta passa um corpo.
MEDIDA = {
    'orelhudo': ((16, 9, 13), (18, 11, 14), (20, 14, 15)), 'chifrudo': ((16, 11, 7), (18, 13, 8), (20, 16, 9)),
    'guelrudo': ((15, 9, 9), (18, 10, 11), (20, 12, 13)), 'toupeiro': ((15, 8, 13), (17, 10, 15), (19, 11, 18)),
    'plumado': ((16, 5, 10), (18, 7, 12), (21, 9, 13)), 'chapeludo': ((17, 12, 10), (19, 14, 11), (22, 17, 13)),
}
FAZ = {f.__name__: f for f in (orelhudo, chifrudo, guelrudo, toupeiro, plumado, chapeludo)}


def abre(povo, t, x, y, w, parede, nivel, var, chao):
    """Porta e janelas, onde cada povo as põe."""
    if povo == 'toupeiro':
        alto = 9 if w < 19 else 11
        t.linha(x - 3, y - alto, x + 3, y - alto, 'roupa4'); t.linha(x - 2, y - alto + 1, x + 2, y - alto + 1, 'roupa2')
        if nivel > 1:
            janela(t, x - w * 0.40, y - 9)
        return
    if povo == 'plumado':
        r = 3.6 if nivel == 0 else 4.2
        py = y - parede - r - 1
        t.bola(x, py, r + 1, r + 0.8, ('terra1', 'terra1', 'terra2', 'terra2'), linha=False)
        t.bola(x, py, r, r, ('ink', 'ink', 'ink', 'ink'), linha=False)
        if nivel:
            janela(t, x + w * 0.31, py - 1)
        return
    base = chao if chao is not None else y
    talo = povo == 'chapeludo'  # no talo só cabe a porta; a janela vai em cima dela
    porta(t, x + (0 if nivel != 1 or talo else (-3 if var % 2 else 0)), base, 5, 8 if nivel == 0 else 9)
    if talo:
        if nivel:
            janela(t, x - 1, base - (13 if nivel == 1 else 14))
        return
    if nivel:
        janela(t, x + w * 0.28, base - 6)
    if nivel > 1:
        janela(t, x - w * 0.38, base - 7)


def casa(povo, nivel, var):
    t = Tela(64, 72, 32, 66)
    w, parede, telhado = MEDIDA[povo][nivel]
    chao = FAZ[povo](t, 0, 0, w, parede, telhado, var)
    abre(povo, t, 0, 0, w, parede, nivel, var, chao)
    return t.contorno()


def salao(povo, qual):
    """0: o abrigo do chefe; 1 e 2: o salão; 3: o castelo da capital."""
    t = Tela(80, 88, 40, 82)
    faz = FAZ[povo]
    w, parede, telhado = MEDIDA[povo][min(qual, 2)]
    if qual == 0:
        w, parede, telhado = w + 5, parede + 2, telhado + 4
    else:
        k = (0, 1.15, 1.25, 1.35)[qual]
        w, parede, telhado = int(w * k), int(parede * k), int(telhado * k)
    lados = {0: (), 1: (-1,), 2: (-1, 1), 3: (-1, 1)}[qual]
    if qual == 3:  # atrás, duas torres altas
        for s in (-1, 1):
            faz(t, s * int(w * 0.52), -3, 13, int(parede * 1.6), int(telhado * 0.8), 1)
    chao = faz(t, 0, 0 if qual < 3 else -2, w, parede, telhado, 0)
    abre(povo, t, 0, 0 if qual < 3 else -2, w, parede, min(2, qual), 0, chao)
    for s in lados:
        lw, lp, lt = MEDIDA[povo][0 if qual < 3 else 1]
        x = s * int(w * 0.5 + lw * 0.28)
        c = faz(t, x, 1, lw, lp, lt, 1)
        abre(povo, t, x, 1, lw, lp, 0, 1, c)
    topo = min(y for (x, y) in t.p if x == 0) if any(x == 0 for x, _ in t.p) else -20
    mastro(t, 0, topo + 1, 9)
    return t.contorno()


def todas():
    for povo in POVOS:
        for nivel in range(3):
            for var in range(VARIAS):
                t = casa(povo, nivel, var)
                yield 'casa/%s/%d/%d' % (povo, nivel, var), t, (t.ox, t.oy)
        for qual in range(4):
            t = salao(povo, qual)
            yield 'salao/%s/%d' % (povo, qual), t, (t.ox, t.oy)


if __name__ == '__main__':
    import sys
    from PIL import Image
    o = Image.new('RGBA', (6 * 34 + 4 * 72, 6 * 64), (92, 172, 60, 255))
    for j, povo in enumerate(POVOS):
        x = 0
        for nome, t, pe in todas():
            if '/%s/' % povo not in nome:
                continue
            im = t.imagem()
            passo_ = 34 if nome.startswith('casa') else 72
            o.alpha_composite(im.crop((pe[0] - passo_ // 2, pe[1] - 60, pe[0] + passo_ // 2, pe[1] + 4)), (x, j * 64))
            x += passo_
    o.resize((o.width * 4, o.height * 4), 0).save(sys.argv[1])
