package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * O que a água deixou para trás: a marca da cheia nas casas, por que cada
 * roda parou, e o que cada vila sabe do que houve no rio.
 *
 * <p>A crônica é do jogador e sabe tudo. A vila só sabe o que alguém dela
 * viu, o que ouviu de quem chegou vivo, ou o vestígio que achou, e por isso
 * duas vilas contam o mesmo dia de jeitos diferentes. O jogo não diz quem
 * tem razão nem o que aquilo quis dizer. Ver docs/decisoes/0029.
 */
public final class Tales {

    public static final int NONE = -1;

    /** O que se viu. Novas só no fim: o número vai no save. */
    public enum View {
        /** A terra subiu no meio do rio. */
        RAISED,
        /** O rio secou, sem se ver por quê. */
        DRY,
        /** A terra do rio cedeu. */
        FELL,
        /** A água chegou até as casas. */
        FLOOD;

        static final View[] VALUES = values();
    }

    /** Como a vila ficou sabendo. Novas só no fim. */
    public enum Way {
        SAW, HEARD, FOUND;

        static final Way[] VALUES = values();
    }

    /** Quantos casos uma vila guarda; cheia, esquece o que soube há mais tempo. */
    public static final int PER_VILLAGE = 6;
    /** Casas marcadas ao mesmo tempo no mundo. */
    static final int MARKS = 96;

    private static final float SEES_TILES = 8f;
    private static final float FINDS_TILES = 3f;

    /** Água guardada que, solta de uma vez, sobe às casas; e a que chega mais longe do leito. */
    static final int FLOOD = 20;
    private static final int GREAT_FLOOD = 40;

    /** Uma roda precisa ficar parada este tanto para o fato ser escrito. */
    private static final int STOPPED_SECONDS = 12;

    private final Simulation simulation;
    private final World world;
    private final Villages villages;
    private final Works works;
    private final Chronicle chronicle;

    private final int[] name = new int[Villages.CAPACITY];
    private final int[] event = new int[Villages.CAPACITY * PER_VILLAGE];
    private final byte[] view = new byte[event.length];
    private final byte[] way = new byte[event.length];
    private final float[] eventAt = new float[event.length];
    private final int[] eventTile = new int[event.length];
    private final float[] learnedAt = new float[event.length];
    private final long[] teller = new long[event.length];
    private final int[] fromVillage = new int[event.length];

    private final int[] wheel = new int[Villages.CAPACITY];
    /** O tile de rio que a empurrava da última vez que girou. */
    private final int[] wheelWater = new int[Villages.CAPACITY];
    /** Há quantos segundos a roda está sem água. */
    private final int[] still = new int[Villages.CAPACITY];
    private final int[] wheelLine = new int[Villages.CAPACITY];

    private int marks;
    private final int[] markTile = new int[MARKS];
    private final int[] markEvent = new int[MARKS];
    private final int[] markDam = new int[MARKS];
    private final float[] markAt = new float[MARKS];

    private int lastFall = NONE;
    private int turn;
    private int version;

    Tales(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.chronicle = simulation.chronicle();
        Arrays.fill(event, NONE);
        Arrays.fill(wheel, NONE);
        Arrays.fill(wheelLine, NONE);
    }

    // --------------------------------------------------------------- consultas

    /** O caso de número {@code i}, de 0 a {@link #PER_VILLAGE} - 1; {@link #NONE}, se não há. */
    public int eventOf(int village, int i) {
        return name[village] == villages.nameSeedOf(village) ? event[village * PER_VILLAGE + i] : NONE;
    }

    public View viewOf(int village, int i) {
        return View.VALUES[view[village * PER_VILLAGE + i]];
    }

    public Way wayOf(int village, int i) {
        return Way.VALUES[way[village * PER_VILLAGE + i]];
    }

    /** Quando foi, e quando a vila soube. */
    public float happenedAt(int village, int i) {
        return eventAt[village * PER_VILLAGE + i];
    }

