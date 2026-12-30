package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

/**
 * Pinta o terreno em pixel art: {@value #PIXELS} × {@value #PIXELS} pixels
 * por tile, com granulado, costa irregular, relevo e vegetação.
 *
 * <p>Não usa placa de vídeo: devolve cores, e quem as envia é o
 * {@link WorldRenderer}. A mesma semente dá sempre o mesmo desenho, e
 * pintar um pedaço dá os mesmos pixels que pintar o mapa todo. É o que
 * deixa um poder mudar um tile sem refazer o resto.
 *
 * <p>O desenho não muda regra nenhuma: árvore não barra ninguém, e o tile
 * continua sendo um quadrado. A borda ondula no máximo {@value #WOBBLE}
 * pixels, então o meio do tile sempre mostra o tipo dele.
 */
final class TerrainPainter {

    static final int PIXELS = 8;

    /** Quanto a divisa entre dois terrenos pode se afastar da reta. */
    private static final int WOBBLE = 2;

    /** Maior alcance, em tiles, de um enfeite para fora do próprio tile. */
    private static final int REACH_UP = 2;
    private static final int REACH_SIDE = 1;

    /** Pixels em volta da região que o cálculo da costa consulta. */
    private static final int MARGIN = 2;

    private static final int FOAM = 0x9FD3E6FF;
    private static final int WET_EDGE = 0x3A3A34FF;

    // ------------------------------------------------ enfeites, letra a letra

    private static final String[] BROADLEAF = {
            "...ddd...",
            "..dLLld..",
            ".dLLlLld.",
            ".dLllllD.",
            "dLlllLlDd",
            "dllllllDd",
            ".dDllDDd.",
            "..ddTdd..",
            "....T....",
    };
    private static final String[] JUNGLE_TREE = {
            "..ddddd..",
            ".dLLLlld.",
            "dLLllLllD",
            "dllLlllDD",
            "dDllllDDd",
            ".dDDTDdd.",
            "...dT.d..",
            "....T....",
            "...TT....",
    };
    private static final String[] CONIFER = {
            "...d...",
            "..dLd..",
            "..dLd..",
            ".dLlDd.",
            "..dlD..",
            ".dLlDd.",
            "dLllDDd",
            ".dddDd.",
            "...T...",
    };
    private static final String[] SNOWY_CONIFER = {
            "...W...",
            "..WWd..",
            "..WLd..",
            ".WWlDd.",
            "..WlD..",
            ".WWlDd.",
            "WWllDDd",
            ".dddDd.",
            "...T...",
    };
    private static final String[] ACACIA = {
            ".ddddddd.",
            "dLLlLlldd",
            ".dDTDdDd.",
            "...TT....",
            "....T....",
            "....T....",
    };
    private static final String[] PALM = {
            ".LL.LL..",
            "LldLlLL.",
            "L.dTd.L.",
            "...T....",
            "...T....",
            "..TT....",
    };
    private static final String[] CACTUS = {
            "..L....",
            "L.Ll.L.",
            "LlLl.l.",
            "..LlLl.",
            "..Ll...",
            "..Ll...",
    };
    private static final String[] DEAD_TREE = {
            "T..T.T.",
            ".T.TT..",
            "..TT...",
            "...T.T.",
            "...TT..",
            "...T...",
    };
    private static final String[] BUSH = {
            ".dd..",
            "dLld.",
            "dllDd",
    };
    private static final String[] FLOWERS = {
            "f...y",
            "..y..",
            ".f..f",
    };
    private static final String[] BOULDER = {
            ".hh..",
            "hhss.",
            "hssss",
    };
    private static final String[] PEAK = {
            ".....h.....",
            "....hhs....",
            "....hhss...",
            "...hhhss...",
            "...hhhsss..",
            "..hhmhssss.",
            "..hhmhmsss.",
            ".hhhmmmssss",
            "hhhmmmmssss",
    };
    private static final String[] WHITE_PEAK = {
            ".....W.....",
            "....WWw....",
            "....WWww...",
            "...WWWww...",
            "...WWhwsw..",
            "..WhhhssSs.",
            "..hhmhmsss.",
            ".hhhmmmssss",
            "hhhmmmmssss",
    };

    private final World world;
    private final int seed;

    TerrainPainter(World world) {
        this.world = world;
        this.seed = (int) (world.seed() ^ (world.seed() >>> 32));
    }

