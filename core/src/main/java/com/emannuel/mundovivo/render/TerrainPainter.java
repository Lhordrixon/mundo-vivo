package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Fire;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * Pinta o terreno em pixel art: {@value #PIXELS} × {@value #PIXELS} pixels
 * por tile, com costa curva, montanha em degraus, manchas de chão, flores,
 * árvores e pedras. A luz vem do alto, à esquerda, e toda sombra cai para a
 * direita.
 *
 * <p>Não usa placa de vídeo: devolve cores, e quem as envia é o
 * {@link WorldRenderer}. A mesma semente dá sempre o mesmo desenho, e
 * pintar um pedaço dá os mesmos pixels que pintar o mapa todo. É o que
 * deixa um poder mudar um tile sem refazer o resto.
 *
 * <p>O desenho não muda regra nenhuma: o tile continua sendo um quadrado. A
 * divisa entre dois terrenos é arredondada, mas o meio do tile sempre é do
 * tipo dele.
 */
final class TerrainPainter {

    static final int PIXELS = 8;

    /** Até quantos tiles uma mudança chega, para cada lado. */
    static final int REACH_UP = 4;
    static final int REACH_SIDE = 3;
    static final int REACH_DOWN = 3;

    /**
     * Tiles desenhados em volta do mapa: a terra que chega na beirada termina
     * em praia, e não num corte reto. Ninguém anda nem toca neles.
     */
    static final int RIM = 8;

    /** Pedra mais baixa que isto é fundo de cratera ou de fenda, e não degrau. */
    private static final float BROKEN = Forces.PIT_HEIGHT + 0.01f;

    /** Altura, em pixels, do paredão de um degrau de montanha. */
    private static final int CLIFF = 5;

    /** Pixels em volta da região que o cálculo do chão consulta. */
    private static final int MARGIN_TOP = 2 * CLIFF;
    private static final int MARGIN_SIDE = 4;
    private static final int MARGIN_BOTTOM = 2;

    /** Quanto a sombra escurece, em porcentagem. */
    private static final int SHADOW = -30;

    private static final int FOAM = 0xBFE0DFFF;
    private static final int WET_EDGE = 0x4A3F33FF;
    private static final int SOIL = 0x9A7F55FF;
    private static final int CHAR = 0x2E2A29FF;
    private static final int PATH = 0xB8996AFF;
    private static final int[] CLIFF_TONES = {0xA49C90FF, 0x847D75FF, 0x6B655FFF, 0x55504DFF, 0x413E3EFF};
    private static final int[] SNOW_CLIFF = {0xCBD5DEFF, 0x98A0A9FF, 0x757A82FF, 0x5C5F67FF, 0x474A52FF};
    private static final int DRY_BED = 0xA98C66FF;
    private static final int[] FLOWERS = {0xE8DA7AFF, 0xE08F9BFF, 0xE9E4DCFF, 0xB59BD6FF};

    private static final Drawing[] FLORA = FloraArt.all();

    private final World world;
    private final int seed;

    /** As plantas e pedras do mundo; nulo pinta só o chão. */
    private final FloraMap flora;

    /** O chão gasto; nulo não pinta caminho. */
    private final TrailMap trails;

    /** O quanto cada tile está pintado como caminho: 0, 1 ou 2. */
    /** O que {@link #trail} guarda a mais que os níveis do caminho batido. */
    private static final int ROAD = 3;
    /** Meia largura da estrada, em tiles. */
    private static final float ROAD_HALF = 0.36f;
    private final byte[] trail;

    /** Quanto o gasto precisa passar do limite para o desenho mudar, senão pisca. */
    private static final int TRAIL_SLACK = 4;

    /** Onde queimou; nulo não pinta cinza. E o quanto cada tile está pintado: 0, 1 ou 2. */
    private final Fire fire;
    private final byte[] burnt;

    /** De onde se sabe que rio secou; nulo, nenhum. E se cada tile está pintado seco. */
    private Waters waters;
    private final byte[] dry;

    /** Cinza que ainda se vê, e a que deixa o chão preto. */
    private static final int THIN_ASH = 10;
    private static final int THICK_ASH = 55;

    /** Tipo e degrau de cada tile, com a volta do mapa: cada pixel consulta quatro. */
    private final byte[] types;
    private final byte[] levels;

    TerrainPainter(World world) {
        this(world, null, null, null);
    }

    /** @param trails os caminhos; nulo, sem eles */
    TerrainPainter(World world, FloraMap flora, TrailMap trails, Fire fire) {
        this.world = world;
        this.seed = (int) (world.seed() ^ (world.seed() >>> 32));
        this.flora = flora;
        this.trails = trails;
        this.trail = new byte[world.tileCount()];
        this.fire = fire;
        this.burnt = new byte[world.tileCount()];
        this.dry = new byte[world.tileCount()];
        for (int tile = 0; tile < trail.length; tile++) {
            followGround(tile);
        }
        this.types = new byte[(world.width() + 2 * RIM) * (world.height() + 2 * RIM)];
        this.levels = new byte[types.length];
        lookAt(-RIM, -RIM, world.width() + RIM, world.height() + RIM);
    }

    /** Daqui em diante, rio sem água se pinta como leito seco. */
    void follow(Waters waters) {
        this.waters = waters;
        for (int tile = 0; tile < dry.length; tile++) {
            followGround(tile);
        }
    }

    /** O número de tudo que um tile mostra e que muda sozinho: a planta, o caminho e a cinza. */
    int lookOf(int x, int y) {
        int tile = world.index(x, y);
        followGround(tile);
        return thingIndexAt(x, y) + 1 + (trail[tile] + 4 * burnt[tile] + 12 * dry[tile]) * (FloraArt.COUNT + 1);
    }

    /** Se de um número de {@link #lookOf} para outro só o chão mudou, e não a planta. */
    static boolean sameThing(int look, int other) {
        return look % (FloraArt.COUNT + 1) == other % (FloraArt.COUNT + 1);
    }

    /** Se este número de {@link #lookOf} é de um rio pintado sem água. */
    boolean isPaintedDry(int look) {
        return look / (FloraArt.COUNT + 1) >= 12;
    }

    private void followGround(int tile) {
        if (fire != null) {
            int ash = fire.ashAt(tile);
            burnt[tile] = (byte) (ash >= THICK_ASH ? 2 : ash >= THIN_ASH ? 1 : 0);
        }
        dry[tile] = (byte) (waters != null && waters.isDry(tile) ? 1 : 0);
        if (trails == null) {
            return;
        }
        int up = trails.levelAt(tile, TRAIL_SLACK);
        int down = trails.levelAt(tile, -TRAIL_SLACK);
        trail[tile] = (byte) (trails.isRoad(tile) ? ROAD : Math.max(up, Math.min(down, trail[tile])));
    }

    /** De 0 a 1, o quanto um nível de 0 a 2 pesa neste pixel: liso de um tile ao outro. */
    private float smoothLevel(byte[] levels, int px, int py) {
        float x = (px + 0.5f) / PIXELS - 0.5f;
        float y = (py + 0.5f) / PIXELS - 0.5f;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        return ((depthAt(levels, x0, y0) * (1f - fx) + depthAt(levels, x0 + 1, y0) * fx) * (1f - fy)
                + (depthAt(levels, x0, y0 + 1) * (1f - fx) + depthAt(levels, x0 + 1, y0 + 1) * fx) * fy) / 2f;
    }

    private float depthAt(byte[] levels, int x, int y) {
        return Math.min(2, levelAt(levels, x, y));
    }

    private int levelAt(byte[] levels, int x, int y) {
        return world.inBounds(x, y) ? levels[world.index(x, y)] : 0;
    }

    /** Relê do mundo os tiles de um retângulo; os de fora do desenho não contam. */
    private void lookAt(int left, int top, int right, int bottom) {
        for (int y = Math.max(-RIM, top); y < Math.min(world.height() + RIM, bottom); y++) {
            for (int x = Math.max(-RIM, left); x < Math.min(world.width() + RIM, right); x++) {
                TileType type = typeAt(x, y);
                types[rimIndex(x, y)] = (byte) type.ordinal();
                levels[rimIndex(x, y)] = (byte) (type.isWater() ? -1 : levelAt(type, x, y));
            }
        }
    }

    /**
     * Pinta um retângulo de tiles.
     *
     * @param out recebe {@code width * PIXELS} cores RGBA8888 por linha, de
     *            cima para baixo
     */
    void paint(int left, int top, int width, int height, int[] out) {
        lookAt(left - REACH_SIDE, top - REACH_DOWN, left + width + REACH_SIDE, top + height + REACH_UP);
        paintGround(left, top, width, height, out);
        int clipLeft = left * PIXELS;
        int clipTop = top * PIXELS;
        int clipWidth = width * PIXELS;
        int clipHeight = height * PIXELS;
        // Primeiro toda sombra, depois tudo que tem altura: a sombra de uma
        // árvore não cai por cima da copa da vizinha.
        boolean[] shaded = new boolean[clipWidth * clipHeight];
        for (int y = top - 1; y < top + height + REACH_UP; y++) {
            for (int x = left - REACH_SIDE; x < left + width + REACH_SIDE; x++) {
                Drawing thing = thingAt(x, y);
                if (thing != null) {
                    castShadow(thing, footX(x, y) - clipLeft, footY(x, y) - clipTop,
                            clipWidth, clipHeight, shaded);
                }
            }
        }
        for (int i = 0; i < shaded.length; i++) {
            if (shaded[i]) {
                out[i] = shade(out[i], SHADOW);
            }
        }
        // De cima para baixo: a copa da árvore da frente cobre a de trás.
        for (int y = top - 1; y < top + height + REACH_UP; y++) {
            for (int x = left - REACH_SIDE; x < left + width + REACH_SIDE; x++) {
                Drawing thing = thingAt(x, y);
                if (thing != null) {
                    thing.copyTo(out, clipWidth, clipHeight, footX(x, y) - clipLeft, footY(x, y) - clipTop);
                }
            }
        }
    }

    /** O terreno que aparece em um pixel do mapa, já com a divisa curva. */
    TileType groundAt(int px, int py) {
        return typeOf(tileOf(px, py));
    }

    /** A cor de base de um terreno, sem granulado nem sombra. */
    static int baseColor(TileType type) {
        switch (type) {
            case DEEP_OCEAN:    return 0x1D4566FF;
            case OCEAN:         return 0x28597CFF;
            case SHALLOW_WATER: return 0x4389A5FF;
            case BEACH:         return 0xE2D2A2FF;
            case DESERT:        return 0xDBC283FF;
            case SAVANNA:       return 0xB4A65BFF;
            case GRASSLAND:     return 0x7FA54FFF;
            case FOREST:        return 0x5D8B45FF;
            case JUNGLE:        return 0x47793FFF;
            case SWAMP:         return 0x617552FF;
            case TAIGA:         return 0x5C7D63FF;
            case TUNDRA:        return 0x929D83FF;
            case SNOW:          return 0xE3EAEEFF;
            case ROCK:          return 0x968F84FF;
            case MOUNTAIN:      return 0x837C74FF;
            case RIVER:         return 0x4F9CC0FF;
            case LAVA:          return 0x4A2E28FF;
            case DAM:           return 0x8E8A80FF;
            default:            return 0xEDF2F6FF;
        }
    }

    // ----------------------------------------------------------------- chão

    /**
     * De qual tile é um pixel: o que pesa mais entre os quatro em volta. Os
     * iguais somam força, e é isso que arredonda a costa. O número é o de
     * {@link #rimIndex}, que também conta a volta do mapa.
     */
    private int tileOf(int px, int py) {
        int wobble = hash(px >> 1, py >> 1, 17);
        float x = (px + 0.5f + (wobble & 3) * 0.8f - 1.2f) / PIXELS - 0.5f;
        float y = (py + 0.5f + (wobble >> 8 & 3) * 0.8f - 1.2f) / PIXELS - 0.5f;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int a = rimIndex(x0, y0);
        int b = rimIndex(x0 + 1, y0);
        int c = rimIndex(x0, y0 + 1);
        int d = rimIndex(x0 + 1, y0 + 1);
        int ka = kindOf(a);
        int kb = kindOf(b);
        int kc = kindOf(c);
        int kd = kindOf(d);
        if (ka == kb && kb == kc && kc == kd) {
            return a;
        }
        float fx = x - x0;
        float fy = y - y0;
        float wa = (1f - fx) * (1f - fy);
        float wb = fx * (1f - fy);
        float wc = (1f - fx) * fy;
        float wd = fx * fy;
        float sa = wa + (kb == ka ? wb : 0f) + (kc == ka ? wc : 0f) + (kd == ka ? wd : 0f);
        float sb = wb + (ka == kb ? wa : 0f) + (kc == kb ? wc : 0f) + (kd == kb ? wd : 0f);
        float sc = wc + (ka == kc ? wa : 0f) + (kb == kc ? wb : 0f) + (kd == kc ? wd : 0f);
        float sd = wd + (ka == kd ? wa : 0f) + (kb == kd ? wb : 0f) + (kc == kd ? wc : 0f);
        if (sa >= sb && sa >= sc && sa >= sd) {
            return a;
        }
        return sb >= sc && sb >= sd ? b : sc >= sd ? c : d;
    }

    /** O número de um tile contando a volta do mapa; muito longe é sempre o canto. */
    private int rimIndex(int x, int y) {
        if (x < -RIM || y < -RIM || x >= world.width() + RIM || y >= world.height() + RIM) {
            return 0;
        }
        return (y + RIM) * (world.width() + 2 * RIM) + x + RIM;
    }

    /** Tipo e degrau juntos: o que faz dois tiles serem o mesmo chão. */
    private int kindOf(int tile) {
        return types[tile] + 32 * levels[tile];
    }

    private TileType typeOf(int tile) {
        return TileType.VALUES[types[tile]];
    }

    /** Fora do mapa a terra da beirada segue um pouco, vira praia e afunda. */
    private TileType typeAt(int x, int y) {
        if (world.inBounds(x, y)) {
            return world.tileAtUnsafe(x, y);
        }
        int edgeX = clampX(x);
        int edgeY = clampY(y);
        float away = (float) Math.hypot(x - edgeX, y - edgeY);
        float reach = smooth(x, y, 3.5f, 67) * 3.2f;
        TileType edge = world.tileAtUnsafe(edgeX, edgeY);
        if (edge.isLand()) {
            if (away < reach) {
                return edge;
            }
            away -= reach;
            if (away < 1.3f) {
                return TileType.BEACH;
            }
            away -= 1.3f;
        } else if (edge != TileType.SHALLOW_WATER) {
            return edge == TileType.OCEAN && away < 1f + reach ? edge : TileType.DEEP_OCEAN;
        }
        return away < 1.2f ? TileType.SHALLOW_WATER
                : away < 1.8f + reach * 0.4f ? TileType.OCEAN : TileType.DEEP_OCEAN;
    }

    private int clampX(int x) {
        return Math.max(0, Math.min(world.width() - 1, x));
    }

    private int clampY(int y) {
        return Math.max(0, Math.min(world.height() - 1, y));
    }

    /** O degrau de um tile: zero na planície, e sobe com a montanha. */
    private int levelAt(TileType type, int x, int y) {
        float e = height(x, y);
        switch (type) {
            case ROCK:      return e < BROKEN ? 0 : e > 0.76f ? 2 : 1;
            case LAVA:      return e > 0.85f ? 4 : e > 0.80f ? 3 : e > 0.76f ? 2 : e > 0.72f ? 1 : 0;
            case MOUNTAIN:  return e > 0.85f ? 4 : 3;
            case SNOW_PEAK: {
                // O topo é plano nos dados; os degraus saem do ruído do desenho.
                float rise = smooth(x, y, 6f, 41);
                return 5 + (rise > 0.64f ? 3 : rise > 0.52f ? 2 : rise > 0.40f ? 1 : 0);
            }
            default:        return 0;
        }
    }

    private void paintGround(int left, int top, int width, int height, int[] out) {
        int columns = width * PIXELS;
        int rows = height * PIXELS;
        int stride = columns + 2 * MARGIN_SIDE;
        int firstX = left * PIXELS - MARGIN_SIDE;
        int firstY = top * PIXELS - MARGIN_TOP;
        int[] tiles = new int[stride * (rows + MARGIN_TOP + MARGIN_BOTTOM)];
        byte[] steps = new byte[tiles.length];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = tileOf(firstX + i % stride, firstY + i / stride);
            steps[i] = levels[tiles[i]];
        }
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int at = (row + MARGIN_TOP) * stride + column + MARGIN_SIDE;
                int px = left * PIXELS + column;
                int py = top * PIXELS + row;
                out[row * columns + column] = steps[at] < 0
                        ? water(tiles, steps, at, stride, px, py)
                        : land(tiles, steps, at, stride, px, py);
            }
        }
    }

    private int water(int[] tiles, byte[] steps, int at, int stride, int px, int py) {
        if (typeOf(tiles[at]) == TileType.RIVER) {
            return river(steps, at, stride, px, py, isDryAt(tiles[at]));
        }
        if (steps[at - 1] >= 0 || steps[at + 1] >= 0 || steps[at - stride] >= 0 || steps[at + stride] >= 0) {
            return FOAM;
        }
        int color = baseColor(typeOf(tiles[at]));
        if (steps[at - 2] >= 0 || steps[at + 2] >= 0 || steps[at - 2 * stride] >= 0 || steps[at - 3 * stride] >= 0) {
            return shade(color, 16);
        }
        // Riscos deitados, quase da mesma cor.
        int dash = hash(px >> 2, py, 3) & 31;
        return dash == 0 ? shade(color, 8) : dash == 1 ? shade(color, -6) : color;
    }

    /** Rio não tem onda: a margem é só mais clara. Onde muita gente passa, uma ponte de tábuas. */
    private int river(byte[] steps, int at, int stride, int px, int py, boolean empty) {
        if (isBoarded(px, py)) {
            if (!isBoarded(px, py - 1) || !isBoarded(px, py + 1) || !isBoarded(px - 1, py) || !isBoarded(px + 1, py)) {
                return 0x4A3322FF; // a viga da beira
            }
            int plank = Math.floorMod(px + py, 4);
            return plank == 0 ? 0x6C4D33FF : (hash(px >> 2, py >> 2, 19) & 3) == 0 ? 0x9A7346FF : 0xB58A57FF;
        }
        if (empty) {
            return dryBed(steps, at, stride, px, py);
        }
        int color = baseColor(TileType.RIVER);
        if (steps[at - 1] >= 0 || steps[at + 1] >= 0 || steps[at - stride] >= 0 || steps[at + stride] >= 0) {
            return shade(color, 22);
        }
        int dash = hash(px >> 1, py >> 1, 3) & 15;
        return dash == 0 ? shade(color, 18) : dash == 1 ? shade(color, -8) : color;
    }

    /** Há tábua neste pixel de rio: gente demais atravessa ali, ou uma ponte foi erguida. */
    private boolean isBoarded(int px, int py) {
        float worn = smoothLevel(trail, px, py);
        return worn > 0.60f || worn > 0f && isOnRoad(px, py);
    }

    /** O número é o de {@link #rimIndex}. */
    private boolean isDryAt(int tile) {
        int stride = world.width() + 2 * RIM;
        int x = tile % stride - RIM;
        int y = tile / stride - RIM;
        return world.inBounds(x, y) && dry[world.index(x, y)] != 0;
    }

    /** Lama rachada, seixos e a margem em degrau: lê-se que ali houve rio. */
    private int dryBed(byte[] steps, int at, int stride, int px, int py) {
        if (steps[at - stride] >= 0 || steps[at - 1] >= 0) {
            return 0x6F5A41FF; // sombra do barranco
        }
        int pebble = hash(px, py, 61) & 31;
        if (pebble < 2) {
            return pebble == 0 ? 0xC9C2B4FF : 0x8F887AFF;
        }
        boolean crack = (hash(px >> 2, py, 29) & 7) == 0 || (hash(px, py >> 2, 31) & 7) == 0;
        return crack ? 0x8A7050FF : shade(DRY_BED, (hash(px >> 1, py >> 1, 37) & 7) - 3);
    }

    private int land(int[] tiles, byte[] steps, int at, int stride, int px, int py) {
        int level = steps[at];
        for (int k = 1; k <= MARGIN_TOP; k++) {
            int rise = steps[at - k * stride] - level;
            if (rise > 0 && k <= Math.min(2, rise) * CLIFF) {
                return cliff(typeOf(tiles[at - k * stride]), k, Math.min(2, rise) * CLIFF, px, py);
            }
        }
        TileType type = typeOf(tiles[at]);
        if (level == 0 && type != TileType.BEACH
                && (steps[at + stride] < 0 || steps[at + 2 * stride] < 0)) {
            return mix(baseColor(type), WET_EDGE, 0.45f); // barranco na água
        }
        int light = relief(px, py);
        if (type == TileType.SNOW_PEAK) {
            light += 4 * (level - 8); // quanto mais alto, mais claro
        }
        if (level > 0) {
            if (steps[at + stride] < level) {
                light += 14; // a quina, antes de despencar
            } else if (steps[at - 1] < level || steps[at - stride] < level) {
                light += 9;
            } else if (steps[at + 1] < level) {
                light -= 14;
            }
        }
        for (int k = 1; k <= MARGIN_SIDE; k++) {
            if (steps[at - k] > level) {
                light += SHADOW * 2 / 3; // sombra do paredão, à direita dele
                break;
            }
        }
        return shade(surface(type, px, py), light);
    }

    /** Paredão: fendas de cima a baixo, mais escuro no pé. */
    private int cliff(TileType above, int depth, int tall, int px, int py) {
        int[] tones = above == TileType.SNOW_PEAK ? SNOW_CLIFF : CLIFF_TONES;
        int crack = hash(px / 2, py / 16, 23) & 7;
        int tone = 1 + depth * 2 / tall;
        if (depth == 1) {
            tone = 0;
        } else if (crack == 0) {
            tone++;
        } else if (crack == 1) {
            tone--;
        }
        return tones[Math.max(0, Math.min(4, tone))];
    }

    /** O chão de cada bioma: manchas, tufos, flores e pedrinhas. */
    private int surface(TileType type, int px, int py) {
        int color = baseColor(type);
        int dot = hash(px, py, 5);
        float patch = smooth(px, py, 26f, 9);
        int amount = patch > 0.60f ? 4 : patch < 0.40f ? -4 : 0;
        switch (type) {
            case GRASSLAND:
            case FOREST:
            case SAVANNA:
            case JUNGLE: {
                float soil = smooth(px, py, 19f, 51) + ((dot >> 4 & 7) - 3.5f) * 0.012f;
                if (soil > (type == TileType.SAVANNA ? 0.70f : 0.78f)) {
                    color = mix(color, SOIL, 0.62f);
                } else if (type != TileType.JUNGLE && smooth(px, py, 30f, 73) > 0.66f && (dot & 31) == 0) {
                    return FLOWERS[(hash(px / 24, py / 24, 7) & 0x7FFFFFFF) % FLOWERS.length];
                } else if ((dot >> 8 & 31) == 0) {
                    amount += 16; // ponta do tufo
                } else if ((hash(px, py - 1, 5) >> 8 & 31) == 0) {
                    amount -= 14; // pé do tufo
                }
                break;
            }
            case DESERT:
            case BEACH: {
                // Ondas de areia, deitadas.
                float dune = (float) Math.sin(py * 0.9f + smooth(px, py, 14f, 33) * 12f);
                amount += type == TileType.DESERT && dune > 0.82f ? -7 : dune < -0.9f ? 5 : 0;
                break;
            }
            case SWAMP:
                if (smooth(px, py, 11f, 61) > 0.70f) {
                    return shade(0x46645FFF, (dot & 15) == 0 ? 12 : 0); // poça
                }
                break;
            case TUNDRA:
                if (smooth(px, py, 17f, 51) > 0.68f) {
                    color = mix(color, SOIL, 0.35f);
                }
                break;
            case LAVA: {
                // Crosta escura, com veias acesas entre as placas.
                float vein = Math.abs(smooth(px, py, 4.5f, 83) - 0.5f);
                return vein < 0.05f ? 0xFFD257FF : vein < 0.11f ? 0xF58A2CFF : vein < 0.17f ? 0xC2451EFF
                        : (dot & 7) == 0 ? 0x5E3A30FF : color;
            }
            case ROCK:
                if (height(px / PIXELS, py / PIXELS) < BROKEN) {
                    color = mix(color, CHAR, 0.55f);
                    amount = (dot >> 8 & 7) == 0 ? 22 : 0; // pedra solta
                }
                break;
            default:
                break;
        }
        float worn = smoothLevel(trail, px, py);
        if (worn > 0f) {
            worn += ((dot >> 13 & 15) - 7.5f) * 0.018f;
            boolean pale = type == TileType.SNOW || type == TileType.DESERT || type == TileType.BEACH;
            if (isOnRoad(px, py)) {
                return shade(cobble(px, py), light(type));
            } else if (worn > 0.62f) {
                color = mix(color, pale ? WET_EDGE : PATH, pale ? 0.22f : 0.86f);
                amount = (dot >> 18 & 15) == 0 ? -12 : 0;
            } else if (worn > 0.36f) {
                color = mix(color, pale ? WET_EDGE : PATH, pale ? 0.10f : 0.42f);
            }
        }
        float ash = smoothLevel(burnt, px, py);
        if (ash > 0f) {
            ash += ((dot >> 22 & 15) - 7.5f) * 0.03f;
            if (ash > 0.25f) {
                color = mix(color, CHAR, ash > 0.6f ? 0.78f : 0.42f);
                amount = (dot >> 18 & 15) == 0 ? 30 : 0; // farelo de cinza clara
            }
        }
        int grain = dot & 15;
        return shade(color, amount + (grain < 2 ? -6 : grain > 13 ? 5 : 0));
    }

    /**
     * Se o pixel está na faixa que liga o meio de um tile de estrada ao do
     * vizinho. Na diagonal também: sem isso a estrada seria um colar de
     * pedaços soltos. Ela tem calçamento, e o caminho batido não.
     */
    private boolean isOnRoad(int px, int py) {
        float x = (px + 0.5f) / PIXELS - 0.5f;
        float y = (py + 0.5f) / PIXELS - 0.5f;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        boolean a = levelAt(trail, x0, y0) == ROAD;
        boolean b = levelAt(trail, x0 + 1, y0) == ROAD;
        boolean c = levelAt(trail, x0, y0 + 1) == ROAD;
        boolean d = levelAt(trail, x0 + 1, y0 + 1) == ROAD;
        return a && isInside(fx, fy) || b && isInside(1f - fx, fy) || c && isInside(fx, 1f - fy)
                || d && isInside(1f - fx, 1f - fy)
                || a && b && fy < ROAD_HALF || c && d && fy > 1f - ROAD_HALF
                || a && c && fx < ROAD_HALF || b && d && fx > 1f - ROAD_HALF
                || a && d && !b && !c && Math.abs(fx - fy) < ROAD_HALF * 1.41f
                || b && c && !a && !d && Math.abs(fx + fy - 1f) < ROAD_HALF * 1.41f;
    }

    private static boolean isInside(float dx, float dy) {
        return dx * dx + dy * dy < ROAD_HALF * ROAD_HALF;
    }

    /** Pedras chatas de 4 por 3, em fiadas desencontradas, com junta de terra. */
    private int cobble(int px, int py) {
        int row = Math.floorDiv(py, 3);
        int along = px + (row & 1) * 2;
        if (Math.floorMod(py, 3) == 0 || Math.floorMod(along, 4) == 0) {
            return 0x7D6B52FF;
        }
        int tone = hash(Math.floorDiv(along, 4), row, 43) & 3;
        return tone == 0 ? 0xA89B86FF : tone == 1 ? 0xC4B8A2FF : 0xB6AA94FF;
    }

    /** Na neve e na areia a pedra pega a cor clara de em volta. */
    private static int light(TileType type) {
        return type == TileType.SNOW || type == TileType.DESERT || type == TileType.BEACH ? 10 : 0;
    }

    /** Luz do relevo, em porcentagem e em degraus, como convém a pixel art. */
    private int relief(int px, int py) {
        float x = (px + 0.5f) / PIXELS - 0.5f;
        float y = (py + 0.5f) / PIXELS - 0.5f;
        float slope = elevation(x + 1f, y + 1f) - elevation(x - 1f, y - 1f);
        int steps = Math.round(slope * 40f);
        return Math.max(-3, Math.min(3, steps)) * 4;
    }

    private float elevation(float x, float y) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        float upper = height(x0, y0) * (1f - fx) + height(x0 + 1, y0) * fx;
        float lower = height(x0, y0 + 1) * (1f - fx) + height(x0 + 1, y0 + 1) * fx;
        return upper * (1f - fy) + lower * fy;
    }

    private float height(int x, int y) {
        return world.rawElevation()[world.index(clampX(x), clampY(y))];
    }

    // -------------------------------------------------------- o que tem altura

    /** A árvore, moita ou pedra de um tile, ou {@code null}. */
    Drawing thingAt(int x, int y) {
        int thing = thingIndexAt(x, y);
        return thing < 0 ? null : FLORA[thing];
    }

    /**
     * O número do desenho em {@link FloraArt#all}, ou -1. O que há no tile, e
     * de que idade, vem da simulação; a espécie sai do bioma.
     */
    int thingIndexAt(int x, int y) {
        if (flora == null || !world.inBounds(x, y)) {
            return -1;
        }
        int tile = world.index(x, y);
        FloraMap.Kind what = flora.kindAt(tile);
        if (what == FloraMap.Kind.NONE) {
            return -1;
        }
        int growth = flora.growthAt(tile);
        int random = hash(x, y, 31);
        int variant = (random >>> 23 & 31) % FloraArt.VARIANTS;
        TileType type = world.tileAtUnsafe(x, y);
        boolean snowy = type == TileType.SNOW || type == TileType.SNOW_PEAK;
        switch (what) {
            case ROCK: return FloraArt.adult(snowy ? FloraArt.Kind.SNOWY_ROCK : FloraArt.Kind.ROCK,
                    worn(variant, growth));
            case ORE:  return FloraArt.adult(FloraArt.Kind.ORE, variant);
            case BUSH: return flora.isRipe(tile) ? FloraArt.withBerries(variant)
                    : growth < FloraMap.YOUNG ? FloraArt.sprout(random)
                    : FloraArt.adult(FloraArt.Kind.BUSH, variant);
            default:   break;
        }
        if (growth < FloraMap.YOUNG) {
            return FloraArt.sprout(random);
        }
        FloraArt.Kind kind = treeOf(type, random >>> 28, smooth(x, y, 9f, 97),
                Math.abs(y * 2f / world.height() - 1f) > 0.6f);
        if (growth < FloraMap.GROWN) {
            return FloraArt.sapling(kind);
        }
        if (kind == FloraArt.Kind.BROADLEAF && variant == 5 && (random >>> 16 & 3) != 0) {
            variant = 3; // a de copa alaranjada é rara
        }
        return FloraArt.adult(kind, variant);
    }

    /** Pedra que já deu pedra é menor. */
    private static int worn(int variant, int left) {
        return Math.min(variant, left * FloraArt.VARIANTS / (FloraMap.FULL + 1));
    }

    /** Que árvore cresce em cada bioma. */
    private static FloraArt.Kind treeOf(TileType type, int dice, float grove, boolean cold) {
        switch (type) {
            case FOREST:    return grove > 0.56f ? FloraArt.Kind.TALL
                    : dice == 0 ? FloraArt.Kind.CONIFER : FloraArt.Kind.BROADLEAF;
            case JUNGLE:    return dice < 3 ? FloraArt.Kind.PALM : FloraArt.Kind.JUNGLE;
            case GRASSLAND: return dice < 8 ? FloraArt.Kind.BROADLEAF : FloraArt.Kind.TALL;
            case SAVANNA:   return FloraArt.Kind.ACACIA;
            case SWAMP:     return dice < 9 ? FloraArt.Kind.DEAD : FloraArt.Kind.BROADLEAF;
            case DESERT:    return FloraArt.Kind.CACTUS;
            case BEACH:     return cold ? FloraArt.Kind.CONIFER : FloraArt.Kind.PALM;
            case SNOW:      return FloraArt.Kind.SNOWY_CONIFER;
            default:        return FloraArt.Kind.CONIFER;
        }
    }

    /** O pé da coisa do tile, em pixels do mapa. */
    int footX(int x, int y) {
        return x * PIXELS + 1 + (hash(x, y, 31) >>> 16) % 7;
    }

    int footY(int x, int y) {
        return y * PIXELS + 2 + (hash(x, y, 37) >>> 16) % 6;
    }

    /** Uma mancha deitada, para a direita do pé. */
    private static void castShadow(Drawing thing, int footX, int footY, int width, int height, boolean[] shaded) {
        float rx = thing.width * 0.46f;
        float ry = Math.max(1.6f, rx * 0.42f);
        float middleX = footX + rx * 0.62f;
        float middleY = footY + 0.3f;
        for (int y = (int) Math.floor(middleY - ry); y <= middleY + ry; y++) {
            for (int x = (int) Math.floor(middleX - rx); x <= middleX + rx; x++) {
                float dx = (x - middleX) / rx;
                float dy = (y - middleY) / ry;
                if (x >= 0 && y >= 0 && x < width && y < height && dx * dx + dy * dy <= 1f) {
                    shaded[y * width + x] = true;
                }
            }
        }
    }

    // ---------------------------------------------------------------- cores

    /** Clareia (positivo) ou escurece (negativo) em porcentagem. */
    static int shade(int color, int percent) {
        int r = scale(color >>> 24, percent);
        int g = scale(color >>> 16 & 0xFF, percent);
        int b = scale(color >>> 8 & 0xFF, percent);
        return r << 24 | g << 16 | b << 8 | color & 0xFF;
    }

    private static int scale(int channel, int percent) {
        return Math.max(0, Math.min(255, channel + channel * percent / 100));
    }

    static int mix(int a, int b, float amount) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 0xFF;
            int to = b >>> shift & 0xFF;
            result |= Math.round(from + (to - from) * amount) << shift;
        }
        return result;
    }

    // ---------------------------------------------------------------- ruído

    /** Ruído largo, de 0 a 1, com manchas de mais ou menos {@code size}. */
    private float smooth(int x, int y, float size, int salt) {
        float fx = x / size;
        float fy = y / size;
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        fx -= x0;
        fy -= y0;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        float upper = unit(x0, y0, salt) * (1f - fx) + unit(x0 + 1, y0, salt) * fx;
        float lower = unit(x0, y0 + 1, salt) * (1f - fx) + unit(x0 + 1, y0 + 1, salt) * fx;
        return upper * (1f - fy) + lower * fy;
    }

    private float unit(int x, int y, int salt) {
        return (hash(x, y, salt) & 0xFFFF) / 65536f;
    }

    /** Número embaralhado e fixo para um ponto: sorteio sem guardar estado. */
    int hash(int x, int y, int salt) {
        int h = seed + x * 0x27D4EB2D + y * 0x165667B1 + salt * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return h ^ h >>> 16;
    }
}
