package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Labour;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Works;

/**
 * Os bonequinhos, desenhados aqui mesmo, letra por letra.
 *
 * <p>Cada quadro é a soma de um corpo, um par de pernas e um objeto na mão.
 * Cada letra é um pixel, com a cor de {@link #colorOf}. Todos olham para a
 * direita; quem anda para a esquerda é espelhado na hora de desenhar.
 *
 * <p>A roupa sai num segundo desenho, em tons de cinza, para o
 * {@link CreatureRenderer} pintar com a cor do reino. Em volta vai um halo
 * escuro e transparente: sem ele, gente deste tamanho some na mata e na
 * neve; com contorno preto cheio, vira um borrão de longe.
 */
final class CreatureSprites {

    /** O que o boneco está fazendo. */
    enum Pose { STAND, STEP_A, STEP_B, EAT_A, EAT_B, FIGHT_A, FIGHT_B, WORK_A, WORK_B, SHOOT_A, SHOOT_B }

    /** Tamanho de um quadro, já com um pixel de folga para o halo. */
    static final int WIDTH = 14;
    static final int HEIGHT = 11;

    private static final int HALO = 0x1E161C78;

    private static final String[][] ADULT = {
            { // Orelhudos: orelha comprida para trás, pele clara, cabelo ruivo
                    "...hhh....",
                    "oohhss....",
                    ".oosse....",
                    "...tttt...",
                    "..stTts...",
                    "...TTT....",
            },
            { // Chifrudos: chifres, pele verde, ombros largos
                    "..k..k....",
                    "..khhk....",
                    "...gge....",
                    "..tttt....",
                    ".gttTtg...",
                    "..TTTT....",
            },
    };

    /** O elmo de quem leva ferro, no lugar do cabelo. */
    private static final String[][] HELMET = {
            {"...mm.....", "...mmm...."},
            {"..mmmm...."},
    };
    private static final int[] HELMET_BOTTOM = {4, 4};

    private static final String[][] CHILD = {
            {
                    "....hh....",
                    ".oohss....",
                    "....ttt...",
            },
            {
                    "...k.k....",
                    "...hgg....",
                    "...ttt....",
            },
    };

    private static final String[] LEGS_STAND = {"...b.b....", "...b.b...."};
    private static final String[] LEGS_STEP_A = {"...b.b....", "..b...b..."};
    private static final String[] LEGS_STEP_B = {"....bb....", "....b....."};
    private static final String[] LEGS_CHILD_STAND = {"....bb...."};
    private static final String[] LEGS_CHILD_STEP = {".....b...."};

    /** Objetos: coluna e altura (a partir dos pés) do canto de baixo. */
    private static final String[] BERRY = {"l.", "rr"};
    private static final String[] BERRY_BITTEN = {"l.", "r."};
    private static final String[] SPEAR_UP = {"m", "w", "w", "w", "w", "w"};
    private static final String[] SPEAR_FORWARD = {"wwwwm"};
    /** Os orelhudos furam de perto e atiram de longe. */
    private static final String[] BOW_HELD = {"w..", "nw.", "n.w", "n.w", "nw.", "w.."};
    private static final String[] BOW_DRAWN = {".w.", "n.w", "nwwwm", "n.w", "n.w", ".w."};
    private static final String[] AXE_UP = {"mmw", "mmw", "m.w", "..w"};
    private static final String[] AXE_FORWARD = {"...mm", "wwwmm", "....m"};
    private static final String[] CLUB_UP = {"ww", "ww", "w.", "w."};
    private static final String[] CLUB_FORWARD = {"..ww", "wwww"};

    /** Criança briga de mãos vazias. */
    private static final String[] NOTHING = {};

    private final Sheet.Piece[] bodies = new Sheet.Piece[Species.PEOPLE.length * 4 * Pose.values().length];
    private final Sheet.Piece[] clothes = new Sheet.Piece[bodies.length];
    private final Sheet.Piece shadow;
    private final Sheet.Piece crown;
    private final Sheet.Piece[] tools = new Sheet.Piece[Labour.Job.values().length * 4];
    private final Sheet.Piece[] balloons = new Sheet.Piece[WorkArt.THOUGHTS.length];
    private final Sheet.Piece[] cargo = new Sheet.Piece[Works.Good.VALUES.length];

