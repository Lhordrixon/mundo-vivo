"""As cenas de vida: barco, cais, farol, muralha e portão, cemitério e cortejo,
festa, pipa, ponte e o que sobra de uma batalha.

Cada desenho: nome -> (Tela, pé). Luz de cima à esquerda, contorno escuro.
"""
import miudos
from atelie import Tela

MADEIRA = ('terra1', 'terra2', 'terra3', 'areia1')
PEDRA = ('ink', 'cinza1', 'cinza2', 'cinza3')
PEDRA_CLARA = ('cinza1', 'cinza2', 'cinza3', 'branco')
PANO = ('cinza2', 'cinza3', 'branco', 'branco')
RUBRO = ('rubro1', 'rubro2', 'rubro3', 'rubro3')
PALHA = ('terra2', 'terra3', 'areia1', 'areia2')
PELE = ('terra2', 'areia1', 'pele', 'areia2')
LUZ = ('fogo1', 'fogo2', 'fogo3', 'branco')
TERRA = ('ink', 'terra1', 'terra2', 'terra3')


# ------------------------------------------------------------------ o mar

def casco(t, x0, x1, y, fundo=4):
    """Um casco de tábuas, mais largo em cima, com a proa levantada à direita."""
    t.forma([(x0, y - 1), (x1 + 2, y - 3), (x1 - 1, y + fundo), (x0 + 3, y + fundo)], MADEIRA)
    t.linha(x0 + 1, y, x1, y - 1, 'areia1')
    t.linha(x0 + 3, y + 2, x1 - 2, y + 2, 'terra1')


def espuma(t, x0, x1, y, i):
    for x in range(x0, x1 + 1):
        if (x + i) % 3 != 0:
            t.px(x, y, 'branco' if (x + i) % 2 else 'mar4')


def pescador(t, x, y, braco):
    """Sentado, de chapéu de palha."""
    t.bola(x, y, 2.4, 2.6, ('ink', 'mar1', 'mar2', 'mar3'))
    t.bola(x, y - 4, 2, 2, PELE)
    t.forma([(x - 4, y - 5), (x + 4, y - 5), (x + 1, y - 8), (x - 1, y - 8)], PALHA)
    t.linha(x + 1, y - 1, x + 1 + braco[0], y - 1 + braco[1], 'pele')


def barco(i):
    """O barco de pesca: casco pequeno, um mastro, vela clara e o pescador na popa."""
    t = Tela(30, 28)
    b = i % 2
    casco(t, 4, 24, 20 + b)
    t.linha(15, 20 + b, 15, 4 + b, 'terra1')
    t.forma([(16, 5 + b), (25, 12 + b), (16, 17 + b)], PANO)
    t.linha(16, 9 + b, 21, 12 + b, 'rubro2')
    t.linha(16, 10 + b, 20, 12 + b, 'rubro2')
    pescador(t, 9, 17 + b, (3, -1))
    t.contorno()
    espuma(t, 3, 26, 25, i)
    return t, (15, 24)


def barco_rede(i):
    """Pescando: a vela arriada, o pescador de pé e a rede na água."""
    t = Tela(30, 28)
    b = i % 2
    casco(t, 4, 24, 20 + b)
    t.linha(15, 20 + b, 15, 6 + b, 'terra1')
    t.forma([(12, 16 + b), (19, 16 + b), (18, 19 + b), (13, 19 + b)], PANO)
    pescador(t, 9, 15 + b, (-4, 3 - i % 2))
    t.contorno()
    # a rede, do lado de fora
    for k in range(4):
        t.linha(3 - k % 2, 19 + b + k, 6, 20 + b + k, 'areia2')
    for k in range(3):
        t.px(2 + k * 2, 24 - (i + k) % 2, 'areia2')
    if i % 2:
        t.px(1, 21, 'mar4'); t.px(3, 23, 'cinza3')
    espuma(t, 3, 26, 25, i)
    return t, (15, 24)


def balsa(i):
    """A balsa: casco largo e baixo, vela grande listrada, convés livre para quem viaja."""
    t = Tela(40, 34)
    b = i % 2
    casco(t, 3, 34, 26 + b, 4)
    t.linha(3, 25 + b, 35, 24 + b, 'areia2')
    t.linha(29, 26 + b, 29, 3 + b, 'terra1')
    t.forma([(30, 4 + b), (38, 13 + b), (30, 22 + b)], PANO)
    t.forma([(18, 6 + b), (28, 4 + b), (28, 21 + b), (17, 20 + b)], PANO)
    for y in (9, 14, 19):
        t.linha(18, y + b, 27, y - 1 + b, 'rubro2')
    t.linha(29, 3 + b, 32, 1 + b + i % 2, 'rubro3')
    t.contorno()
    espuma(t, 2, 37, 31, i)
    return t, (19, 30)


