package com.emannuel.mundovivo.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;

import java.util.Arrays;

/**
 * As bandeiras: um pano na cor do reino, uma faixa de outra cor e um
 * emblema. Os três são desenhos brancos, tingidos ao desenhar, então uma
 * folha pequena dá conta de todas as combinações.
 *
 * <p>Quem vê mal as cores ainda distingue pela faixa e pelo emblema.
 */
final class Flags {

    static final int WIDTH = 13;
    static final int HEIGHT = 9;

    /** Tintas da faixa, nenhuma escura a ponto de sumir numa placa; o reino usa a primeira, a partir da dele, que se destaque do pano. */
    private static final int[] DYES = {
        0xF2E4C4FF, 0x7D55A8FF, 0xE4B23CFF, 0x8E2F35FF, 0x2D4B86FF, 0x35683FFF,
    };

    /** Distância, somando os três canais de 0 a 255, a partir da qual duas tintas não se confundem. */
    private static final int APART = 230;

    /** O emblema é claro, com contorno escuro: aparece sobre qualquer pano. */
    private static final int EMBLEM = 0xFFF8E6FF;
    private static final int OUTLINE = 0x1E161CFF;

    private static final String[][] EMBLEMS = {
        {"..x..", ".xxx.", "xxxxx", ".xxx.", "..x.."}, // losango
        {"..x..", "..x..", "xxxxx", "..x..", ".x.x."}, // estrela
        {"x...x", ".x.x.", "..x..", ".x.x.", "x...x"}, // lanças cruzadas
        {"..x..", ".xxx.", "xxxxx", "..x..", "..x.."}, // árvore
        {"xxxxx", "x.x.x", "xxxxx", ".xxx.", "..x.."}, // escudo
        {".xxx.", "xx...", "x....", "xx...", ".xxx."}, // lua
        {".....", "x.x.x", "xxxxx", "xxxxx", "....."}, // coroa
        {"x...x", "xx.xx", "xxxxx", ".xxx.", "..x.."}, // chifres
        {".....", ".x.x.", "x.x.x", ".....", ".x.x."}, // ondas
        {"..x..", ".x.x.", "x.x.x", ".x.x.", "..x.."}, // olho
    };

    private static final Color THREAD = new Color(Palette.INK);

    private final Sheet.Piece cloth;
    private final Sheet.Piece pole;
    private final Sheet.Piece[] bands = new Sheet.Piece[FactionRegistry.FLAG_BANDS];
    private final Sheet.Piece[] emblems = new Sheet.Piece[FactionRegistry.FLAG_EMBLEMS];

    private FactionRegistry factions;
    /** Prontas para desenhar, por reino; refeitas se a bandeira mudar. */
    private Color[] ground = new Color[0];
    private Color[] band = new Color[0];
    private int[] seen = new int[0];

    /** Põe os desenhos numa folha, que ainda precisa ser enviada. */
    Flags(Sheet sheet, FactionRegistry factions) {
        this.factions = factions;
        cloth = sheet.add(clothDrawing());
        pole = sheet.add(poleDrawing());
        for (int i = 0; i < bands.length; i++) {
            bands[i] = sheet.add(bandDrawing(i));
        }
        for (int i = 0; i < emblems.length; i++) {
            emblems[i] = sheet.add(emblemDrawing(i));
        }
    }

    /** A bandeira com o canto de baixo em (left, bottom); {@code scale} é o lado de um pixel dela. */
    void draw(SpriteBatch batch, int faction, float left, float bottom, float scale) {
        prepare(faction);
        int flag = factions.flagOf(faction);
        batch.setColor(ground[faction]);
        cloth.draw(batch, left, bottom, scale);
        batch.setColor(band[faction]);
        bands[FactionRegistry.bandOf(flag)].draw(batch, left, bottom, scale);
        batch.setColor(Color.WHITE);
        emblems[FactionRegistry.emblemOf(flag)].draw(batch, left, bottom, scale);
    }

    /** A mesma, num mastro com o pé em (x, y). */
    void drawOnPole(SpriteBatch batch, int faction, float x, float y, float scale) {
        batch.setColor(Color.WHITE);
        pole.draw(batch, x, y, scale);
        draw(batch, faction, x + 0.5f * scale, y + (POLE - HEIGHT - 1) * scale, scale);
    }

