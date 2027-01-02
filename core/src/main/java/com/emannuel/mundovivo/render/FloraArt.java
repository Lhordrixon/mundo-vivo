package com.emannuel.mundovivo.render;

/**
 * Árvores, arbustos e pedras, montados por conta em vez de carimbados: cada
 * espécie tem vários tamanhos, formas e tons.
 *
 * <p>A copa é um monte de bolas. Cada pixel recebe a luz da bola que está na
 * frente, e a luz vem sempre do alto, à esquerda. Não há contorno preto: a
 * beirada na sombra é só o tom mais escuro da própria folha.
 *
 * <p>Não usa placa de vídeo nem o sorteador do mundo: o mesmo número dá
 * sempre o mesmo desenho.
 */
final class FloraArt {

    enum Kind {
        BROADLEAF, TALL, JUNGLE, CONIFER, SNOWY_CONIFER, ACACIA, PALM, CACTUS, DEAD, BUSH, ROCK, SNOWY_ROCK, ORE, CHARRED;

        static final Kind[] VALUES = values();
    }

    /** Desenhos diferentes de cada espécie, do menor para o maior. */
    static final int VARIANTS = 6;

    private static final int[][] OAK = {
            {Palette.LEAF_1, Palette.LEAF_2, Palette.LEAF_2, Palette.LEAF_3, Palette.MEADOW},
            {Palette.LEAF_1, Palette.LEAF_2, Palette.LEAF_3, Palette.MEADOW, Palette.LEAF_4},
            {Palette.LEAF_2, Palette.LEAF_3, Palette.LEAF_3, Palette.MEADOW, Palette.LEAF_4},
    };
    private static final int[][] WET = {
            {Palette.LEAF_1, Palette.LAKE_1, Palette.LEAF_2, Palette.LEAF_3, Palette.MEADOW},
            {Palette.LEAF_1, Palette.LAKE_1, Palette.LAKE_1, Palette.LAKE_2, Palette.LEAF_4},
    };
    private static final int[][] PINE = {
            {Palette.LEAF_1, Palette.LEAF_1, Palette.LAKE_1, Palette.LAKE_2, Palette.LEAF_4},
            {Palette.LEAF_1, Palette.LEAF_1, Palette.LEAF_2, Palette.LEAF_3, Palette.MEADOW},
    };
    private static final int[] SNOW = {Palette.GREY_3, Palette.SEA_4, Palette.WHITE, Palette.WHITE, Palette.WHITE};
    private static final int[] DRY = {Palette.EARTH_2, Palette.LEAF_2, Palette.MEADOW, Palette.LEAF_4, Palette.LEAF_4};
    private static final int[] SWAMP = {Palette.INK, Palette.LEAF_1, Palette.PURPLE_1, Palette.LEAF_2, Palette.LAKE_2};
    private static final int[] CACTUS = {Palette.LEAF_1, Palette.LEAF_2, Palette.LEAF_3, Palette.MEADOW, Palette.LEAF_4};
    private static final int[] STONE = {Palette.GREY_1, Palette.GREY_2, Palette.GREY_2, Palette.GREY_3, Palette.WHITE};
    private static final int[] BARK = {Palette.EARTH_1, Palette.EARTH_1, Palette.EARTH_2, Palette.EARTH_3};

    private FloraArt() {
    }

    /** Depois das adultas: uma muda de cada espécie, os arbustos com fruta e os brotos. */
    private static final int SAPLINGS = Kind.VALUES.length * VARIANTS;
    private static final int BERRIES = SAPLINGS + Kind.VALUES.length;
    private static final int SPROUTS = BERRIES + VARIANTS;
    static final int COUNT = SPROUTS + 2;

    static int adult(Kind kind, int variant) {
        return kind.ordinal() * VARIANTS + variant;
    }

    static int sapling(Kind kind) {
        return SAPLINGS + kind.ordinal();
    }

    static int withBerries(int variant) {
        return BERRIES + variant;
    }

    static int sprout(int look) {
        return SPROUTS + (look & 1);
    }