def cais():
    """Três tábuas sobre estacas, entrando na água."""
    t = Tela(18, 12)
    for x in (2, 8, 14):
        t.linha(x, 5, x, 10, 'terra1')
    t.forma([(0, 3), (17, 3), (17, 6), (0, 6)], MADEIRA)
    t.linha(1, 4, 16, 4, 'areia1')
    for x in (5, 11):
        t.linha(x, 3, x, 6, 'terra1')
    t.contorno()
    return t, (9, 8)


def recife():
    """A pedra no raso onde o farol se firma, com espuma em volta."""
    t = Tela(26, 14)
    t.forma([(3, 9), (5, 5), (10, 3), (17, 3), (21, 5), (23, 9), (19, 11), (7, 11)], PEDRA)
    t.linha(8, 5, 16, 4, 'cinza3')
    t.contorno()
    for x in range(1, 25):
        if x % 4:
            t.px(x, 11 if 5 < x < 20 else 10, 'branco')
    return t, (13, 7)


def farol(aceso):
    """Torre alta de faixas brancas e vermelhas, com a lanterna no topo."""
    t = Tela(22, 50)
    t.forma([(5, 46), (17, 46), (15, 12), (7, 12)], PEDRA_CLARA)
    for y0 in (18, 30, 42):
        w0 = 4 + (46 - y0) * 0.06
        t.forma([(11 - w0 - (y0 - 12) * 0.05, y0), (11 + w0 + (y0 - 12) * 0.05, y0),
                 (11 + w0 + (y0 - 8) * 0.05, y0 + 5), (11 - w0 - (y0 - 8) * 0.05, y0 + 5)], RUBRO)
    t.forma([(4, 12), (18, 12), (17, 10), (5, 10)], PEDRA)
    t.forma([(7, 10), (15, 10), (15, 5), (7, 5)], LUZ if aceso else ('ink', 'cinza1', 'mar1', 'mar2'))
    t.linha(11, 5, 11, 10, 'ink')
    t.forma([(5, 5), (17, 5), (11, 0)], RUBRO)
    t.forma([(9, 46), (13, 46), (13, 40), (9, 40)], MADEIRA)
    t.contorno()
    t.linha(3, 47, 19, 47, 'cinza1')
    return t, (11, 47)


def farol_obra():
    """O pé da torre e o andaime."""
    t = Tela(22, 50)
    t.forma([(5, 46), (17, 46), (16, 30), (6, 30)], PEDRA_CLARA)
    for x in (3, 19):
        t.linha(x, 46, x, 22, 'terra2')
    for y in (38, 30, 23):
        t.linha(3, y, 19, y, 'terra3')
    t.linha(3, 38, 19, 30, 'terra1')
    t.contorno()
    return t, (11, 47)


def clarao():
    """A luz do farol: um leque claro para a direita, que se desfaz em pontos até sumir."""
    t = Tela(52, 26)
    grade = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))
    for x in range(52):
        meia = 1 + x * 0.21
        for y in range(26):
            d = abs(y - 12.5)
            if d <= meia and grade[y % 4][x % 4] >= (x - 14) / 38 * 16:
                t.px(x, y, 'fogo3' if d < meia * 0.45 else 'fogo2')
    return t, (0, 12)


# -------------------------------------------------------------- a muralha

def muro_h(k):
    """Um tile de muralha vista de frente: pedra, com ameias em cima."""
    t = Tela(8, 16)
    t.forma([(0, 4), (8, 4), (8, 15), (0, 15)], PEDRA, linha=False, luz=0.1)
    for x in range(8):
        t.px(x, 4, 'cinza3')
        t.px(x, 15, 'ink')
        t.px(x, 14, 'cinza1')
    for x in ((0, 1, 2, 5, 6, 7) if k == 0 else (1, 2, 3, 6, 7)):
        t.px(x, 3, 'cinza3'); t.px(x, 2, 'cinza3'); t.px(x, 1, 'ink')
    for x, y in ((1, 7), (2, 7), (5, 9), (6, 9), (3, 12), (4, 12), (0, 10), (7, 6)):
        t.px(x, y + k, 'cinza1')
    for x in range(8):
        if (x, 3) not in t.p:
            t.px(x, 3, 'ink')
    return t, (4, 15)