    /** Pano branco, sem emblema: quem passa em paz pela terra de outro reino. */
    void drawWhiteOnPole(SpriteBatch batch, float x, float y, float scale) {
        float half = Math.max(0.5f, 0.5f * scale); // trégua: pano pequeno, com um fio escuro em volta
        float left = x + half;
        float bottom = y + (POLE - HEIGHT - 1) * scale;
        batch.setColor(Color.WHITE);
        pole.draw(batch, x, y, scale);
        batch.setColor(THREAD);
        cloth.draw(batch, left, bottom - 1f, half + 0.12f);
        batch.setColor(Color.WHITE);
        cloth.draw(batch, left, bottom, half);
    }

    /** Uma segunda bandeira no mesmo mastro: a do aliado por quem se luta. */
    void drawUnder(SpriteBatch batch, int faction, float x, float y, float scale) {
        draw(batch, faction, x + 0.5f * scale, y + (POLE - 2 * HEIGHT - 2) * scale, scale);
    }

    private void prepare(int faction) {
        if (faction >= seen.length) {
            int before = seen.length;
            int size = factions.factionCount();
            seen = Arrays.copyOf(seen, size);
            ground = Arrays.copyOf(ground, size);
            band = Arrays.copyOf(band, size);
            Arrays.fill(seen, before, size, -1);
        }
        int flag = factions.flagOf(faction);
        if (seen[faction] != flag) {
            seen[faction] = flag;
            int color = KingdomColor.rgba(factions.colorOf(faction));
            ground[faction] = new Color(color);
            band[faction] = new Color(dyeFor(color, FactionRegistry.dyeOf(flag)));
        }
    }

    /** A tinta pedida, ou a seguinte que se destaque do pano. */
    static int dyeFor(int ground, int first) {
        for (int i = 0; i < DYES.length; i++) {
            int dye = DYES[(first + i) % DYES.length];
            if (distance(ground, dye) >= APART) {
                return dye;
            }
        }
        return DYES[0];
    }

    static int distance(int a, int b) {
        return Math.abs((a >>> 24) - (b >>> 24)) + Math.abs((a >>> 16 & 0xFF) - (b >>> 16 & 0xFF))
                + Math.abs((a >>> 8 & 0xFF) - (b >>> 8 & 0xFF));
    }

    // --------------------------------------------------------------- desenhos

    private static final int POLE = 24;

    private static Drawing blank() {
        return new Drawing(WIDTH, HEIGHT, 0, HEIGHT - 1);
    }

    /** Dobras de pano: colunas um pouco mais escuras. */
    private static int fold(int x) {
        return x % 6 == 4 ? 0xD6D6D6FF : x % 6 == 5 ? 0xC2C2C2FF : 0xFFFFFFFF;
    }

    private static Drawing clothDrawing() {
        Drawing d = blank();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                d.set(x, y, fold(x));
            }
        }
        return d;
    }

    private static Drawing bandDrawing(int which) {
        Drawing d = blank();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (isBand(which, x, y)) {
                    d.set(x, y, fold(x));
                }
            }
        }
        return d;
    }

    private static boolean isBand(int which, int x, int y) {
        switch (which) {
            case 0:  return y < 2 || y >= HEIGHT - 2;                      // faixas em cima e embaixo
            case 1:  return x < 3 || x >= WIDTH - 3;                       // faixas dos lados
            case 2:  return y >= HEIGHT / 2 + 1;                           // metade de baixo
            case 3:  return x <= WIDTH / 2;                                // metade da haste
            case 4:  return Math.abs(x - y * 1.5f) <= 1.8f;                // diagonal
            case 5:  return x == 0 || y == 0 || x == WIDTH - 1 || y == HEIGHT - 1; // moldura
            case 6:  return x <= WIDTH / 2 != y <= HEIGHT / 2;             // quatro quartos
            default: return x <= 5 - Math.abs(y - HEIGHT / 2) * 5 / 4;     // ponta na haste
        }
    }

    private static Drawing emblemDrawing(int which) {
        Drawing small = new Drawing(7, 7, 0, 0);
        for (int i = 0; i < 25; i++) {
            if (EMBLEMS[which][i / 5].charAt(i % 5) == 'x') {
                small.set(1 + i % 5, 1 + i / 5, EMBLEM);
            }
        }
        small.addHalo(OUTLINE);
        Drawing d = blank();
        small.copyTo(d.pixels, WIDTH, HEIGHT, (WIDTH - 7) / 2, (HEIGHT - 7) / 2);
        return d;
    }

    private static Drawing poleDrawing() {
        Drawing d = new Drawing(3, POLE, 1, POLE - 1);
        for (int y = 1; y < POLE; y++) {
            d.set(1, y, y == 1 ? 0xE9C35AFF : 0x6B4A2CFF);
        }
        d.addHalo(0x1E161CA0);
        return d;
    }
}
