package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.faction.Works;

/**
 * Os desenhos do trabalho: a fogueira, o depósito com o que há nele, a
 * lavoura, o moinho, o andaime, as ferramentas, a carga e os balões.
 *
 * <p>Como o resto da arte, tudo é desenhado aqui mesmo. Letra por letra
 * quando é pequeno; por conta quando se repete ou gira.
 */
final class WorkArt {

    private static final int HALO = 0x1E161C78;
    private static final int OUTLINE = 0x1E161CB0;

    private WorkArt() {
    }

    // --------------------------------------------------------------- fogueira

    static final int FLAMES = 4;

    private static final String[][] FLAME = {
            {"...y....", "..yy.o..", "..yoyo..", ".oyyyoo.", ".oYYyyo.", "..oYYo.."},
            {"....y...", "..o.yy..", "..oyyo..", ".ooyyyo.", ".oyYYyo.", "..oYYo.."},
            {"..y.....", "..yy....", ".oyyoy..", ".oyyyyo.", ".oyYYyo.", "..oYYo.."},
            {"....o...", "...yo...", "..oyyo..", ".oyyyyo.", ".oYYyyo.", "..oYYo.."},
    };

    /** A roda de pedras com a lenha, ou só cinza quando o fogo apagou. */
    static Drawing hearth(boolean lit) {
        String[] art = lit ? new String[] {
                "..........",
                ".q.wWWw.q.",
                "qQwWwwWwQq",
                ".qQ.qQ.qQ.",
        } : new String[] {
                "..........",
                ".q.zzzz.q.",
                "qQzzwzzzQq",
                ".qQ.qQ.qQ.",
        };
        return letters(art, 5, 2, HALO);
    }

    static Drawing flame(int frame) {
        return letters(FLAME[frame], 4, 6, 0);
    }

    /** As labaredas de um incêndio, do tamanho de um arbusto. */
    private static final String[][] BLAZE = {
            {"......o.....", ".....oo.....", "..o..oyo....", ".oo.oyyo..o.", ".oyooyyoo.o.", "ooyyyyyyooo.",
             "oyyyyYYyyyoo", "oyyYYYYYyyyo", ".oyYYYYYYyo.", "..oyYYYYyo.."},
            {".....o......", "....oo...o..", "....oyo..o..", ".o.oyyo.oo..", ".oooyyyooyo.", ".oyyyyyyyyo.",
             "ooyyYYYyyyoo", "oyyYYYYYYyyo", ".oyYYYYYYyo.", "..oyYYYYyo.."},
            {"...o........", "...oo....o..", "..oyo...oo..", "..oyyo.oyo..", "o.oyyyooyyo.", "ooyyyyyyyyo.",
             "oyyyYYYyyyoo", "oyyYYYYYYyyo", ".oyYYYYYYyo.", "..oyYYYYyo.."},
            {".......o....", "..o...oo....", "..oo..oyo...", ".oyo.oyyo...", ".oyyooyyyoo.", ".oyyyyyyyyo.",
             "ooyyyYYYyyoo", "oyyYYYYYyyyo", ".oyYYYYYYyo.", "..oyYYYYyo.."},
    };

    /** Beira vermelha, corpo laranja e só um fio amarelo no miolo: clara demais, parecia trigo ou copa de outono. */
    static Drawing blaze(int frame) {
        String[] art = new String[BLAZE[frame].length];
        for (int i = 0; i < art.length; i++) {
            art[i] = BLAZE[frame][i].replace('o', 'r').replace('y', 'o').replace('Y', 'y');
        }
        return letters(art, 6, 9, 0);
    }

    // --------------------------------------------------------------- depósito

    /** Quantas alturas tem cada pilha, além de nenhuma. */
    static final int HEAPS = 3;

