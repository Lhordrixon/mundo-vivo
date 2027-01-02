"""A gente, desenhada já no tamanho em que aparece: onze pixels de alto.

Nesse tamanho cada pixel conta, e encolher um desenho grande vira borrão. Aqui
é ao contrário: cabeça clara, a túnica inteira na cor do reino, duas pernas, e
a ferramenta exagerada. O contorno é da cor da própria parte, só mais escura.

O (0, 0) é o chão entre os pés; para cima é negativo. Tudo olha para a direita.
"""
import math
from atelie import Tela

# A cabeça de cada povo: cinco linhas, a última encosta no ombro. O ponto é vazio.
# A tela de uma pessoa, e onde cai o pé: larga, porque a ferramenta passa por cima da cabeça.
LADO, ALTO, PE_X, PE_Y = 44, 32, 20, 28

CABECAS = {
    'orelhudo': (['.ff......', '..fFff...', '..fFFFf..', 'sSfSSSsSs', '..sSkSk..', '..sSSSS..'], -4,
                 {'f': 'mata2', 'F': 'mata3', 's': 'areia1', 'S': 'areia2', 'k': 'ink'}),
    'chifrudo': (['w.......w', 'ww.....ww', '.wpPPPPw.', '..pPyPy..', '..pPPPP..'], -4,
                 {'w': 'branco', 'p': 'terra2', 'P': 'terra3', 'y': 'fogo3'}),
    # Crista de peixe da nuca à testa; a guelra é só um risco no rosto: nadadeira dos dois lados virava estrela.
    'guelrudo': (['.bb......', 'bBBb.....', 'bBBBBb...', '.blLLLL..', '.blkLkLL.', '..bLLLL..'], -4,
                 {'b': 'rubro3', 'B': 'rosa', 'l': 'mar3', 'L': 'mar4', 'k': 'ink'}),
    'toupeiro': (['..cccc...', '.cCCCCc..', 'cCCkSkSc.', 'cCSSSSrr.', '.cSSSSS..'], -4,
                 {'c': 'cinza1', 'C': 'cinza2', 'S': 'areia2', 'k': 'ink', 'r': 'rosa'}),
    'plumado': (['.o.f.....', '.rooff...', '..wWWW...', '..wWkWoo.', '..wWWW...'], -4,
                {'o': 'fogo1', 'f': 'fogo2', 'r': 'rubro3', 'w': 'cinza3', 'W': 'branco', 'k': 'ink'}),
    'chapeludo': (['...rRRRr...', '.rRWRRRRWRr.', 'rRRRRRWRRRRr', 'rr.sSkSk..rr', '...sSSSS....'], -5,
                  {'r': 'rubro2', 'R': 'rubro3', 'W': 'branco', 's': 'areia2', 'S': 'branco', 'k': 'ink'}),
}
# O elmo de quem tem ferro entra no lugar das duas primeiras linhas do meio.
ELMO = (['..mMMm..', '.mMMMMm.'], -4, {'m': 'cinza2', 'M': 'branco'})
PELE = {'orelhudo': 'areia2', 'chifrudo': 'terra3', 'guelrudo': 'mar4', 'toupeiro': 'rosa', 'plumado': 'branco', 'chapeludo': 'branco'}
# A outra pessoa do mesmo povo: outro cabelo, outro pelo, outro chapéu.
OUTRO = {
    'orelhudo': {'mata2': 'terra2', 'mata3': 'terra3'},
    'chifrudo': {'terra2': 'terra3', 'terra3': 'areia1'},
    'guelrudo': {'rubro3': 'roxo2', 'rosa': 'roxo3'},
    'toupeiro': {'cinza1': 'terra2', 'cinza2': 'terra3'},
    'plumado': {'fogo1': 'mar3', 'fogo2': 'mar4', 'rubro3': 'mar2'},
    'chapeludo': {'rubro2': 'terra3', 'rubro3': 'areia1'},
}
PERNA = {'plumado': 'terra3', 'guelrudo': 'mar2', 'chapeludo': 'cinza2'}
# De que cor é o contorno junto de cada cor: a própria, mais escura.
BORDA = {'roupa1': 'roupa1', 'roupa2': 'roupa1', 'roupa3': 'roupa1', 'roupa4': 'roupa1',
         'mata2': 'mata1', 'mata3': 'mata1', 'areia1': 'terra2', 'areia2': 'terra2', 'roxo2': 'roxo1', 'roxo3': 'roxo1',
         'mar2': 'mar1', 'mar3': 'mar1', 'mar4': 'mar1', 'lago1': 'ink', 'lago2': 'lago1', 'cinza2': 'cinza1', 'cinza3': 'cinza1',
         'rubro2': 'rubro1', 'rubro3': 'rubro1', 'rosa': 'rubro1', 'fogo1': 'terra2', 'fogo2': 'terra2', 'fogo3': 'terra2',
         'terra2': 'terra1', 'terra3': 'terra1', 'branco': 'cinza1'}

