package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.creature.Species;

/**
 * As construções das vilas, montadas por conta, em cor de coisa de verdade.
 * Cada povo tem as suas: os orelhudos, madeira alta e telhado em ponta; os
 * chifrudos, pedra baixa, couro e chifres na cumeeira. Quem vê só o contorno
 * já sabe de quem é. A cor do reino fica nos panos: a bandeira, a cortina da
 * porta e a faixa do beiral.
 *
 * <p>Cada construção são dois desenhos do mesmo tamanho: o corpo, e os panos
 * em cinza, para pintar com a cor do reino. A luz vem do alto, à esquerda.
 */
final class HouseArt {

    /** Aparências da mesma casa, para a rua não ser um carimbo só. */
    static final int VARIANTS = 4;
    static final int STAGES = 3;

    private static final int[] THATCH = {0x6E5426FF, 0x957438FF, 0xB8934CFF, 0xD6B567FF, 0xEBD18CFF};
    private static final int[] PLANK = {0x3F2A1CFF, 0x5B3E28FF, 0x775336FF, 0x946A45FF, 0xB08558FF};
    private static final int[] CLAY = {0x54271FFF, 0x7A3A2AFF, 0x9C5038FF, 0xB96A49FF, 0xD28A63FF};
    private static final int[] SLATE = {0x2C3442FF, 0x414C5CFF, 0x586677FF, 0x738292FF, 0x95A2AEFF};
    private static final int[] WOOD = {0x3E2B1DFF, 0x5E422BFF, 0x7E5B3AFF, 0x9C754CFF, 0xB98F61FF};
    private static final int[] PLASTER = {0x7C6A52FF, 0xA58F70FF, 0xC9B491FF, 0xDFCCA9FF, 0xEEDFC2FF};
    private static final int[] STONE = {0x4B4A50FF, 0x6B696CFF, 0x8B8887FF, 0xA8A49FFF, 0xC5C0B7FF};
    private static final int[] MOSS = {0x2B4430FF, 0x3F6140FF, 0x577F4EFF, 0x779E5FFF, 0x9DBE78FF};
    private static final int[] TIMBER = {0x553A22FF, 0x7A5532FF, 0x9D7244FF, 0xBC8F5AFF, 0xD6AE78FF};
    private static final int[] LEAVES = {0x3D5A2EFF, 0x56793CFF, 0x73974CFF, 0x93B462FF, 0xB6CE80FF};
    private static final int HORN = 0xF1E6C8FF;
    private static final int HORN_SHADE = 0xBCA987FF;
    private static final int[][] HIDES = {
            {0x7D5E3DFF, 0xA07A50FF, 0xC09A69FF, 0xD6B587FF, 0xE8CDA4FF},
            {0x5F4029FF, 0x7E573AFF, 0x9B7050FF, 0xB38867FF, 0xC9A384FF},
            {0x85765BFF, 0xAA9A79FF, 0xCBBC98FF, 0xDFD2B2FF, 0xF0E6CBFF},
    };
    private static final int DOOR = 0x2A1C15FF;
    private static final int GLASS = 0xF3CF7AFF;
    private static final int GLASS_DARK = 0xB98A3CFF;
    private static final int POLE = 0x5B4632FF;
    private static final int CLOTH = 0xFFFFFFFF;
    private static final int CLOTH_SHADE = 0xB8B8B8FF;

    final Drawing body;
    final Drawing cloth;

    /** Espaço à direita para a sombra. */
    private static final int SHADE = 7;