    /** O estrado de tábuas, com um telheiro de palha atrás. */
    static Drawing store() {
        return letters(new String[] {
                "..aaaaaaaaaaaaaaaa...",
                ".aAaaAaaaAaaaAaaaAa..",
                "aaaaaaaaaaaaaaaaaaaa.",
                "BBBBBBBBBBBBBBBBBBBB.",
                ".w..................w",
                ".w..................w",
                ".w..................w",
                ".w..................w",
                ".w..................w",
                "wWwWwWwWwWwWwWwWwWwWw",
                "BBBBBBBBBBBBBBBBBBBBB",
        }, 10, 9, HALO);
    }

    /** Uma pilha do que se guarda, da menor à maior. */
    static Drawing heap(Works.Good good, int size) {
        String[][] art;
        switch (good) {
            case WOOD:
                art = new String[][] {
                        {"cwwwwW", "cwwwwW"},
                        {".cwwwW", "cwwwwW", "cwwwwW"},
                        {".cwwW.", ".cwwwW", "cwwwwW", "cwwwwW"}};
                break;
            case STONE:
                art = new String[][] {
                        {"qQ.qQ", "qQQqQ"},
                        {".qQ..", "qQqQQ", "qQQqQ"},
                        {".qQ..", "qQqQ.", "qQqQQ", "qQQqQ"}};
                break;
            case IRON:
                art = new String[][] {
                        {"mmmM"},
                        {".mmM.", "mmmmM"},
                        {".mmM.", "mmmmM", "mmmmM"}};
                break;
            default: // sacos de comida e feixes de grão
                art = new String[][] {
                        {".n..", "nNnN"},
                        {".n.n", "nNnN", "nNnN"},
                        {".yn.", "nNyN", "nNnN", "nNnN"}};
                break;
        }
        return letters(art[size - 1], 2, art[size - 1].length, HALO);
    }

    // ---------------------------------------------------------------- lavoura

    /** Terra nua, broto, verde, alta e madura. */
    static final int CROP_STAGES = 5;
    static final int CROP_VARIANTS = 2;

    /** De que lados a roça acaba, um bit para cada: oeste, leste, norte e sul. */
    static final int CROP_EDGES = 16;

    /** Na beira da roça a terra mexida acaba aos poucos, e não em linha de ladrilho. */
    private static boolean frayed(int x, int y, int size, int variant, int outside) {
        int dice = (x * 7 + y * 13 + variant * 5) % 5;
        int deep = dice < 2 ? 1 : dice == 4 ? 2 : 0;
        return (outside & 1) != 0 && x < deep || (outside & 2) != 0 && x >= size - deep
                || (outside & 4) != 0 && y < deep || (outside & 8) != 0 && y >= size - deep;
    }

