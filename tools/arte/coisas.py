"""O que não é ser: ferramenta, coroa, carga."""
import math
from atelie import Tela


def _cabo(t, x, y, graus, n):
    g = math.radians(graus)
    a, b = x + math.cos(g) * n, y + math.sin(g) * n
    t.membro([(x - math.cos(g) * 1.6, y - math.sin(g) * 1.6), (a, b)], [1.1, 1.1], 'madeira')
    return a, b, math.cos(g), math.sin(g)


def ferramenta(nome, baixa, ferro):
    """O (0, 0) é a mão."""
    t = Tela(22, 22, 9, 11)
    lamina = 'pano' if ferro else 'pedra'
    a, b, u, v = _cabo(t, 0, 0, 25 if baixa else -70, 6)
    if nome == 'machado':
        t.forma([(a - u * 2, b - v * 2), (a - v * 4 - u, b + u * 4 - v), (a - v * 4 + u * 3, b + u * 4 + v * 3), (a + u * 2, b + v * 2)], lamina, luz=0.6)
    elif nome == 'picareta':
        t.membro([(a + v * 4 - u * 2, b - u * 4 - v * 2), (a + u, b + v), (a - v * 4 - u * 2, b + u * 4 - v * 2)], [1, 2, 1], lamina)
    elif nome == 'martelo':
        t.membro([(a + v * 2, b - u * 2), (a - v * 2.6, b + u * 2.6)], [3.4, 3.4], lamina)
    elif nome == 'enxada':
        t.membro([(a, b), (a - v * 3.6 - u, b + u * 3.6 - v)], [1.6, 2.4], lamina)
    elif nome == 'foice':
        t.membro([(a, b), (a - v * 3 + u * 2, b + u * 3 + v * 2), (a - v * 5 - u, b + u * 5 - v)], [1.6, 1.6, 0.8], lamina)
    return t.contorno()


def asa(i):
    """As asas do plumado em voo, atrás do corpo. O (0, 0) é o pé."""
    t = Tela(36, 30, 18, 24)
    s = (-9, -2, 5, -1)[i]
    for lado, r in ((1, 'brasa'), (-1, 'fogo')):
        t.forma([(lado * 2, -11), (lado * 7, -12 + s * 0.6), (lado * 15, -10 + s), (lado * 13, -7 + s), (lado * 11, -6 + s * 0.8),
                 (lado * 9, -4 + s * 0.6), (lado * 6, -5 + s * 0.3), (lado * 2, -6)], r)
        t.linha(lado * 3, -10, lado * 13, -9 + s, 'fogo3')
    return t.contorno()


def agua(i):
    """A linha da água na barriga de quem nada."""
    t = Tela(18, 4, 9, 2)
    for x in range(-7, 8):
        y = ((x + i * 2) // 2) % 2
        t.px(x, y - 1, 'branco'); t.px(x, y, 'mar4' if x % 3 else 'mar3')
    return t


def terra(i):
    """O monte que o toupeiro levanta ao passar por dentro da serra."""
    t = Tela(20, 9, 10, 6)
    for k, (x, y, r) in enumerate(((-5, 0, 2.4), (0, -1, 3), (5, 0, 2.6))):
        t.bola(x + (i if k == 1 else 0), y, r, r * 0.8, 'pelo')
    t.px(-7 + i, -3, 'terra3'); t.px(7 - i, -4, 'areia1')
    return t.contorno()


def coroa():
    t = Tela(11, 8, 5, 6)
    t.carimbo(-4, -4, ['l...l...l', 'l.o.l.o.l', 'ooooooooo', 'orooroooo'.replace('r', 'r'), 'eeeeeeeee'],
              {'l': 'fogo3', 'o': 'fogo2', 'r': 'rubro3', 'e': 'fogo1'})
    return t.contorno()


TRABALHOS = {'CHOP': 'machado', 'MINE': 'picareta', 'FORGE': 'martelo', 'BUILD': 'martelo', 'SOW': 'enxada', 'REAP': 'foice'}


def todas():
    for trabalho, nome in TRABALHOS.items():
        for ferro in (0, 1):
            for baixa in (0, 1):
                yield 'lida/%s/%d' % (trabalho, ferro * 2 + baixa), ferramenta(nome, baixa, ferro), (9, 11)
    yield 'coroa', coroa(), (5, 6)
    for i in range(4):
        yield 'asa/%d' % i, asa(i), (18, 24)
    for i in range(2):
        yield 'agua/%d' % i, agua(i), (9, 2)
        yield 'terra/%d' % i, terra(i), (10, 6)