def muro_v():
    """Um tile de muralha que vai de cima para baixo: as mesmas pedras do lado de frente, vistas de cima, e a sombra dela no chão."""
    t = Tela(12, 9)
    for y in range(9):
        for x in range(2, 10):
            t.px(x, y, 'ink' if x in (2, 9) else 'cinza3' if x < 5 else 'cinza2')
        t.px(8, y, 'cinza1')
    # A junta é curta e desencontrada: de lado a lado, dava um trilho de trem.
    for x, y in ((3, 2), (4, 2), (5, 2), (5, 3), (6, 6), (7, 6), (6, 7), (4, 5), (7, 0), (3, 7)):
        t.px(x, y, 'cinza1')
    return t, (6, 8)


def torrinha():
    """A torre baixa no meio do muro de lado."""
    t = Tela(12, 17)
    t.forma([(1, 16), (11, 16), (11, 6), (1, 6)], PEDRA)
    t.forma([(0, 6), (12, 6), (12, 3), (0, 3)], PEDRA_CLARA)
    for x in (1, 5, 9):
        t.px(x, 2, 'cinza3'); t.px(x + 1, 2, 'cinza3')
    t.px(6, 9, 'ink'); t.px(6, 10, 'ink')
    for x, y in ((3, 12), (8, 13), (4, 8)):
        t.px(x, y, 'cinza1'); t.px(x + 1, y, 'cinza1')
    t.contorno()
    return t, (6, 15)


def portinhola(k):
    """A porta da gente da casa. 0 e 1 aberta, de frente e de lado; 2 e 3 trancada."""
    t = Tela(14, 19)
    t.forma([(1, 17), (13, 17), (13, 6), (1, 6)], PEDRA)
    t.forma([(0, 6), (14, 6), (14, 4), (0, 4)], PEDRA_CLARA)
    for x in (1, 6, 11):
        t.px(x, 3, 'cinza3'); t.px(x + 1, 3, 'cinza3')
    for y in range(9, 18):
        for x in range(4, 10):
            if y > 9 or 4 < x < 9:
                t.px(x, y, ('terra3' if x % 2 else 'terra2') if k > 1 else 'ink' if y < 12 or x == 4 else 'areia1' if k == 0 else 'terra3')
    if k > 1:
        for x in range(4, 10):
            t.px(x, 13, 'cinza1')
    t.contorno()
    return t, (7, 17)


def torre():
    """A torre do canto: mais alta, com telhado."""
    t = Tela(14, 26)
    t.forma([(2, 24), (12, 24), (12, 9), (2, 9)], PEDRA)
    t.forma([(1, 9), (13, 9), (13, 6), (1, 6)], PEDRA_CLARA)
    for x in (1, 5, 9):
        t.px(x + 1, 5, 'cinza3'); t.px(x + 2, 5, 'cinza3')
    t.forma([(0, 6), (14, 6), (7, 0)], RUBRO)
    t.px(7, 13, 'ink'); t.px(7, 14, 'ink')
    for x, y in ((4, 17), (9, 20), (5, 21), (9, 12)):
        t.px(x, y, 'cinza1'); t.px(x + 1, y, 'cinza1')
    t.contorno()
    return t, (7, 24)


def portao(estado):
    """Duas torres e o arco. Aberto, vê-se o chão; fechado, as folhas de madeira; caído, as tábuas no chão."""
    t = Tela(26, 28)
    t.forma([(1, 26), (8, 26), (8, 8), (1, 8)], PEDRA)
    t.forma([(18, 26), (25, 26), (25, 8), (18, 8)], PEDRA)
    t.forma([(0, 8), (9, 8), (9, 5), (0, 5)], PEDRA_CLARA)
    t.forma([(17, 8), (26, 8), (26, 5), (17, 5)], PEDRA_CLARA)
    for x in (0, 4, 17, 21):
        t.px(x + 1, 4, 'cinza3'); t.px(x + 2, 4, 'cinza3')
    t.forma([(8, 14), (18, 14), (18, 9), (8, 9)], PEDRA)
    t.linha(8, 9, 18, 9, 'cinza3')
    if estado == 'fechado':
        t.forma([(9, 26), (17, 26), (17, 14), (9, 14)], MADEIRA)
        t.linha(13, 14, 13, 26, 'terra1')
        for y in (17, 22):
            t.linha(9, y, 17, y, 'cinza2')
        t.px(12, 20, 'fogo2'); t.px(14, 20, 'fogo2')
    elif estado == 'caido':
        t.forma([(9, 26), (14, 26), (12, 20), (9, 22)], MADEIRA)
        t.linha(15, 25, 17, 22, 'terra2')
        t.px(16, 26, 'terra3'); t.px(11, 24, 'ink')
        t.px(14, 16, 'terra2'); t.px(15, 17, 'terra1')
    elif estado == 'lado':  # no muro de lado passa-se por dentro: escuro no fundo, chão batido na soleira
        for y in range(14, 27):
            for x in range(9, 18):
                t.px(x, y, 'ink' if y < 21 or x in (9, 17) else 'terra1' if y < 23 else 'terra3' if y < 25 else 'areia1')
    else:
        t.linha(9, 14, 9, 26, 'terra2')
        t.linha(17, 14, 17, 26, 'terra2')
    t.contorno()
    return t, (13, 26)