    /** Põe todos os quadros numa folha, que ainda precisa ser enviada. */
    CreatureSprites(Sheet sheet) {
        char[][] cell = new char[HEIGHT][WIDTH];
        for (Species species : Species.PEOPLE) {
            for (int child = 0; child < 2; child++) {
                for (Pose pose : Pose.values()) {
                    for (int iron = 0; iron < 2; iron++) {
                        compose(cell, species.ordinal(), child == 1, pose, iron == 1);
                        int index = indexOf(species, child == 1, pose, iron == 1);
                        bodies[index] = sheet.add(paint(cell, false));
                        clothes[index] = sheet.add(paint(cell, true));
                    }
                }
            }
        }
        for (int i = 0; i < tools.length; i++) {
            boolean down = i % 2 == 1;
            clear(cell);
            stamp(cell, WorkArt.tool(Labour.Job.values()[i / 4], down, i % 4 >= 2), 8, down ? 3 : 4);
            tools[i] = sheet.add(paint(cell, false));
        }
        for (int i = 0; i < balloons.length; i++) {
            balloons[i] = sheet.add(WorkArt.balloon(WorkArt.THOUGHTS[i]));
        }
        for (Works.Good good : Works.Good.VALUES) {
            clear(cell);
            stamp(cell, WorkArt.cargo(good), good == Works.Good.WOOD ? 2 : 3, 7);
            cargo[good.ordinal()] = sheet.add(paint(cell, false));
        }
        shadow = sheet.add(shadow(7));
        crown = sheet.add(crownDrawing());
    }

    /** Três pontas de ouro e uma pedra, com contorno. O pé é a base dela. */
    private static Drawing crownDrawing() {
        String[] letters = {"y.y.y", "yyyyy", "yyryy"};
        Drawing d = new Drawing(7, 5, 3, 4);
        for (int i = 0; i < 15; i++) {
            char letter = letters[i / 5].charAt(i % 5);
            if (letter != '.') {
                d.set(1 + i % 5, 1 + i / 5, letter == 'r' ? 0xD2453FFF : i < 5 ? 0xFFE88AFF : 0xF2BC3AFF);
            }
        }
        d.addHalo(HALO);
        return d;
    }

    Sheet.Piece crown() {
        return crown;
    }

    /** Uma mancha deitada, para a direita do pé, como a das árvores. */
    static Drawing shadow(int width) {
        Drawing d = new Drawing(width, 3, width / 2 - 1, 1);
        for (int y = 0; y < 3; y++) {
            int in = y == 1 ? 0 : 1;
            for (int x = in; x < width - in; x++) {
                d.set(x, y, 0x10141A50);
            }
        }
        return d;
    }

    Sheet.Piece body(Species species, boolean child, Pose pose) {
        return body(species, child, pose, false);
    }

    /** @param iron quem leva ferro tem elmo e arma de metal */
    Sheet.Piece body(Species species, boolean child, Pose pose, boolean iron) {
        return bodies[indexOf(species, child, pose, iron)];
    }

    /** A roupa do mesmo quadro, em cinza, para pintar com a cor do reino. */
    Sheet.Piece clothes(Species species, boolean child, Pose pose) {
        return clothes[indexOf(species, child, pose, false)];
    }

    Sheet.Piece shadow() {
        return shadow;
    }

    /** O balão com um dos desenhos de {@link WorkArt#THOUGHTS}. */
    Sheet.Piece balloon(String[] thought) {
        for (int i = 0; i < balloons.length; i++) {
            if (WorkArt.THOUGHTS[i] == thought) {
                return balloons[i];
            }
        }
        throw new IllegalArgumentException("pensamento sem balão");
    }

    /** A ferramenta na mão, no mesmo quadro do boneco. */
    Sheet.Piece tool(Labour.Job job, boolean down, boolean iron) {
        return tools[job.ordinal() * 4 + (iron ? 2 : 0) + (down ? 1 : 0)];
    }

    Sheet.Piece cargo(Works.Good good) {
        return cargo[good.ordinal()];
    }

    private static int indexOf(Species species, boolean child, Pose pose, boolean iron) {
        return (species.ordinal() * 4 + (child ? 2 : 0) + (iron ? 1 : 0)) * Pose.values().length + pose.ordinal();
    }

    // ------------------------------------------------------------- montagem