    private HouseArt(int width, int height) {
        body = new Drawing(width + SHADE, height, width / 2, height - 2);
        cloth = new Drawing(width + SHADE, height, width / 2, height - 2);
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

    /** @param stage 0, tenda; 1, casa; 2, casa grande */
    static HouseArt house(Species people, int stage, int variant) {
        boolean eared = people == Species.EARED;
        if (stage == 0) {
            return tent(13 + variant % 2 * 2, 10 + variant / 2, eared ? LEAVES : HIDES[variant % HIDES.length], false);
        }
        return eared ? steepHouse(stage, variant) : stage == 1 ? lowHouse(variant) : stoneHouse(variant);
    }

    /** Dos orelhudos: estreita, de tábua, com o telhado em ponta e as vigas cruzadas em cima. */
    private static HouseArt steepHouse(int stage, int variant) {
        int wide = 11 + variant % 2 * 2 + (stage - 1) * 2;
        int roof = 10 + stage + variant / 2;
        int wall = stage == 1 ? 5 : 11;
        HouseArt h = new HouseArt(wide + 3, roof + wall + 6);
        int base = h.body.height - 2;
        int middle = 1 + wide / 2;
        h.wall(2, base - wall + 1, wide - 2, wall, TIMBER, 1);
        if (stage == 2) { // o andar de cima passa um pouco do de baixo
            h.beam(1, base - 5, wide);
            h.window(middle - 4, base - 8);
            h.window(middle + 3, base - 8);
        }
        h.steepRoof(1, base - wall - roof + 1, wide, roof, variant % 3 == 0 ? THATCH : variant == 1 ? MOSS : PLANK);
        h.window(middle - 1, base - wall - roof / 3 + 1);
        h.door(middle - 1, base, 3, 4);
        h.pennant(middle + 1, base - wall - roof - 1);
        return h.withShadow(wide, base, wall);
    }

    /** Dos chifrudos: larga e baixa, pé de pedra, telhado de couro e um par de chifres. */
    private static HouseArt lowHouse(int variant) {
        int wide = 15 + variant % 2 * 2;
        int roof = 5 + variant / 2;
        int wall = 6;
        HouseArt h = new HouseArt(wide + 3, roof + wall + 8);
        int base = h.body.height - 2;
        h.wall(2, base - wall + 1, wide - 2, wall, WOOD, 1);
        h.wall(2, base - 1, wide - 2, 2, STONE, 3);
        h.roof(1, base - wall - roof + 1, wide, roof, HIDES[(variant + 1) % HIDES.length], 3);
        h.horns(1 + wide / 2, base - wall - roof, 3);
        h.door(variant % 2 == 0 ? wide / 2 : 4, base, 3, 5);
        h.pennant(2, base - wall - roof - 1);
        return h.withShadow(wide, base, wall + 2);
    }

    /** Pedra sobre pedra: ou uma cúpula, ou uma torre baixa com ameias. */
    private static HouseArt stoneHouse(int variant) {
        int wide = 17;
        int tall = variant % 2 == 0 ? 12 : 11;
        HouseArt h = new HouseArt(wide + 3, tall + 9);
        int base = h.body.height - 2;
        int middle = 1 + wide / 2;
        if (variant % 2 == 0) {
            h.dome(middle, base, wide / 2, tall);
            h.horns(middle, base - tall, 3);
        } else {
            h.wall(2, base - tall + 1, wide - 2, tall, STONE, 3);
            h.battlement(1, base - tall - 1, wide);
            h.roof(middle - 4, base - 7, 9, 3, variant == 1 ? CLAY : HIDES[1], 1);
        }
        h.door(middle - 1, base, 3, 5);
        h.window(middle - 6, base - 5);
        h.window(middle + 5, base - 5);
        h.pennant(3, base - tall - 1);
        return h.withShadow(wide, base, tall - 2);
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
    static HouseArt hall(Species people, int which) {
        if (people == Species.EARED) {
            return which == CASTLE ? woodenCastle() : which == 2 ? spiredHall() : which == 1 ? gabledHall()
                    : tent(23, 17, LEAVES, true);
        }
        return which == CASTLE ? castle() : which == 2 ? stoneHall() : which == 1 ? longhouse()
                : tent(23, 17, HIDES[0], true);
    }

    /** Três pontas juntas, a do meio mais alta. */
    private static HouseArt gabledHall() {
        HouseArt h = new HouseArt(30, 34);
        int base = h.body.height - 2;
        int middle = 15;
        for (int side = -1; side <= 1; side += 2) {
            int left = middle + side * 8 - 5;
            h.wall(left + 1, base - 6, 9, 7, TIMBER, 1);
            h.steepRoof(left, base - 16, 11, 10, MOSS);
            h.window(left + 5, base - 4);
        }
        h.wall(middle - 6, base - 8, 12, 9, TIMBER, 1);
        h.steepRoof(middle - 7, base - 23, 15, 15, THATCH);
        h.window(middle - 1, base - 13);
        h.door(middle - 2, base, 4, 6);
        h.band(middle - 6, base - 8, 12);
        h.flag(middle + 1, base - 31, 9, 6);
        return h.withShadow(27, base, 11);
    }

    /** O salão alto de madeira, com duas torres finas. */
    private static HouseArt spiredHall() {
        HouseArt h = new HouseArt(32, 42);
        int base = h.body.height - 2;
        int middle = 16;
        h.spire(4, base, 7, 13, MOSS);
        h.spire(22, base, 7, 13, MOSS);
        h.wall(middle - 7, base - 13, 14, 14, TIMBER, 1);
        h.beam(middle - 8, base - 7, 16);
        h.steepRoof(middle - 8, base - 31, 17, 18, THATCH);
        h.window(middle - 5, base - 11);
        h.window(middle + 3, base - 11);
        h.window(middle - 1, base - 19);
        h.door(middle - 2, base, 4, 6);
        h.band(middle - 7, base - 13, 14);
        h.flag(middle + 1, base - 39, 9, 6);
        return h.withShadow(28, base, 14);
    }

    /** O castelo dos orelhudos: paliçada, quatro torres em ponta e o salão no meio. */
    private static HouseArt woodenCastle() {
        int wide = 40;
        HouseArt h = new HouseArt(wide, 48);
        int base = h.body.height - 2;
        int middle = wide / 2;
        h.spire(9, base - 4, 7, 20, MOSS);
        h.spire(wide - 17, base - 4, 7, 20, MOSS);
        h.wall(middle - 6, base - 22, 12, 20, TIMBER, 1);
        h.beam(middle - 7, base - 14, 14);
        h.steepRoof(middle - 7, base - 38, 15, 16, THATCH);
        h.window(middle - 1, base - 26);
        h.window(middle - 4, base - 19);
        h.window(middle + 2, base - 19);
        h.wall(8, base - 8, wide - 17, 9, WOOD, 1);
        for (int x = 8; x < wide - 9; x += 3) { // as pontas da paliçada
            h.body.set(x, base - 9, WOOD[4]);
            h.body.set(x + 1, base - 9, WOOD[3]);
            h.body.set(x, base - 10, WOOD[4]);
        }
        h.spire(1, base, 8, 15, MOSS);
        h.spire(wide - 10, base, 8, 15, MOSS);
        h.door(middle - 2, base, 5, 7);
        h.banner(12, base - 7, 3, 6);
        h.banner(wide - 16, base - 7, 3, 6);
        h.flag(middle + 1, base - 46, 8, 5);
        return h.withShadow(wide - 3, base, 16);
    }

    /** Couro esticado em varas cruzadas, com a abertura no meio: o que se leva nas costas. */
    private static HouseArt tent(int wide, int tall, int[] hide, boolean chief) {
        HouseArt h = new HouseArt(wide + 3, tall + (chief ? 10 : 6));
        int base = h.body.height - 2;
        int middle = 1 + wide / 2;
        for (int y = 0; y < tall; y++) {
            float half = (y + 1) * wide / 2f / tall;
            for (int x = -(int) half; x <= (int) half; x++) {
                int tone = x < -half * 0.45f ? 3 : x < half * 0.3f ? 2 : 1;
                if (x == -(int) half) {
                    tone = 4;
                } else if ((x + 40) % 5 == 0 || y == tall - 1) {
                    tone--; // costura do couro
                }
                h.body.set(middle + x, base - tall + 1 + y, hide[Math.max(0, tone)]);
            }
        }
        for (int k = 0; k < 3; k++) { // as pontas das varas
            h.body.set(middle - 1 - k, base - tall - k, POLE);
            h.body.set(middle + 1 + k, base - tall - k, POLE);
        }
        int door = tall * 2 / 3;
        for (int y = 0; y < door; y++) {
            int half = (door - y) * wide / 8 / door;
            for (int x = -half; x <= half; x++) {
                h.body.set(middle + x, base - y, DOOR);
            }
        }
        if (hide != LEAVES) {
            h.horns(middle, base - tall, chief ? 4 : 3);
        }
        if (chief) {
            h.band(middle - wide / 4, base - tall / 2, wide / 2);
            h.flag(middle, base - tall - 7, 9, 6);
        } else {
            h.pennant(middle + 1, base - tall - 2);
        }
        return h.withShadow(1 + wide - 1, base, tall / 3);
    }

    /** Casa comprida de madeira e couro, com pé de pedra e pórtico na frente. */
    private static HouseArt longhouse() {
        HouseArt h = new HouseArt(30, 30);
        int base = h.body.height - 2;
        int middle = 15;
        int wide = 24;
        int left = middle - wide / 2;
        h.wall(left + 1, base - 7, wide - 2, 8, WOOD, 1);
        h.wall(left + 1, base - 2, wide - 2, 3, STONE, 3);
        h.chimney(left + wide - 6, base - 19, 6);
        h.roof(left, base - 16, wide, 9, HIDES[1], 4);
        h.horns(left + 5, base - 16, 4);
        h.horns(left + wide - 6, base - 16, 4);
        h.window(left + 3, base - 4);
        h.window(left + wide - 5, base - 4);
        h.wall(middle - 5, base - 7, 10, 8, STONE, 3);
        h.roof(middle - 6, base - 13, 12, 6, HIDES[0], 4);
        h.door(middle - 2, base, 4, 6);
        h.band(middle - 5, base - 7, 10);
        h.flag(middle, base - 27, 9, 6);
        return h.withShadow(left + wide - 1, base, 11);
    }

    /** Casa da vila: pedra, telhado de ardósia e uma torre com a bandeira. */
    private static HouseArt stoneHall() {
        HouseArt h = new HouseArt(30, 36);
        int base = h.body.height - 2;
        h.wall(3, base - 8, 23, 9, STONE, 3);
        h.roof(2, base - 18, 25, 10, SLATE, 4);
        h.window(5, base - 5);
        h.window(9, base - 5);
        h.window(23, base - 5);
        h.wall(13, base - 20, 8, 21, STONE, 3);
        h.roof(12, base - 27, 10, 8, SLATE, 4);
        h.window(16, base - 15);
        h.door(15, base, 4, 6);
        h.band(13, base - 8, 8);
        h.horns(7, base - 18, 4);
        h.flag(17, base - 34, 8, 5);
        return h.withShadow(26, base, 13);
    }

    private static HouseArt castle() {
        int wide = 36;
        HouseArt h = new HouseArt(wide, 38);
        int base = h.body.height - 2;
        int middle = wide / 2;
        h.tower(2, base, 9, 22);
        h.tower(wide - 12, base, 9, 22);
        h.wall(9, base - 12, wide - 19, 13, STONE, 2);
        h.battlement(9, base - 14, wide - 19);
        h.tower(middle - 6, base - 8, 11, 18);
        h.door(middle - 2, base, 5, 8);
        h.window(middle - 1, base - 17);
        h.window(6, base - 13);
        h.window(wide - 8, base - 13);
        h.banner(12, base - 10, 3, 7);
        h.banner(wide - 16, base - 10, 3, 7);
        h.horns(6, base - 24, 4);
        h.horns(wide - 8, base - 24, 4);
        h.flag(middle, base - 36, 8, 5);
        return h.withShadow(wide - 2, base, 20);
    }

    // -------------------------------------------------------------- pedaços

    /** Telhado que sobe até a ponta, com a cumeeira de viga cruzada. */
    private void steepRoof(int left, int top, int width, int height, int[] ramp) {
        roof(left, top, width, height, ramp, width / 2);
        int middle = left + width / 2;
        for (int k = 0; k < 2; k++) {
            body.set(middle - 1 - k, top - 1 - k, POLE);
            body.set(middle + 1 + k, top - 1 - k, POLE);
        }
        body.set(middle, top, POLE);
    }

    /** Uma torre fina de madeira, com o telhado em ponta. */
    private void spire(int left, int base, int width, int height, int[] ramp) {
        wall(left, base - height + 1, width, height, TIMBER, 1);
        steepRoof(left - 1, base - height - width - 2, width + 2, width + 3, ramp);
        window(left + width / 2 - 1, base - height + 5);
    }

    private void beam(int left, int y, int width) {
        for (int x = 0; x < width; x++) {
            body.set(left + x, y, TIMBER[4]);
            body.set(left + x, y + 1, TIMBER[0]);
        }
    }

    /** Dois chifres que se abrem para cima, com o pé em (middle, y). */
    private void horns(int middle, int y, int reach) {
        for (int side = -1; side <= 1; side += 2) {
            body.set(middle + side, y, HORN_SHADE);
            body.set(middle + side * 2, y, HORN);
            for (int k = 1; k < reach; k++) {
                body.set(middle + side * 3, y - k, HORN);
            }
        }
    }

    private void dome(int middle, int base, int half, int height) {
        for (int y = 0; y < height; y++) {
            float up = y / (float) height;
            int reach = Math.round(half * (float) Math.sqrt(1f - up * up));
            for (int x = -reach; x <= reach; x++) {
                int tone = x == -reach || y == height - 1 ? 4 : x < -reach / 3 ? 3 : x < reach / 2 ? 2 : 1;
                if (y % 3 == 0 || (x + y / 3 * 2 + 60) % 5 == 0) {
                    tone--; // a junta entre as pedras
                }
                body.set(middle + x, base - y, STONE[Math.max(0, tone)]);
            }
        }
    }

    private void wall(int left, int top, int width, int height, int[] ramp, int texture) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int tone = x == 0 ? 3 : x >= width - 2 ? 1 : 2;
                if (y == 0) {
                    tone--; // sombra do beiral
                }
                boolean joint = texture == 1 ? x % 3 == 2 : texture == 3 && y % 2 == 1 && (x + y / 2 * 2) % 4 == 0;
                if (joint || y == height - 1) {
                    tone--;
                }
                body.set(left + x, top + y, ramp[Math.max(0, tone)]);
            }
        }
        if (texture == 2) { // viga aparente
            for (int y = 0; y < height; y++) {
                body.set(left, top + y, WOOD[1]);
                body.set(left + width - 1, top + y, WOOD[0]);
            }
        }
    }

    /** Duas águas vistas de frente: a cumeeira em cima, o beiral embaixo. */
    private void roof(int left, int top, int width, int height, int[] ramp, int slant) {
        for (int y = 0; y < height; y++) {
            int in = Math.round(slant * (1f - y / (height - 1f)));
            for (int x = in; x < width - in; x++) {
                int tone = y == 0 ? 4 : y < height / 2 ? 3 : 2;
                if (x > width * 0.72f) {
                    tone--;
                }
                if (x == in && y > 0) {
                    tone = 4;
                }
                // Fiadas de telha, com a junta deslocada.
                if (y % 2 == 0 && y > 0 && (x + (y / 2 % 2) * 2) % 4 == 0 || y == height - 1 || x == width - in - 1) {
                    tone--;
                }
                if (y == height - 1) {
                    tone = x > width * 0.6f ? 0 : 1;
                }
                body.set(left + x, top + y, ramp[Math.max(0, tone)]);
            }
        }
    }

    private void chimney(int left, int top, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < 3; x++) {
                body.set(left + x, top + y, STONE[y == 0 ? 0 : x == 0 ? 3 : x == 1 ? 2 : 1]);
            }
        }
    }

    private void door(int left, int base, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                body.set(left + x, base - y, DOOR);
            }
        }
    }

    private void window(int left, int top) {
        body.set(left, top, GLASS);
        body.set(left + 1, top, GLASS);
        body.set(left, top + 1, GLASS_DARK);
        body.set(left + 1, top + 1, GLASS_DARK);
    }

    private void battlement(int left, int top, int width) {
        for (int x = 0; x < width; x++) {
            body.set(left + x, top + 1, STONE[3]);
            if (x % 3 != 2) {
                body.set(left + x, top, STONE[4]);
            }
        }
    }

    private void tower(int left, int base, int width, int height) {
        wall(left, base - height + 1, width, height, STONE, 3);
        battlement(left - 1, base - height - 1, width + 2);
        for (int x = -1; x <= width; x++) {
            body.set(left + x, base - height + 1, STONE[1]);
        }
    }

    // ----------------------------------------------------------------- panos

    private void sew(int x, int y, boolean shade) {
        cloth.set(x, y, shade ? CLOTH_SHADE : CLOTH);
    }

    private void pennant(int x, int top) {
        for (int y = 0; y < 5; y++) {
            body.set(x, top - 1 + y, POLE);
        }
        for (int y = 0; y < 3; y++) {
            for (int i = 1; i <= 4 - y; i++) {
                sew(x + i, top - 1 + y, y == 2);
            }
        }
    }

    private void flag(int x, int top, int width, int height) {
        for (int y = 0; y < height + 6; y++) {
            body.set(x, top + y, POLE);
        }
        for (int y = 0; y < height; y++) {
            for (int i = 1; i <= width - (y % 2); i++) {
                sew(x + i, top + y + (i > width / 2 ? 1 : 0), y >= height - 2 || i == width / 2);
            }
        }
    }

    private void banner(int left, int top, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (y < height - 1 || x != width / 2) {
                    sew(left + x, top + y, x == width - 1);
                }
            }
        }
    }

    private void band(int left, int top, int width) {
        for (int x = 0; x < width; x++) {
            sew(left + x, top, false);
            if (x % 2 == 0) {
                sew(left + x, top + 1, true);
            }
        }
    }
}