# ------------------------------------------------------------ o cemitério

COVAS = {
    0: (".333.", "33332", "31112", "33332", "33332", "33332"),
    1: ("..m..", ".mnm.", "..n..", "..n..", "..n..", "ttttt"),
    2: (".....", ".333.", "33332", "31112", "33332", "r333y"),
    3: (".333.", "33332", "31112", "33332", "r3332", "g333y"),
    4: (".....", ".....", ".....", "..t..", ".ttt.", "ttttt"),
}
CORES_DA_COVA = {'3': 'cinza3', '2': 'cinza2', '1': 'cinza1', 'm': 'areia1', 'n': 'terra3', 'y': 'fogo2',
                 't': 'terra3', 'u': 'terra2', 'r': 'rosa', 'g': 'mata3'}


def cova(k):
    """0 e 3 lápide alta, 1 marco de madeira, 2 lápide baixa com flor, 4 terra fresca.

    Clara e com risco escrito, desenhada já no tamanho da tela: encolhida, parecia colmeia."""
    t = Tela(7, 8)
    for y, linha in enumerate(COVAS[k]):
        for x, c in enumerate(linha):
            if c != '.':
                t.px(x + 1, y + 1, CORES_DA_COVA[c])
    t.contorno(borda=miudos.BORDA)
    return t, (3, 6)


def esquife():
    """O corpo enrolado num lençol branco, numa tábua: os pés de um lado, a cabeça do outro."""
    t = Tela(15, 7)
    t.linha(0, 5, 14, 5, 'terra3')
    t.linha(2, 4, 11, 4, 'cinza3')
    t.linha(3, 3, 9, 3, 'branco')
    t.px(2, 3, 'branco'); t.px(2, 2, 'branco')   # a ponta dos pés
    t.linha(6, 2, 8, 2, 'branco')
    for x, y, c in ((10, 4, 'areia2'), (11, 4, 'areia2'), (10, 3, 'areia2'), (11, 3, 'areia2'), (12, 3, 'terra2'), (11, 2, 'terra2'), (12, 4, 'terra2')):
        t.px(x, y, c)
    t.contorno(borda=miudos.BORDA)
    return t, (7, 6)


def luto():
    """O pano escuro que vai à frente do cortejo, numa vara alta."""
    t = Tela(7, 14)
    t.linha(1, 12, 1, 1, 'terra3')
    for y, n in ((2, 4), (3, 4), (4, 3), (5, 3), (6, 1)):
        for x in range(2, 2 + n):
            t.px(x, y, 'roxo2' if x < 4 else 'roxo1')
    t.contorno(borda=miudos.BORDA)
    return t, (1, 12)


# ---------------------------------------------------------------- a festa

def mesa():
    t = Tela(18, 12)
    for x in (2, 15):
        t.linha(x, 6, x, 10, 'terra1')
    t.forma([(0, 4), (17, 4), (17, 7), (0, 7)], MADEIRA)
    t.linha(1, 5, 16, 5, 'areia2')
    t.bola(4, 3, 2, 1.6, ('rubro1', 'rubro2', 'rubro3', 'fogo1'))
    t.bola(9, 3, 2.4, 1.8, PALHA)
    t.forma([(13, 4), (15, 4), (15, 1), (13, 1)], ('mar1', 'mar2', 'mar3', 'mar4'))
    t.px(9, 1, 'mata3')
    t.contorno()
    return t, (9, 10)