    static void compose(char[][] cell, int species, boolean child, Pose pose, boolean iron) {
        clear(cell);
        String[] legs;
        if (child) {
            legs = pose == Pose.STEP_B ? LEGS_CHILD_STEP : LEGS_CHILD_STAND;
        } else if (pose == Pose.STEP_A || pose == Pose.FIGHT_B) {
            legs = LEGS_STEP_A;
        } else {
            legs = pose == Pose.STEP_B ? LEGS_STEP_B : LEGS_STAND;
        }
        // Quem come se abaixa; quem golpeia avança um pixel.
        int crouch = !child && (pose == Pose.EAT_A || pose == Pose.EAT_B) ? 1 : 0;
        int lunge = pose == Pose.FIGHT_B || pose == Pose.WORK_B ? 1 : 0;
        stamp(cell, legs, 1, 1);
        stamp(cell, child ? CHILD[species] : ADULT[species], 1 + lunge, 1 + legs.length - crouch);
        if (iron && !child) {
            stamp(cell, HELMET[species], 1 + lunge, 1 + legs.length - crouch + HELMET_BOTTOM[species]);
        }

        int hand = child ? 7 : 8;
        switch (pose) {
            case EAT_A: stamp(cell, BERRY, hand, child ? 2 : 4); break;
            case EAT_B: stamp(cell, BERRY_BITTEN, hand, child ? 2 : 5); break;
            case FIGHT_A: stamp(cell, weapon(child, species, false, iron), hand, 3); break;
            case FIGHT_B: stamp(cell, weapon(child, species, true, iron), hand, 4); break;
            case SHOOT_A: stamp(cell, child ? NOTHING : BOW_HELD, hand, 2); break;
            case SHOOT_B: stamp(cell, child ? NOTHING : BOW_DRAWN, hand, 2); break;
            default: break;
        }
    }

    private static String[] weapon(boolean child, int species, boolean striking, boolean iron) {
        if (child) {
            return NOTHING;
        }
        if (species == Species.EARED.ordinal()) {
            return striking ? SPEAR_FORWARD : SPEAR_UP;
        }
        return iron ? striking ? AXE_FORWARD : AXE_UP : striking ? CLUB_FORWARD : CLUB_UP;
    }

    private static void clear(char[][] cell) {
        for (char[] line : cell) {
            java.util.Arrays.fill(line, '.');
        }
    }

    /** Carimba o desenho com o canto de baixo em (left, bottom). */
    private static void stamp(char[][] cell, String[] drawing, int left, int bottom) {
        for (int i = 0; i < drawing.length; i++) {
            int y = HEIGHT - 1 - bottom - (drawing.length - 1 - i);
            for (int x = 0; x < drawing[i].length(); x++) {
                char pixel = drawing[i].charAt(x);
                if (pixel != '.' && y >= 0 && left + x < WIDTH) {
                    cell[y][left + x] = pixel;
                }
            }
        }
    }

    /** O pé fica no meio da linha de baixo do boneco. */
    private static Drawing paint(char[][] cell, boolean onlyClothes) {
        Drawing d = new Drawing(WIDTH, HEIGHT, 5, HEIGHT - 2);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                char pixel = cell[y][x];
                boolean clothing = pixel == 't' || pixel == 'T';
                if (onlyClothes) {
                    d.set(x, y, clothing ? colorOf(pixel) : 0);
                } else if (pixel != '.') {
                    d.set(x, y, colorOf(pixel));
                } else if (touchesDrawing(cell, x, y)) {
                    d.set(x, y, HALO);
                }
            }
        }
        return d;
    }

    private static boolean touchesDrawing(char[][] cell, int x, int y) {
        return drawn(cell, x - 1, y) || drawn(cell, x + 1, y)
                || drawn(cell, x, y - 1) || drawn(cell, x, y + 1);
    }

    private static boolean drawn(char[][] cell, int x, int y) {
        return x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT && cell[y][x] != '.';
    }

    static int colorOf(char pixel) {
        switch (pixel) {
            case 's': return 0xF2C79BFF; // pele clara
                        case 'o': return 0xE0A077FF; // orelha
            case 'h': return 0x8A4B2AFF; // cabelo
            case 'g': return 0x9CC46AFF; // pele verde
            case 'k': return 0xF1E6C8FF; // chifre
            case 'e': return 0x15121CFF; // olho
            case 't': return 0xFFFFFFFF; // roupa
            case 'T': return 0xBEBEBEFF; // roupa na sombra
            case 'b': return 0x4A3426FF; // bota
            case 'w': return 0xA9743FFF; // madeira
            case 'm': return 0xDCE4ECFF; // metal
            case 'r': return 0xDE4350FF; // fruta e coração
            case 'l': return 0x6CC24AFF; // folha
            case 'n': return 0xF4EFE2FF; // tigela
            default: return WorkArt.colorOf(pixel);
        }
    }
}
