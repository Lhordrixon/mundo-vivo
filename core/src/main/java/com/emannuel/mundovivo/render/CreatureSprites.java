package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.emannuel.mundovivo.sim.creature.Species;

/**
 * Os bonequinhos, desenhados aqui mesmo, letra por letra.
 *
 * <p>Cada quadro é a soma de um corpo, um par de pernas e um objeto na mão.
 * Cada letra é um pixel, com a cor de {@link #colorOf}. Todos olham para a
 * direita; quem anda para a esquerda é espelhado na hora de desenhar.
 *
 * <p>A roupa sai numa segunda imagem, em tons de cinza, para o
 * {@link CreatureRenderer} pintar com a cor do reino. O contorno escuro é
 * calculado: sem ele, os bonecos somem na neve e na floresta.
 */
final class CreatureSprites implements Disposable {

    /** O que o boneco está fazendo. */
    enum Pose { STAND, STEP_A, STEP_B, EAT_A, EAT_B, FIGHT_A, FIGHT_B }

    /** Tamanho de um quadro, já com um pixel de folga para o contorno. */
    static final int WIDTH = 18;
    static final int HEIGHT = 16;

    /** Linhas entre a base do quadro e o ponto que fica na posição da criatura. */
    static final int ANCHOR = 4;

    private static final int CLEAR = 0;
    private static final int OUTLINE = 0x15121CFF;

    private static final String[][] ADULT = {
            { // Orelhudos: orelhas compridas para trás, pele clara, cabelo ruivo
                    "....hhhhh.....",
                    "...hhhhhhh....",
                    "oo.hhhssss....",
                    ".oohhseses....",
                    "..o.hsssss....",
                    ".....SSSS.....",
                    ".....tttt.....",
                    "....ttttts....",
                    ".....tTTt.....",
            },
            { // Chifrudos: chifres, pele verde, ombros largos
                    "..k......k....",
                    "..kk....kk....",
                    "...khhhhk.....",
                    "...hhgggg.....",
                    "...hgegeg.....",
                    "...gggggg.....",
                    "....GGGG......",
                    "...tttttt.....",
                    "...ttttttg....",
                    "....TTTT......",
            },
    };

    private static final String[][] CHILD = {
            {
                    "....hhhh......",
                    "oo.hhssss.....",
                    ".oohseses.....",
                    "....SSSS......",
                    "....tttt......",
            },
            {
                    "...k...k......",
                    "...khhhk......",
                    "...hgggg......",
                    "...gegeg......",
                    "....tttt......",
            },
    };

    private static final String[] LEGS_STAND = {".....b..b.....", ".....b..b....."};
    private static final String[] LEGS_STEP_A = {".....b..b.....", "....b....b...."};
    private static final String[] LEGS_STEP_B = {"......bb......", "......bb......"};
    private static final String[] LEGS_CHILD_STAND = {"....b..b......"};
    private static final String[] LEGS_CHILD_STEP = {".....bb......."};

    /** Objetos: coluna e altura (a partir dos pés) do canto de baixo. */
    private static final String[] BERRY = {".l", "rr", "rr"};
    private static final String[] BERRY_BITTEN = {".l", "r.", "rr"};
    private static final String[] SPEAR_UP = {"m", "m", "w", "w", "w", "w", "w", "w"};
    private static final String[] SPEAR_FORWARD = {"wwwwwmm"};
    private static final String[] CLUB_UP = {"ww", "ww", "ww", "w.", "w."};
    private static final String[] CLUB_FORWARD = {"..www", "wwwww", "..www"};

    /** Criança briga de mãos vazias. */
    private static final String[] NOTHING = {};

    static final String[] HEART = {"r.r", "rrr", ".r."};
    static final String[] HUNGER = {"nnnnn", "n...n", ".nnn."};

    private final Texture texture;
    private final TextureRegion[] bodies;
    private final TextureRegion[] clothes;
    private final TextureRegion heart;
    private final TextureRegion hunger;

    private static final int ICON_ROW = Species.VALUES.length * 2;

    /** Tamanho da folha com todos os quadros. */
    static final int SHEET_WIDTH = Pose.values().length * 2 * WIDTH;
    static final int SHEET_HEIGHT = (ICON_ROW + 1) * HEIGHT;

    /** Uma folha só para eles. */
    CreatureSprites() {
        this(ownSheet(), 0);
    }

    private static Texture ownSheet() {
        Pixmap sheet = new Pixmap(SHEET_WIDTH, SHEET_HEIGHT, Pixmap.Format.RGBA8888);
        sheet.setBlending(Pixmap.Blending.None);
        paintAll(sheet, 0);
        Texture texture = new Texture(sheet);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        sheet.dispose();
        return texture;
    }

