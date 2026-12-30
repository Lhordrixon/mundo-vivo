package com.emannuel.mundovivo.sim.ecology;

import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * O chão gasto de tanto passarem: onde muita gente anda, nasce um caminho.
 *
 * <p>Cada pessoa que entra num tile gasta um pouco dele, e o tempo o refaz.
 * Ninguém desenha caminho: ele aparece entre os lugares que as pessoas usam,
 * e some quando deixam de usar.
 */
public final class TrailMap {

    static final int MOST = 120;

    /** Gasto a partir do qual o chão aparece batido, e a partir do qual é caminho. */
    private static final int WORN = 14;
    private static final int PATH = 30;

    private static final int FOOTPRINT = 1;

    /** De quantos em quantos segundos cada tile se refaz um pouco. */
    static final int ROUND_SECONDS = 8;

    /** Uma parte em tantas do gasto some a cada visita. */
    private static final int HEALING = 16;

    private final byte[] wear;
    private int cursor;

    public TrailMap(World world) {
        wear = new byte[world.tileCount()];
    }

    /** Alguém entrou no tile. */
    public void tread(int tile) {
        wear[tile] = (byte) Math.min(MOST, wear[tile] + FOOTPRINT);
    }

    /** 0: chão inteiro; 1: batido; 2: caminho. */
    public int levelAt(int tile) {
        return levelAt(tile, 0);
    }

    /** O mesmo, pedindo {@code more} de gasto a mais para cada nível. */
    public int levelAt(int tile, int more) {
        return wear[tile] >= PATH + more ? 2 : wear[tile] >= WORN + more ? 1 : 0;
    }

    public int wearAt(int tile) {
        return wear[tile];
    }

    public void clear(int tile) {
        wear[tile] = 0;
    }

    /** Um segundo: a fatia da vez se refaz. */
    public void update() {
        int slice = (wear.length + ROUND_SECONDS - 1) / ROUND_SECONDS;
        for (int i = 0; i < slice; i++) {
            // Quanto mais gasto, mais se refaz: o que fica é o movimento de agora.
            wear[cursor] -= (byte) ((wear[cursor] + HEALING - 1) / HEALING);
            cursor = cursor + 1 == wear.length ? 0 : cursor + 1;
        }
    }

    public void writeTo(DataOutput out) throws IOException {
        out.writeInt(cursor);
        out.write(wear);
    }

    public void readFrom(DataInput in) throws IOException {
        cursor = in.readInt();
        in.readFully(wear);
        boolean valid = cursor >= 0 && cursor < wear.length;
        for (byte w : wear) {
            valid &= w >= 0 && w <= MOST;
        }
        if (!valid) {
            throw new IOException("caminho impossível no save");
        }
    }
}