# Por quadro: o tronco para a frente, quanto abaixa, os dois pés, a mão de trás, a da frente, e a ferramenta e o ângulo.
POSES = {
    'corta': [(-1, 0, (-3, 1), (-3, -7), (-3, -8), ('machado', -150)), (0, 0, (-2, 1), (1, -8), (2, -9), ('machado', -85)),
              (1, 0, (-3, 2), (4, -4), (5, -4), ('machado', -40)), (1, 1, (-3, 2), (4, -4), (5, -4), ('machado', -34))],
    'quebra': [(-1, 0, (-2, 1), (-2, -9), (-1, -10), ('picareta', -120)), (0, -1, (-2, 1), (2, -10), (3, -10), ('picareta', -60)),
               (3, 2, (-3, 2), (4, -3), (5, -3), ('picareta', 40)), (2, 1, (-3, 2), (4, -4), (5, -4), ('picareta', 15))],
    'planta': [(0, 0, (-2, 1), (1, -7), (3, -8), ('enxada', -60)), (3, 2, (-3, 2), (3, -5), (5, -6), ('enxada', 24)),
               (2, 2, (-3, 2), (1, -5), (3, -6), ('enxada', 24)), (2, 1, (-2, 2), (2, -5), (5, -7), ('muda', 0)),
               (4, 3, (-3, 2), (4, -2), (6, -2), ('muda', 1))],
    'colhe': [(0, 1, (-3, 2), (1, -4), (4, -5), ('foice', -35)), (2, 2, (-3, 2), (2, -4), (4, -5), ('foice', 5)),
              (1, 2, (-3, 3), (-1, -4), (1, -5), ('foice', 12)), (0, -1, (-1, 1), (-3, -9), (3, -9), ('feixe', 0))],
    'ergue': [(-1, 0, (-2, 1), (4, -3), (-2, -9), ('martelo', -130)), (0, 0, (-2, 1), (4, -3), (1, -10), ('martelo', -20)),
              (0, 0, (-2, 1), (4, -3), (0, -9), ('martelo', -70))],
    # Na casa em obra: bate nela mesma, e não numa estaca à parte.
    'prega': [(-1, 0, (-2, 1), (4, -6), (-2, -10), ('martelo', -130)), (1, 0, (-2, 1), (4, -7), (3, -9), ('martelo', -10)),
              (0, 0, (-2, 1), (4, -6), (1, -10), ('martelo', -70))],
    'forja': [(-1, 0, (-2, 1), (5, -4), (-2, -9), ('martelo', -130)), (0, 0, (-2, 1), (5, -5), (3, -9), ('martelo', -5)),
              (0, 0, (-2, 1), (5, -4), (1, -9), ('martelo', -70))],
    'fala': [(1, 0, (-1, 1), (-4, -5), (7, -5), 'voz'), (2, -1, (-2, 1), (-3, -2), (7, -9), 'voz2'),
             (1, 0, (-1, 1), (-4, -8), (7, -4), 'voz'), (1, 0, (-1, 1), (-3, -2), (2, -4), None)],
    # Quem não tem ofício varre a frente da casa.
    'varre': [(0, 0, (-2, 1), (1, -5), (3, -7), ('vassoura', 62)), (1, 1, (-2, 1), (2, -5), (4, -6), ('vassoura', 42)),
              (1, 0, (-2, 1), (2, -5), (3, -7), ('vassoura', 80))],
    'danca': [(-1, 0, (-3, 1), (-4, -8), (4, -4), None), (0, -2, (-1, 1), (-4, -9), (4, -9), None),
              (1, 0, (-1, 3), (-4, -4), (4, -8), None), (0, 1, (-2, 2), (-4, -4), (4, -4), None)],
    # De pé com a cabeça caída, e curvado com as duas mãos no rosto: quem perdeu a casa.
    'luto': [(1, 0, (-1, 1), (2, -2), (2, -2), None), (0, 0, (-1, 1), (3, -4), (4, -4), None)],
    # As duas mãos na cabeça, encolhido: medo, e não aceno.
    'balde': [(-1, 1, (-2, 2), (2, -3), (4, -3), ('balde', 0)), (0, 0, (-2, 2), (3, -5), (5, -6), ('balde', 1)),
              (1, 0, (-2, 2), (4, -5), (6, -6), ('balde', 2))],
    # Agachado e encolhido, com as mãos no rosto, a tremer: de pé e de braço no ar, parecia torcer.
    'susto': [(1, 2, (-3, 3), (-3, -4), (3, -4), None), (0, 2, (-2, 2), (-3, -4), (2, -3), None)],
    # De pé, com as mãos na cabeça: é espanto. De braço erguido, parecia acenar.
    'aponta': [(0, 0, (-1, 1), (-4, -8), (5, -8), None), (0, 1, (-1, 2), (-4, -7), (5, -7), None)],
}
LAMINAS = {'machado', 'picareta', 'enxada', 'foice', 'martelo'}


def traco(t, x0, y0, x1, y1, cor):
    n = max(1, int(round(max(abs(x1 - x0), abs(y1 - y0)))))
    for i in range(n + 1):
        t.px(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, cor)


def solta(t, x, y, cor):
    """O que está no ar, como a semente e a voz: sem fio em volta, que juntaria tudo num borrão."""
    x, y = int(round(x)), int(round(y))
    t.no_ar = getattr(t, 'no_ar', {})
    t.no_ar[(x, y)] = cor


