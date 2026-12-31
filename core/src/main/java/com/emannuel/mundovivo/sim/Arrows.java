package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * As flechas no ar. Cada uma voa para onde o alvo estava quando saiu do
 * arco: quem anda depressa escapa, e quem fica parado leva.
 *
 * <p>Só há flecha entre reinos em guerra. Os números e a medida estão em
 * docs/decisoes/0025-povos-diferentes.md. Nada aloca depois da construção.
 */
public final class Arrows {

    /** Quantas cabem no ar ao mesmo tempo. */
    static final int CAPACITY = 512;

    /** Alcance do arco em tiles, segundos entre duas flechas, e vida que uma tira. */
    public static final float REACH = 5f;
    public static final float RELOAD_SECONDS = 2f;
    static final float DAMAGE = 0.16f;

    /** Quem não achou alvo só olha de novo daqui a isto. */
    public static final float LOOK_SECONDS = 0.5f;

    private static final float TILES_PER_SECOND = 9f;
    /** A que distância de onde a flecha cai o alvo ainda é atingido. */
    private static final float HIT_TILES = 0.6f;

    private final Simulation simulation;
    private final CreaturePool pool;

    private final float[] fromX = new float[CAPACITY];
    private final float[] fromY = new float[CAPACITY];
    private final float[] toX = new float[CAPACITY];
    private final float[] toY = new float[CAPACITY];
    private final float[] flown = new float[CAPACITY];
    private final float[] damage = new float[CAPACITY];
    private final int[] target = new int[CAPACITY];
    private final long[] targetId = new long[CAPACITY];
    private final long[] shooter = new long[CAPACITY];
    private final int[] shooterFaction = new int[CAPACITY];
    private int count;

    Arrows(Simulation simulation) {
        this.simulation = simulation;
        this.pool = simulation.creatures();
    }

    public int count() {
        return count;
    }

    /** De 0, no arco, a 1, no chão. */
    public float progress(int i) {
        return flown[i];
    }

    public float fromX(int i) {
        return fromX[i];
    }

    public float fromY(int i) {
        return fromY[i];
    }

    public float toX(int i) {
        return toX[i];
    }

    public float toY(int i) {
        return toY[i];
    }

    /** @return se coube no ar */
    boolean shoot(Creature from, Creature at, float strength) {
        if (count == CAPACITY) {
            return false;
        }
        fromX[count] = from.x;
        fromY[count] = from.y;
        toX[count] = at.x;
        toY[count] = at.y;
        flown[count] = 0f;
        damage[count] = DAMAGE * strength;
        target[count] = at.slot();
        targetId[count] = at.id;
        shooter[count] = from.id;
        shooterFaction[count] = from.factionId;
        count++;
        return true;
    }

    void step(float dt) {
        for (int i = count - 1; i >= 0; i--) {
            float dx = toX[i] - fromX[i];
            float dy = toY[i] - fromY[i];
            flown[i] += TILES_PER_SECOND * dt / Math.max(0.5f, (float) Math.sqrt(dx * dx + dy * dy));
            if (flown[i] >= 1f) {
                land(i);
                remove(i);
            }
        }
    }

    private void land(int i) {
        if (!pool.isAlive(target[i]) || pool.bySlot(target[i]).id != targetId[i]) {
            return;
        }
        Creature c = pool.bySlot(target[i]);
        float dx = c.x - toX[i];
        float dy = c.y - toY[i];
        if (dx * dx + dy * dy <= HIT_TILES * HIT_TILES
                && simulation.relations().hostile(shooterFaction[i], c.factionId)) {
            simulation.pierce(c, damage[i], shooter[i], shooterFaction[i], fromX[i], fromY[i]);
        }
    }

    private void remove(int i) {
        int last = --count;
        fromX[i] = fromX[last];
        fromY[i] = fromY[last];
        toX[i] = toX[last];
        toY[i] = toY[last];
        flown[i] = flown[last];
        damage[i] = damage[last];
        target[i] = target[last];
        targetId[i] = targetId[last];
        shooter[i] = shooter[last];
        shooterFaction[i] = shooterFaction[last];
    }

    void writeTo(DataOutput out) throws IOException {
        out.writeShort(count);
        for (int i = 0; i < count; i++) {
            out.writeFloat(fromX[i]);
            out.writeFloat(fromY[i]);
            out.writeFloat(toX[i]);
            out.writeFloat(toY[i]);
            out.writeFloat(flown[i]);
            out.writeFloat(damage[i]);
            out.writeInt(target[i]);
            out.writeLong(targetId[i]);
            out.writeLong(shooter[i]);
            out.writeInt(shooterFaction[i]);
        }
    }

    void readFrom(DataInput in, int factionCount) throws IOException {
        count = in.readShort();
        if (count < 0 || count > CAPACITY) {
            throw new IOException("flechas demais no save: " + count);
        }
        for (int i = 0; i < count; i++) {
            fromX[i] = in.readFloat();
            fromY[i] = in.readFloat();
            toX[i] = in.readFloat();
            toY[i] = in.readFloat();
            flown[i] = in.readFloat();
            damage[i] = in.readFloat();
            target[i] = in.readInt();
            targetId[i] = in.readLong();
            shooter[i] = in.readLong();
            shooterFaction[i] = in.readInt();
            if (target[i] < 0 || target[i] >= pool.capacity()
                    || shooterFaction[i] < 0 || shooterFaction[i] >= factionCount) {
                throw new IOException("flecha impossível no save");
            }
        }
    }
}