    public float learnedAt(int village, int i) {
        return learnedAt[village * PER_VILLAGE + i];
    }

    public int tileOf(int village, int i) {
        return eventTile[village * PER_VILLAGE + i];
    }

    /** Quem viu, contou ou achou; {@link #NONE} quando foi a vila toda. */
    public long tellerOf(int village, int i) {
        return teller[village * PER_VILLAGE + i];
    }

    /** O nome, em número, da vila de quem contou; zero, se ninguém contou. */
    public int sourceOf(int village, int i) {
        return fromVillage[village * PER_VILLAGE + i];
    }

    /** A linha da crônica em que a roda da vila parou, ou {@link #NONE} se ela não parou por falta de água. */
    public int stoppedLineOf(int village) {
        return wheelLine[village];
    }

    /** A marca da cheia na casa deste tile, ou {@link #NONE}. */
    public int markAt(int tile) {
        for (int i = 0; i < marks; i++) {
            if (markTile[i] == tile) {
                return i;
            }
        }
        return NONE;
    }

    public int markCount() {
        return marks;
    }

    public int markedTile(int mark) {
        return markTile[mark];
    }

    /** Onde ficava a barragem de que veio a água, e quando ela caiu. */
    public int markDamTile(int mark) {
        return markDam[mark];
    }

    public float markedAt(int mark) {
        return markAt[mark];
    }

    // ----------------------------------------------------------------- a água

