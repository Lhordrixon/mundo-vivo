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

    /** Quantas viagens com carga firmam o chão para sempre. */
    static final int LOADS_FOR_ROAD = 8;

    private final byte[] wear;
    /** Quantas viagens já passaram; de {@link #LOADS_FOR_ROAD} em diante, é estrada. */
    private final byte[] loads;
    private int roads;
    private int cursor;

    public TrailMap(World world) {
        wear = new byte[world.tileCount()];
        loads = new byte[world.tileCount()];
    }

    /** Passou uma viagem de uma vila a outra. @return se o tile virou estrada agora */
    public boolean carry(int tile) {
        if (loads[tile] >= LOADS_FOR_ROAD) {
            return false;
        }
        loads[tile]++;
        roads += isRoad(tile) ? 1 : 0;
        return isRoad(tile);
    }

    /** Põe estrada de uma vez: na água, é uma ponte. */
    public void layRoad(int tile) {
        if (!isRoad(tile)) {
            loads[tile] = LOADS_FOR_ROAD;
            roads++;
        }
    }

    /** Chão firmado: não se refaz sozinho. */
    public boolean isRoad(int tile) {
        return loads[tile] >= LOADS_FOR_ROAD;
    }

    /** Num rio, há tábuas por onde passar. */
    public boolean isPassage(int tile) {
        return isRoad(tile) || levelAt(tile) == 2;
    }

    /** Quantos tiles de estrada e ponte há no mundo. */
    public int roads() {
        return roads;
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
        return isRoad(tile) || wear[tile] >= PATH + more ? 2 : wear[tile] >= WORN + more ? 1 : 0;
    }

    public int wearAt(int tile) {
        return isRoad(tile) ? MOST : wear[tile];
    }

    public void clear(int tile) {
        wear[tile] = 0;
        roads -= isRoad(tile) ? 1 : 0;
        loads[tile] = 0;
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

    /** Só os tiles por onde alguma viagem passou: quase todo o mapa fica de fora. */
    public void writeLoads(DataOutput out) throws IOException {
        int used = 0;
        for (byte load : loads) {
            used += load == 0 ? 0 : 1;
        }
        out.writeInt(used);
        for (int tile = 0; tile < loads.length; tile++) {
            if (loads[tile] != 0) {
                out.writeInt(tile);
                out.writeByte(loads[tile]);
            }
        }
    }

    public void readLoads(DataInput in) throws IOException {
        for (int left = in.readInt(); left > 0; left--) {
            int tile = in.readInt();
            byte load = in.readByte();
            if (tile < 0 || tile >= loads.length || load < 1 || load > LOADS_FOR_ROAD) {
                throw new IOException("estrada impossível no save: tile " + tile);
            }
            loads[tile] = load;
            roads += isRoad(tile) ? 1 : 0;
        }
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
