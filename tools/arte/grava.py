"""Grava tudo o que o ateliê desenha no arquivo que o jogo lê. Uso: python3 grava.py"""
import os
import struct
import zlib
from atelie import CORES
import casas
import cenas
import coisas
import monstros
import poderes
import seres

AQUI = os.path.dirname(os.path.abspath(__file__))
ALVO = os.path.join(AQUI, '..', '..', 'core', 'src', 'main', 'resources', 'arte', 'seres.bin')

NUMERO = {c: i + 1 for i, c in enumerate(CORES)}
NUMERO.update({'roupa%d' % k: 32 + k for k in (1, 2, 3, 4)})


def um(nome, t, pe):
    xs = [x for x, _ in t.p]
    ys = [y for _, y in t.p]
    x0, y0, x1, y1 = min(xs), min(ys), max(xs), max(ys)
    w, h = x1 - x0 + 1, y1 - y0 + 1
    pixels = bytes(NUMERO.get(t.p.get((x, y)), 0) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1))
    n = nome.encode()
    # O pé pode cair fora do recorte: quem voa, por exemplo.
    return struct.pack('>H', len(n)) + n + struct.pack('>HHhh', w, h, pe[0] - t.ox - x0, pe[1] - t.oy - y0) + pixels


def main():
    partes = [um(*q) for fonte in (seres.todos(), monstros.todos(), poderes.todos(), coisas.todas(), casas.todas(), cenas.todas()) for q in fonte]
    dados = struct.pack('>32I', *CORES.values()) + struct.pack('>H', len(partes)) + b''.join(partes)
    os.makedirs(os.path.dirname(ALVO), exist_ok=True)
    with open(ALVO, 'wb') as f:
        f.write(zlib.compress(dados, 9))
    print(len(partes), 'desenhos,', os.path.getsize(ALVO), 'bytes')


if __name__ == '__main__':
    main()
