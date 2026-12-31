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