    /** @return a linha da crônica */
    int damRaised(int tile) {
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.DAM_RAISED, Chronicle.Cause.PLAYER, NONE, tile);
        entry.village = villages.nameSeedNear(tile % world.width(), tile / world.width());
        witness(entry.id, View.RAISED, tile);
        return entry.id;
    }

    /**
     * Uma barragem caiu, e o que ela guardava desce.
     *
     * @param raised a linha em que ela subiu, ou {@link #NONE}
     * @return a linha em que ela caiu
     */
    int damFell(int tile, int water, int raised, Chronicle.Cause cause) {
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.DAM_FELL, cause, NONE, tile);
        entry.village = villages.nameSeedNear(tile % world.width(), tile / world.width());
        entry.amount = water;
        entry.because = raised;
        lastFall = entry.id;
        int id = entry.id;
        witness(id, View.FELL, tile);
        if (water >= FLOOD) {
            entry.otherAmount = markHouses(id, tile, water);
        }
        return id;
    }

    /** A água desce tantos tiles quanto havia guardado, e marca as casas da beira. */
    private int markHouses(int id, int dam, int water) {
        Waters waters = simulation.waters();
        int reach = water >= GREAT_FLOOD ? 2 : 1;
        int houses = 0;
        int tile = waters.nextOf(dam);
        for (int step = 0; step < water && tile != Waters.NONE && waters.isBed(tile); step++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    int x = tile % world.width() + dx;
                    int y = tile / world.width() + dy;
                    if (world.inBounds(x, y) && villages.villageAt(world.index(x, y)) != Villages.NONE
                            && mark(world.index(x, y), id, dam)) {
                        houses++;
                        learn(villages.villageAt(world.index(x, y)), id, View.FLOOD, Way.SAW,
                                simulation.elapsedSeconds(), dam, NONE, 0);
                    }
                }
            }
            int next = waters.nextOf(tile);
            tile = next == tile ? Waters.NONE : next;
        }
        return houses;
    }

    /** @return se a casa ganhou a marca agora, e não já nesta mesma cheia */
    private boolean mark(int tile, int id, int dam) {
        int i = markAt(tile);
        if (i != NONE && markEvent[i] == id) {
            return false;
        }
        if (i == NONE) {
            if (marks == MARKS) {
                System.arraycopy(markTile, 1, markTile, 0, MARKS - 1);
                System.arraycopy(markEvent, 1, markEvent, 0, MARKS - 1);
                System.arraycopy(markDam, 1, markDam, 0, MARKS - 1);
                System.arraycopy(markAt, 1, markAt, 0, MARKS - 1);
                marks--;
            }
            i = marks++;
        }
        markTile[i] = tile;
        markEvent[i] = id;
        markDam[i] = dam;
        markAt[i] = simulation.elapsedSeconds();
        version++;
        return true;
    }

    // ------------------------------------------------------------- um segundo

    /** Chamar depois da água e das obras. */
    void update() {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v)) {
                if (name[v] != villages.nameSeedOf(v)) {
                    forget(v);
                }
                watchWheel(v);
            }
        }
        for (int i = marks - 1; i >= 0; i--) {
            if (villages.villageAt(markTile[i]) == Villages.NONE) {
                marks--;
                System.arraycopy(markTile, i + 1, markTile, i, marks - i);
                System.arraycopy(markEvent, i + 1, markEvent, i, marks - i);
                System.arraycopy(markDam, i + 1, markDam, i, marks - i);
                System.arraycopy(markAt, i + 1, markAt, i, marks - i);
                version++;
            }
        }
        // Uma barragem por segundo: quem passa por ela acha o vestígio.
        turn = (turn + 1) % Waters.CAPACITY;
        int dam = simulation.waters().damInPlace(turn);
        if (dam != Waters.NONE) {
            findTrace(dam);
        }
    }

    private void forget(int v) {
        name[v] = villages.nameSeedOf(v);
        Arrays.fill(event, v * PER_VILLAGE, (v + 1) * PER_VILLAGE, NONE);
        wheel[v] = NONE;
        still[v] = 0;
        wheelLine[v] = NONE;
    }

    /** Só leva a culpa a água que faltou a uma roda que girava. */
    private void watchWheel(int v) {
        int mill = works.waterMillOf(v);
        if (mill == Villages.NONE) {
            wheel[v] = NONE;
            still[v] = 0;
            wheelLine[v] = NONE;
            return;
        }
        if (works.isMillTurning(v)) {
            if (wheelLine[v] != NONE) {
                Chronicle.Entry stop = chronicle.find(wheelLine[v]);
                if (stop == null || stop.cause != Chronicle.Cause.THIRST) {
                    tellItTurns(v, mill);
                }
                wheelLine[v] = NONE;
            }
            wheel[v] = mill;
            wheelWater[v] = simulation.waters().besideOf(mill);
            still[v] = 0;
        } else if (wheel[v] == mill && wheelLine[v] == NONE && ++still[v] >= STOPPED_SECONDS) {
            tellItStopped(v, mill);
        }
    }

    private void tellItTurns(int v, int mill) {
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.WHEEL_TURNS, Chronicle.Cause.WATER,
                villages.factionOf(v), mill);
        entry.village = villages.nameSeedOf(v);
        Chronicle.Entry fall = chronicle.find(lastFall);
        entry.because = fall != null && fall.id > wheelLine[v] ? fall.id : wheelLine[v];
    }

    private void tellItStopped(int v, int mill) {
        Waters waters = simulation.waters();
        int dam = waters.holderAbove(wheelWater[v]);
        int drinker = dam == Waters.NONE ? waters.drinkerAbove(wheelWater[v]) : Waters.NONE;
        int told = drinker == Waters.NONE ? NONE : thirstToldAt(mill);
        if (told != NONE) {
            wheelLine[v] = told;
            return;
        }
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.WHEEL_STOPPED,
                dam != Waters.NONE ? Chronicle.Cause.WATER : drinker != Waters.NONE ? Chronicle.Cause.THIRST
                        : Chronicle.Cause.UNKNOWN, villages.factionOf(v), mill);
        entry.village = villages.nameSeedOf(v);
        entry.amount = drinker == Waters.NONE ? 0 : villages.nameSeedOf(drinker);
        entry.because = dam == Waters.NONE ? NONE : waters.lineOf(dam);
        wheelLine[v] = entry.id;
        if (dam != Waters.NONE && waters.lineOf(dam) != NONE && villages.residentsOf(v) > 0) {
            learn(v, waters.lineOf(dam), View.DRY, Way.SAW, simulation.elapsedSeconds(), mill, NONE, 0);
        }
    }

    /** Roda no limite para e volta conforme a vila cresce: isso se escreve uma vez, e não a cada estiagem. */
    private int thirstToldAt(int mill) {
        for (int i = 0; i < chronicle.historyCount(); i++) {
            Chronicle.Entry entry = chronicle.history(i);
            if (entry.kind == Chronicle.Kind.WHEEL_STOPPED && entry.tile == mill
                    && entry.cause == Chronicle.Cause.THIRST) {
                return entry.id;
            }
        }
        return NONE;
    }

    // ------------------------------------------------------- quem fica sabendo

    /** Quem estava acordado e perto viu: um por vila basta, o mais próximo. */
    private void witness(int id, View what, int tile) {
        float now = simulation.elapsedSeconds();
        CreaturePool pool = simulation.creatures();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                continue;
            }
            Creature nearest = null;
            float best = SEES_TILES * SEES_TILES;
            for (int i = 0, n = pool.activeCount(); i < n; i++) {
                Creature c = pool.activeAt(i);
                float away = squared(c, tile);
                if (away <= best && isAtHome(c, v) && (nearest == null || away < best)) {
                    best = away;
                    nearest = c;
                }
            }
            if (nearest != null) {
                learn(v, id, what, Way.SAW, now, tile, nearest.id, 0);
            }
        }
        simulation.journeys().witness(id, what, tile, SEES_TILES);
    }

    /** Quem dá com terra erguida no rio e não sabe de nada conta em casa que achou. */
    private void findTrace(int tile) {
        int line = simulation.waters().lineOf(simulation.waters().damAt(tile));
        if (line == NONE) {
            return;
        }
        CreaturePool pool = simulation.creatures();
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (squared(c, tile) > FINDS_TILES * FINDS_TILES || c.factionId < 0) {
                continue;
            }
            int home = villages.homeOf(c.factionId, c.x, c.y);
            if (home != Villages.NONE && isAtHome(c, home)) {
                learn(home, line, View.RAISED, Way.FOUND, simulation.elapsedSeconds(), tile, c.id, 0);
            }
        }
        simulation.journeys().witness(line, View.RAISED, tile, FINDS_TILES);
    }

    private boolean isAtHome(Creature c, int village) {
        return c.state != CreatureState.SLEEPING && c.state != CreatureState.TRAVELLING
                && villages.factionOf(village) == c.factionId && villages.homeOf(c.factionId, c.x, c.y) == village;
    }

    private float squared(Creature c, int tile) {
        float dx = tile % world.width() + 0.5f - c.x;
        float dy = tile / world.width() + 0.5f - c.y;
        return dx * dx + dy * dy;
    }

    /**
     * A vila guarda o caso, se é novidade para ela: a mesma coisa vista do
     * mesmo jeito não entra duas vezes, e quem já viu não precisa de vestígio.
     */
    boolean learn(int v, int id, View what, Way how, float when, int tile, long who, int source) {
        if (name[v] != villages.nameSeedOf(v)) {
            forget(v);
        }
        int free = v * PER_VILLAGE;
        for (int i = v * PER_VILLAGE; i < (v + 1) * PER_VILLAGE; i++) {
            if (event[i] == id && (view[i] == what.ordinal() || how == Way.FOUND)) {
                return false;
            }
            if (event[free] != NONE && (event[i] == NONE || learnedAt[i] < learnedAt[free])) {
                free = i;
            }
        }
        event[free] = id;
        view[free] = (byte) what.ordinal();
        way[free] = (byte) how.ordinal();
        eventAt[free] = when;
        eventTile[free] = tile;
        learnedAt[free] = simulation.elapsedSeconds();
        teller[free] = who;
        fromVillage[free] = source;
        version++;
        return true;
    }

    /**
     * Quem saiu de uma vila em {@code left} chegou a outra: conta o que lá se
     * sabia ao partir, e nota as marcas da água nas casas daqui.
     */
    void tell(int from, int fromName, float left, int to, long messenger) {
        for (int i = 0; i < PER_VILLAGE; i++) {
            int k = from * PER_VILLAGE + i;
            if (name[from] == fromName && event[k] != NONE && learnedAt[k] <= left) {
                learn(to, event[k], View.VALUES[view[k]], Way.HEARD, eventAt[k], eventTile[k], messenger, fromName);
            }
        }
    }

    /** O viajante volta de uma vila com casas marcadas pela água, ou {@link #NONE}. */
    int markIn(int village) {
        for (int i = 0; i < marks; i++) {
            if (villages.villageAt(markTile[i]) == village) {
                return i;
            }
        }
        return NONE;
    }

    int eventOfMark(int mark) {
        return markEvent[mark];
    }

    /** Muda quando uma marca aparece ou some, e quando uma vila fica sabendo de algo. */
    public int version() {
        return version;
    }

    // ------------------------------------------------------- salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(turn);
        out.writeInt(lastFall);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(name[v]);
            out.writeInt(wheel[v]);
            out.writeInt(wheelWater[v]);
            out.writeInt(still[v]);
            out.writeInt(wheelLine[v]);
            for (int i = v * PER_VILLAGE; i < (v + 1) * PER_VILLAGE; i++) {
                out.writeInt(event[i]);
                if (event[i] == NONE) {
                    continue;
                }
                out.writeByte(view[i]);
                out.writeByte(way[i]);
                out.writeFloat(eventAt[i]);
                out.writeInt(eventTile[i]);
                out.writeFloat(learnedAt[i]);
                out.writeLong(teller[i]);
                out.writeInt(fromVillage[i]);
            }
        }
        out.writeInt(marks);
        for (int i = 0; i < marks; i++) {
            out.writeInt(markTile[i]);
            out.writeInt(markEvent[i]);
            out.writeInt(markDam[i]);
            out.writeFloat(markAt[i]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        turn = in.readInt();
        require(turn >= 0 && turn < Waters.CAPACITY);
        lastFall = in.readInt();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            name[v] = in.readInt();
            wheel[v] = in.readInt();
            wheelWater[v] = readTile(in);
            still[v] = in.readInt();
            wheelLine[v] = in.readInt();
            for (int i = v * PER_VILLAGE; i < (v + 1) * PER_VILLAGE; i++) {
                event[i] = in.readInt();
                if (event[i] == NONE) {
                    continue;
                }
                view[i] = in.readByte();
                way[i] = in.readByte();
                eventAt[i] = in.readFloat();
                eventTile[i] = readTile(in);
                learnedAt[i] = in.readFloat();
                teller[i] = in.readLong();
                fromVillage[i] = in.readInt();
                require(view[i] >= 0 && view[i] < View.VALUES.length && way[i] >= 0 && way[i] < Way.VALUES.length);
            }
        }
        marks = in.readInt();
        require(marks >= 0 && marks <= MARKS);
        for (int i = 0; i < marks; i++) {
            markTile[i] = readTile(in);
            markEvent[i] = in.readInt();
            markDam[i] = readTile(in);
            markAt[i] = in.readFloat();
        }
        version++;
    }

    private int readTile(DataInput in) throws IOException {
        int tile = in.readInt();
        require(tile >= 0 && tile < world.tileCount());
        return tile;
    }

    private static void require(boolean condition) throws IOException {
        if (!condition) {
            throw new IOException("lembrança impossível no save");
        }
    }
}
