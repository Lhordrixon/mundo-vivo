package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.creature.Species;

/**
 * As construções das vilas. As casas e os salões de cada povo vêm do ateliê
 * ({@code tools/arte/casas.py}); a ruína é a própria casa, quebrada aqui. Quem vê só o
 * contorno já sabe de que povo é. A cor do reino fica nos panos: a bandeira,
 * a cortina da porta e a faixa do beiral.
 */
final class HouseArt {

    /** Aparências da mesma casa, para a rua não ser um carimbo só. */
    static final int VARIANTS = 2;
    static final int STAGES = 3;

    private static final int[] WOOD = {0x3E2B1DFF, 0x5E422BFF, 0x7E5B3AFF, 0x9C754CFF, 0xB98F61FF};
    private static final int[] STONE = {0x4B4A50FF, 0x6B696CFF, 0x8B8887FF, 0xA8A49FFF, 0xC5C0B7FF};

    /** Espaço à direita para a sombra. */
    private static final int SHADE = 7;

    private HouseArt() {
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

    /**
     * A casa de antes, caída: um canto da parede em pé, o outro no chão, e o
     * telhado dela, partido, escorregado para a frente. Quem viu a casa a
     * reconhece.
     *
     * @param old se o mato já tomou conta
     */
    static Drawing fallen(Species people, int stage, int variant, boolean old) {
        SpriteBook.Page page = SpriteBook.get().page("casa/" + CreatureSprites.NAMES[people.ordinal()] + "/" + stage + "/" + variant);
        Drawing house = page.body;
        int top = 0;
        while (top < house.footY && isBlankRow(house, top)) {
            top++;
        }
        int base = house.footY;
        int tall = base - top;
        int eave = base - Math.round(tall * 0.42f);
        Drawing ruin = new Drawing(house.width + SHADE, house.height, house.footX, house.footY);
        for (int x = 0; x < house.width; x++) {
            // Da esquerda, quase inteira, à direita, só o rodapé; o corte é serrilhado.
            float part = Math.min(1f, Math.max(0.14f, 1.5f - 1.7f * x / house.width));
            int stands = Math.round((base - eave) * (old ? 0.6f * part : part)) + (x * 7 + variant * 3) % 3 - 1;
            for (int y = Math.max(0, base - stands); y < house.height; y++) {
                ruin.set(x, y, dim(page.cloth != null && page.cloth.at(x, y) != 0 ? 0x8C4A3EFF : house.at(x, y), 0.9f));
            }
        }
        // O telhado: o que havia do beiral para cima, achatado e de banda, com buracos.
        for (int y = top; y < eave; y++) {
            for (int x = 0; x < house.width; x++) {
                int color = page.cloth != null && page.cloth.at(x, y) != 0 ? 0x8C4A3EFF : house.at(x, y);
                boolean hole = ((x * 5 + y * 3 + variant) % 11 < 2 || old && (x + y * 2) % 5 < 2) && (x / 2 + y / 2) % 2 == 0;
                if (color == 0 || (color & 0xFF) < 0xFF || hole) {
                    continue;
                }
                int toX = Math.round(house.width * 0.24f + x * 0.78f);
                int toY = Math.round(base + 1 - (eave - y) * 0.62f - (house.width - x) * 0.14f);
                ruin.set(toX, toY, dim(color, 0.9f));
            }
        }
        // As vigas que ficaram espetadas, e o entulho em volta.
        for (int i = 0; i < 9; i++) {
            ruin.set(house.footX + 1 + i / 2, base - 6 - i, WOOD[2]);
            ruin.set(house.footX + 2 + i / 2, base - 6 - i, WOOD[1]);
            ruin.set(house.footX + 7 + i, base - 2 - i / 2, WOOD[3]);
            ruin.set(house.footX + 7 + i, base - 1 - i / 2, WOOD[1]);
        }
        for (int i = 0; i < 9; i++) {
            int x = (i * 11 + variant * 5) % (house.width + 3);
            ruin.set(x, base + i % 2, i % 3 == 0 ? STONE[2] : WOOD[3]);
            ruin.set(x + 1, base + i % 2, i % 3 == 0 ? STONE[1] : WOOD[1]);
        }
        for (int i = 0; old && i < 22; i++) { // o mato
            int x = (i * 7 + variant) % house.width;
            ruin.set(x, base - i % 5, i % 2 == 0 ? 0x5D8B45FF : 0x7FA54FFF);
        }
        ruin.addHalo(0x1D1726FF);
        return ruin;
    }

    private static boolean isBlankRow(Drawing drawing, int y) {
        for (int x = 0; x < drawing.width; x++) {
            if (drawing.at(x, y) != 0) {
                return false;
            }
        }
        return true;
    }

    private static int dim(int color, float by) {
        return color == 0 ? 0 : (int) ((color >>> 24) * by) << 24 | (int) ((color >>> 16 & 0xFF) * by) << 16
                | (int) ((color >>> 8 & 0xFF) * by) << 8 | color & 0xFF;
    }

    /** Os prédios principais: um por fase, e o castelo, que é só da capital. */
    static final int HALLS = STAGES + 1;
    static final int CASTLE = STAGES;

    /** O prédio principal: o que se vê primeiro ao olhar a vila. */
    static SpriteBook.Page hall(Species people, int which) {
        return grounded("salao/" + CreatureSprites.NAMES[people.ordinal()] + "/" + which);
    }
}