def utensilio(t, x, y, nome, graus, ferro):
    if nome == 'muda':  # na mão, com a raiz; depois, de pé no sulco
        base = y - 1 if not graus else 0
        px = x + 1 if not graus else x + 4
        # Torrão escuro, talo escuro e folha clara: toda verde sumia na roça, e toda amarela parecia trigo.
        for dx, dy, c in ((-1, 0, 'terra1'), (0, 0, 'terra1'), (1, 0, 'terra1'), (0, -1, 'mata2'), (0, -2, 'mata2'), (0, -3, 'mata3'),
                          (-1, -3, 'mata4'), (-2, -4, 'mata4'), (-1, -4, 'mata4'), (1, -3, 'mata4'), (2, -4, 'mata4'), (1, -4, 'mata4'), (0, -5, 'fogo3')):
            t.px(px + dx, base + dy, c)
        return
    if nome == 'semente':
        # Um punhado que se abre em leque e cai no sulco.
        for dx, dy in (((1, -1), (3, -2), (5, -1), (3, 1), (6, 1)) if not graus else ((2, 2), (4, 1), (6, 3), (4, 4), (7, 4))):
            solta(t, x + dx, y + dy, 'fogo3')
        for dx in range(-9, -5):  # a sacola de sementes, a tiracolo
            for dy in range(1, 5):
                t.px(x + dx, y + dy, 'terra2' if dy == 1 else 'terra3')
        return
    if nome == 'balde':  # cheio, virando, e a água no ar
        if graus == 0:
            for dy in range(5):
                for dx in range(-2, 3):
                    if dy < 4 or abs(dx) < 2:
                        t.px(x + dx, y + dy, 'mar4' if dy == 0 else 'cinza2' if dy in (1, 3) else 'terra3')
            return
        for dx in range(5):
            for dy in range(-2, 3):
                if dx or abs(dy) < 2:
                    t.px(x + dx, y + dy, 'mar4' if dx == 4 else 'cinza2' if dx in (1, 3) else 'terra3')
        jato = ((5, -2), (6, -2), (5, -1), (6, -1), (7, -2), (5, 0)) if graus == 1 else \
            tuple((5 + k, round(-1 - 4 * math.sin(k / 9 * math.pi)) + e) for k in range(10) for e in ((0, 1, 2) if k > 2 else (0, 1)))
        for k, (dx, dy) in enumerate(jato):
            t.px(x + dx, y + dy, ('mar4', 'branco', 'mar3')[k % 3])
        return
    if nome == 'feixe':  # a braçada de trigo, por cima da cabeça
        for dy, x0, x1 in ((-6, -5, 6), (-5, -4, 5), (-4, -3, 4), (-3, -2, 3), (-2, -3, 4), (-1, -4, 5)):
            for dx in range(x0, x1):
                t.px(x - 3 + dx, y + dy, 'terra3' if dy == -3 else ('fogo2', 'fogo3', 'fogo1')[(dx + dy) % 3])
        return
    g = math.radians(graus)
    u, v = math.cos(g), math.sin(g)
    if nome == 'vassoura':
        traco(t, x - 5 * u, y - 5 * v, x + 5 * u, y + 5 * v, 'terra3')
        for k in range(5, 9):
            for l in range(-(k - 3) // 2, (k - 3) // 2 + 1):
                t.px(x + u * k - v * l, y + v * k + u * l, 'rubro2' if k == 5 else 'fogo2' if l % 2 else 'fogo1')
        if graus < 60:
            for dx, dy in ((8, 4), (10, 3), (11, 5), (9, 1)):  # a poeira
                solta(t, x + dx, y + dy, 'areia2')
        return
    n = {'martelo': 6.2, 'foice': 8.5, 'enxada': 8.5}.get(nome, 7.5)
    a, b = x + u * n, y + v * n
    traco(t, x - u, y - v, a, b, 'terra3')
    claro, escuro = ('branco', 'cinza3') if ferro else ('branco', 'cinza2')
    # A lâmina fica do lado para onde se bate.
    # Grande, mais do que seria: a esta distância é pela lâmina que se sabe o que a pessoa faz.
    for k, l, c in {'machado': [(k, l, 'cinza2' if k < 2 else claro) for k, a, b in ((-1, -1, 0), (0, -1, 1), (1, -1, 1), (2, -2, 1), (3, -3, 2), (4, -4, 2)) for l in range(a, b + 1)],
                    'picareta': [(k, -abs(k) // 2 + 1, escuro if abs(k) > 3 else claro) for k in range(-5, 6)] + [(k, -abs(k) // 2, claro) for k in range(-3, 4)],
                    'martelo': [(k, l, 'cinza3' if l == -1 else 'cinza2') for k in range(-2, 4) for l in (-1, 0, 1)],
                    'enxada': [(0, 0, escuro)] + [(k, l, claro if k < 4 else 'branco') for k in (1, 2, 3, 4) for l in (-1, 0, 1)],
                    'foice': [(0, 0, escuro)] + [(k, round(2.2 - (k - 3.5) ** 2 / 5.5), claro) for k in range(1, 9)] + [(k, round(1.2 - (k - 3.5) ** 2 / 5.5), 'branco') for k in range(2, 7)]}[nome]:
        t.px(a - v * k + u * l, b + u * k + v * l, c)


def no_ombro(nome):
    """A ferramenta de quem vai para o trabalho: o cabo some atrás da pessoa, e a lâmina sobra por cima do ombro."""
    t = Tela(LADO, ALTO, PE_X, PE_Y)
    if nome == 'tabua':  # quem vai para a obra leva as tábuas
        for k, c in enumerate(('areia2', 'areia1', 'terra3')):
            for x in range(-11, 9):
                t.px(x, -6 + k - (1 if x < -3 else 0), 'terra2' if x in (-11, 8) else c)
        return contorno(t)
    if nome == 'canga':  # quem corre para o incêndio: a vara nos ombros e um balde cheio em cada ponta
        for x in range(-11, 12):
            t.px(x, -8 + (1 if abs(x) > 7 else 0), 'terra3')
        for lado in (-10, 10):
            t.px(lado, -6, 'terra2')
            for dy in range(5):
                for dx in range(-2, 3):
                    if dy < 4 or abs(dx) < 2:
                        t.px(lado + dx, -5 + dy, ('branco' if dx == 0 else 'mar4') if dy == 0 else 'cinza2' if dy == 2 else 'areia1')
        return contorno(t)
    if nome == 'mudas':  # quem vai plantar: o caixote de mudas nas costas, com as folhas de fora
        for y, x0, x1 in ((-8, -11, -2), (-7, -11, -2), (-6, -10, -3), (-5, -10, -3)):
            for x in range(x0, x1):
                t.px(x, y, 'terra2' if y in (-8, -5) else 'areia1')
        for k, x in enumerate((-10, -7, -4)):
            for dx, dy, c in ((0, 0, 'mata3'), (0, -1, 'mata3'), (-1, -2, 'mata4'), (1, -2, 'mata3'), (0, -3, 'mata4')):
                t.px(x + dx, -9 + dy, c)
        return contorno(t)
    if nome == 'cesta':  # quem vai à feira ou à horta: a cesta cheia nas costas
        for y, x0, x1 in ((-10, -9, -4), (-9, -10, -3), (-8, -10, -3), (-7, -10, -3), (-6, -9, -3), (-5, -9, -4)):
            for x in range(x0, x1):
                t.px(x, y, ('rubro3', 'fogo2', 'mata3')[x % 3] if y == -10 else 'areia2' if (x + y) % 2 else 'terra3')
        return contorno(t)
    for k in range(2):  # cabo grosso: fino, sumia na rua
        traco(t, 3, -4 + k, -6, -10 + k, 'terra3' if k else 'areia1')
    utensilio(t, -1, -8, nome, -146, False)
    return contorno(t)


def arma(t, nome, x, y, i, ferro):
    g = math.radians((-115, -20, 35)[i])
    u, v = math.cos(g), math.sin(g)
    claro = 'branco' if ferro else 'cinza3'
    if nome == 'toupeiro':
        for k in (-0.6, 0, 0.6):
            traco(t, x + math.cos(g + k), y + math.sin(g + k), x + 3 * math.cos(g + k), y + 3 * math.sin(g + k), 'branco')
        return
    n = {'orelhudo': 5, 'plumado': 5, 'guelrudo': 4, 'chifrudo': 3, 'chapeludo': 4}[nome]
    a, b = x + u * n, y + v * n
    traco(t, x - u, y - v, a, b, 'terra3')
    if nome in ('orelhudo', 'plumado'):
        traco(t, a + u, b + v, a + 2 * u, b + 2 * v, claro)
    elif nome == 'guelrudo':
        for k in (-1.4, 0, 1.4):
            traco(t, a - v * k, b + u * k, a - v * k + u * 2, b + u * k + v * 2, claro)
    else:
        c = ('cinza3', 'cinza2') if nome == 'chifrudo' and not ferro else ('branco', 'cinza3') if nome == 'chifrudo' else ('rosa', 'roxo3')
        for dx, dy, k in ((0, 0, 0), (1, 0, 0), (0, 1, 1), (1, 1, 1), (0, -1, 0), (-1, 0, 1)):
            t.px(a + dx, b + dy, c[k])


# A roupa de cada ofício: anda com a pessoa, trabalhando ou não. (cor do avental, cor do chapéu)
TRAJES = {'roca': ('areia2', 'areia1'), 'lenha': ('terra1', 'rubro2'), 'pedra': ('cinza1', 'cinza2'),
          'obra': ('terra2', 'fogo2'), 'forja': ('ink', 'terra1')}
TRAJE_DE = {'planta': 'roca', 'colhe': 'roca', 'corta': 'lenha', 'quebra': 'pedra', 'ergue': 'obra', 'forja': 'forja'}
# Por linha, a partir do alto da cabeça: de onde a onde vai o chapéu, e a cor.
CHAPEUS = {
    'roca': ((-1, 3, 6, 'areia2'), (0, 2, 7, 'areia1'), (1, 1, 8, 'mata2'), (2, 0, 9, 'areia1')),
    'lenha': ((-1, 2, 6, 'rubro3'), (0, 1, 7, 'rubro2'), (1, 0, 8, 'rubro1'), (2, -1, 1, 'terra3'), (3, -1, 1, 'terra3')),
    'pedra': ((-1, 2, 6, 'cinza3'), (0, 1, 7, 'cinza2'), (1, 0, 8, 'cinza2'), (1, 7, 9, 'fogo3'), (0, 7, 9, 'fogo3'), (2, 0, 8, 'cinza1')),
    'obra': ((-1, 3, 6, 'fogo3'), (0, 2, 7, 'fogo2'), (1, 1, 8, 'fogo2'), (2, 1, 11, 'fogo1')),
    'forja': ((0, 1, 7, 'terra2'), (1, 1, 8, 'terra1'), (1, -2, 1, 'terra1'), (2, -3, -1, 'terra1')),
}


def pessoa(nome, gesto, i, cria=False, ferro=False, outro=False, traje=None, velho=False):
    t = Tela(LADO, ALTO, PE_X, PE_Y)
    traje = None if cria else traje or TRAJE_DE.get(gesto)
    desce = avanca = 0
    pe_a, pe_c = (-1, 0), (1, 0)
    atras, frente, coisa = None, None, None
    if gesto in ('parado', 'cama'):
        desce = -(i % 2)
        lado = 5 if nome == 'toupeiro' else 3
        atras, frente = (-lado, -2 + desce), (lado, -2 + desce)   # os braços ao longo do corpo
    elif gesto in ('andar', 'leva'):
        pe_a, pe_c = (((-2, 0), (2, 0)), ((-1, -1), (1, 0)), ((2, 0), (-2, 0)), ((1, 0), (-1, -1)))[i]
        desce = -(i % 2)
        if gesto == 'leva':
            atras, frente = (-3, -9 + desce), (3, -9 + desce)
        else:
            frente = ((3, -3), (2, -2), (1, -2), (2, -2))[i]
    elif gesto == 'foge':
        pe_a, pe_c = (((-4, -1), (3, 0)), ((-1, -1), (1, -1)), ((3, 0), (-4, -1)), ((1, -1), (-1, -1)))[i]
        desce, avanca = -(i % 2) * 2, 2
        atras, frente = (-3, (-9, -7)[i % 2] + desce), (5, (-7, -9)[i % 2] + desce)
    elif gesto == 'come':
        desce, frente = 1, ((3, -4), (3, -6))[i % 2]
    elif gesto == 'atira':
        pe_a, pe_c, frente = (-2, 0), (2, 0), (4, -5)
    elif gesto == 'senta':  # num toco, de pernas para a frente e mãos no joelho
        pe_a, pe_c, frente = (-1, 0), (-1, 0), ((4, -2), (5, -3), (6, -8), (7, -5))[i]
        atras = (None, None, (-5, -5), (-4, -8))[i]  # conversando, os braços falam também
    elif gesto == 'agir':
        frente = ((1, -7), (4, -5), (4, -3))[i]
        if i:
            pe_a, pe_c, avanca = (-2, 0), (2, 0), 1
    else:
        avanca, desce, (a, c), atras, frente, coisa = POSES[gesto][i]
        pe_a, pe_c = (a, 0), (c, 0)
    if velho:  # curvado, de bengala
        avanca += 1
        if gesto in ('parado', 'andar'):
            atras, frente = None, (5, -4)
    voz = coisa if isinstance(coisa, str) else (None, None, 'voz2', 'voz')[i] if gesto == 'senta' else None
    coisa = None if voz else coisa
    largo = nome == 'toupeiro'  # o povo que cava é baixo e largo
    alto = 2 if cria or largo else 3  # do tronco
    perna = 1 if cria else 2
    topo = -perna - alto + 1 + desce   # a linha do ombro
    cor_perna = PERNA.get(nome, 'terra1')
    pele = PELE[nome]
    por_tras = coisa and coisa[0] in LAMINAS and coisa[1] < -90
    if cria:
        atras = atras and (atras[0], atras[1] + 3)
        frente = frente and (frente[0] - (1 if frente[0] > 2 else 0), frente[1] + 3)
    if nome == 'guelrudo' and not cria:     # a ponta da cauda, para baixo: deitada, parecia perna
        for x, y, c in ((-3, -2, 'mar3'), (-4, -2, 'mar3'), (-4, -1, 'mar3'), (-5, -3, 'mar4'), (-5, -2, 'mar3'), (-5, -1, 'mar3'), (-6, -3, 'mar4')):
            t.px(x, y + desce, c)
    if nome == 'plumado':      # cauda em leque
        for x, y, c in ((-3, -4, 'rubro3'), (-4, -4, 'fogo1'), (-4, -5, 'fogo2')):
            t.px(x, y + desce, c)
    if gesto == 'agir' and i == 0 and not cria:
        arma(t, nome, *frente, 0, ferro)
    if por_tras:
        utensilio(t, *frente, *coisa, ferro)
    for (x, y), c in ((pe_c, cor_perna), (pe_a, cor_perna)):
        t.px(x, y, c)
        if perna > 1:
            t.px(x if abs(x) < 2 else x * 0.5, -1 + min(0, y), c)
    if atras:
        traco(t, -2 + avanca, topo + 1, atras[0], atras[1], 'roupa2')
        t.px(*atras, pele)
    barra = 0 if outro and gesto not in ('foge', 'danca') else -perna
    for y in range(topo, barra + 1):
        d = avanca * (barra - y) / max(1, barra - topo)
        larga = 1 if y > topo + 1 else 0
        for x in range(-3 if largo else -2, 3 + (1 if larga and outro or largo else 0)):
            t.px(x + d, y, 'roupa4' if x < 0 and y < barra else 'roupa3' if x < 2 and y < barra else 'roupa2')
    if traje:  # cada ofício tem o seu avental por cima da roupa, e o seu corpo
        for y in range(topo + 1, barra + 1):
            for x in (0, 1, 2):
                t.px(x + avanca * (barra - y) / max(1, barra - topo), y, TRAJES[traje][0])
        if traje in ('lenha', 'forja'):  # ombros largos, de pele ou de couro
            for x in range(-4 - largo, 5 + largo):
                t.px(x + avanca, topo, 'terra3' if traje == 'lenha' else 'terra1')
                if abs(x) > 2:
                    t.px(x + avanca, topo + 1, 'terra2' if traje == 'lenha' else 'ink')
        elif traje == 'pedra':  # o saco nas costas
            for x, y, c in ((-4, 0, 'terra2'), (-5, 0, 'terra2'), (-4, 1, 'terra3'), (-5, 1, 'terra3'), (-6, 1, 'terra2'), (-4, 2, 'terra3'), (-5, 2, 'terra2')):
                t.px(x - largo + avanca, topo + y, c)
        elif traje == 'roca':  # a saia do avental abre embaixo
            t.px(3 + largo, barra, 'areia2')
            t.px(-3 - largo, barra, 'areia2')
    linhas, dx, cores = CABECAS[nome]
    if cria:  # a cabeça uma linha mais baixa: com a de gente grande, criança e adulto eram do mesmo tamanho
        linhas = linhas[:1] + linhas[2:]
    hx = dx + avanca + (1 if gesto in ('luto', 'foge') else -1 if gesto == 'aponta' else 0)
    hy = topo - len(linhas) + (1 if gesto == 'luto' else 1 if velho else 0)
    t.troca = OUTRO[nome] if outro else None
    if velho:  # cabelo branco
        t.troca = {c: 'branco' if c in ('mata3', 'terra3', 'rosa', 'cinza2', 'fogo2', 'rubro3') else 'cinza3' for c in OUTRO[nome]}
        if nome == 'chifrudo':
            t.troca = {'terra2': 'cinza2', 'terra3': 'cinza3'}
    elif traje and nome == 'chapeludo':  # o chapéu já é dele: muda a cor
        claro = TRAJES[traje][1]
        t.troca = {'rubro3': claro, 'rubro2': {'areia1': 'terra3', 'rubro2': 'rubro1', 'cinza2': 'cinza1', 'fogo2': 'fogo1', 'terra1': 'ink'}[claro]}
    if gesto in ('luto', 'cama'):  # de olhos fechados
        # No luto a pálpebra é um risco da cor da pele, mais escuro: sem nada no lugar do olho, o rosto era uma placa lisa.
        palpebra = PELE[nome] if gesto == 'cama' else {'mar4': 'mar2', 'areia2': 'terra2', 'terra3': 'ink', 'rosa': 'rubro1', 'branco': 'cinza2'}[PELE[nome]]
        cores = dict(cores, k=palpebra, y=palpebra)
    t.carimbo_reto = None
    for j, linha in enumerate(linhas):
        for k, c in enumerate(linha):
            if c != '.':
                t.px(hx + k, hy + j, cores[c])
    t.troca = None
    if traje and nome != 'chapeludo':
        base = hy + len(linhas) - 5
        for y, x0, x1, c in CHAPEUS[traje]:
            for x in range(x0, x1):
                t.px(hx + x, base + y, c)
    elif traje == 'pedra':
        for x, y in ((9, 2), (10, 2), (9, 3), (10, 3)):
            t.px(hx + x, hy + y, 'fogo3')
    if ferro and not coisa:
        for j, linha in enumerate(ELMO[0]):
            for k, c in enumerate(linha):
                if c != '.':
                    t.px(hx + k + (2 if nome == 'chapeludo' else 0), hy + len(linhas) - 5 + j + (0 if nome != 'chifrudo' else 1), ELMO[2][c])
    if gesto == 'agir' and i > 0 and not cria:
        arma(t, nome, *frente, i, ferro)
    if gesto == 'atira':
        x, y = frente
        for d, c in ((-3, 'terra3'), (3, 'terra3')):
            t.px(x, y + d, c)
        for d in (-2, -1, 0, 1, 2):
            t.px(x + 1, y + d, 'terra3')
        if i:
            traco(t, x - 3, y, x + 3, y, 'areia2'); t.px(x + 3, y, 'branco')
    if gesto == 'ergue':  # a estaca que se prega
        for x in range(6, 16):
            for y in range(-6, 1):
                t.px(x, y, 'terra2' if x in (6, 15) else 'terra3' if y % 2 else 'areia2')
        for y in range(-10, 1):
            t.px(7, y, 'areia1'); t.px(8, y, 'terra3')
            if y > -9:
                t.px(13, y, 'areia1'); t.px(14, y, 'terra3')
    if gesto == 'corta' and i >= 2:  # as lascas de madeira
        for x, y in ((14, -10), (16, -8), (13, -12), (17, -11)) if i == 2 else ((15, -6), (17, -4), (13, -13), (18, -8)):
            solta(t, x, y, 'areia2')
            solta(t, x + 1, y, 'areia1')
    if gesto == 'prega' and i == 1:  # a batida
        for x, y in ((12, -14), (14, -12), (15, -9), (14, -6), (12, -4)):
            solta(t, x, y, 'branco')
            solta(t, x + 1, y, 'fogo3')
    if gesto == 'senta':
        for x in range(-4, 3):
            t.px(x, -1, 'areia1' if x < 1 else 'areia2')
            t.px(x, 0, 'terra2' if x < 1 else 'terra3')
        for x, y in ((3, -1), (4, -1), (5, -1), (6, -1), (6, 0), (7, 0)) if not cria else ((3, -1), (4, -1), (4, 0)):
            t.px(x, y, cor_perna)
    if gesto == 'forja':  # a bigorna, com a peça em brasa
        for y, x0, x1, c in ((-5, 5, 14, 'cinza3'), (-4, 6, 13, 'cinza2'), (-3, 8, 12, 'cinza2'), (-2, 8, 12, 'cinza1'), (-1, 7, 13, 'cinza1'), (0, 6, 14, 'cinza1'), (-6, 7, 12, 'fogo1')):
            for x in range(x0, x1):
                t.px(x, y, c)
        for x, y in ((8, -6), (9, -6), (10, -6)):
            t.px(x, y, 'fogo3')
        if i == 1:
            for x, y in ((6, -9), (13, -9), (15, -7), (5, -7), (14, -11)):
                solta(t, x, y, 'fogo2')
    if velho and gesto in ('parado', 'andar'):
        for y in range(-5, 1):
            t.px(6, y, 'terra3')
        t.px(5, -5, 'terra3')
    if gesto == 'colhe' and i < 3:
        # O trigo na frente da foice: de pé, depois cortado e a tombar, depois deitado no chão com a espiga para fora.
        for k in range(3 if i == 0 else 4):
            x = 8 + 2 * k
            if i == 0:
                hastes = [(x, -y, 'fogo2' if y < 4 else 'fogo3') for y in range(6)]
            elif i == 1:
                hastes = [(x, 0, 'terra3')] + [(x + 1 + y // 2, -2 - y + (y * y) // 6, 'fogo2' if y < 3 else 'fogo3') for y in range(5)]
            else:
                hastes = [(x, 0, 'terra3'), (x + 1, 1, 'fogo2'), (x + 2, 1, 'fogo3'), (x + 3, 2, 'fogo3')]
            for hx0, hy0, c in hastes:
                t.px(hx0, hy0, c)
    if coisa and not por_tras:
        utensilio(t, *frente, *coisa, ferro)
    if voz:  # a fala sai da boca em riscos: quem só ouve não tem nenhum
        for x, y in ((9, 3), (10, 4), (10, 5), (9, 6)) + (((11, 1), (12, 2), (13, 3), (13, 4), (13, 5), (13, 6), (12, 7), (11, 8)) if voz == 'voz2' else ()):
            solta(t, hx + x + (1 if largo else 2 if nome == 'chapeludo' else 0), hy + len(linhas) - 6 + y, 'branco')
    if frente:
        traco(t, 1 + avanca, topo + 1, frente[0], frente[1], 'roupa2')
        t.px(*frente, pele)
    if gesto == 'luto' and i % 2 and not cria:  # a lágrima
        for y in (0, 1):
            t.px(hx + 7 + (1 if largo else 0), hy + len(linhas) - 2 + y, 'mar4')
    if largo and gesto == 'parado':   # a pata larga de quem cava
        for x in (-5, 5):
            t.px(x, -1 + desce, pele)
    if gesto == 'foge':  # a poeira que fica e o suor que voa: isto é pressa, e não festa
        for x, y in (((-7, 0), (-8, -1), (-10, 0), (-9, 0), (-12, -1)), ((-8, 0), (-9, -2), (-11, 0), (-13, -2)),
                     ((-7, 0), (-7, -1), (-9, -1), (-11, 0), (-12, 0)), ((-9, 0), (-8, -1), (-12, -2), (-14, -1)))[i]:
            solta(t, x, y, 'areia2')
        for x, y in ((-5, topo - 4), (-7, topo - 2 - i % 2)):
            solta(t, x, y, 'mar4')
    if gesto == 'come':
        t.px(frente[0] + 1, frente[1], 'rubro3')
    return t


def dorme(nome, i, cria=False, ferro=False, outro=False, traje=None, velho=False):
    """Na cama, vista de cima: a cabeça no travesseiro, de olhos fechados, e a manta que sobe e desce com a respiração."""
    em_pe = pessoa(nome, 'cama', 0, cria, ferro, outro, None, velho)
    t = Tela(em_pe.w, em_pe.h, em_pe.ox, em_pe.oy)
    ombro = -3 if cria else -5
    alto = ombro - (5 if cria else 6)
    for y in range(alto, ombro + 2):  # o travesseiro, atrás da cabeça
        for x in range(-5, 7):
            if not (y == alto and x in (-5, 6)):
                t.px(x, y, 'areia2' if y < ombro else 'areia1')
    for (x, y), c in em_pe.p.items():
        if y <= ombro and -7 < x < 8:
            t.px(x, y, c)
    olhos = [(x, y) for (x, y), c in pessoa(nome, 'parado', 0, cria, ferro, outro, None, velho).p.items() if c == 'ink' and y < ombro and -4 < x < 7]
    for x, y in olhos[-2:]:  # dois riscos
        t.px(x, y, 'terra1')
    fundo = 1 if cria else 2
    for y in range(ombro + 1, fundo + 1):
        for x in range(-5, 7):
            if not (y == fundo and x in (-5, 6)):
                dobra = y == ombro + 1 + i % 2 or y == ombro + 1
                t.px(x, y, 'branco' if dobra else 'roupa4' if x < 0 else 'roupa3' if x < 5 else 'roupa2')
    return t


def contorno(t, forte=False):
    """Um fio em volta, da cor da parte vizinha, mais escura: recorta sem virar mancha preta. Na gente é tinta, como na casa: a roupa de cor de chão sumia nele."""
    novo = {}
    for (x, y), c in t.p.items():
        for a, b in ((0, 1), (1, 0), (-1, 0), (0, -1)):
            q = (x + a, y + b)
            if q not in t.p and t.cabe(*q):
                fio = 'ink' if forte else BORDA.get(c, 'ink')
                if q not in novo or novo[q] == 'roupa1':
                    novo[q] = fio
    t.p.update(novo)
    for (x, y), c in getattr(t, 'no_ar', {}).items():
        t.px(x, y, c)
    return t


# --------------------------------------------------------------- os bichos
# Corpo, cabeça em pé e onde ela fica ao pastar; as pernas vão à parte, porque andam.
# x e y da cabeça contam do canto do corpo; 'come' é para onde ela vai ao baixar.
BICHOS = {
    'cervo': dict(corpo=['.bbbbbbb.', 'wbbBBBbbb', 'wbbbbbbbb', '.llllllb.'], cabeca=['.e.e.', '.bbbb', '.bkbb', 'bb...', 'bb...'],
                  em=(7, -5), come=(8, 1), fio=2, pernas=(1, 7), perna=3, cor='terra2',
                  cores={'b': 'terra3', 'B': 'areia1', 'l': 'areia2', 'w': 'branco', 'e': 'terra2', 'k': 'ink'}),
    'galhudo': dict(corpo=['.bbbbbbb.', 'wbbBBBbbb', 'wbbbbbbbb', '.llllllb.'], cabeca=['a.a.a.a', 'a.a.a.a', '.aa.aa.', '..bbbb.', '..bkbbb', '.bb....', '.bb....'],
                    em=(6, -7), come=(7, -1), fio=2, pernas=(1, 7), perna=3, cor='terra1',
                    cores={'b': 'terra2', 'B': 'terra3', 'l': 'areia1', 'w': 'branco', 'a': 'areia2', 'k': 'ink'}),
    'lanudo': dict(corpo=['.wwwwww.', 'wwwwwwww', 'wWwwWwww', 'wwWwwwWw', '.WWWWWW.'], cabeca=['hh.', 'hkh', 'hhh'],
                   em=(7, 0), come=(7, 3), fio=0, pernas=(1, 6), perna=2, cor='cinza1',
                   cores={'w': 'branco', 'W': 'cinza3', 'h': 'cinza1', 'k': 'branco'}),
    'bisonho': dict(corpo=['.....mmmm..', '..bbmmmmmm.', 'tbbbbmmmmmm', 'tbBBbbmmmmm', '.bbbbbmmmm.', '.bbbbb.mm..'], cabeca=['w...w', 'mmmm.', 'mkmmm', 'mmmm.', '.mm..'],
                    em=(9, 0), come=(9, 2), fio=0, pernas=(1, 8), perna=2, cor='terra1',
                    cores={'b': 'terra2', 'B': 'terra3', 'm': 'terra1', 't': 'terra1', 'w': 'areia2', 'k': 'areia2'}),
    'ursao': dict(corpo=['..bbbbbb..', '.bbBBbbbbb', 'bbBBbbbbbb', 'bbbbbbbbbb', '.bbbbbbbb.'], cabeca=['b..b.', 'bbbb.', 'bkbll', 'bbbln'],
                  em=(8, -2), come=(8, 0), fio=0, pernas=(1, 7), perna=2, cor='terra1',
                  cores={'b': 'terra2', 'B': 'terra3', 'l': 'areia1', 'n': 'ink', 'k': 'ink'}),
    'lobo': dict(corpo=['t........', 'ttdddddd.', '.bbbbbbbb', '.bbbbbbbb', '..llllbb.'], cabeca=['d.d..', 'dddd.', 'bybbb', 'bbwww', 'bb...'],
                 em=(7, -3), come=(8, -1), fio=0, pernas=(2, 7), perna=2, cor='cinza1',
                 cores={'b': 'cinza2', 'd': 'cinza1', 'l': 'cinza3', 't': 'cinza1', 'y': 'fogo3', 'w': 'branco'}),
    'javardo': dict(corpo=['..mmmm..', '.mbbbmmm', 'tbbbbbbb', '.bbbbbbb', '.bbbbbb.'], cabeca=['m.m..', 'bbbb.', 'bkbrr', 'bbwr.'],
                    em=(7, 0), come=(7, 2), fio=0, pernas=(1, 6), perna=1, cor='terra1',
                    cores={'b': 'terra2', 'm': 'terra1', 't': 'terra1', 'r': 'rosa', 'w': 'branco', 'k': 'ink'}),
    'saltico': dict(corpo=['.bbb.', 'wbbbb', 'wblbb'], cabeca=['e.e', 'e.e', 'bbb', 'bkb'],
                    em=(3, -3), come=(4, -2), fio=0, pernas=(1, 4), perna=1, cor='terra3',
                    cores={'b': 'areia1', 'l': 'areia2', 'e': 'areia2', 'w': 'branco', 'k': 'ink'}),
}


def bicho(nome, gesto, i, cria=False):
    b = BICHOS[nome]
    t = Tela(32, 24, 14, 20)
    corpo, perna = b['corpo'], b['perna']
    tras, frente = b['pernas']
    hx, hy = b['em']
    if cria:  # o filhote: o corpo mais curto e mais baixo, a cabeça do mesmo tamanho
        meio = len(corpo[0]) // 2
        corpo = [l[:meio - 1] + l[meio + 2 if len(l) > 6 else meio:] for k, l in enumerate(corpo) if k != 1]
        curto = len(b['corpo'][0]) - len(corpo[0])
        hx, frente, perna = hx - curto, frente - curto, max(1, perna - 1)
    largo = len(corpo[0])
    x0 = -(largo + 2) // 2
    sobe = i % 2 if gesto == 'andar' else 0
    avanca = 0
    passo = ((1, -1), (0, 0), (-1, 1), (0, 0))[i % 4] if gesto == 'andar' else (0, 0)
    if gesto == 'agir':
        if nome in ('lobo', 'ursao', 'bisonho', 'javardo'):  # a investida
            avanca = (0, 2, 1)[i]
            hy += (-1, 1, 0)[i]
            passo = ((0, 0), (-1, 1), (0, 0))[i]
        else:  # pasta
            hx, hy = b['come'][0] - (largo != len(b['corpo'][0])) * 2, b['come'][1] - (1 if cria else 0) + (0, 1, 0)[i]
    elif gesto == 'parado':
        hy += i % 2
    salto = 0
    if nome == 'saltico' and gesto == 'andar':
        salto = (0, 2, 3, 1)[i]
        passo = ((0, 0), (-1, 1), (-1, 1), (0, 0))[i]
    chao = -salto
    topo = chao - perna - len(corpo) + 1 - sobe
    for lado, (px, anda) in enumerate(((tras, passo[0]), (frente, passo[1]))):
        for longe in (1, 0):
            dx = -anda if longe else anda
            x = x0 + px + (1 if longe else 0) + (avanca if lado else 0)
            for y in range(perna + sobe):
                t.px(x + (dx if y < perna - 1 or perna == 1 else 0), chao - y, b['cor'])
    for j, linha in enumerate(corpo):
        for k, c in enumerate(linha):
            if c != '.':
                t.px(x0 + k + (avanca if k > largo // 2 else avanca // 2), topo + j, b['cores'][c])
    pasta = gesto == 'agir' and nome not in ('lobo', 'ursao', 'bisonho', 'javardo')
    linhas = b['cabeca'][:len(b['cabeca']) - b['fio']] if pasta and b['fio'] else b['cabeca']
    for j, linha in enumerate(linhas):
        for k, c in enumerate(linha):
            if c != '.':
                t.px(x0 + hx + k + avanca, topo + hy + j, b['cores'][c])
    return t