    /** Todos os desenhos, na ordem dos números acima. */
    static Drawing[] all() {
        Drawing[] all = new Drawing[COUNT];
        for (Kind kind : Kind.VALUES) {
            for (int v = 0; v < VARIANTS; v++) {
                all[adult(kind, v)] = draw(kind, v);
            }
            all[sapling(kind)] = young(kind);
        }
        for (int v = 0; v < VARIANTS; v++) {
            all[withBerries(v)] = berries(draw(Kind.BUSH, v), v);
        }
        all[sprout(0)] = sproutDrawing(0);
        all[sprout(1)] = sproutDrawing(1);
        for (int i = 0; i < COUNT; i++) {
            all[i] = Land.calm(i < SPROUTS ? Palette.outline(all[i]) : all[i]);
            Kind kind = i < SAPLINGS ? Kind.VALUES[i / VARIANTS] : null;
            if (kind != null && kind != Kind.ROCK && kind != Kind.SNOWY_ROCK && kind != Kind.ORE) {
                soften(all[i], 0.34f);
            }
        }
        return all;
    }

    /** Traz cada cor para perto da média da planta: de longe, a mata vira uma massa, e não cem contornos. */
    static void soften(Drawing d, float much) {
        long r = 0L;
        long g = 0L;
        long b = 0L;
        int count = 0;
        for (int color : d.pixels) {
            if ((color & 0xFF) == 0xFF) {
                r += color >>> 24;
                g += color >> 16 & 255;
                b += color >> 8 & 255;
                count++;
            }
        }
        if (count == 0) {
            return;
        }
        int mean = (int) (r / count) << 24 | (int) (g / count) << 16 | (int) (b / count) << 8 | 0xFF;
        for (int i = 0; i < d.pixels.length; i++) {
            if ((d.pixels[i] & 0xFF) == 0xFF) {
                d.pixels[i] = TerrainPainter.mix(d.pixels[i], mean, much);
            }
        }
    }

    /** A planta com metade do tamanho: a mesma cor e a mesma forma. */
    private static Drawing young(Kind kind) {
        int salt = 900 + kind.ordinal();
        switch (kind) {
            case BROADLEAF: return round(OAK[1], 3.4f, 0.9f, 2, salt);
            case TALL:      return round(OAK[2], 2.7f, 1.4f, 1, salt);
            case JUNGLE:    return round(WET[1], 3.7f, 0.85f, 2, salt);
            case CONIFER:   return conifer(PINE[1], null, 7, salt);
            case SNOWY_CONIFER: return conifer(PINE[1], SNOW, 7, salt);
            case ACACIA:    return round(DRY, 4.2f, 0.5f, 2, salt);
            case DEAD:      return dead(-4, salt);
            case CHARRED:   return charred(0, salt);
            case PALM:      return round(WET[0], 3f, 0.6f, 2, salt);
            case CACTUS:    return cactus(-3);
            case BUSH:      return round(OAK[1], 2.4f, 0.7f, -1, salt);
            default:        return rock(0, kind == Kind.SNOWY_ROCK, salt);
        }
    }

    private static Drawing sproutDrawing(int look) {
        Drawing d = new Drawing(3, 4, 1, 3);
        d.set(1, 3, OAK[1][0]);
        d.set(1, 2, OAK[1][2]);
        d.set(look == 0 ? 0 : 2, 1, OAK[1][4]);
        d.set(look == 0 ? 2 : 0, 2, OAK[1][3]);
        return d;
    }

    /** Frutas vermelhas, espalhadas e com brilho: dá para ver que está maduro. */
    private static Drawing berries(Drawing bush, int salt) {
        for (int y = 1; y < bush.height - 1; y++) {
            for (int x = 1; x < bush.width - 1; x++) {
                if (bush.at(x, y) != 0 && (x * 3 + y * 5 + salt) % 8 == 0 && bush.at(x + 1, y) != 0) {
                    bush.set(x, y, Palette.RED_3);
                    bush.set(x + 1, y, Palette.RED_2);
                }
            }
        }
        return bush;
    }

