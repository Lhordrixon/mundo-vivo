package com.emannuel.mundovivo.render;

/**
 * As 32 cores do jogo. Tudo o que se desenha no mapa sai daqui, e é isso que
 * faz bicho, casa, árvore e chão parecerem do mesmo mundo. São as mesmas de
 * {@code tools/arte/atelie.py}, que desenha os seres.
 */
final class Palette {

    static final int INK = 0x1D1726FF;
    static final int GREY_1 = 0x3D3A4FFF;
    static final int GREY_2 = 0x6B6A80FF;
    static final int GREY_3 = 0xA3A5B5FF;
    static final int WHITE = 0xEEF1F2FF;
    static final int EARTH_1 = 0x4A2A2AFF;
    static final int EARTH_2 = 0x7A4630FF;
    static final int EARTH_3 = 0xB0713FFF;
    static final int SAND_1 = 0xDCA066FF;
    static final int SAND_2 = 0xF2D29BFF;
    static final int LEAF_1 = 0x1F4A3AFF;
    static final int LEAF_2 = 0x2F7A3FFF;
    static final int LEAF_3 = 0x5CAC3CFF;
    static final int LEAF_4 = 0xA7D94AFF;
    static final int MEADOW = 0x86C63EFF;
    /** O capim da savana: só um tom acima da terra dela. Verde vivo sobre areia parecia um buraco no desenho. */
    static final int DRY_GRASS = 0xC6B172FF;
    static final int SEA_1 = 0x1F3566FF;
    static final int SEA_2 = 0x2F63B0FF;
    static final int SEA_3 = 0x3FA0E0FF;
    static final int SEA_4 = 0x9BE3F5FF;
    static final int RED_1 = 0x6E1F33FF;
    static final int RED_2 = 0xB8323AFF;
    static final int RED_3 = 0xEC5F45FF;
    static final int FIRE_1 = 0xF08A2CFF;
    static final int FIRE_2 = 0xF9C233FF;
    static final int FIRE_3 = 0xFDF08AFF;
    static final int PURPLE_1 = 0x43265EFF;
    static final int PURPLE_2 = 0x7B3FA0FF;
    static final int PURPLE_3 = 0xC46FD6FF;
    static final int PINK = 0xF29BB0FF;
    static final int SKIN = 0xE9A67CFF;
    static final int LAKE_1 = 0x1C6F72FF;
    static final int LAKE_2 = 0x35B39AFF;

    private static final int[] ALL = {INK, GREY_1, GREY_2, GREY_3, WHITE, EARTH_1, EARTH_2, EARTH_3, SAND_1, SAND_2,
            LEAF_1, LEAF_2, LEAF_3, LEAF_4, MEADOW, SEA_1, SEA_2, SEA_3, SEA_4, RED_1, RED_2, RED_3, FIRE_1, FIRE_2,
            FIRE_3, PURPLE_1, PURPLE_2, PURPLE_3, PINK, SKIN, LAKE_1, LAKE_2};

    private Palette() {
    }

    /** As 32 cores, para quem confere que um desenho não usa outra. */
    static int[] all() {
        return ALL.clone();
    }

    /** A cor da paleta mais perto desta, puxando um pouco para a mais viva. */
    static int near(int color) {
        int r = color >>> 24;
        int g = color >>> 16 & 0xFF;
        int b = color >>> 8 & 0xFF;
        // Cor lavada ganha vida antes da escolha.
        int grey = (r + g + b) / 3;
        r = push(r, grey);
        g = push(g, grey);
        b = push(b, grey);
        int best = INK;
        int least = Integer.MAX_VALUE;
        for (int candidate : ALL) {
            int dr = r - (candidate >>> 24);
            int dg = g - (candidate >>> 16 & 0xFF);
            int db = b - (candidate >>> 8 & 0xFF);
            int far = 3 * dr * dr + 4 * dg * dg + 2 * db * db;
            if (far < least) {
                least = far;
                best = candidate;
            }
        }
        return best;
    }

    private static int push(int channel, int grey) {
        return Math.max(0, Math.min(255, grey + (channel - grey) * 5 / 4));
    }

    /** A cor da paleta que esta vira na sombra. */
    static int shadowOf(int color) {
        switch (color) {
            case WHITE:   return GREY_3;
            case GREY_3:  return GREY_2;
            case GREY_2:  return GREY_1;
            case SAND_2:  return SAND_1;
            case DRY_GRASS:
            case SAND_1:  return EARTH_3;
            case EARTH_3: return EARTH_2;
            case EARTH_2: return EARTH_1;
            case LEAF_4:  return LEAF_3;
            case MEADOW:
            case LEAF_3:  return LEAF_2;
            case LEAF_2:
            case LAKE_1:  return LEAF_1;
            case LAKE_2:  return LAKE_1;
            case SEA_4:   return SEA_3;
            case SEA_3:   return SEA_2;
            case SEA_2:   return SEA_1;
            case FIRE_3:  return FIRE_2;
            case FIRE_2:  return FIRE_1;
            case PINK:
            case FIRE_1:  return RED_3;
            case RED_3:   return RED_2;
            default:      return INK;
        }
    }

    /** O desenho só com cores da paleta; o que é meio transparente fica como está. */
    static Drawing repaint(Drawing d) {
        for (int i = 0; i < d.pixels.length; i++) {
            if ((d.pixels[i] & 0xFF) == 0xFF) {
                d.pixels[i] = near(d.pixels[i]);
            }
        }
        return d;
    }

    /** O mesmo desenho com um contorno escuro de um pixel, e uma folga em volta para ele caber. */
    static Drawing outline(Drawing d) {
        Drawing wide = new Drawing(d.width + 2, d.height + 2, d.footX + 1, d.footY + 1);
        for (int y = 0; y < d.height; y++) {
            for (int x = 0; x < d.width; x++) {
                wide.set(x + 1, y + 1, d.at(x, y));
            }
        }
        for (int y = 0; y < wide.height; y++) {
            for (int x = 0; x < wide.width; x++) {
                if (!isSolid(d, x - 1, y - 1) && (isSolid(d, x - 2, y - 1) || isSolid(d, x, y - 1)
                        || isSolid(d, x - 1, y - 2) || isSolid(d, x - 1, y))) {
                    wide.set(x, y, INK);
                }
            }
        }
        return wide;
    }

    private static boolean isSolid(Drawing d, int x, int y) {
        return (d.at(x, y) & 0xFF) == 0xFF;
    }
}