    /**
     * Pinta um retângulo de tiles.
     *
     * @param out recebe {@code width * PIXELS} cores RGBA8888 por linha, de
     *            cima para baixo
     */
    void paint(int left, int top, int width, int height, int[] out) {
        paintGround(left, top, width, height, out);
        int clipWidth = width * PIXELS;
        int clipHeight = height * PIXELS;
        // De cima para baixo: a copa da árvore da frente cobre a de trás.
        for (int y = top - 1; y < top + height + REACH_UP; y++) {
            for (int x = left - REACH_SIDE; x < left + width + REACH_SIDE; x++) {
                if (world.inBounds(x, y)) {
                    decorate(x, y, left * PIXELS, top * PIXELS, clipWidth, clipHeight, out);
                }
            }
        }
    }

    /** O terreno que aparece em um pixel do mapa, já com a borda irregular. */
    TileType groundAt(int px, int py) {
        int wobble = hash(px >> 1, py >> 1, 17);
        int x = px + Math.floorMod(wobble, 2 * WOBBLE + 1) - WOBBLE;
        int y = py + Math.floorMod(wobble >> 8, 2 * WOBBLE + 1) - WOBBLE;
        return tileAt(Math.floorDiv(x, PIXELS), Math.floorDiv(y, PIXELS));
    }

    /** Fora do mapa repete a beirada: a borda do mundo não é costa. */
    private TileType tileAt(int x, int y) {
        return world.tileAtUnsafe(
                Math.max(0, Math.min(world.width() - 1, x)),
                Math.max(0, Math.min(world.height() - 1, y)));
    }

    // ----------------------------------------------------------------- chão

    private void paintGround(int left, int top, int width, int height, int[] out) {
        int columns = width * PIXELS;
        int stride = columns + 2 * MARGIN;
        TileType[] line = new TileType[stride * (2 * MARGIN + 1)];
        int firstX = left * PIXELS - MARGIN;
        int firstY = top * PIXELS - MARGIN;
        int kept = 2 * MARGIN + 1;
        for (int i = 0; i < 2 * MARGIN; i++) {
            fillLine(line, i, stride, firstX, firstY + i);
        }
        for (int row = 0; row < height * PIXELS; row++) {
            // Só cinco linhas de terreno vivem na memória, em rodízio.
            fillLine(line, (row + 2 * MARGIN) % kept, stride, firstX, firstY + row + 2 * MARGIN);
            int py = top * PIXELS + row;
            int here = ((row + MARGIN) % kept) * stride + MARGIN;
            int up = ((row + MARGIN - 1) % kept) * stride + MARGIN;
            int down = ((row + MARGIN + 1) % kept) * stride + MARGIN;
            int down2 = ((row + MARGIN + 2) % kept) * stride + MARGIN;
            for (int column = 0; column < columns; column++) {
                TileType type = line[here + column];
                int px = left * PIXELS + column;
                int color;
                if (type.isWater()) {
                    boolean shore = line[here + column - 1].isLand() || line[here + column + 1].isLand()
                            || line[up + column].isLand() || line[down + column].isLand();
                    color = shore ? FOAM : ripple(type.colorRgba8888(), px, py);
                } else {
                    boolean bank = line[down + column].isWater()
                            || (type != TileType.BEACH && line[down2 + column].isWater());
                    color = bank && type != TileType.BEACH
                            ? mix(type.colorRgba8888(), WET_EDGE, 0.55f)
                            : shade(grain(type.colorRgba8888(), px, py, 8), relief(px, py));
                }
                out[row * columns + column] = color;
            }
        }
    }

    private void fillLine(TileType[] line, int slot, int stride, int firstX, int py) {
        for (int i = 0; i < stride; i++) {
            line[slot * stride + i] = groundAt(firstX + i, py);
        }
    }

    /** Água: riscos deitados, quase da mesma cor. */
    private int ripple(int color, int px, int py) {
        int dash = hash(px >> 2, py, 3) & 31;
        return dash == 0 ? shade(color, 9) : dash == 1 ? shade(color, -7) : color;
    }

    /** Pontinhos mais claros e mais escuros, para o chão não ser liso. */
    private int grain(int color, int px, int py, int percent) {
        int dot = hash(px, py, 5) & 15;
        int patch = (hash(px + (py >> 1) >> 2, py + (px >> 2) >> 2, 9) & 3) - 1;
        int amount = patch;
        if (dot < 2) {
            amount -= percent;
        } else if (dot > 13) {
            amount += percent;
        }
        return shade(color, amount);
    }

    /**
     * Luz do relevo, em porcentagem: o sol vem do alto, à esquerda. Sai em
     * degraus, como convém a pixel art.
     */
    private int relief(int px, int py) {
        float x = (px + 0.5f) / PIXELS - 0.5f;
        float y = (py + 0.5f) / PIXELS - 0.5f;
        float slope = elevation(x + 1f, y + 1f) - elevation(x - 1f, y - 1f);
        int steps = Math.round(slope * 45f);
        return Math.max(-4, Math.min(4, steps)) * 5;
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
        return world.rawElevation()[world.index(
                Math.max(0, Math.min(world.width() - 1, x)),
                Math.max(0, Math.min(world.height() - 1, y)))];
    }

