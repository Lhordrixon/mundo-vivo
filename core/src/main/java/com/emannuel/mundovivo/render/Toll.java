package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Forces;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;

/**
 * O balanço de um meteoro: o que havia de pé em volta antes, e o que ainda há
 * depois que o fogo que ele acendeu se apagou. Só olha.
 */
public final class Toll {

    /** Até onde se conta, e por quanto tempo se espera o fogo acabar. */
    private static final int REACH_TILES = 9;
    private static final float WAIT_SECONDS = 9f;

    private static final int HOUSES = 0;
    private static final int FIELDS = 1;
    private static final int MILLS = 2;
    private static final int DEPOTS = 3;
    private static final int FORGES = 4;
    private static final int KINDS = 5;

    private final Simulation simulation;
    private final int[] before = new int[KINDS];
    private final int[] least = new int[KINDS];
    private final int[] now = new int[KINDS];
    private int tile = -1;
    private float countAt;

    public Toll(Simulation simulation) {
        this.simulation = simulation;
    }

    public boolean isCounting() {
        return tile >= 0 && countAt > 0f || falling() >= 0;
    }

    /** O meteoro que ainda desce, ou -1. */
    private int falling() {
        Forces forces = simulation.forces();
        for (int slot = 0; slot < Forces.CAPACITY; slot++) {
            if (forces.kindOf(slot) == Forces.Kind.METEOR) {
                return slot;
            }
        }
        return -1;
    }

    /** Bateu aqui. O que havia antes já foi contado enquanto ele descia. */
    public void start(int impactTile) {
        tile = impactTile;
        countAt = simulation.elapsedSeconds() + WAIT_SECONDS;
        System.arraycopy(before, 0, least, 0, before.length);
    }

    /** Chamar uma vez por quadro. @return o balanço, uma vez só, quando ele fecha */
    public String update() {
        int slot = falling();
        if (slot >= 0) {
            count(simulation.world().index((int) simulation.forces().xOf(slot), (int) simulation.forces().yOf(slot)), before);
        }
        if (tile < 0 || countAt <= 0f) {
            return null;
        }
        count(tile, now);
        for (int i = 0; i < now.length; i++) {
            least[i] = Math.min(least[i], now[i]);
        }
        if (simulation.elapsedSeconds() < countAt) {
            return null;
        }
        countAt = 0f;
        Chronicle.Entry entry = simulation.chronicle().find(simulation.forces().lastImpactLine());
        return sentence(entry == null ? 0 : entry.amount, before[HOUSES] - least[HOUSES], before[MILLS] - least[MILLS],
                before[DEPOTS] - least[DEPOTS], before[FORGES] - least[FORGES], before[FIELDS] - least[FIELDS], now[HOUSES] - least[HOUSES]);
    }

    private void count(int middle, int[] into) {
        java.util.Arrays.fill(into, 0);
        int width = simulation.world().width();
        for (int dy = -REACH_TILES; dy <= REACH_TILES; dy++) {
            for (int dx = -REACH_TILES; dx <= REACH_TILES; dx++) {
                int x = middle % width + dx;
                int y = middle / width + dy;
                if (!simulation.world().inBounds(x, y)) {
                    continue;
                }
                int at = y * width + x;
                Works.Place place = simulation.works().placeAt(at);
                into[HOUSES] += simulation.villages().villageAt(at) != Villages.NONE ? 1 : 0;
                into[FIELDS] += place == Works.Place.FIELD ? 1 : 0;
                into[MILLS] += place == Works.Place.MILL || place == Works.Place.WATERMILL ? 1 : 0;
                into[DEPOTS] += place == Works.Place.DEPOT ? 1 : 0;
                into[FORGES] += place == Works.Place.FORGE ? 1 : 0;
            }
        }
    }

    /** @param raised quantas das casas caídas já estão de pé outra vez */
    static String sentence(int dead, int houses, int mills, int depots, int forges, int fields, int raised) {
        StringBuilder lost = new StringBuilder();
        add(lost, dead, " morte", " mortes");
        add(lost, houses, " casa no chão", " casas no chão");
        add(lost, mills, " moinho", " moinhos");
        add(lost, depots, " depósito", " depósitos");
        add(lost, forges, " forja", " forjas");
        add(lost, fields, " canteiro perdido", " canteiros perdidos");
        if (lost.length() == 0) {
            return "O meteoro não levou nada além do chão";
        }
        return "O meteoro levou: " + lost + (raised > 0 ? ". " + raised + " já de pé outra vez" : houses > 0 ? ". Quem ficou reergue" : "");
    }

    private static void add(StringBuilder text, int count, String one, String many) {
        if (count > 0) {
            text.append(text.length() == 0 ? "" : ", ").append(count).append(count == 1 ? one : many);
        }
    }
}