    /** Um tile de lavoura: três sulcos, e a planta em cada um. */
    static Drawing crop(int stage, int variant, int outside) {
        int size = TerrainPainter.PIXELS;
        int rise = 3;
        Drawing d = new Drawing(size, size + rise, size / 2, size / 2 + rise);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int color = y % 3 == 2 ? 0x62452AFF : (x * 5 + y * 3 + variant * 7) % 11 == 0 ? 0x8C6A3FFF : 0x7A5835FF;
                if (!frayed(x, y, size, variant, outside)) {
                    d.set(x, y + rise, color);
                }
            }
        }
        for (int row = 0; row < 3 && stage > 0; row++) {
            int ground = rise + row * 3 + 1;
            for (int x = (row + variant) % 2; x < size; x += stage == 1 ? 2 : 1) {
                if (frayed(x, row * 3 + 1, size, variant, outside)) {
                    continue;
                }
                int tall = Math.min(stage, 4) - (x + row + variant) % 3 / 2;
                for (int k = 0; k < Math.max(1, tall); k++) {
                    boolean tip = k == Math.max(1, tall) - 1;
                    int color = stage == 4 ? (tip ? 0xF6DA74FF : k == 0 ? 0x9A7A2EFF : 0xD9AE43FF)
                            : stage == 3 ? (tip ? 0xBFCB62FF : 0x6F9440FF) : tip ? 0x8FC25AFF : 0x5E9440FF;
                    d.set(x, ground - k, color);
                }
            }
        }
        return d;
    }

    // ----------------------------------------------------------------- moinho

    static final int MILL_TURNS = 6;
    static final int MILL_HUB = 17;

    static Drawing mill() {
        Drawing d = new Drawing(20, 26, 8, 23);
        for (int y = 0; y < 17; y++) {
            int half = 3 + y / 5;
            for (int x = -half; x <= half; x++) {
                int tone = x < -half + 2 ? 0xEADFC4FF : x > half - 2 ? 0x9E8E70FF : 0xCDBD9AFF;
                if (y % 4 == 3 && (x + y) % 3 == 0) {
                    tone = 0xB3A280FF;
                }
                d.set(8 + x, 7 + y, tone);
            }
        }
        for (int y = 0; y < 6; y++) { // o chapéu
            for (int x = -y; x <= y; x++) {
                d.set(8 + x, 2 + y, x < 0 ? 0xA5573FFF : 0x7A3A2AFF);
            }
        }
        for (int y = 0; y < 5; y++) {
            for (int x = -1; x <= 1; x++) {
                d.set(8 + x, 23 - y, 0x2A1C15FF);
            }
        }
        d.set(7, 14, 0xF3CF7AFF);
        d.set(8, 14, 0xF3CF7AFF);
        d.addHalo(HALO);
        for (int y = 0; y < 9; y++) {
            for (int x = 14; x < 19 - y / 3; x++) {
                if (d.at(x, 23 - y) == 0) {
                    d.set(x, 23 - y, 0x10141A50);
                }
            }
        }
        return d;
    }

    // -------------------------------------------------------- a água que trabalha

    static final int WHEEL_TURNS = 4;
    static final int DAM_GATES = 4;

    /** O moinho de roda: pé de pedra, tábuas em cima e a janela acesa do lado da mó. */
    static Drawing waterMill() {
        return letters(new String[] {
                ".......FF.........",
                ".....ffFfFF.......",
                "....fffFfffFF.....",
                "...ffFffffFfFF....",
                "..fffffFffffFFF...",
                ".fFfffffffFfffFF..",
                "fffffFfffffffFFFF.",
                ".wwwwwwwwwwwwWWW..",
                ".wccwwwwwwwBwWWW..",
                ".wcYwwwwwwwBwWWW..",
                ".wwwwwBBBwwwwWWW..",
                ".qqqqBBBBBqqqQQQ..",
                ".qQqqBBBBBqQqQQQ..",
                ".qqqqBBBBBqqqQQQ..",
                ".QqqQBBBBBqqQQQQ..",
        }, 8, 14, HALO);
    }

    /** A roda, vista de frente, um pouco mais girada a cada quadro; o pé é o eixo. */
    static Drawing wheel(int turn) {
        int size = 15;
        int middle = size / 2;
        Drawing d = new Drawing(size, size, middle, middle);
        for (int step = 0; step < 64; step++) {
            double angle = Math.PI * step / 32;
            d.set((int) Math.round(middle + Math.cos(angle) * 5), (int) Math.round(middle + Math.sin(angle) * 5),
                    0xC08A50FF); // aro claro: escuro, sumia na parede do moinho
        }
        for (int paddle = 0; paddle < 8; paddle++) {
            double angle = Math.PI / 4 * (paddle + turn / (double) WHEEL_TURNS);
            for (double along = 0; along <= 7; along += 0.5) {
                d.set((int) Math.round(middle + Math.cos(angle) * along),
                        (int) Math.round(middle + Math.sin(angle) * along), along > 5 ? 0xF0D9A0FF : 0x8F6036FF);
            }
        }
        d.set(middle, middle, 0x2A1C15FF);
        d.addHalo(HALO);
        return d;
    }

    /**
     * A barragem: muro de pedra com uma comporta de tábuas no meio. Quanto
     * mais aberta, mais alta a tábua e maior o vão de água embaixo dela.
     *
     * @param across o rio passa de cima para baixo, e o muro atravessa a tela
     */
    static Drawing dam(boolean across, int gate) {
        int wide = across ? 20 : 12;
        int tall = across ? 11 : 19;
        Drawing d = new Drawing(wide + 2, tall + 2, wide / 2 + 1, across ? 9 : 13);
        int face = across ? 6 : 5;
        for (int y = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++) {
                boolean corner = (x == 0 || x == wide - 1) && (y == 0 || y == tall - 1);
                boolean front = y >= tall - face;
                boolean joint = (x + (y / 3 % 2) * 2) % 5 == 0 || y % 3 == 2;
                if (!corner) {
                    d.set(x + 1, y + 1, front ? (joint ? 0x5F5C58FF : 0x827F7AFF) : joint ? 0x96938DFF : 0xB9B6B0FF);
                }
            }
        }
        int left = wide / 2 - 2;
        int top = across ? tall - 9 : tall / 2 - 4;
        for (int y = 0; y < 9; y++) {
            for (int x = 0; x < 6; x++) {
                boolean post = x == 0 || x == 5;
                boolean open = y >= 9 - 2 * gate;
                d.set(left + x + 1, top + y + 1, post ? 0x4E3520FF : open ? (y % 2 == 0 ? 0x8CCBE2FF : 0x4F9CC0FF)
                        : x % 2 == 0 ? 0xA9743FFF : 0x8A5C32FF);
            }
        }
        d.addHalo(HALO);
        return d;
    }

    /** A forja: pedra, chaminé larga, a boca do forno na frente e a bigorna ao lado. */
    static Drawing forge(boolean lit) {
        String mouth = lit ? "YYyo" : "BBBB";
        String glow = lit ? "yYyo" : "zBBz";
        return letters(new String[] {
                "...........qqQ....",
                "...........qBQ....",
                "...........qqQ....",
                "...........qQQ....",
                "..ffffffffffffF...",
                ".fffFffFffFffFFF..",
                "fffFffFffFffFffFF.",
                "FFFFFFFFFFFFFFFFF.",
                ".qqqQqqqqQqqqqQQ..",
                ".qQq" + "qBBBBq" + "qqQqQQ..",
                ".qqqB" + mouth + "BqqqQQQ..",
                ".qQqB" + glow + "BqQqqQQ..",
                ".qqqB" + glow + "BqqqqQQ.mm",
                ".QQQBBBBBBQQQQQQ.MM",
        }, 8, 13, HALO);
    }

    /** As quatro pás, um pouco mais giradas a cada quadro; o pé é o eixo. */
    static Drawing sails(int turn) {
        int size = 23;
        int middle = size / 2;
        Drawing d = new Drawing(size, size, middle, middle);
        for (int arm = 0; arm < 4; arm++) {
            double angle = Math.PI / 2 * (arm + turn / (double) MILL_TURNS);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (double along = 2.5; along <= 10; along += 0.4) {
                for (double across = 0.5; across <= 3; across += 0.4) {
                    int x = (int) Math.round(middle + cos * along - sin * across);
                    int y = (int) Math.round(middle + sin * along + cos * across);
                    d.set(x, y, across > 2.3 || along > 9.4 ? 0xC9BC9CFF : 0xF2EAD4FF);
                }
            }
        }
        for (int arm = 0; arm < 4; arm++) {
            double angle = Math.PI / 2 * (arm + turn / (double) MILL_TURNS);
            for (double along = 0; along <= 10; along += 0.4) {
                d.set((int) Math.round(middle + Math.cos(angle) * along),
                        (int) Math.round(middle + Math.sin(angle) * along), 0x5E422BFF);
            }
        }
        d.set(middle, middle, 0x2A1C15FF);
        return d;
    }

    /** O andaime na frente do que estão erguendo. */
    static Drawing scaffold() {
        Drawing d = new Drawing(20, 17, 9, 15);
        for (int y = 0; y < 16; y++) {
            d.set(1, y, 0x8A6238FF);
            d.set(18, y, 0x6E4C2BFF);
            if (y > 3) {
                d.set(9, y, 0x8A6238FF);
            }
        }
        for (int x = 0; x < 20; x++) {
            d.set(x, 4, 0xC69A62FF);
            d.set(x, 5, 0x7A5631FF);
            d.set(x, 10, 0xC69A62FF);
            d.set(x, 11, 0x7A5631FF);
        }
        for (int y = 5; y < 16; y++) { // a escada
            d.set(12, y, 0xA97C4AFF);
            d.set(15, y, 0xA97C4AFF);
            if (y % 2 == 0) {
                d.set(13, y, 0xC69A62FF);
                d.set(14, y, 0xC69A62FF);
            }
        }
        return d;
    }

    // ------------------------------------------------------ ferramenta e carga

    /** O que vai no ombro. */
    static String[] cargo(Works.Good good) {
        switch (good) {
            case WOOD:  return new String[] {"cwwwwwwwwW", "cWWWWWWWWW", "cwwwwwwwwW", "cWWWWWWWWW"};
            case STONE: return new String[] {"..qqq..", ".qqqqQ.", "qqqqQQQ", "qqqQQQQ"};
            // Deitado na cabeça: o feixe em pé, de longe, virava coroa.
            case GRAIN: return new String[] {".nnnwyyyy.y", "YYYYwYYYYYy", ".nnnwyyyyy.", "YYYYwYYYY.y"};
            case MEAL:  return new String[] {"..nn..", ".nnnN.", "nnnnNN", "nnnNNN", ".nnNN."};
            case ORE:   return new String[] {"..fqf..", ".qffqQ.", "qfqfqQQ", "fqqQfQQ"};
            case IRON:  return new String[] {".mmmmM.", "mmmmmMM", "mmmmMMM"};
            case FLINT: return new String[] {"..qq", ".qqQ", "qqQ.", ".w.."};
            default:    return new String[0];
        }
    }

    /** A carga como desenho, com o pé embaixo e no meio: vai na cabeça de quem leva. */
    static Drawing load(Works.Good good) {
        String[] art = cargo(good);
        Drawing d = new Drawing(art[0].length(), art.length, art[0].length() / 2, art.length - 1);
        for (int y = 0; y < art.length; y++) {
            for (int x = 0; x < art[y].length(); x++) {
                if (art[y].charAt(x) != '.') {
                    d.set(x, y, colorOf(art[y].charAt(x)));
                }
            }
        }
        return d;
    }

    // ----------------------------------------------------------------- balões

    static final String[] HEART = {".r.r.", "rrrrr", ".rrr.", "..r.."};
    static final String[] SLEEP = {"zzzz", "..z.", ".z..", "zzzz"};
    static final String[] BOWL = {"..ll.", "rrlrr", "rrrrr", "rrrrr", ".rrr."}; // fome: a maçã
    static final String[] SPEAR = {"...mm", "...mm", "..w..", ".w...", "w...."};

    /** O que se faz se vê no corpo; no balão fica só o que não tem gesto. */
    static final String[] TALK = {"zzzzz", ".....", "zzz.."};
    /** Quem escuta: três pontos. Com o par de balões se vê que são dois na mesma prosa. */
    static final String[] LISTEN = {"z.z.z"};
    static final String[] ALARM = {"rr", "rr", "rr", "..", "rr"};
    /** De que morreu quem acaba de tombar: luta, fogo, fera, doença, e o tempo. */
    static final String[] BLADES = {"z...z", ".z.z.", "..z..", ".w.w.", "w...w"};
    static final String[] BURNT = {"..o..", ".oo..", ".oyo.", "oyyo.", ".oo.."};
    static final String[] CLAWS = {".F.F.", "F...F", "..F..", ".FFF.", ".F.F."};
    static final String[] FEVER = {".lll.", "lzlzl", "lllll", ".lzl.", ".lll."};
    static final String[] AGE = {"zzzzz", ".ooo.", "..o..", ".ooo.", "zzzzz"}; // a ampulheta
    static final String[][] THOUGHTS = {HEART, BOWL, SPEAR, SLEEP, TALK, LISTEN, ALARM, BLADES, BURNT, CLAWS, FEVER, AGE};

    /** Um balão com o desenho dentro; o pé é a ponta do bico. */
    static Drawing balloon(String[] icon) {
        int width = 9;
        int height = 7;
        Drawing d = new Drawing(width, height + 2, 3, height + 1);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean corner = (x == 0 || x == width - 1) && (y == 0 || y == height - 1);
                boolean edge = x == 0 || y == 0 || x == width - 1 || y == height - 1;
                if (!corner) {
                    d.set(x, y, edge ? OUTLINE : 0xFFFDF4FF);
                }
            }
        }
        d.set(3, height - 1, 0xFFFDF4FF);
        d.set(4, height - 1, 0xFFFDF4FF);
        d.set(2, height, OUTLINE);
        d.set(3, height, 0xFFFDF4FF);
        d.set(4, height, OUTLINE);
        d.set(3, height + 1, OUTLINE);
        int left = (width - icon[0].length()) / 2;
        int top = (height - icon.length) / 2;
        for (int y = 0; y < icon.length; y++) {
            for (int x = 0; x < icon[y].length(); x++) {
                if (icon[y].charAt(x) != '.') {
                    int color = colorOf(icon[y].charAt(x));
                    d.set(left + x, top + y, color);
                }
            }
        }
        return d;
    }

    // ----------------------------------------------------------------- letras

    private static Drawing letters(String[] art, int footX, int footY, int halo) {
        Drawing d = new Drawing(art[0].length() + 2, art.length + 2, footX + 1, footY + 1);
        for (int y = 0; y < art.length; y++) {
            for (int x = 0; x < art[y].length(); x++) {
                if (art[y].charAt(x) != '.') {
                    d.set(x + 1, y + 1, colorOf(art[y].charAt(x)));
                }
            }
        }
        if (halo != 0) {
            d.addHalo(halo);
        }
        return d;
    }

    static int colorOf(char letter) {
        switch (letter) {
            case 'w': return 0xA9743FFF; // madeira
            case 'W': return 0x7A5230FF; // madeira na sombra
            case 'c': return 0xE3C08AFF; // corte da tora
            case 'B': return 0x4E3520FF; // tábua escura
            case 'm': return 0xDCE4ECFF; // metal
            case 'M': return 0x8796A6FF; // metal na sombra
            case 'f': return 0xB4663EFF; // telha, e o minério na pedra
            case 'F': return 0x7E4029FF; // telha na sombra
            case 'q': return 0xA8A6A2FF; // pedra
            case 'Q': return 0x76747AFF; // pedra na sombra
            case 'y': return 0xF2C84BFF; // chama e trigo
            case 'Y': return 0xFFF1A8FF; // miolo da chama
            case 'o': return 0xEE7A2BFF; // ponta da chama
            case 'z': return 0x5A5654FF; // cinza
            case 'a': return 0xC39B52FF; // palha
            case 'A': return 0xE2C179FF; // palha ao sol
            case 'n': return 0xE9DDBFFF; // saco
            case 'N': return 0xB9A67EFF; // saco na sombra
            case 'r': return 0xDE4350FF;
            case 'l': return 0x5BA83CFF;
            default: throw new IllegalArgumentException("desenho sem cor: " + letter);
        }
    }
}