    // ------------------------------------------------------------- enfeites

    private void decorate(int x, int y, int clipLeft, int clipTop,
                          int clipWidth, int clipHeight, int[] out) {
        TileType type = world.tileAtUnsafe(x, y);
        int random = hash(x, y, 31);
        String[] drawing = decorationOf(type, (random & 0xFFFF) % 100, random >>> 28);
        if (drawing == null) {
            return;
        }
        int width = drawing[0].length();
        int centerX = x * PIXELS + 2 + ((random >>> 16) & 3);
        int baseY = y * PIXELS + 4 + ((random >>> 20) & 3);
        int left = centerX - width / 2 - clipLeft;
        int top = baseY - drawing.length + 1 - clipTop;
        for (int row = 0; row < drawing.length; row++) {
            int py = top + row;
            if (py < 0 || py >= clipHeight) {
                continue;
            }
            for (int column = 0; column < width; column++) {
                int px = left + column;
                char letter = drawing[row].charAt(column);
                if (letter != '.' && px >= 0 && px < clipWidth) {
                    out[py * clipWidth + px] = colorOf(letter, type);
                }
            }
        }
    }

    /** @param chance sorteio de 0 a 99 do tile; cada tipo decide a densidade */
    private static String[] decorationOf(TileType type, int chance, int variant) {
        switch (type) {
            case FOREST:     return chance < 58 ? BROADLEAF : chance < 66 ? BUSH : null;
            case JUNGLE:     return chance < 78 ? JUNGLE_TREE : chance < 88 ? BUSH : null;
            case TAIGA:      return chance < 55 ? CONIFER : null;
            case SNOW:       return chance < 10 ? SNOWY_CONIFER : null;
            case TUNDRA:     return chance < 7 ? SNOWY_CONIFER : chance < 12 ? BOULDER : null;
            case GRASSLAND:  return chance < 5 ? BROADLEAF : chance < 12 ? BUSH
                    : chance < 22 ? FLOWERS : null;
            case SAVANNA:    return chance < 10 ? ACACIA : chance < 16 ? BUSH : null;
            case SWAMP:      return chance < 14 ? DEAD_TREE : chance < 34 ? BUSH : null;
            case DESERT:     return chance < 5 ? CACTUS : chance < 8 ? BOULDER : null;
            case BEACH:      return chance < 7 ? PALM : null;
            case ROCK:       return chance < 26 ? BOULDER : null;
            case MOUNTAIN:   return chance < 48 ? PEAK : chance < 60 ? BOULDER : null;
            case SNOW_PEAK:  return chance < 55 ? WHITE_PEAK : null;
            default:         return null;
        }
    }

    private static int colorOf(char letter, TileType type) {
        switch (letter) {
            case 'T': return 0x5B3B22FF; // tronco
            case 'W': return 0xF7FBFFFF; // neve
            case 'w': return 0xC3D3E4FF; // neve na sombra
            case 'h': return 0x938C82FF; // pedra na luz
            case 'm': return 0x7A736AFF; // pedra
            case 's':
            case 'S': return 0x4B4741FF; // pedra na sombra
            case 'f': return 0xE8697DFF; // flor
            case 'y': return 0xF4DE72FF; // flor
            default:  return leaf(letter, type);
        }
    }

    /** Folhas: contorno, sombra, meio e luz, no tom de cada bioma. */
    private static int leaf(char letter, TileType type) {
        int tone;
        switch (type) {
            case JUNGLE:    tone = 0x2F8F3AFF; break;
            case TAIGA:
            case SNOW:
            case TUNDRA:    tone = 0x2F6B55FF; break;
            case SAVANNA:   tone = 0x93973FFF; break;
            case SWAMP:     tone = 0x5C7A45FF; break;
            case DESERT:    tone = 0x5E9A4AFF; break;
            default:        tone = 0x4C9440FF; break;
        }
        switch (letter) {
            case 'L': return shade(tone, 24);
            case 'l': return tone;
            case 'D': return shade(tone, -20);
            case 'd': return shade(tone, -46);
            default: throw new IllegalArgumentException("pixel sem cor: " + letter);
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

    private static int mix(int a, int b, float amount) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 0xFF;
            int to = b >>> shift & 0xFF;
            result |= Math.round(from + (to - from) * amount) << shift;
        }
        return result;
    }

    /** Número embaralhado e fixo para um ponto: sorteio sem guardar estado. */
    int hash(int x, int y, int salt) {
        int h = seed + x * 0x27D4EB2D + y * 0x165667B1 + salt * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return h ^ h >>> 16;
    }
}
