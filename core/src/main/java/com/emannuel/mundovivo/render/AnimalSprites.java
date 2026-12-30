package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.creature.Species;

/**
 * Os bichos em pixel art, olhando para a direita. O cervo é alto, claro e de
 * rabo branco, e o macho tem galhada; o lobo é baixo, cinza e comprido. Dá
 * para distinguir pela forma, sem depender da cor.
 */
final class AnimalSprites {

    enum Pose { STAND, STEP_A, STEP_B, EAT }

    /** Os desenhos de cada espécie: adulto, adulto com galhada, filhote. */
    private static final int LOOKS = 3;

    private static final String[] DEER = {
            "........od.",
            "........dde",
            "........d..",
            "wdddddddd..",
            ".dddddddd..",
            ".Dlllldd...",
    };
    private static final String[] DEER_EATING = {
            "wddddddd...",
            ".dddddddd..",
            ".Dlllldddo.",
            "........dde",
            ".........d.",
    };
    private static final String[] ANTLERS = {
            "a.a..",
            ".aaa.",
    };
    private static final String[] FAWN = {
            ".....od",
            ".....de",
            "wdwdwd.",
            ".ddddd.",
    };
    private static final String[] WOLF = {
            "........g.g.",
            "........ggg.",
            "gg.....gggee",
            ".GggggggggG.",
            "..GgggggGG..",
    };
    private static final String[] WOLF_EATING = {
            "gg..........",
            ".Ggggggg....",
            "..Ggggggg.g.",
            "........gggr",
    };
    private static final String[] CUB = {
            "......g.",
            "g....gge",
            ".gggggg.",
    };

    private static final String[][] LONG_LEGS = {
            {".D.d..D.d", ".D.d..D.d", ".b.b..b.b"},
            {".D.d..D.d", "D...d.D..d", "b...bb...b"},
            {".D.d..D.d", "..Dd..Dd.", "..bb..bb."},
    };
    private static final String[][] SHORT_LEGS = {
            {"..G.g...G.g", "..k.k...k.k"},
            {".G...g.G...g", ".k...kk....k"},
            {"...Gg...Gg.", "...kk...kk."},
    };

    private final Sheet.Piece[] pieces = new Sheet.Piece[2 * LOOKS * Pose.values().length];
    private final Sheet.Piece shadow;

    AnimalSprites(Sheet sheet) {
        for (int kind = 0; kind < 2; kind++) {
            for (int look = 0; look < LOOKS; look++) {
                for (Pose pose : Pose.values()) {
                    pieces[index(kind, look, pose)] = sheet.add(draw(kind == 1, look, pose));
                }
            }
        }
        shadow = sheet.add(CreatureSprites.shadow(11));
    }

    Sheet.Piece piece(Species species, boolean child, boolean antlers, Pose pose) {
        return pieces[index(species == Species.WOLF ? 1 : 0, child ? 2 : antlers ? 1 : 0, pose)];
    }

    Sheet.Piece shadow() {
        return shadow;
    }

    private static int index(int kind, int look, Pose pose) {
        return (kind * LOOKS + look) * Pose.values().length + pose.ordinal();
    }

    static Drawing draw(boolean wolf, int look, Pose pose) {
        boolean child = look == 2;
        boolean eating = pose == Pose.EAT;
        String[] body = wolf ? child ? CUB : eating ? WOLF_EATING : WOLF
                : child ? FAWN : eating ? DEER_EATING : DEER;
        String[] legs = (wolf ? SHORT_LEGS : LONG_LEGS)[pose == Pose.STEP_A ? 1 : pose == Pose.STEP_B ? 2 : 0];
        int legRows = child ? 1 : legs.length;
        Drawing d = new Drawing(15, 14, 6, 12);
        int bottom = 12;
        for (int i = 0; i < legRows; i++) {
            stamp(d, legs[legs.length - 1 - i], 1, bottom - i, child ? 7 : 99);
        }
        for (int i = 0; i < body.length; i++) {
            // Com a cabeça no chão, o focinho desce na frente das pernas.
            int down = eating && !child ? wolf ? 1 : 2 : 0;
            stamp(d, body[i], 1, bottom - legRows - body.length + 1 + i + down, 99);
        }
        if (!wolf && look == 1 && !eating) {
            stamp(d, ANTLERS[0], 7, bottom - legRows - body.length - 1, 99);
            stamp(d, ANTLERS[1], 7, bottom - legRows - body.length, 99);
        }
        d.addHalo(0x1E161C78);
        return d;
    }

    private static void stamp(Drawing d, String line, int left, int y, int most) {
        for (int x = 0; x < Math.min(line.length(), most); x++) {
            if (line.charAt(x) != '.') {
                d.set(left + x, y, colorOf(line.charAt(x)));
            }
        }
    }

    private static int colorOf(char pixel) {
        switch (pixel) {
            case 'd': return 0xB98552FF; // pelo do cervo
            case 'D': return 0x8E6038FF; // pelo na sombra
            case 'l': return 0xDDBE92FF; // barriga
            case 'o': return 0xCF9C6BFF; // orelha
            case 'w': return 0xF4EFE2FF; // rabo e pintas
            case 'a': return 0xE8D9B5FF; // galhada
            case 'g': return 0x8D929EFF; // pelo do lobo
            case 'G': return 0x60646FFF;
            case 'k': return 0x3E414AFF;
            case 'b': return 0x4A3426FF; // casco
            case 'e': return 0x15121CFF; // olho e focinho
            case 'r': return 0xC0392FFF;
            default: throw new IllegalArgumentException("pixel sem cor: " + pixel);
        }
    }
}
