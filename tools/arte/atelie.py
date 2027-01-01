"""O ateliê: desenha os seres pixel a pixel, por partes, com uma paleta só.

Cada parte (corpo, cabeça, perna, asa) é um volume com luz do alto, à
esquerda; o contorno escuro de 1 px sai no fim. Nada aqui vem de fora.
"""
import math
from PIL import Image

CORES = {
    'ink': 0x1D1726, 'cinza1': 0x3D3A4F, 'cinza2': 0x6B6A80, 'cinza3': 0xA3A5B5, 'branco': 0xEEF1F2,
    'terra1': 0x4A2A2A, 'terra2': 0x7A4630, 'terra3': 0xB0713F, 'areia1': 0xDCA066, 'areia2': 0xF2D29B,
    'mata1': 0x1F4A3A, 'mata2': 0x2F7A3F, 'mata3': 0x5CAC3C, 'mata4': 0xA7D94A,
    'mar1': 0x1F3566, 'mar2': 0x2F63B0, 'mar3': 0x3FA0E0, 'mar4': 0x9BE3F5,
    'rubro1': 0x6E1F33, 'rubro2': 0xB8323A, 'rubro3': 0xEC5F45,
    'fogo1': 0xF08A2C, 'fogo2': 0xF9C233, 'fogo3': 0xFDF08A,
    'roxo1': 0x43265E, 'roxo2': 0x7B3FA0, 'roxo3': 0xC46FD6,
    'rosa': 0xF29BB0, 'pele': 0xE9A67C, 'lago1': 0x1C6F72, 'lago2': 0x35B39A, 'relva': 0x86C63E,
}
assert len(CORES) <= 32
# A roupa: cinza, que o jogo pinta com a cor do reino.
ROUPA = {'roupa1': 0x5A5A5A, 'roupa2': 0x9A9A9A, 'roupa3': 0xD6D6D6, 'roupa4': 0xFFFFFF}

# Rampas: linha entre partes, sombra, meio, luz.
R = {
    'pelo': ('terra1', 'terra2', 'terra3', 'areia1'),
    'mel': ('terra1', 'terra3', 'areia1', 'areia2'),
    'la': ('cinza1', 'cinza3', 'branco', 'branco'),
    'escuro': ('ink', 'terra1', 'terra2', 'terra3'),
    'pedra': ('ink', 'cinza1', 'cinza2', 'cinza3'),
    'osso': ('cinza1', 'cinza3', 'areia2', 'branco'),
    'chifre': ('terra2', 'areia1', 'areia2', 'branco'),
    'folha': ('mata1', 'mata2', 'mata3', 'mata4'),
    'mato': ('ink', 'mata1', 'mata2', 'mata3'),
    'agua': ('mar1', 'mar2', 'mar3', 'mar4'),
    'fundo': ('ink', 'mar1', 'mar2', 'mar3'),
    'brasa': ('ink', 'rubro1', 'rubro2', 'rubro3'),
    'fogo': ('rubro2', 'rubro3', 'fogo1', 'fogo2'),
    'luz': ('fogo1', 'fogo2', 'fogo3', 'branco'),
    'sombra': ('ink', 'ink', 'roxo1', 'roxo2'),
    'magia': ('roxo1', 'roxo2', 'roxo3', 'rosa'),
    'pele': ('terra2', 'areia1', 'pele', 'areia2'),
    'lago': ('mata1', 'lago1', 'lago2', 'mar4'),
    'rosa': ('rubro1', 'rubro3', 'rosa', 'branco'),
    'pano': ('cinza1', 'cinza2', 'cinza3', 'branco'),
    'roupa': ('roupa1', 'roupa2', 'roupa3', 'roupa4'),
    'madeira': ('terra1', 'terra2', 'terra3', 'areia1'),
}
LUZ = (-0.58, -0.81)


