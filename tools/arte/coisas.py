"""O que não é ser, mas anda com ele: asa, água, terra, coroa."""
from atelie import Tela
import miudos
import seres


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
    for x in range(-4, 6):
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
    t = Tela(9, 6, 4, 4)
    t.carimbo(-2, -2, ['l.l.l', 'looro', 'eeeee'], {'l': 'fogo3', 'o': 'fogo2', 'r': 'rubro3', 'e': 'fogo1'})
    return t.contorno()


def miudo(faz, i):
    """No tamanho da gente."""
    Tela.K = seres.TAMANHO_GENTE
    try:
        return faz(i)
    finally:
        Tela.K = 1.0


def todas():
    yield 'coroa', coroa(), (4, 4)
    for nome in ('machado', 'picareta', 'enxada', 'foice', 'martelo', 'tabua', 'cesta', 'canga', 'mudas'):
        yield 'ombro/' + nome, miudos.no_ombro(nome), (miudos.PE_X, miudos.PE_Y)
    for i in range(4):
        yield 'asa/%d' % i, miudo(asa, i), (18, 24)
    for i in range(2):
        yield 'agua/%d' % i, agua(i), (9, 2)
        yield 'terra/%d' % i, miudo(terra, i), (10, 6)