    private static Drawing draw(Kind kind, int v) {
        int salt = kind.ordinal() * 101 + v * 7;
        switch (kind) {
            case BROADLEAF: return round(OAK[v % 3], 5.6f + v * 0.6f, 0.86f, 2 + v / 3, salt);
            case TALL:      return round(OAK[(v + 1) % 3], 4.1f + v * 0.3f, 1.7f, 1 + v / 3, salt);
            case JUNGLE:    return round(WET[v % 2], 6f + v * 0.75f, 0.78f, 3 + v / 2, salt);
            case CONIFER:   return conifer(PINE[v % 2], null, 12 + v * 2, salt);
            case SNOWY_CONIFER: return conifer(PINE[v % 2], SNOW, 12 + v * 2, salt);
            case ACACIA:    return round(DRY, 7.5f + v * 0.6f, 0.4f, 4 + v / 2, salt);
            case PALM:      return palm(v, salt);
            case CACTUS:    return cactus(v);
            case DEAD:      return dead(v, salt);
            case CHARRED:   return charred(v, salt);
            case BUSH:      return round(v % 3 == 2 ? SWAMP : OAK[v % 3], 3f + v * 0.35f, 0.7f, -1, salt);
            case ROCK:      return rock(v, false, salt);
            case SNOWY_ROCK: return rock(v, true, salt);
            default:        return ore(rock(2 + v / 2, false, salt), v);
        }
    }

    // ------------------------------------------------------------- copas

    /**
     * @param radius metade da largura da copa
     * @param aspect altura da copa sobre a largura
     * @param trunk  pixels de tronco à vista; menos que um é moita
     */
    private static Drawing round(int[] ramp, float radius, float aspect, int trunk, int salt) {
        int blobs = radius < 4f ? 3 : 7;
        float[] bx = new float[blobs];
        float[] by = new float[blobs];
        float[] br = new float[blobs];
        float tall = radius * aspect;
        for (int i = 0; i < blobs; i++) {
            float angle = (i + unit(salt, i, 1) * 0.7f) / blobs * 6.2832f;
            float away = i == 0 ? 0f : 0.56f;
            bx[i] = (float) Math.cos(angle) * radius * away;
            by[i] = (float) Math.sin(angle) * tall * away;
            br[i] = Math.min(radius, tall * 1.25f) * (i == 0 ? 0.72f : 0.46f + 0.16f * unit(salt, i, 2));
        }
        int half = (int) Math.ceil(radius) + 2;
        int up = (int) Math.ceil(tall) + 2;
        Drawing d = new Drawing(2 * half + 1, 2 * up + trunk + 1, half, 2 * up + trunk - 1);
        if (trunk > 0) {
            trunk(d, half, up + (int) (tall * 0.4f), d.footY, radius > 7f ? 3 : 2);
        }
        for (int y = 0; y <= 2 * up; y++) {
            for (int x = 0; x < d.width; x++) {
                float best = -1f;
                float light = 0f;
                for (int i = 0; i < blobs; i++) {
                    float nx = (x - half - bx[i]) / br[i];
                    float ny = (y - up - by[i]) / br[i];
                    float left = 1f - nx * nx - ny * ny;
                    // As bolas de baixo ficam na frente.
                    float depth = left < 0f ? -1f : (float) Math.sqrt(left) * br[i] + by[i] * 0.45f + 50f;
                    if (depth > best) {
                        best = depth;
                        light = -0.50f * nx - 0.62f * ny + 0.42f * (float) Math.sqrt(left);
                    }
                }
                if (best < 0f) {
                    continue;
                }
                // A copa inteira também é uma bola: a base direita escurece.
                light = light * 0.72f - 0.30f * (x - half) / radius - 0.42f * (y - up) / tall;
                light += (unit(salt, x >> 1, (y >> 1) * 31 + 7) - 0.5f) * 0.30f;
                d.set(x, y, ramp[step(light)]);
            }
        }
        darkenEdge(d, ramp[0], 2 * up);
        return d;
    }

    private static int step(float light) {
        return light > 0.78f ? 4 : light > 0.36f ? 3 : light > -0.05f ? 2 : light > -0.45f ? 1 : 0;
    }

