package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.creature.Species;

/**
 * As construções das vilas. As casas e os salões de cada povo vêm do ateliê
 * ({@code tools/arte/casas.py}); as ruínas são montadas aqui. Quem vê só o
 * contorno já sabe de que povo é. A cor do reino fica nos panos: a bandeira,
 * a cortina da porta e a faixa do beiral.
 */
final class HouseArt {

    /** Aparências da mesma casa, para a rua não ser um carimbo só. */
    static final int VARIANTS = 2;
    static final int STAGES = 3;

    private static final int[] WOOD = {0x3E2B1DFF, 0x5E422BFF, 0x7E5B3AFF, 0x9C754CFF, 0xB98F61FF};
    private static final int[] STONE = {0x4B4A50FF, 0x6B696CFF, 0x8B8887FF, 0xA8A49FFF, 0xC5C0B7FF};

    final Drawing body;

    /** Espaço à direita para a sombra. */
    private static final int SHADE = 7;

    private HouseArt(int width, int height) {
        body = new Drawing(width + SHADE, height, width / 2, height - 2);
    }

    /** A sombra cai para a direita, mais comprida no chão. */
    private HouseArt withShadow(int right, int base, int tall) {
        for (int i = 0; i < tall; i++) {
            int reach = Math.max(1, SHADE - 1 - i * (SHADE - 1) / tall);
            for (int x = 0; x < reach; x++) {
                if (body.at(right + x, base - i) == 0) {
                    body.set(right + x, base - i, 0x10141A50);
                }
            }
        }
        return this;
    }

    /** @param stage 0, o abrigo de quem chega; 1, casa; 2, casa grande */
    static SpriteBook.Page house(Species people, int stage, int variant) {
        return grounded("casa/" + CreatureSprites.NAMES[people.ordinal()] + "/" + stage + "/" + variant);
    }

    /** O desenho do ateliê com a sombra que ele faz no chão, à direita. */
    private static SpriteBook.Page grounded(String name) {
        SpriteBook.Page page = SpriteBook.get().page(name);
        return new SpriteBook.Page(shaded(page.body, page.body), page.cloth == null ? null : shaded(page.cloth, null));
    }

    private static Drawing shaded(Drawing drawing, Drawing solid) {
        Drawing wide = new Drawing(drawing.width + SHADE, drawing.height, drawing.footX, drawing.footY);
        int tall = Math.min(16, drawing.height / 2);
        for (int y = 0; y < drawing.height; y++) {
            int right = -1;
            for (int x = 0; x < drawing.width; x++) {
                wide.set(x, y, drawing.at(x, y));
                right = drawing.at(x, y) != 0 ? x : right;
            }
            int up = drawing.height - 1 - y;
            for (int x = 1; solid != null && up < tall && x < SHADE - up * (SHADE - 1) / tall; x++) {
                wide.set(right + x, y, 0x1D172658);
            }
        }
        return wide;
    }

    /** O que sobra de uma casa: desenhos por material, aparência e tempo. */
    static final int RUINS = 2 * 2 * 2;

    /**
     * Paredes quebradas e entulho, sem telhado.
     *
     * @param which de 0 a {@link #RUINS} menos um: material, aparência e, no
     *              fim, se o mato já tomou conta
     */
    static Drawing ruin(int which) {
        boolean stone = which / 4 == 1;
        int look = which / 2 % 2;
        boolean old = which % 2 == 1;
        int[] ramp = stone ? STONE : WOOD;
        int wide = stone ? 17 : 15;
        HouseArt h = new HouseArt(wide + 3, 14);
        int base = h.body.height - 2;
        for (int x = 0; x < wide; x++) {
            int side = look == 0 ? x : wide - 1 - x;
            int tall = side < 3 ? 9 : side < 6 ? 6 - side / 2 : side > wide - 3 ? 6 : 1 + (side * 7 + look) % 3;
            tall = old ? (tall + 1) / 2 : tall;
            for (int y = 0; y < tall; y++) {
                int tone = x == 0 ? 3 : y == tall - 1 ? 4 : 2 - (x + y / 2 * 2) % 4 / 3;
                h.body.set(1 + x, base - y, ramp[Math.max(0, stone ? tone : tone - 1)]);
            }
        }
        for (int i = 0; i < 16; i++) { // o entulho, e a viga caída
            int x = 1 + (i * 5 + look * 3) % wide;
            h.body.set(x, base + 1 - i % 3, ramp[1 + i % 3]);
            if (i < 8) {
                h.body.set(4 + i + look, base - 2 - i / 2, WOOD[old ? 1 : 0]);
            }
        }
        for (int i = 0; old && i < 14; i++) { // o mato
            int x = 1 + (i * 7 + look) % wide;
            h.body.set(x, base + 1 - i % 4, i % 2 == 0 ? 0x5D8B45FF : 0x7FA54FFF);
        }
        return h.withShadow(wide, base, old ? 2 : 4).body;
    }

    /** Os prédios principais: um por fase, e o castelo, que é só da capital. */
    static final int HALLS = STAGES + 1;
    static final int CASTLE = STAGES;

    /** O prédio principal: o que se vê primeiro ao olhar a vila. */
    static SpriteBook.Page hall(Species people, int which) {
        return grounded("salao/" + CreatureSprites.NAMES[people.ordinal()] + "/" + which);
    }
}
