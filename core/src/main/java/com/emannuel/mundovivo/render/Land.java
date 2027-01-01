package com.emannuel.mundovivo.render;

/**
 * As cores da paisagem. O chão, a água e a mata são o fundo da cena: cada
 * cor da paleta tem aqui a sua versão calma, mais apagada e de tons mais
 * próximos, sem contorno preto. A cor viva e o contorno escuro ficam para
 * quem age: gente, casa, bicho e perigo.
 */
final class Land {

    private Land() {
    }

    /** A cor que uma cor da paleta tem na paisagem. */
    static int calm(int color) {
        switch (color) {
            case Palette.LEAF_4:  return 0xA8C86CFF;
            case Palette.MEADOW:  return 0x90B95DFF;
            case Palette.LEAF_3:  return 0x7CAA57FF;
            case Palette.LEAF_2:  return 0x598950FF;
            case Palette.LEAF_1:  return 0x406649FF;
            case Palette.LAKE_2:  return 0x6CAA74FF;
            case Palette.LAKE_1:  return 0x4B8068FF;
            case Palette.SAND_2:  return 0xE7D0A0FF;
            case Palette.SAND_1:  return 0xD5B07BFF;
            case Palette.EARTH_3: return 0xAD845CFF;
            case Palette.EARTH_2: return 0x826046FF;
            case Palette.EARTH_1: return 0x5D473EFF;
            case Palette.WHITE:   return 0xE6EAE9FF;
            case Palette.GREY_3:  return 0xB4B7BCFF;
            case Palette.GREY_2:  return 0x8D8F99FF;
            case Palette.GREY_1:  return 0x676975FF;
            case Palette.INK:     return 0x4C5C4CFF;
            case Palette.SEA_1:   return 0x2C4B76FF;
            case Palette.SEA_2:   return 0x3C6FA8FF;
            case Palette.SEA_3:   return 0x59A0CCFF;
            case Palette.SEA_4:   return 0xA1D3E1FF;
            default:              return color;
        }
    }

    static Drawing calm(Drawing d) {
        for (int i = 0; i < d.pixels.length; i++) {
            if ((d.pixels[i] & 0xFF) == 0xFF) {
                d.pixels[i] = calm(d.pixels[i]);
            }
        }
        return d;
    }
}
