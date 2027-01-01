package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.ecology.FloraMap;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * O que sobra de uma casa que caiu.
 *
 * <p>Tenda vazia ou de vila que acabou não deixa nada; a que um desastre
 * derruba marca onde a vila vai erguer de novo. Casa de madeira e de pedra deixam paredes
 * quebradas, que o mato toma em alguns minutos. Quem constrói por perto
 * começa por elas: a casa que nasce sobre a ruína gasta metade do material
 * até voltar a ser o que era. Quem funda uma vila entre as ruínas de outra
 * a reergue com o nome antigo.
 */
public final class Ruins {

    /** Quantos segundos uma ruína resiste, e de quantos em quantos o mato avança. */
    static final int LASTS_SECONDS = 600;
    private static final int DECAY_EVERY = 5;
    private static final int WHOLE = LASTS_SECONDS / DECAY_EVERY;

    /** Até onde quem funda uma vila aproveita as ruínas de outra. */
    static final int REFOUND_TILES = Villages.GATHERING_TILES;

    private final int width;
    private final byte[] level;
    private final byte[] left;
    private final int[] name;
    /** Há quantos segundos de obra a casa que caiu aqui sobe de novo. */
    private final byte[] raised;
    /** Quantas ruínas há em cada quadrado de {@link #REFOUND_TILES} de lado. */
    private static final int BLOCK = REFOUND_TILES;
    private final int across;
    private final int[] blocks;
    private int seconds;
    private int version;

    Ruins(int width, int tiles) {
        this.width = width;
        level = new byte[tiles];
        left = new byte[tiles];
        name = new int[tiles];
        raised = new byte[tiles];
        across = (width + BLOCK - 1) / BLOCK;
        blocks = new int[across * ((tiles / width + BLOCK - 1) / BLOCK)];
    }

    /** O que a casa era: {@link Villages#WOOD_HOUSE} ou {@link Villages#BIG_HOUSE}; zero, se não há ruína. */
    public int levelAt(int tile) {
        return level[tile];
    }

    /** O nome, em número, da vila de que ela era. */
    int nameAt(int tile) {
        return name[tile];
    }

    public int raisedAt(int tile) {
        return raised[tile];
    }

    void raise(int tile, int workSeconds) {
        raised[tile] = (byte) workSeconds;
    }

    /** De 0 a 1, o quanto ainda está de pé. */
    public float wholeness(int tile) {
        return left[tile] / (float) WHOLE;
    }

    /** Muda quando uma ruína aparece ou some. */
    public int version() {
        return version;
    }

    void leave(int tile, int houseLevel, int villageName) {
        if (houseLevel > Villages.TENT) {
            count(tile, level[tile] == 0 ? 1 : 0);
            level[tile] = (byte) houseLevel;
            left[tile] = (byte) WHOLE;
            raised[tile] = 0;
            name[tile] = villageName;
            version++;
        }
    }

    public void clear(int tile) {
        if (level[tile] != 0) {
            count(tile, -1);
            level[tile] = 0;
            left[tile] = 0;
            version++;
        }
    }

    /** Um segundo: o mato avança, e onde nasce árvore não resta nada. */
    public void update(FloraMap flora, Villages villages) {
        if (++seconds % DECAY_EVERY != 0) {
            return;
        }
        for (int tile = 0; tile < level.length; tile++) {
            // Embaixo de casa nova a ruína é alicerce, e espera a casa ficar pronta.
            if (level[tile] != 0 && villages.villageAt(tile) == Villages.NONE
                    && (--left[tile] == 0 || flora.kindAt(tile) == FloraMap.Kind.TREE)) {
                clear(tile);
            }
        }
    }

    /** A ruína mais perto do tile em que dá para recomeçar, até {@link #REFOUND_TILES}, ou {@link Villages#NONE}. */
    int nearest(int from, Villages villages) {
        return nearest(from, villages, true);
    }

    /** A ruína mais perto cujo nome ninguém usa, mesmo que nela não dê para construir. */
    int nearestToInherit(int from, Villages villages) {
        return nearest(from, villages, false);
    }

    private int nearest(int from, Villages villages, boolean toBuildOn) {
        int best = Villages.NONE;
        int bestDistance = REFOUND_TILES * REFOUND_TILES + 1;
        for (int dy = -REFOUND_TILES; dy <= REFOUND_TILES; dy++) {
            for (int dx = -REFOUND_TILES; dx <= REFOUND_TILES; dx++) {
                int x = from % width + dx;
                int y = from / width + dy;
                int distance = dx * dx + dy * dy;
                if (x >= 0 && x < width && y >= 0 && y < level.length / width
                        && level[y * width + x] != 0 && distance < bestDistance
                        && (toBuildOn ? villages.canRaise(y * width + x) : !villages.isNamed(name[y * width + x]))) {
                    best = y * width + x;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    /** Resposta rápida, e larga, para quem mora longe de qualquer ruína: a maioria, a cada segundo. */
    boolean areNear(int tile) {
        int x = tile % width / BLOCK;
        int y = tile / width / BLOCK;
        for (int by = Math.max(0, y - 1); by <= Math.min(blocks.length / across - 1, y + 1); by++) {
            for (int bx = Math.max(0, x - 1); bx <= Math.min(across - 1, x + 1); bx++) {
                if (blocks[by * across + bx] > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private void count(int tile, int change) {
        blocks[tile / width / BLOCK * across + tile % width / BLOCK] += change;
    }

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(seconds);
        int count = 0;
        for (byte l : level) {
            count += l != 0 ? 1 : 0;
        }
        out.writeInt(count);
        for (int tile = 0; tile < level.length; tile++) {
            if (level[tile] != 0) {
                out.writeInt(tile);
                out.writeByte(level[tile]);
                out.writeByte(left[tile]);
                out.writeInt(name[tile]);
                out.writeByte(raised[tile]);
            }
        }
    }

    void readFrom(DataInput in, int saved) throws IOException {
        seconds = in.readInt();
        version++;
        for (int count = in.readInt(); count > 0; count--) {
            int tile = in.readInt();
            int was = in.readByte();
            int still = in.readByte();
            if (tile < 0 || tile >= level.length || was < Villages.WOOD_HOUSE || was > Villages.BIG_HOUSE
                    || still <= 0 || still > WHOLE) {
                throw new IOException("ruína impossível no save");
            }
            count(tile, level[tile] == 0 ? 1 : 0);
            level[tile] = (byte) was;
            left[tile] = (byte) still;
            name[tile] = in.readInt();
            raised[tile] = saved >= 28 ? in.readByte() : 0;
            if (raised[tile] < 0) {
                throw new IOException("obra impossível no save");
            }
        }
    }
}
