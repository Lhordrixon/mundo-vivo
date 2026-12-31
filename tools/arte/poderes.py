"""Os invocados, os ícones dos poderes e as marcas que os poderes deixam no chão.

Invocados: (gesto, i) -> Tela, olhando para a direita, como os monstros.
"""
import math
from atelie import Tela, passo
from seres import QUADROS, sobe, espuma

GELO = ('mar2', 'mar3', 'mar4', 'branco')
OURO = ('terra2', 'fogo1', 'fogo2', 'fogo3')
NUVEM = ('cinza2', 'cinza3', 'branco', 'branco')


# ---------------------------------------------------------------- invocados

def sentinela(gesto, i):
    """Guarda de pedra clara e ouro: elmo de crista azul, escudo redondo e maça."""
    t = Tela(34, 40)
    b = sobe(gesto, i)
    anda = gesto == 'andar'
    bate = gesto == 'agir'
    a = passo(i / 4, 2.6, 2) if anda else (0, 0)
    c = passo(i / 4 + 0.5, 2.6, 2) if anda else (0, 0)
    pedra = ('cinza1', 'cinza2', 'cinza3', 'branco')
    # a perna e o braço de trás
    t.membro([(19, 27), (20 + c[0], 36 + c[1])], [5, 4.6], ('ink', 'cinza1', 'cinza2', 'cinza2'))
    t.bola(21 + c[0], 37 + c[1], 3, 1.6, OURO)
    # a maça, atrás do corpo quando parada, erguida e descendo quando bate
    if bate:
        mx, my = ((26, 4), (30, 10), (31, 20))[i]
        t.membro([(22, 17), (mx - 2, my + 3)], [4, 3.4], pedra)
        t.linha(mx - 3, my + 4, mx, my, 'terra2')
        t.bola(mx, my, 3.4, 3.4, OURO)
        t.px(mx - 3, my - 3, 'fogo3'); t.px(mx + 3, my - 3, 'fogo3'); t.px(mx + 3, my + 3, 'fogo1')
    else:
        t.membro([(22, 17 + b), (26 + a[0] * 0.4, 25 + b)], [4, 3.4], pedra)
        t.linha(26, 24 + b, 28, 14 + b, 'terra2')
        t.bola(28, 12 + b, 3, 3, OURO)
    t.membro([(13, 27), (12 + a[0], 36 + a[1])], [5.4, 5], pedra)
    t.bola(13 + a[0], 37 + a[1], 3.2, 1.6, OURO)
    # o tronco, com a faixa de ouro
    t.bola(16, 20 + b, 8, 8.4, pedra)
    t.linha(9, 22 + b, 23, 22 + b, 'fogo2'); t.linha(9, 23 + b, 23, 23 + b, 'fogo1')
    t.bola(16, 22.5 + b, 1.6, 1.6, ('mar1', 'mar2', 'mar3', 'mar4'), linha=False)
    # o elmo e a crista
    t.bola(17, 9 + b, 5.6, 5.2, pedra)
    t.forma([(12, 5 + b), (16, -1 + b), (22, 5 + b)], ('mar1', 'mar2', 'mar3', 'mar4'))
    t.linha(12, 8 + b, 22, 8 + b, 'fogo2')
    t.linha(15, 10.4 + b, 21, 10.4 + b, 'ink'); t.px(17, 10.4 + b, 'mar4'); t.px(20, 10.4 + b, 'mar4')
    # o escudo, na frente
    ex, ey = (9, 19 + b) if not bate else (8, 20)
    t.bola(ex, ey, 6, 6.6, OURO)
    t.bola(ex, ey, 4, 4.6, ('mar1', 'mar2', 'mar3', 'mar4'), linha=False)
    t.px(ex - 1, ey - 2, 'branco'); t.px(ex - 2, ey - 1, 'branco'); t.px(ex, ey, 'fogo3')
    return t