    /** Desenha todos os quadros na folha, a partir da linha {@code top}. */
    static void paintAll(Pixmap sheet, int top) {
        int poses = Pose.values().length;
        char[][] cell = new char[HEIGHT][WIDTH];
        for (Species species : Species.VALUES) {
            for (int child = 0; child < 2; child++) {
                for (Pose pose : Pose.values()) {
                    compose(cell, species.ordinal(), child == 1, pose);
                    int row = species.ordinal() * 2 + child;
                    paint(sheet, cell, pose.ordinal() * WIDTH, top + row * HEIGHT, false);
                    paint(sheet, cell, (poses + pose.ordinal()) * WIDTH, top + row * HEIGHT, true);
                }
            }
        }
        clear(cell);
        stamp(cell, HEART, 1, 1);
        paint(sheet, cell, 0, top + ICON_ROW * HEIGHT, false);
        clear(cell);
        stamp(cell, HUNGER, 1, 1);
        paint(sheet, cell, WIDTH, top + ICON_ROW * HEIGHT, false);
    }

    /** Os quadros de uma folha pintada com {@link #paintAll}. */
    CreatureSprites(Texture texture, int top) {
        this.texture = texture;
        int poses = Pose.values().length;
        int count = Species.VALUES.length * 2 * poses;
        bodies = new TextureRegion[count];
        clothes = new TextureRegion[count];
        for (int i = 0; i < count; i++) {
            int x = i % poses;
            int y = i / poses;
            bodies[i] = new TextureRegion(texture, x * WIDTH, top + y * HEIGHT, WIDTH, HEIGHT);
            clothes[i] = new TextureRegion(texture, (poses + x) * WIDTH, top + y * HEIGHT, WIDTH, HEIGHT);
        }
        heart = new TextureRegion(texture, 0, top + SHEET_HEIGHT - 5, 5, 5);
        hunger = new TextureRegion(texture, WIDTH, top + SHEET_HEIGHT - 5, 7, 5);
    }

    TextureRegion body(Species species, boolean child, Pose pose) {
        return bodies[indexOf(species, child, pose)];
    }

    /** A roupa do mesmo quadro, em cinza, para pintar com a cor do reino. */
    TextureRegion clothes(Species species, boolean child, Pose pose) {
        return clothes[indexOf(species, child, pose)];
    }

    TextureRegion heart() {
        return heart;
    }

    TextureRegion hunger() {
        return hunger;
    }

    private static int indexOf(Species species, boolean child, Pose pose) {
        return (species.ordinal() * 2 + (child ? 1 : 0)) * Pose.values().length + pose.ordinal();
    }

    // ------------------------------------------------------------- montagem

    static void compose(char[][] cell, int species, boolean child, Pose pose) {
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
        int lunge = pose == Pose.FIGHT_B ? 1 : 0;
        stamp(cell, legs, 1, 1);
        stamp(cell, child ? CHILD[species] : ADULT[species], 1 + lunge, 1 + legs.length - crouch);

        int hand = child ? 9 : 10;
        switch (pose) {
            case EAT_A: stamp(cell, BERRY, hand, child ? 2 : 3); break;
            case EAT_B: stamp(cell, BERRY_BITTEN, hand, child ? 3 : 4); break;
            case FIGHT_A: stamp(cell, weapon(child, species, false), hand + 1, 4); break;
            case FIGHT_B: stamp(cell, weapon(child, species, true), hand, 4); break;
            default: break;
        }
    }

    private static String[] weapon(boolean child, int species, boolean striking) {
        if (child) {
            return NOTHING;
        }
        if (species == Species.EARED.ordinal()) {
            return striking ? SPEAR_FORWARD : SPEAR_UP;
        }
        return striking ? CLUB_FORWARD : CLUB_UP;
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

    private static void paint(Pixmap sheet, char[][] cell, int left, int top, boolean onlyClothes) {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                char pixel = cell[y][x];
                boolean clothing = pixel == 't' || pixel == 'T';
                int color = CLEAR;
                if (onlyClothes) {
                    color = clothing ? colorOf(pixel) : CLEAR;
                } else if (pixel != '.') {
                    color = colorOf(pixel);
                } else if (touchesDrawing(cell, x, y)) {
                    color = OUTLINE;
                }
                sheet.drawPixel(left + x, top + y, color);
            }
        }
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
            case 'S': return 0xC98F66FF; // pele na sombra
            case 'o': return 0xE0A077FF; // orelha
            case 'h': return 0x8A4B2AFF; // cabelo
            case 'g': return 0x9CC46AFF; // pele verde
            case 'G': return 0x6B9148FF; // pele verde na sombra
            case 'k': return 0xF1E6C8FF; // chifre
            case 'e': return 0x15121CFF; // olho
            case 't': return 0xFFFFFFFF; // roupa
            case 'T': return 0xB4B4B4FF; // roupa na sombra
            case 'b': return 0x4A3426FF; // bota
            case 'w': return 0xA9743FFF; // madeira
            case 'm': return 0xDCE4ECFF; // metal
            case 'r': return 0xE8394AFF; // fruta e coração
            case 'l': return 0x6CC24AFF; // folha
            case 'n': return 0xF4EFE2FF; // tigela
            default: throw new IllegalArgumentException("pixel sem cor: " + pixel);
        }
    }

    @Override
    public void dispose() {
        texture.dispose();
    }
}
