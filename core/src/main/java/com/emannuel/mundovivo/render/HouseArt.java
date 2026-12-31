package com.emannuel.mundovivo.render;

/**
 * As construções das vilas, montadas por conta: telhado de palha, tábua,
 * barro ou ardósia, e couro nas tendas, em cor de coisa de verdade. A cor do reino fica só nos
 * panos: a bandeira, a cortina da porta e a faixa do beiral.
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

    /** @param stage 0, tenda; 1, madeira; 2, pedra */
    static HouseArt house(int stage, int variant) {
        if (stage == 0) {
            return tent(13 + variant % 2 * 2, 10 + variant / 2, HIDES[variant % HIDES.length], false);
        }
        int wide = 13 + stage + variant % 2 * 2;
        int roof = 7 + stage / 2 + variant / 2;
        int wall = 5 + (stage + 1) / 2;
        HouseArt h = new HouseArt(wide + 3, roof + wall + 6);
        int base = h.body.height - 2;
        int left = 1;
        int[] tiles = stage == 1 ? (variant % 3 == 0 ? THATCH : PLANK)
                : variant % 3 == 2 ? SLATE : CLAY;
        int[] walls = stage == 1 ? (variant % 2 == 0 ? WOOD : PLASTER) : (variant == 1 ? PLASTER : STONE);
        h.wall(left + 1, base - wall + 1, wide - 2, wall, walls, stage + 1);
        h.chimney(left + wide - 4, base - wall - roof - 1, 5);
        h.roof(left, base - wall - roof + 1, wide, roof, tiles, 2 + stage / 2);
        int door = variant % 2 == 0 ? left + wide / 2 - 1 : left + 3;
        h.door(door, base, 3, Math.min(5, wall));
        for (int x = left + 3; x < left + wide - 4; x += 4) {
            if (Math.abs(x - door) >= 3) {
                h.window(x, base - wall + 3);
            }
        }
        h.pennant(left + 1, base - wall - roof - 1);
        return h.withShadow(left + wide - 1, base, wall + 3);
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
    static HouseArt hall(int which) {
        return which == CASTLE ? castle() : which == 2 ? stoneHall() : which == 1 ? longhouse()
                : tent(23, 17, HIDES[0], true);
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
        if (chief) {
            h.band(middle - wide / 4, base - tall / 2, wide / 2);
            h.flag(middle, base - tall - 7, 9, 6);
        } else {
            h.pennant(middle + 1, base - tall - 2);
        }
        return h.withShadow(1 + wide - 1, base, tall / 3);
    }

    /** Casa comprida de madeira, com pórtico na frente. */
    private static HouseArt longhouse() {
        HouseArt h = new HouseArt(30, 30);
        int base = h.body.height - 2;
        int middle = 15;
        int wide = 24;
        int left = middle - wide / 2;
        h.wall(left + 1, base - 7, wide - 2, 8, PLASTER, 2);
        h.chimney(left + wide - 6, base - 21, 6);
        h.roof(left, base - 18, wide, 11, PLANK, 4);
        h.window(left + 3, base - 4);
        h.window(left + wide - 5, base - 4);
        h.wall(middle - 5, base - 7, 10, 8, WOOD, 1);
        h.roof(middle - 6, base - 13, 12, 6, PLANK, 4);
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
        h.flag(middle, base - 36, 8, 5);
        return h.withShadow(wide - 2, base, 20);
    }

    // -------------------------------------------------------------- pedaços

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