def aguaceira(gesto, i):
    """Uma nuvem gorda, de cara boa; quando age, despeja."""
    t = Tela(44, 34)
    b = (0, 1)[i % 2] if gesto != 'andar' else (0, -1, 0, 1)[i]
    chove = gesto == 'agir'
    puffs = ((10, 14, 7.4, 6), (20, 10, 9, 7.6), (31, 13, 8, 6.4), (15, 17, 9, 5.6), (27, 17.4, 10, 5.6))
    for x, y, rx, ry in puffs:
        t.bola(x + (1 if gesto == 'andar' and i % 2 else 0), y + b, rx, ry, NUVEM, linha=False)
    # a barriga cinza, de chuva
    t.bola(21, 20 + b, 15, 3, ('cinza2', 'cinza2', 'cinza3', 'cinza3'), linha=False)
    # a cara
    ox = 24
    t.px(ox, 13 + b, 'ink'); t.px(ox, 14 + b, 'ink'); t.px(ox + 6, 13 + b, 'ink'); t.px(ox + 6, 14 + b, 'ink')
    t.px(ox - 2, 16 + b, 'rosa'); t.px(ox - 1, 16 + b, 'rosa'); t.px(ox + 7, 16 + b, 'rosa'); t.px(ox + 8, 16 + b, 'rosa')
    if chove:
        t.bola(ox + 3, 17 + b, 1.6, 1.6, ('ink', 'ink', 'rubro1', 'rubro1'), linha=False)
    else:
        t.linha(ox + 2, 17 + b, ox + 4, 17 + b, 'ink')
    # as gotas
    n = 9 if chove else 3
    for k in range(n):
        x = 8 + k * (28 // n) + (k * 5) % 3
        y = 24 + ((k * 7 + i * 3) % 8)
        t.px(x, y, 'mar3'); t.px(x, y + 1, 'mar4')
        if chove:
            t.px(x, y - 1, 'mar2')
    return t


def vagalumes(gesto, i):
    """Um punhado de luzes que voam juntas."""
    t = Tela(32, 30)
    n = 7
    fase = {'parado': 0.0, 'andar': 0.13, 'agir': 0.31, 'morrer': 0.0}[gesto] + i * 0.11
    aberto = 1.25 if gesto == 'agir' else 1.0
    for k in range(n):
        a = 2 * math.pi * (k / n + fase * (1 if k % 2 else -1))
        r = (5 + (k * 3) % 5) * aberto
        x = 16 + math.cos(a) * r * 1.2
        y = 14 + math.sin(a) * r * 0.8 + (k % 3)
        aceso = (k + i) % 3 != 0
        if aceso:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                t.px(x + dx, y + dy, 'fogo2')
            t.px(x, y, 'fogo3')
            t.px(x + 2, y, 'mata4'); t.px(x - 2, y, 'mata4')
        else:
            t.px(x, y, 'mata4'); t.px(x + 1, y, 'mata3')
    return t


def baleiao(gesto, i):
    """A baleia: lombo azul fora d'água, rabo de leque e o esguicho."""
    t = Tela(62, 40)
    b = (0, 1)[i % 2]
    azul = ('mar1', 'mar1', 'mar2', 'mar3')
    # o rabo
    ry = (0, -2, 0, 2)[i] if gesto == 'andar' else 0
    t.membro([(16, 26 + b), (8, 20 + ry)], [7, 4], azul)
    t.forma([(9, 21 + ry), (1, 12 + ry), (6, 22 + ry)], azul)
    t.forma([(9, 21 + ry), (4, 28 + ry), (11, 24 + ry)], azul)
    # o corpo
    t.bola(33, 25 + b, 20, 10, azul)
    t.bola(36, 29 + b, 15, 4.6, ('mar2', 'cinza3', 'branco', 'branco'), linha=False)
    for x in (27, 31, 35, 39, 43):
        t.linha(x, 28 + b, x + 2, 32 + b, 'cinza3')
    t.px(46, 21 + b, 'ink'); t.px(47, 21 + b, 'ink'); t.px(46, 20 + b, 'branco')
    t.linha(44, 26 + b, 52, 25 + b, 'mar1')
    # as cracas
    for x, y in ((24, 19), (30, 17), (38, 18)):
        t.px(x, y + b, 'mar4'); t.px(x + 1, y + b, 'mar3')
    # o esguicho
    if gesto == 'agir':
        h = (5, 10, 13)[i]
        t.linha(36, 15 + b, 36, 15 + b - h, 'mar4'); t.linha(37, 15 + b, 37, 15 + b - h, 'branco')
        for k in range(-3, 4):
            t.px(36.5 + k * 1.4, 15 + b - h - 2 + abs(k), 'branco' if k % 2 else 'mar4')
            if i == 2:
                t.px(36.5 + k * 2, 15 + b - h + 2 + abs(k) * 2, 'mar4')
    else:
        t.px(36, 14 + b, 'mar4'); t.px(37, 13 + b, 'branco')
    espuma(t, 30, ((33, 21), (8, 6)), i)
    return t


def obreiro(gesto, i):
    """Mestre de obras: barba branca, avental de couro, chapéu de palha e um martelo do tamanho dele."""
    t = Tela(34, 40)
    b = sobe(gesto, i)
    anda = gesto == 'andar'
    bate = gesto == 'agir'
    a = passo(i / 4, 2.4, 2) if anda else (0, 0)
    c = passo(i / 4 + 0.5, 2.4, 2) if anda else (0, 0)
    t.membro([(18, 28), (19 + c[0], 36 + c[1])], [5, 4.6], ('ink', 'terra1', 'terra1', 'terra2'))
    t.membro([(12, 28), (11 + a[0], 36 + a[1])], [5.4, 5], 'pelo')
    t.bola(12 + a[0], 37 + a[1], 3, 1.6, 'escuro'); t.bola(20 + c[0], 37 + c[1], 3, 1.6, 'escuro')
    # o tronco e o avental
    t.bola(15, 21 + b, 8, 8.6, ('cinza1', 'cinza3', 'branco', 'branco'))
    t.forma([(9, 17 + b), (21, 17 + b), (22, 29 + b), (8, 29 + b)], 'mel')
    t.linha(9, 17 + b, 21, 17 + b, 'terra1')
    t.px(12, 22 + b, 'terra1'); t.px(18, 22 + b, 'terra1')
    # a cabeça, a barba e o chapéu
    t.bola(16, 11 + b, 5.2, 5, 'pele')
    t.bola(18, 15.6 + b, 4.6, 3.4, ('cinza2', 'cinza3', 'branco', 'branco'))
    t.px(18, 10 + b, 'ink'); t.px(18, 9 + b, 'ink'); t.px(17, 8 + b, 'cinza3'); t.px(18, 8 + b, 'cinza3'); t.px(19, 8 + b, 'cinza3')
    t.px(21, 11 + b, 'areia1'); t.px(22, 11 + b, 'pele'); t.px(21, 12 + b, 'rubro3')
    t.bola(15, 5.6 + b, 8, 1.6, ('terra2', 'areia1', 'areia2', 'areia2'))
    t.bola(15, 3.4 + b, 4.4, 2.6, ('terra2', 'areia1', 'areia2', 'areia2'))
    t.linha(11, 4.6 + b, 19, 4.6 + b, 'rubro2')
    # o braço e o martelo
    if bate:
        mx, my = ((22, 2), (29, 8), (30, 21))[i]
        t.membro([(21, 17), (mx - 1, my + 5)], [4.4, 3.8], 'pele')
        t.linha(mx - 2, my + 7, mx, my, 'terra2'); t.linha(mx - 1, my + 7, mx + 1, my, 'terra3')
        t.forma([(mx - 4, my - 3), (mx + 5, my - 3), (mx + 5, my + 2), (mx - 4, my + 2)], 'pedra')
        if i == 2:
            for x, y in ((mx + 4, my + 5), (mx - 5, my + 4), (mx + 1, my + 7)):
                t.px(x, y, 'fogo3'); t.px(x + 1, y - 1, 'fogo2')
    else:
        t.membro([(21, 17 + b), (24 + a[0] * 0.4, 25 + b)], [4.4, 3.8], 'pele')
        t.linha(24, 27 + b, 27, 9 + b, 'terra2'); t.linha(25, 27 + b, 28, 9 + b, 'terra3')
        t.forma([(23, 4 + b), (32, 5 + b), (32, 10 + b), (23, 9 + b)], 'pedra')
    return t


def abelhao(gesto, i):
    """Abelha gorda de listras, com as asas que não param."""
    t = Tela(36, 32)
    b = (0, -1, 0, 1)[i % 4] if gesto != 'parado' else (0, 1)[i]
    # as asas: para cima e para baixo, um quadro sim, outro não
    alto = (i % 2 == 0)
    for dx in (0, 5):
        if alto:
            t.bola(14 + dx, 6 + b, 4, 6, ('mar3', 'mar4', 'branco', 'branco'), gira=-0.4)
        else:
            t.bola(13 + dx, 11 + b, 6, 3, ('mar3', 'mar4', 'branco', 'branco'), gira=0.2)
    # o ferrão e o corpo
    t.forma([(5, 18 + b), (0, 20 + b), (5, 21 + b)], 'pedra')
    t.bola(15, 19 + b, 10, 7.4, ('terra2', 'fogo1', 'fogo2', 'fogo3'))
    for x in (9, 14, 19):
        for y in range(11, 28):
            for w in (0, 1):
                q = (x + w, y + b)
                if q in t.p and t.p[q] != 'terra2':
                    t.p[q] = 'ink' if y > 15 else 'terra1'
    # a cabeça
    t.bola(26, 18 + b, 5, 5, ('ink', 'terra1', 'terra2', 'terra3'))
    t.px(28, 17 + b, 'branco'); t.px(29, 17 + b, 'ink'); t.px(28, 18 + b, 'ink')
    t.linha(27, 13 + b, 30, 9 + b, 'ink'); t.linha(25, 13 + b, 26, 9 + b, 'ink')
    t.px(30, 8 + b, 'fogo2'); t.px(26, 8 + b, 'fogo2')
    # as pernas
    for x in (13, 17, 21):
        t.linha(x, 25 + b, x + 1, 28 + b, 'ink')
    if gesto == 'agir':
        for k in range(3 + i):
            t.px(10 + k * 6 + i, 29 + (k % 2), 'fogo3'); t.px(11 + k * 6 + i, 30 + (k % 2), 'rosa')
    return t


INVOCADOS = (sentinela, aguaceira, vagalumes, baleiao, obreiro, abelhao)
TODOS = {f.__name__: f for f in INVOCADOS}
PE = {'baleiao': (33, 31), 'aguaceira': (22, 32), 'vagalumes': (16, 28), 'abelhao': (16, 30)}


def quadro(nome, gesto, i):
    f = TODOS[nome]
    if gesto == 'morrer':
        # vão embora encolhendo, num brilho
        t = f('parado', 0)
        if nome == 'baleiao':
            return t.contorno()
        t = t.menor((0.7, 0.4)[i])
        return t.contorno()
    return f(gesto, i).contorno()


def pe_de(nome, t):
    return PE.get(nome, (t.w // 2, t.h - 2))


# ------------------------------------------------------------------ ícones

COR = {'k': 'ink', 'w': 'branco', 'g': 'cinza3', 's': 'cinza2', 'S': 'cinza1',
       'y': 'fogo2', 'Y': 'fogo3', 'o': 'fogo1', 'r': 'rubro3', 'R': 'rubro2', 'D': 'rubro1',
       'G': 'mata3', 'L': 'mata4', 'e': 'mata2', 'E': 'mata1',
       'b': 'mar3', 'B': 'mar2', 'c': 'mar4', 'N': 'mar1',
       't': 'terra3', 'T': 'terra2', 'U': 'terra1', 'a': 'areia1', 'A': 'areia2',
       'p': 'rosa', 'P': 'roxo3', 'v': 'roxo2', 'V': 'roxo1', 'f': 'pele', 'l': 'lago2'}

ICONES = {
    'fartura': [
        '......Y.Y.....', '.....YyYyY....', '..Y..yYyYy..Y.', '.YyY.YyYyY.YyY', '.yYy..yYy..yYy', '..y...oyo...y.',
        '..o...oyo...o.', '...o..oyo..o..', '....o.oyo.o...', '.....orrro....', '.....rRRRr....', '....o.oyo.o...',
        '...oo.oyo.oo..', '...o..o.o..o..'],
    'berco': [
        '..............', '....rr..rr....', '...rpprrppr...', '...rpwprrrr...', '...rprrrrRr...', '....rrrrRr....',
        '.....rrRr.....', '......rr......', '.t..........t.', '.tTTTTTTTTTTt.', '.tAaAaAaAaAat.', '..tTTTTTTTTt..',
        '..t.tttttt.t..', '.tt........tt.'],
    'escudo': [
        '..yyyyyyyyyy..', '.yYbbbbbbbbYy.', '.ybcwbbbbbbBy.', '.ybwcbbyybbBy.', '.ybcbbyYYybBy.', '.ybbbbyYYybBy.',
        '.ybbbbbyybbBy.', '.ybbbbbbbbbBy.', '..ybbbbbbbBy..', '..ybbbbbbbBy..', '...ybbbbbBy...', '....ybbbBy....',
        '.....ybBy.....', '......yy......'],
    'primavera': [
        '.....pp.pp....', '....pwwpwwp...', '...ppwpppwpp..', '..pwwpyYypwwp.', '..pwppYyYppwp.', '...ppwyYywpp..',
        '....pwwpwwp...', '.....pp.pp....', '.......e......', '..LG...e..GL..', '..GLG..e.GLG..', '...GGe.eeGG...',
        '.....eee......', '......e.......'],
    'vigor': [
        '......LL......', '.....LGGL.....', '....LGGGGL....', '...LGGGGGGL...', '..LGGeGGeGGL..', '..eee.GG.eee..',
        '......GG......', '......LL......', '.....LGGL.....', '....LGGGGL....', '...LGGGGGGL...', '..LGGeGGeGGL..',
        '..eee.GG.eee..', '......ee......'],
    'mutirao': [
        '..sssssss.....', '.sgggggggs....', '.sgwgggggs....', '.sgggggggs....', '..sssstTs.....', '......tT......',
        '......tT....Y.', '......tT...YyY', '.....rtTr...Y.', '....rRtTRr....', '...rRRRRRRr...', '...aAAAAAAa...',
        '...aAUUAcAa...', '...aAUUAAAa...'],
    'peste': [
        '......v.......', '..v...P...v...', '...P.vPv.P....', '....vPPPv.....', '.v.vPGPPPv.v..', '..PvPPPGLPvP..',
        '.vPPGLPPPPPv..', '..vPPPPkPPv...', '.v.vPkPPPv.v..', '....vPPPv.....', '...P.vPv.P....', '..v...P...v...',
        '......v.......', '..............'],
    'seca': [
        '..y...y...y...', '...y.....y....', '.....yyy......', '.y..yYYYy..y..', '....yYwYy.....', '.y..yYYYy..y..',
        '.....yyy......', '...y.....y....', '..y...y...y...', '..............', '.aaaaaaaaaaaa.', '.aAaUaAAUaAAa.',
        '.aUAaUaUAaUAa.', '.TTTTTTTTTTTT.'],
    'gafanhotos': [
        '..............', '.........k.k..', '........k.k...', '....eeeeGGk...', '..eeGLLLGGGk..', '.eGLLLLGGwkG..',
        'eGGLLGGGGGGG..', '.eeGGGGGGee...', '..e.eGe.eG....', '.e..e.G..e.G..', 'e..e...G..e.G.', '...e....G...G.',
        '..............', '..............'],
    'sono': [
        '.........www..', '...........w..', '..yyy.....w...', '.yYYy....www..', 'yYYy..........', 'yYYy....cc....',
        'yYYy.....c....', 'yYYYy...cc....', 'yYYYYyy.......', '.yYYYYYYy.....', '.yyYYYYYy.....', '...yyyyy......',
        '..............', '..............'],
    'nevasca': [
        '......w.......', '....w.w.w.....', '.....www......', '.w....w....w..', '..w.c.w.c.w...', '.www.cwc.www..',
        '......w.......', '.www.cwc.www..', '..w.c.w.c.w...', '.w....w....w..', '.....www......', '....w.w.w.....',
        '......w.......', '..............'],
    'granizo': [
        '....ssss......', '..ssggggss....', '.sggwwgggss...', 'sggwggggggs...', 'sgggggggggSs..', '.sSSSSSSSSs...',
        '..............', '..c...c...c...', '.cwc.cwc.cwc..', '..c...c...c...', '.....c...c....', '....cwc.cwc...',
        '.....c...c....', '..............'],
    'aba.bencaos': [
        '......Y.......', '......Y.......', '.....YyY......', '.....YyY...Y..', '....YyyyY.YyY.', '.YYYyyyyyYYY..',
        'YyyyywwyyyyyY.', '.YYYyyyyyYYY..', '....YyyyY.....', '.....YyY......', '..Y..YyY......', '.YyY..Y.......',
        '..Y...Y.......', '..............'],
    'aba.maldicoes': [
        '..V.......V...', '..vV.....Vv...', '..vPV...VPv...', '...vPV.VPv....', '.V..vPVPv..V..', '.vV..vPv..Vv..',
        '.vPVVvPvVVPv..', '..vPPPPPPPv...', '...vPPkPPv....', '..VvPkkkPvV...', '.VPvPPkPPvPV..', '.vv.vPPPv.vv..',
        '.....vvv......', '..............'],
    'aba.invocacoes': [
        '..............', '.........ttt..', '.......ttAAt..', '......tAAaat..', '.....tAaaat...', '....tAaaTt....',
        '...tAaaTt.....', '..tAaTTt...c..', '.tAaTt....c.c.', '.tATt...c..c..', '.yyt...c.c....', 'yYy.....c.....',
        '.y............', '..............'],
}

SINAIS = {
    'z': ['wwww', '..w.', '.w..', 'wwww'],
    'coracao': ['.r.r.', 'rprrr', 'rrrrR', '.rrR.', '..R..'],
    'seta': ['..L..', '.LGL.', 'LGGGL', '..G..', '..e..'],
    'gafanhoto': ['.G.', 'GLe'],
    'pedrinha': ['.w.', 'wcc', '.c.'],
    'floco': ['w.w', '.w.', 'w.w'],
    'petala': ['.p.', 'pwp', '.p.'],
    'grao': ['Y', 'y'],
    'peixe': ['.b..b', 'bcbb.', '.b..b'],
    'bolha': ['.G.', 'G.L', '.G.'],
}


def icone(nome):
    t = Tela(16, 16)
    t.carimbo(1, 1, ICONES[nome], COR)
    return t.contorno()


def sinal(nome):
    linhas = SINAIS[nome]
    t = Tela(len(linhas[0]) + 2, len(linhas) + 2)
    t.carimbo(1, 1, linhas, COR)
    return t.contorno() if nome in ('z', 'coracao', 'seta', 'peixe') else t


# ------------------------------------------------------ as marcas no chão

def _ruido(x, y, s):
    n = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


MW, MH = 44, 26


def _elipse(t, f, semente=1):
    """Chama f(d, ângulo, ruído) para cada ponto: d é 0 no meio e 1 na beira. f devolve a cor ou None."""
    cx, cy = MW / 2 - 0.5, MH / 2 - 0.5
    for y in range(MH):
        for x in range(MW):
            dx, dy = (x - cx) / (MW / 2 - 1), (y - cy) / (MH / 2 - 1)
            cor = f(math.hypot(dx, dy), math.atan2(dy, dx), _ruido(x, y, semente), x, y)
            if cor:
                t.px(x, y, cor)


def marca(nome):
    t = Tela(MW, MH)
    if nome == 'queimado':
        def f(d, a, r, x, y):
            beira = 0.78 + 0.2 * math.sin(a * 5) * 0.5 + r * 0.12
            if d > beira:
                return None
            if d < 0.35:
                return 'ink'
            return 'ink' if r < 0.45 else 'cinza1' if r < 0.8 else 'terra1' if d > 0.6 else 'fogo1' if r > 0.985 else 'cinza1'
        _elipse(t, f, 3)
    elif nome == 'terra':
        for k in range(7):
            a = k * 0.9 + 0.3
            x, y = MW / 2, MH / 2
            for n in range(16):
                a += (_ruido(k, n, 5) - 0.5) * 0.9
                x += math.cos(a) * 1.3
                y += math.sin(a) * 0.75
                t.px(x, y, 'ink' if n < 11 else 'terra1')
                if n % 3 == 0:
                    t.px(x + 1, y, 'terra1')
        t.bola(MW / 2, MH / 2, 4, 2.4, ('ink', 'ink', 'terra1', 'terra1'), linha=False)
    elif nome == 'agua':
        def f(d, a, r, x, y):
            beira = 0.8 + 0.14 * math.sin(a * 4 + 1)
            if d > beira:
                return None
            if d > beira - 0.1:
                return 'mar2'
            return 'mar4' if (x + y * 2) % 9 == 0 and r > 0.4 else 'mar3'
        _elipse(t, f, 7)
    elif nome == 'gelo':
        def f(d, a, r, x, y):
            beira = 0.82 + 0.16 * math.sin(a * 7)
            if d > beira:
                return None
            if d > beira - 0.12:
                return 'mar3'
            return 'branco' if r > 0.55 else 'mar4'
        _elipse(t, f, 9)
    elif nome in ('bencao', 'maldicao', 'invocacao', 'pincel'):
        cores = {'bencao': ('fogo3', 'fogo2', 'branco', 'rosa'), 'maldicao': ('roxo2', 'roxo1', 'roxo3', 'ink'),
                 'invocacao': ('mar4', 'mar3', 'branco', 'mar2'), 'pincel': ('branco', 'cinza3', 'branco', 'cinza3')}[nome]

        def f(d, a, r, x, y):
            anel = abs(d - 0.86)
            if nome == 'maldicao' and 0.86 < d < 1.0 and int((a + math.pi) * 9) % 3 == 0 and d - 0.86 < 0.13:
                return cores[1]  # os espinhos, para fora
            if anel < 0.045:
                return cores[0] if int((a + math.pi) * 14) % 4 else cores[2]
            if nome == 'invocacao' and abs(d - 0.6) < 0.035 and int((a + math.pi) * 6) % 2:
                return cores[1]
            if nome == 'bencao' and d < 0.8 and r > 0.965:
                return cores[3] if r > 0.985 else cores[0]
            if nome == 'maldicao' and d < 0.75 and r > 0.97:
                return cores[3]
            return None
        _elipse(t, f, 11)
        if nome == 'invocacao':
            for k in range(4):
                a = k * math.pi / 2 + 0.4
                x, y = MW / 2 + math.cos(a) * 11, MH / 2 + math.sin(a) * 6
                t.px(x, y, 'branco'); t.px(x + 1, y, 'mar4'); t.px(x, y + 1, 'mar4'); t.px(x - 1, y, 'mar4'); t.px(x, y - 1, 'mar4')
        if nome == 'bencao':
            for k in range(6):
                a = k * math.pi / 3 + 0.2
                x, y = MW / 2 + math.cos(a) * 12, MH / 2 + math.sin(a) * 6.6
                t.px(x, y, 'fogo2'); t.px(x + 1, y, 'rosa'); t.px(x - 1, y, 'rosa'); t.px(x, y - 1, 'rosa'); t.px(x, y + 1, 'mata4')
    elif nome == 'vida':
        for k in range(14):
            a = k * 2 * math.pi / 14
            x, y = MW / 2 + math.cos(a) * (15 + (k % 3)), MH / 2 + math.sin(a) * (8 + (k % 2))
            t.px(x, y, 'mata4'); t.px(x, y - 1, 'mata3'); t.px(x + 1, y - 1, 'mata4')
            if k % 3 == 0:
                t.px(x, y - 2, 'fogo3' if k % 2 else 'rosa')
    return t


# --------------------------------------------------------- o que paira no ar

ARES = ('redoma', 'nuvem', 'nevoa')


def ar(nome):
    """A redoma do escudo, a nuvem do granizo e o floco de névoa: grandes, para pôr sobre um lugar inteiro."""
    if nome == 'redoma':
        w, h = 58, 50
        t = Tela(w, h)
        cx, base = w / 2 - 0.5, 40.0
        for k in range(720):
            a = k * math.pi / 360
            # a cúpula: meia elipse alta
            if a <= math.pi:
                x, y = cx + math.cos(a) * 27.5, base - math.sin(a) * 38.5
                t.px(x, y, 'branco' if 1.9 < a < 2.6 else 'mar4')
                if 2.0 < a < 2.5:
                    t.px(x + 1, y + 1, 'mar4')
            # o pé dela no chão: uma elipse deitada, tracejada atrás
            x, y = cx + math.cos(a) * 27.5, base + math.sin(a) * 8.5
            if a <= math.pi or k % 12 < 6:
                t.px(x, y, 'mar3' if a > math.pi else 'mar4')
        # o brilho do vidro, do lado da luz
        for k in range(14):
            t.px(13 + k * 0.45, 22 - k * 0.9, 'branco')
            if k < 8:
                t.px(17 + k * 0.45, 25 - k * 0.9, 'mar4')
        for x, y in ((40, 12), (47, 26), (10, 34), (30, 5)):
            t.px(x, y, 'branco'); t.px(x + 1, y, 'fogo3'); t.px(x - 1, y, 'fogo3'); t.px(x, y + 1, 'fogo3'); t.px(x, y - 1, 'fogo3')
        return t, (w // 2, 40)
    if nome == 'nuvem':
        t = Tela(46, 22)
        for x, y, rx, ry in ((11, 13, 9, 6), (22, 9, 11, 8), (34, 13, 10, 6), (22, 15, 16, 5)):
            t.bola(x, y, rx, ry, ('ink', 'cinza1', 'cinza2', 'cinza3'), linha=False)
        for x, y, rx, ry in ((13, 10, 5, 3), (23, 6, 7, 3), (33, 10, 5, 3)):
            t.bola(x, y, rx, ry, ('cinza2', 'cinza3', 'cinza3', 'branco'), linha=False)
        t.contorno()
        return t, (23, 11)
    t = Tela(40, 16)
    for y in range(16):
        for x in range(40):
            dx, dy = (x - 19.5) / 19.0, (y - 7.5) / 7.0
            d = math.hypot(dx, dy) + 0.12 * math.sin(x * 0.9) * math.cos(y * 1.3)
            if d < 0.62 or (d < 0.82 and (x + y) % 2 == 0) or (d < 1.0 and (x + 2 * y) % 5 == 0):
                t.px(x, y, 'branco' if y < 10 else 'cinza3')
    return t, (20, 8)


MARCAS = ('queimado', 'terra', 'agua', 'gelo', 'bencao', 'maldicao', 'invocacao', 'pincel', 'vida')


def todos():
    for nome in TODOS:
        for gesto, n in QUADROS.items():
            for i in range(n):
                t = quadro(nome, gesto, i)
                yield '%s/%s/%d' % (nome, gesto, i), t, pe_de(nome, t)
    for nome in ICONES:
        yield 'icone/' + nome, icone(nome), (8, 15)
    for nome in SINAIS:
        t = sinal(nome)
        yield 'sinal/' + nome, t, (t.w // 2, t.h // 2)
    for nome in MARCAS:
        yield 'marca/' + nome, marca(nome), (MW // 2, MH // 2)
    for nome in ARES:
        t, pe = ar(nome)
        yield 'ar/' + nome, t, pe


if __name__ == '__main__':
    import sys
    from atelie import folha
    saida = sys.argv[1]
    for nome in TODOS:
        qs = [quadro(nome, g, i) for g, n in QUADROS.items() for i in range(n)]
        folha(qs, 4, por_linha=6).save('%s/%s.png' % (saida, nome))
    folha([icone(n) for n in ICONES], 8, por_linha=8, fundo=(92, 60, 40)).save(saida + '/icones.png')
    folha([marca(n) for n in MARCAS], 6, por_linha=3).save(saida + '/marcas.png')
    folha([sinal(n) for n in SINAIS], 10, por_linha=10).save(saida + '/sinais.png')