class Tela:
    """Uma grade de nomes de cor; None é vazio."""

    K = 1.0  # o tamanho do traço: o mesmo desenho, refeito menor, e não uma imagem encolhida

    def __init__(self, w, h, ox=0, oy=0):
        """(ox, oy): onde cai o (0, 0) de quem desenha."""
        self.w, self.h, self.ox, self.oy = w, h, ox, oy
        self.p = {}
        self.k = Tela.K
        self.vai = (0, 0)   # quanto o que se desenha agora sai do lugar: o corpo que se inclina
        self.troca = None   # cores trocadas: o mesmo povo com outro pelo ou outro chapéu

    def cabe(self, x, y):
        return -self.ox <= x < self.w - self.ox and -self.oy <= y < self.h - self.oy

    def px(self, x, y, cor):
        if self.troca:
            cor = self.troca.get(cor, cor)
        self._px((x + self.vai[0]) * self.k, (y + self.vai[1]) * self.k, cor)

    def _px(self, x, y, cor):
        x, y = int(round(x)), int(round(y))
        if self.cabe(x, y):
            if cor is None:
                self.p.pop((x, y), None)
            else:
                self.p[(x, y)] = cor

    def _parte(self, dentro, rampa, linha=True):
        """dentro: {(x,y): luz de -1 a 1}. Pinta o volume e a linha que o separa do que está atrás."""
        r = R[rampa] if isinstance(rampa, str) else rampa
        if self.troca:
            r = [self.troca.get(c, c) for c in r]
        for (x, y), l in dentro.items():
            borda = linha and any((x + a, y + b) not in dentro and (x + a, y + b) in self.p
                                  for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            self._novo[(x, y)] = r[0] if borda else r[3] if l > 0.52 else r[2] if l > -0.22 else r[1]

    def _pinta(self, dentro, rampa, linha):
        self._novo = {}
        self._parte(dentro, rampa, linha)
        self.p.update(self._novo)

    def bola(self, cx, cy, rx, ry, rampa, linha=True, gira=0.0):
        d = {}
        cx, cy, rx, ry = (cx + self.vai[0]) * self.k, (cy + self.vai[1]) * self.k, max(0.7, rx * self.k), max(0.7, ry * self.k)
        c, s = math.cos(gira), math.sin(gira)
        m = int(max(rx, ry)) + 2
        for y in range(int(cy) - m, int(cy) + m + 1):
            for x in range(int(cx) - m, int(cx) + m + 1):
                dx, dy = x - cx, y - cy
                u, v = (dx * c + dy * s) / rx, (-dx * s + dy * c) / ry
                if u * u + v * v <= 1.0 and self.cabe(x, y):
                    d[(x, y)] = (dx / max(rx, ry) * LUZ[0] + dy / max(1, min(rx, ry)) * LUZ[1])
        self._pinta(d, rampa, linha)

    def membro(self, pontos, larguras, rampa, linha=True):
        """Uma perna, um pescoço, uma cauda: linha quebrada que engrossa e afina."""
        d = {}
        pontos = [((a + self.vai[0]) * self.k, (b + self.vai[1]) * self.k) for a, b in pontos]
        larguras = [max(1.0, a * self.k) if self.k < 1 else a for a in larguras]
        for y in range(-self.oy, self.h - self.oy):
            for x in range(-self.ox, self.w - self.ox):
                melhor = None
                for i in range(len(pontos) - 1):
                    (ax, ay), (bx, by) = pontos[i], pontos[i + 1]
                    vx, vy = bx - ax, by - ay
                    n = vx * vx + vy * vy or 1e-6
                    t = max(0, min(1, ((x - ax) * vx + (y - ay) * vy) / n))
                    ex, ey = x - ax - vx * t, y - ay - vy * t
                    w = (larguras[i] + (larguras[i + 1] - larguras[i]) * t) / 2
                    e = math.hypot(ex, ey) / max(w, 0.5)
                    if e <= 1.0 and (melhor is None or e < melhor[0]):
                        melhor = (e, (ex * LUZ[0] + ey * LUZ[1]) / max(w, 0.5))
                if melhor:
                    d[(x, y)] = melhor[1]
        self._pinta(d, rampa, linha)

    def forma(self, pontos, rampa, linha=True, luz=None):
        """Um polígono cheio: asa, orelha, vela. A luz cai de cima para baixo."""
        d = {}
        pontos = [((a + self.vai[0]) * self.k, (b + self.vai[1]) * self.k) for a, b in pontos]
        y0, y1 = min(p[1] for p in pontos), max(p[1] for p in pontos)
        x0, x1 = min(p[0] for p in pontos), max(p[0] for p in pontos)
        n = len(pontos)
        for y in range(max(-self.oy, int(y0)), min(self.h - self.oy, int(y1) + 2)):
            for x in range(max(-self.ox, int(x0)), min(self.w - self.ox, int(x1) + 2)):
                k = False
                for i in range(n):
                    (ax, ay), (bx, by) = pontos[i], pontos[(i + 1) % n]
                    if (ay > y) != (by > y) and x < (bx - ax) * (y - ay) / (by - ay) + ax:
                        k = not k
                if k:
                    l = luz if luz is not None else 0.75 - 1.5 * (y - y0) / max(1, y1 - y0)
                    d[(x, y)] = l
        self._pinta(d, rampa, linha)

    def linha(self, x0, y0, x1, y1, cor):
        if self.troca:
            cor = self.troca.get(cor, cor)
        dx, dy = self.vai
        x0, y0, x1, y1 = (x0 + dx) * self.k, (y0 + dy) * self.k, (x1 + dx) * self.k, (y1 + dy) * self.k
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            self._px(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, cor)

    def carimbo(self, x, y, linhas, cores):
        for j, l in enumerate(linhas):
            for i, c in enumerate(l):
                if c != '.':
                    self._px((x + self.vai[0]) * self.k + i, (y + self.vai[1]) * self.k + j, cores[c])

    def contorno(self, cor='ink', borda=None):
        """Um fio em volta; com ``borda``, cada cor diz a do fio junto dela."""
        novo = {}
        for (x, y), c in self.p.items():
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + a, y + b)
                if q not in self.p and self.cabe(*q):
                    novo[q] = borda.get(c, cor) if borda else cor
        self.p.update(novo)
        tona = getattr(self, 'tona', None)
        if tona is not None:  # quem nada: nada aparece abaixo da linha da água
            for q in [q for q in self.p if q[1] > tona]:
                del self.p[q]
            for x, y, c in self.espuma:
                if self.cabe(x, y):
                    self.p[(x, y)] = c
        return self

    def sobre(self, outra, dx=0, dy=0):
        for (x, y), c in outra.p.items():
            self._px(x + dx, y + dy, c)
        return self

    def deitado(self, graus):
        """Tomba a tela inteira, pixel a pixel, sem inventar cor, e a pousa no chão."""
        lado = max(self.w, self.h) + 2
        c, s = math.cos(math.radians(graus)), math.sin(math.radians(graus))
        cx, cy = self.w / 2 - 0.5 - self.ox, self.h / 2 - 0.5 - self.oy
        g = {}
        for y in range(-lado, lado):
            for x in range(-lado, lado):
                o = (int(math.floor(x * c + y * s + cx + 0.501)), int(math.floor(-x * s + y * c + cy + 0.501)))
                if o in self.p:
                    g[(x, y)] = self.p[o]
        t = Tela(lado, self.h)
        x0 = min(x for x, _ in g)
        x1 = max(x for x, _ in g)
        y1 = max(y for _, y in g)
        for (x, y), cor in g.items():
            t._px(x - (x0 + x1) // 2 + lado // 2, y - y1 + self.h - 1, cor)
        return t

    def menor(self, k):
        """O mesmo desenho encolhido, sem o contorno, com o pé no mesmo lugar."""
        t = Tela(self.w, self.h, self.ox, self.oy)
        cx, cy = self.w / 2 - 0.5 - self.ox, self.h - 2 - self.oy
        for y in range(-self.oy, self.h - self.oy):
            for x in range(-self.ox, self.w - self.ox):
                o = (int(math.floor((x - cx) / k + cx + 0.5)), int(math.floor((y - cy) / k + cy + 0.5)))
                if o in self.p:
                    t.p[(x, y)] = self.p[o]
        return t

    def assenta(self, px, py):
        """Quem foi desenhado menor volta a pisar no mesmo ponto (px, py) da tela grande."""
        dx, dy = int(round(px * (1 - self.k))), int(round(py * (1 - self.k)))
        self.p = {(x + dx, y + dy): c for (x, y), c in self.p.items() if self.cabe(x + dx, y + dy)}
        if getattr(self, 'tona', None) is not None:
            self.tona += dy
            self.espuma = [(x + dx, y + dy, c) for x, y, c in self.espuma]
        self.k = 1.0
        return self

    def caido(self):
        """O corpo no chão, com as patas dobradas por baixo: de patas para o ar, parecia brincar."""
        t = Tela(self.w, self.h)
        y0, y1 = min(y for _, y in self.p), max(y for _, y in self.p)
        patas = max(2, round((y1 - y0 + 1) * 0.28))
        for (x, y), cor in self.p.items():
            if y <= y1 - patas - 1 or y == y1:
                t._px(x + self.ox, self.h - 1 - (y1 - y - (patas if y < y1 else 0)), cor)
        return t

    def imagem(self):
        im = Image.new('RGBA', (self.w, self.h))
        for (x, y), c in self.p.items():
            v = CORES[c] if c in CORES else ROUPA[c]
            im.putpixel((x + self.ox, y + self.oy), (v >> 16, v >> 8 & 255, v & 255, 255))
        return im


def passo(fase, passada, altura):
    """Onde o pé está nesta fase do andar: para a frente no ar, para trás no chão."""
    a = 2 * math.pi * fase
    return passada * math.cos(a), -max(0.0, math.sin(a)) * altura


def folha(quadros, escala=6, fundo=(92, 172, 60), por_linha=None):
    """Uma folha ampliada, para olhar."""
    por_linha = por_linha or len(quadros)
    w, h = max(q.w for q in quadros), max(q.h for q in quadros)
    linhas = (len(quadros) + por_linha - 1) // por_linha
    im = Image.new('RGBA', (por_linha * (w + 2), linhas * (h + 2)), fundo + (255,))
    for i, q in enumerate(quadros):
        im.alpha_composite(q.imagem(), (i % por_linha * (w + 2) + 1, i // por_linha * (h + 2) + 1))
    return im.resize((im.width * escala, im.height * escala), Image.NEAREST)