    /** A beirada de baixo e da direita fica no tom mais escuro. */
    private static void darkenEdge(Drawing d, int color, int lastRow) {
        int[] before = d.pixels.clone();
        for (int y = 0; y <= lastRow && y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                if (before[y * d.width + x] != 0 && (x + 1 >= d.width || before[y * d.width + x + 1] == 0
                        || y + 1 >= d.height || before[(y + 1) * d.width + x] == 0)) {
                    d.set(x, y, color);
                }
            }
        }
    }

    private static void trunk(Drawing d, int x, int top, int bottom, int thick) {
        for (int y = top; y <= bottom; y++) {
            for (int i = 0; i < thick; i++) {
                d.set(x - thick / 2 + i, y, BARK[i == 0 ? 3 : i == thick - 1 ? 0 : 2]);
            }
        }
    }

    private static Drawing conifer(int[] ramp, int[] snow, int tall, int salt) {
        int half = Math.round(tall * 0.27f) + 1;
        Drawing d = new Drawing(2 * half + 1, tall + 4, half, tall + 2);
        trunk(d, half, tall - 2, tall + 2, 2);
        int tier = 4 + tall / 12;
        for (int y = 0; y < tall; y++) {
            float down = (y + 1f) / tall;
            int inTier = y % tier;
            float reach = half * (0.18f + 0.82f * down) * (0.62f + 0.38f * (inTier + 1f) / tier);
            for (int x = -half; x <= half; x++) {
                if (Math.abs(x) > reach) {
                    continue;
                }
                float light = 0.55f - 0.9f * x / (half + 0.5f) - 0.5f * (inTier / (float) tier)
                        + (unit(salt, x, y) - 0.5f) * 0.5f;
                boolean white = snow != null && inTier <= 1 + (x < 0 ? 1 : 0) && unit(salt, x >> 1, y / tier) > 0.2f;
                d.set(half + x, y, (white ? snow : ramp)[step(light)]);
            }
        }
        darkenEdge(d, ramp[0], tall - 1);
        return d;
    }

    private static Drawing palm(int v, int salt) {
        int tall = 9 + v;
        Drawing d = new Drawing(17, tall + 7, 8, tall + 5);
        int lean = v % 2 == 0 ? 1 : -1;
        int headX = 8 + 2 * lean;
        for (int i = 0; i < tall; i++) {
            float t = i / (float) tall;
            int x = 8 + Math.round(2f * lean * t * t);
            d.set(x, d.footY - i, BARK[i % 3 == 0 ? 1 : 3]);
            d.set(x + 1, d.footY - i, BARK[1]);
        }
        int headY = d.footY - tall;
        float[] angles = {-2.95f, -2.35f, -1.75f, -1.1f, -0.5f, 0.05f, 2.75f};
        for (int f = 0; f < angles.length; f++) {
            float reach = 6.2f + unit(salt, f, 3) * 1.4f;
            for (float t = 0f; t < 1f; t += 0.08f) {
                int x = Math.round(headX + (float) Math.cos(angles[f]) * reach * t);
                int y = Math.round(headY + (float) Math.sin(angles[f]) * reach * 0.7f * t + 4.5f * t * t);
                int tone = f < 3 ? 4 : f < 5 ? 3 : 2;
                d.set(x, y, WET[0][tone]);
                if (t > 0.2f) {
                    d.set(x, y + 1, WET[0][Math.max(0, tone - 2)]);
                }
            }
        }
        d.set(headX, headY + 1, BARK[0]);
        return d;
    }

    private static Drawing cactus(int v) {
        int tall = 7 + v;
        Drawing d = new Drawing(11, tall + 1, 5, tall);
        column(d, 4, 0, tall, 3);
        if (v > 0) {
            column(d, 1, tall / 3, tall * 2 / 3, 2);
            column(d, 2, tall * 2 / 3 - 1, tall * 2 / 3, 3);
        }
        if (v > 2) {
            column(d, 8, tall / 4, tall / 2, 2);
            column(d, 7, tall / 2 - 1, tall / 2, 2);
        }
        return d;
    }

    private static void column(Drawing d, int left, int top, int bottom, int thick) {
        for (int y = top; y <= bottom; y++) {
            for (int i = 0; i < thick; i++) {
                d.set(left + i, y, CACTUS[i == 0 ? 4 : i == thick - 1 ? 1 : y % 2 == 0 ? 2 : 3]);
            }
        }
    }

    /** O que o fogo deixa de uma árvore: o tronco preto, de pé, com brasa no pé. Alto, para passar das copas da frente. */
    private static Drawing charred(int v, int salt) {
        int tall = 15 + v;
        Drawing d = new Drawing(15, tall + 1, 7, tall);
        for (int y = 2; y <= tall; y++) {
            int half = y > tall - 2 ? 2 : 1;
            for (int x = 7 - half; x <= 7 + half; x++) {
                d.set(x, y, x < 7 ? Palette.GREY_1 : Palette.INK);
            }
        }
        d.set(7, 1, Palette.INK); // a ponta quebrada
        for (int b = 0; b < 3; b++) {
            int side = (b + v) % 2 == 0 ? -1 : 1;
            int y = 5 + b * 3;
            int reach = 3 + (int) (unit(salt, b, 5) * 3f);
            for (int i = 1; i <= reach; i++) {
                d.set(7 + side * i, y - i / 2, side < 0 ? Palette.GREY_1 : Palette.INK);
            }
        }
        d.set(7, tall - 1, Palette.FIRE_1);
        d.set(8, tall - 3, Palette.RED_2);
        d.set(6, tall - 5, Palette.FIRE_1);
        return d;
    }

    private static Drawing dead(int v, int salt) {
        int tall = 9 + v;
        Drawing d = new Drawing(13, tall + 1, 6, tall);
        trunk(d, 6, tall / 3, tall, 2);
        for (int b = 0; b < 4 + v / 2; b++) {
            int side = b % 2 == 0 ? -1 : 1;
            int y = tall / 3 + b * 2 - 1;
            int reach = 3 + (int) (unit(salt, b, 5) * 3f);
            for (int i = 0; i < reach; i++) {
                d.set(6 + side * i, y - i / 2 - i % 2, BARK[side < 0 ? 3 : 1]);
            }
        }
        return d;
    }

    // -------------------------------------------------------------- pedras

    private static Drawing rock(int v, boolean snowy, int salt) {
        float rx = 2.6f + v * 0.75f;
        float ry = 2.0f + v * 0.55f;
        int half = (int) Math.ceil(rx) + 1;
        int tall = (int) Math.ceil(ry * 1.7f) + 1;
        Drawing d = new Drawing(2 * half + 1, tall + 1, half, tall - 1);
        for (int y = 0; y < tall; y++) {
            for (int x = -half; x <= half; x++) {
                float ny = (y - tall + ry * 0.7f) / ry;
                float jag = 1f + (unit(salt, x, 11) - 0.5f) * 0.35f;
                if (x * x / (rx * rx) + ny * ny * jag > 1f || y == tall - 1 && Math.abs(x) > rx * 0.8f) {
                    continue;
                }
                // Faces planas: a da esquerda na luz, a da direita na sombra.
                int tone = x + ny * 1.5f < -rx * 0.25f ? 3 : x < rx * 0.35f ? 2 : 1;
                if (ny < -0.62f) {
                    tone++;
                }
                boolean white = snowy && ny < -0.35f + unit(salt, x, 3) * 0.3f;
                d.set(half + x, y, white ? SNOW[Math.min(4, tone + 1)] : STONE[tone]);
            }
        }
        darkenEdge(d, STONE[0], tall - 1);
        return d;
    }

    /** Veios à vista: cobre, ferro ou ouro. */
    private static Drawing ore(Drawing rock, int v) {
        int[] veins = {Palette.FIRE_1, Palette.RED_3, Palette.FIRE_2};
        for (int y = 1; y < rock.height - 2; y++) {
            for (int x = 1; x < rock.width - 1; x++) {
                if (rock.at(x, y) != 0 && rock.at(x + 1, y) != 0 && (x * 2 + y * 3 + v) % 7 == 0) {
                    rock.set(x, y, veins[v % 3]);
                }
            }
        }
        return rock;
    }

    /** Um número de 0 a 1, sempre o mesmo para os mesmos três. */
    static float unit(int a, int b, int c) {
        int h = a * 0x27D4EB2D + b * 0x165667B1 + c * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0x1000000;
    }
}