def varal(i):
    """Um fio de bandeirinhas de três cores."""
    t = Tela(32, 8)
    cores = ('rubro3', 'fogo2', 'mar3', 'mata4', 'rosa')
    for x in range(32):
        y = 1 + round(2.0 * (1 - ((x - 15.5) / 15.5) ** 2))
        t.px(x, y, 'ink')
        if x % 5 == 2:
            c = cores[(x // 5) % len(cores)]
            v = (i + x // 5) % 2
            t.px(x - 1, y + 1, c); t.px(x, y + 1, c); t.px(x + 1, y + 1, c)
            t.px(x - v, y + 2, c); t.px(x + 1 - v, y + 2, c)
            t.px(x - v, y + 3, c)
    return t, (16, 4)


def lanterna():
    t = Tela(7, 18)
    t.linha(3, 16, 3, 5, 'terra2')
    t.bola(3, 3, 2.4, 2.4, LUZ)
    t.px(3, 0, 'terra1')
    t.contorno()
    return t, (3, 16)


def nota(k):
    t = Tela(7, 9)
    if k == 0:
        t.carimbo(1, 0, ['..oo', '..o.', '..o.', '.oo.', 'ooo.', '.o..'], {'o': 'branco'})
    else:
        t.carimbo(0, 0, ['.oooo', '.o..o', '.o..o', 'oo.oo', 'oo.oo'], {'o': 'fogo3'})
    t.contorno()
    return t, (3, 4)


def pipa(i):
    """Um losango de pano vermelho e amarelo, com rabo de laços."""
    t = Tela(13, 17)
    for y in range(7):
        half = y if y < 4 else 6 - y
        for x in range(-half, half + 1):
            t.px(6 + x, 1 + y, 'rubro3' if (x < 0) == (y < 3) and x else 'fogo2' if x else 'terra2')
    t.contorno()
    for k in range(6):
        x = 6 + ((k // 2 + i) % 2)
        t.px(x, 9 + k, 'rubro3' if k % 2 else 'areia2')
    return t, (6, 8)


def ponto(cor):
    t = Tela(1, 1)
    t.px(0, 0, cor)
    return t, (0, 0)


# ---------------------------------------------------------------- a ponte

def ponte_h(k):
    """Um tile de ponte de oeste a leste: tábuas, e o corrimão dos dois lados. k=1 é a ponta, com poste."""
    t = Tela(8, 12)
    t.forma([(0, 4), (8, 4), (8, 10), (0, 10)], MADEIRA, linha=False, luz=0.3)
    for x in (2, 5):
        t.linha(x, 5, x, 9, 'terra2')
    for x in range(8):
        t.px(x, 3, 'ink'); t.px(x, 10, 'ink')
        t.px(x, 2, 'terra3'); t.px(x, 9, 'terra1')
        t.px(x, 1, 'ink')
    if k:
        for y in range(0, 4):
            t.px(3, y, 'areia1'); t.px(4, y, 'terra2')
        t.px(3, -1, 'ink'); t.px(4, -1, 'ink')
        for y in range(7, 11):
            t.px(3, y, 'areia1'); t.px(4, y, 'terra2')
    return t, (4, 10)


def ponte_v(k):
    """Um tile de ponte de norte a sul."""
    t = Tela(10, 8)
    t.forma([(2, 0), (8, 0), (8, 8), (2, 8)], MADEIRA, linha=False, luz=0.3)
    for y in (2, 5):
        t.linha(3, y, 7, y, 'terra2')
    for y in range(8):
        t.px(1, y, 'ink'); t.px(8, y, 'ink')
        t.px(2, y, 'areia1'); t.px(7, y, 'terra1')
        t.px(0, y, 'ink' if k else None); t.px(9, y, 'ink' if k else None)
    if k:
        for y in (3, 4):
            t.px(0, y, 'terra3'); t.px(1, y, 'areia1'); t.px(8, y, 'terra2'); t.px(9, y, 'terra1')
        for x in (0, 1, 8, 9):
            t.px(x, 2, 'ink'); t.px(x, 5, 'ink')
        for y in (0, 1, 6, 7):
            t.px(0, y, None); t.px(9, y, None)
    return t, (5, 7)


def andaime():
    """A obra da ponte: estacas fincadas no rio."""
    t = Tela(8, 12)
    for x in (1, 6):
        t.linha(x, 2, x, 10, 'terra2')
        t.px(x, 1, 'areia1')
    t.linha(1, 5, 6, 5, 'terra3')
    t.contorno()
    return t, (4, 10)


# -------------------------------------------------------------- a batalha

def resto(k):
    """0 lança partida fincada, 1 escudo no chão, 2 flechas fincadas, 3 elmo, 4 estandarte caído."""
    t = Tela(14, 12)
    if k == 0:
        t.linha(4, 10, 7, 2, 'terra3')
        t.px(8, 1, 'cinza3'); t.px(7, 1, 'cinza3'); t.px(8, 0, 'branco')
        t.linha(8, 9, 11, 8, 'terra2')
    elif k == 1:
        t.bola(6, 8, 4, 2.2, MADEIRA)
        t.px(6, 8, 'cinza3'); t.px(5, 8, 'cinza3')
        t.linha(3, 7, 9, 7, 'cinza2')
    elif k == 2:
        for x, top in ((3, 3), (6, 1), (9, 4)):
            t.linha(x, 10, x + 1, top, 'terra3')
            t.px(x + 1, top - 1, 'branco'); t.px(x + 2, top, 'rubro3')
    elif k == 3:
        t.bola(6, 8, 3, 2.4, PEDRA_CLARA)
        t.px(4, 9, 'ink'); t.px(5, 9, 'ink')
        t.px(8, 5, 'rubro3'); t.px(9, 4, 'rubro3')
    else:
        t.linha(1, 10, 12, 6, 'terra2')
        t.forma([(6, 8), (12, 6), (12, 10), (8, 11)], ('roupa1', 'roupa2', 'roupa3', 'roupa4'))
        t.px(10, 9, None)
    t.contorno()
    return t, (6, 10)


def atadura():
    """A faixa branca na cabeça de quem volta ferido."""
    t = Tela(5, 2)
    t.carimbo(0, 0, ['bbrbb', '....b'], {'b': 'branco', 'r': 'rubro3'})
    return t, (2, 1)


def poeira(i):
    t = Tela(9, 6)
    for x, y in (((1, 4), (3, 3), (4, 4), (6, 3), (7, 4), (2, 2)), ((0, 3), (2, 1), (5, 2), (7, 2), (8, 4), (4, 0)))[i]:
        t.px(x, y, 'areia2')
        t.px(x, y + 1, 'areia1')
    return t, (4, 5)


def menor(k, faz, *mais):
    """O mesmo desenho com traço menor: o que é enfeite não disputa com a casa."""
    Tela.K = k
    try:
        t, pe = faz(*mais)
    finally:
        Tela.K = 1.0
    t.assenta(*pe)
    return t, pe


def todas():
    for i in range(2):
        yield ('cena/barco/%d' % i,) + barco(i)
        yield ('cena/barco.rede/%d' % i,) + barco_rede(i)
        yield ('cena/balsa/%d' % i,) + balsa(i)
        yield ('cena/varal/%d' % i,) + varal(i)
        yield ('cena/nota/%d' % i,) + nota(i)
        yield ('cena/pipa/%d' % i,) + pipa(i)
        yield ('cena/muro.h/%d' % i,) + muro_h(i)
        yield ('cena/ponte.h/%d' % i,) + ponte_h(i)
        yield ('cena/ponte.v/%d' % i,) + ponte_v(i)
        yield ('cena/poeira/%d' % i,) + poeira(i)
    yield ('cena/cais',) + cais()
    yield ('cena/recife',) + recife()
    yield ('cena/farol/0',) + menor(0.72, farol, False)
    yield ('cena/farol/1',) + menor(0.72, farol, True)
    yield ('cena/farol.obra',) + menor(0.72, farol_obra)
    yield ('cena/clarao',) + clarao()
    yield ('cena/muro.v',) + muro_v()
    yield ('cena/torrinha',) + torrinha()
    for i in range(4):
        yield ('cena/portinhola/%d' % i,) + portinhola(i)
    yield ('cena/torre',) + torre()
    for estado in ('aberto', 'lado', 'fechado', 'caido'):
        yield ('cena/portao.' + estado,) + portao(estado)
    for k in range(5):
        yield ('cena/cova/%d' % k,) + cova(k)
        yield ('cena/resto/%d' % k,) + resto(k)
    yield ('cena/esquife',) + esquife()
    yield ('cena/luto',) + luto()
    yield ('cena/mesa',) + mesa()
    yield ('cena/lanterna',) + lanterna()
    yield ('cena/ponto',) + ponto('terra2')
    yield ('cena/andaime',) + andaime()
    yield ('cena/atadura',) + atadura()


if __name__ == '__main__':
    import sys
    from atelie import folha
    folha([t for _, t, _ in todas()], 6, por_linha=10).save(sys.argv[1])
