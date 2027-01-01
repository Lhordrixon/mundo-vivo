package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Os barcos das vilas da costa: o cais, o barco de pesca que sai e volta
 * com peixe para o depósito, a balsa que leva gente de uma vila cheia para
 * outra do mesmo reino pelo mar, e o farol que deixa pescar de noite.
 *
 * <p>Barco não é criatura: não come, não morre, não luta. Quem viaja na
 * balsa é gente de verdade, que fica parada a bordo até desembarcar.
 */
public final class Boats {

    public static final int NONE = -1;
    public static final int CAPACITY = 24;
    public static final int SEATS = 3;
    static final int PATH = 160;

    public enum Kind { FISHER, FERRY;
        static final Kind[] VALUES = values();
    }

    public enum Leg { MOORED, OUT, FISHING, BACK, LOADING, CROSSING, LANDING, RETURNING;
        static final Leg[] VALUES = values();
    }

    static final int PIER_TILES = 9;
    static final int FISHER_RESIDENTS = 4;
    static final int FERRY_RESIDENTS = 16;
    private static final int FERRY_APART = 20;
    private static final int SEA_NEEDED = 40;
    private static final int FISH_NEAR = 6;
    private static final int FISH_FAR = 13;
    static final float SPEED = 1.5f;
    static final float FISH_SECONDS = 7f;
    static final float REST_SECONDS = 8f;
    static final float LOAD_SECONDS = 16f;
    static final float FERRY_REST = 50f;
    public static final int CATCH = 1;
    static final int LIGHT_TRIPS = 2;
    static final int LIGHT_HOUSES = 5;
    static final float LIGHT_SECONDS = 20f;
    private static final int BOARD_TILES = 12;

    private final Simulation simulation;
    private final World world;
    private final Villages villages;
    private final Works works;
    private final CreaturePool pool;

    private final int[] seed = new int[Villages.CAPACITY];
    private final int[] pier = new int[Villages.CAPACITY];
    private final int[] dock = new int[Villages.CAPACITY];
    private final int[] trips = new int[Villages.CAPACITY];
    private final float[] light = new float[Villages.CAPACITY];
    private final float[] ferryRest = new float[Villages.CAPACITY];

    private final int[] home = new int[CAPACITY];
    private final Kind[] kind = new Kind[CAPACITY];
    private final Leg[] leg = new Leg[CAPACITY];
    private final float[] x = new float[CAPACITY];
    private final float[] y = new float[CAPACITY];
    private final boolean[] left = new boolean[CAPACITY];
    private final float[] time = new float[CAPACITY];
    private final int[] dest = new int[CAPACITY];
    private final int[] length = new int[CAPACITY];
    private final int[] at = new int[CAPACITY];
    private final int[] path = new int[CAPACITY * PATH];
    private final int[] seat = new int[CAPACITY * SEATS];

    /** Em que barco está quem ocupa cada vaga do pool, ou {@link #NONE}. */
    private final byte[] boatOf;

    private final int[] queue;
    private final int[] from;
    private final int[] depth;
    private final int[] stamp;
    private int stampNow;
    private final short[] land;
    private int landVersion = -1;

    private float second;
    private int tick;
    private int caught;
    private int crossings;

    Boats(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.pool = simulation.creatures();
        Arrays.fill(seed, Integer.MIN_VALUE);
        Arrays.fill(pier, NONE);
        Arrays.fill(dock, NONE);
        Arrays.fill(home, NONE);
        Arrays.fill(kind, Kind.FISHER);
        Arrays.fill(leg, Leg.MOORED);
        Arrays.fill(dest, NONE);
        Arrays.fill(seat, NONE);
        boatOf = new byte[pool.capacity()];
        Arrays.fill(boatOf, (byte) NONE);
        int tiles = world.tileCount();
        queue = new int[tiles];
        from = new int[tiles];
        depth = new int[tiles];
        stamp = new int[tiles];
        land = new short[tiles];
    }

    // --------------------------------------------------------------- consultas

    public boolean has(int village) {
        return village >= 0 && villages.exists(village) && seed[village] == villages.nameSeedOf(village);
    }

    /** O tile de mar onde o barco encosta, ou {@link #NONE}. */
    public int pierOf(int village) {
        return has(village) ? pier[village] : NONE;
    }

    /** O chão de onde se embarca. */
    public int dockOf(int village) {
        return has(village) ? dock[village] : NONE;
    }

    /** De 0, nada, a 1, farol aceso. */
    public float lighthouse(int village) {
        return has(village) ? light[village] : 0f;
    }

    public boolean isActive(int boat) {
        return home[boat] != NONE;
    }

    public int homeOf(int boat) {
        return home[boat];
    }

    public Kind kindOf(int boat) {
        return kind[boat];
    }

    public Leg legOf(int boat) {
        return leg[boat];
    }

    public float xOf(int boat) {
        return x[boat];
    }

    public float yOf(int boat) {
        return y[boat];
    }

    public boolean facesLeft(int boat) {
        return left[boat];
    }

    public int aboard(int boat) {
        int n = 0;
        for (int k = 0; k < SEATS; k++) {
            int slot = seat[boat * SEATS + k];
            if (slot != NONE && boatOf[slot] == boat) {
                n++;
            }
        }
        return n;
    }

    public int count(Kind which) {
        int n = 0;
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] != NONE && kind[b] == which) {
                n++;
            }
        }
        return n;
    }

    /** Quantos peixes já chegaram a algum depósito. */
    public int caught() {
        return caught;
    }

    /** Quantas travessias desembarcaram gente. */
    public int crossings() {
        return crossings;
    }

    public boolean carries(Creature c) {
        return boatOf[c.slot()] != NONE;
    }

    private boolean isSea(int tile) {
        TileType type = world.tileAtUnsafe(tile % world.width(), tile / world.width());
        return type == TileType.OCEAN || type == TileType.SHALLOW_WATER || type == TileType.DEEP_OCEAN;
    }

    private boolean isGround(int tile) {
        TileType type = world.tileAtUnsafe(tile % world.width(), tile / world.width());
        return type.walkable() && type != TileType.RIVER && type != TileType.DAM;
    }

    // -------------------------------------------------------------- embarque

    /** Quem viaja não anda, não come, não trabalha: vai onde o barco vai. */
    void hold(Creature c) {
        int b = boatOf[c.slot()];
        int k = 0;
        while (k < SEATS - 1 && seat[b * SEATS + k] != c.slot()) {
            k++;
        }
        simulation.ferry(c, x[b] + (k - 1) * 0.45f, y[b]);
    }

    /** Quem morre a bordo deixa o lugar. */
    void forget(Creature c) {
        boatOf[c.slot()] = (byte) NONE;
    }

    /**
     * A balsa chama quem está à toa perto do cais. Quem chega embarca.
     *
     * @return o tile do embarque, ou {@link #NONE} se não há balsa esperando
     */
    int callFor(Creature c) {
        if (c.factionId < 0 || c.soldier || c.cargo != Works.Good.NONE || !c.isAdult(simulation.config())) {
            return NONE;
        }
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE || !has(v) || dock[v] == NONE) {
            return NONE;
        }
        int b = ferryOf(v);
        if (b == NONE || leg[b] != Leg.LOADING || aboard(b) >= SEATS) {
            return NONE;
        }
        int width = world.width();
        float dx = dock[v] % width + 0.5f - c.x;
        float dy = dock[v] / width + 0.5f - c.y;
        float distance = dx * dx + dy * dy;
        if (distance > BOARD_TILES * BOARD_TILES) {
            return NONE;
        }
        if (distance <= 1.7f) {
            for (int k = 0; k < SEATS; k++) {
                int slot = seat[b * SEATS + k];
                if (slot == NONE || boatOf[slot] != b) {
                    seat[b * SEATS + k] = c.slot();
                    boatOf[c.slot()] = (byte) b;
                    c.state = CreatureState.WANDERING;
                    c.targetTile = -1;
                    break;
                }
            }
            return NONE;
        }
        return dock[v];
    }

    private int ferryOf(int village) {
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] == village && kind[b] == Kind.FERRY) {
                return b;
            }
        }
        return NONE;
    }

    private int fisherOf(int village) {
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] == village && kind[b] == Kind.FISHER) {
                return b;
            }
        }
        return NONE;
    }

    private int freeBoat() {
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] == NONE) {
                return b;
            }
        }
        return NONE;
    }

    // ------------------------------------------------------------------ o mar

    /**
     * Busca em largura pelo mar a partir de um tile.
     *
     * @param goal onde parar, ou {@link #NONE} para só espalhar
     * @return quantos tiles entraram na fila
     */
    private int spread(int start, int goal, int limit) {
        stampNow++;
        int width = world.width();
        int tail = 0;
        queue[tail++] = start;
        stamp[start] = stampNow;
        depth[start] = 0;
        from[start] = NONE;
        for (int head = 0; head < tail; head++) {
            int tile = queue[head];
            if (tile == goal) {
                return tail;
            }
            if (depth[tile] >= limit) {
                continue;
            }
            int tx = tile % width;
            int ty = tile / width;
            for (int side = 0; side < 4; side++) {
                int nx = tx + (side == 0 ? -1 : side == 1 ? 1 : 0);
                int ny = ty + (side == 2 ? -1 : side == 3 ? 1 : 0);
                if (!world.inBounds(nx, ny)) {
                    continue;
                }
                int next = world.index(nx, ny);
                if (stamp[next] == stampNow || !isSea(next)) {
                    continue;
                }
                stamp[next] = stampNow;
                depth[next] = depth[tile] + 1;
                from[next] = tile;
                queue[tail++] = next;
            }
        }
        return tail;
    }

    /** Guarda no barco o caminho do começo da última busca até o tile. @return se coube */
    private boolean keepPath(int b, int end) {
        int steps = depth[end] + 1;
        if (steps > PATH) {
            return false;
        }
        int tile = end;
        for (int i = steps - 1; i >= 0; i--) {
            path[b * PATH + i] = tile;
            tile = from[tile];
        }
        length[b] = steps;
        at[b] = 0;
        return true;
    }

    private boolean isCrater(int tile) {
        return simulation.forces().isEmber(tile % world.width() + 0.5f, tile / world.width() + 0.5f);
    }

    private void findPier(int v) {
        int width = world.width();
        int c = villages.centerOf(v);
        int cx = c % width;
        int cy = c / width;
        int best = NONE;
        int bestDock = NONE;
        int bestDistance = Integer.MAX_VALUE;
        for (int dy = -PIER_TILES; dy <= PIER_TILES; dy++) {
            for (int dx = -PIER_TILES; dx <= PIER_TILES; dx++) {
                int tx = cx + dx;
                int ty = cy + dy;
                if (!world.inBounds(tx, ty) || dx * dx + dy * dy >= bestDistance || !isSea(world.index(tx, ty))) {
                    continue;
                }
                for (int side = 0; side < 4; side++) {
                    int nx = tx + (side == 0 ? -1 : side == 1 ? 1 : 0);
                    int ny = ty + (side == 2 ? -1 : side == 3 ? 1 : 0);
                    if (world.inBounds(nx, ny) && isGround(world.index(nx, ny)) && !isCrater(world.index(nx, ny))) {
                        best = world.index(tx, ty);
                        bestDock = world.index(nx, ny);
                        bestDistance = dx * dx + dy * dy;
                        break;
                    }
                }
            }
        }
        if (best != NONE && spread(best, NONE, FISH_FAR) >= SEA_NEEDED) {
            pier[v] = best;
            dock[v] = bestDock;
        }
    }

    /** Numera cada pedaço de terra firme, para saber quem mora em ilha diferente. */
    private void labelLand() {
        landVersion = world.version();
        int width = world.width();
        Arrays.fill(land, (short) 0);
        short next = 0;
        for (int start = 0; start < land.length; start++) {
            if (land[start] != 0 || !world.tileAtUnsafe(start % width, start / width).walkable()) {
                continue;
            }
            next++;
            int tail = 0;
            queue[tail++] = start;
            land[start] = next;
            for (int head = 0; head < tail; head++) {
                int tile = queue[head];
                int tx = tile % width;
                int ty = tile / width;
                for (int side = 0; side < 4; side++) {
                    int nx = tx + (side == 0 ? -1 : side == 1 ? 1 : 0);
                    int ny = ty + (side == 2 ? -1 : side == 3 ? 1 : 0);
                    if (world.inBounds(nx, ny) && land[world.index(nx, ny)] == 0
                            && world.tileAtUnsafe(nx, ny).walkable()) {
                        land[world.index(nx, ny)] = next;
                        queue[tail++] = world.index(nx, ny);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- o passo

    void step(float dt) {
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] != NONE) {
                stepBoat(b, dt);
            }
        }
        second += dt;
        if (second < 1f) {
            return;
        }
        second -= 1f;
        tick++;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v)) {
                stepVillage(v);
            }
        }
    }

    private void stepVillage(int v) {
        if (seed[v] != villages.nameSeedOf(v)) {
            seed[v] = villages.nameSeedOf(v);
            pier[v] = NONE;
            dock[v] = NONE;
            trips[v] = 0;
            light[v] = 0f;
            ferryRest[v] = 0f;
            dismiss(v);
        }
        int residents = villages.residentsOf(v);
        if (pier[v] != NONE && (!isSea(pier[v]) || !isGround(dock[v]) || isCrater(dock[v]) || isCrater(pier[v]))) {
            // O mar recuou, a praia afundou, ou um meteoro caiu em cima: o cais fica sem serventia.
            pier[v] = NONE;
            dock[v] = NONE;
            dismiss(v);
        }
        if (pier[v] == NONE) {
            if (residents >= 3 && (tick + v) % 10 == 0) {
                findPier(v);
            }
            return;
        }
        if (ferryRest[v] > 0f) {
            ferryRest[v] -= 1f;
        }
        if (trips[v] >= LIGHT_TRIPS && villages.housesOf(v) >= LIGHT_HOUSES && light[v] < 1f) {
            light[v] = Math.min(1f, light[v] + 1f / LIGHT_SECONDS);
        }
        if (residents >= FISHER_RESIDENTS && fisherOf(v) == NONE) {
            launch(v, Kind.FISHER);
        }
        if (residents >= FERRY_RESIDENTS && ferryRest[v] <= 0f && ferryOf(v) == NONE && (tick + v) % 5 == 0) {
            planFerry(v, residents);
        }
    }

    private int launch(int v, Kind which) {
        int b = freeBoat();
        if (b == NONE) {
            return NONE;
        }
        home[b] = v;
        kind[b] = which;
        leg[b] = Leg.MOORED;
        x[b] = pier[v] % world.width() + 0.5f;
        y[b] = pier[v] / world.width() + 0.5f;
        left[b] = false;
        time[b] = 2f;
        dest[b] = NONE;
        length[b] = 0;
        at[b] = 0;
        Arrays.fill(seat, b * SEATS, b * SEATS + SEATS, NONE);
        return b;
    }

    /** A vila cheia manda gente, pelo mar, à vila do mesmo reino que tem a metade ou menos: de preferência em outra ilha. */
    private void planFerry(int v, int residents) {
        if (landVersion != world.version()) {
            labelLand();
        }
        int width = world.width();
        int faction = villages.factionOf(v);
        int c = villages.centerOf(v);
        int chosen = NONE;
        boolean chosenIsland = false;
        float chosenDistance = Float.MAX_VALUE;
        for (int d = 0; d < Villages.CAPACITY; d++) {
            if (d == v || !villages.exists(d) || !has(d) || pier[d] == NONE || villages.factionOf(d) != faction
                    || villages.residentsOf(d) * 2 > residents) {
                continue;
            }
            boolean island = land[dock[d]] != land[dock[v]];
            float distance = villages.squaredDistance(d, c % width + 0.5f, c / width + 0.5f);
            if (!island && distance < FERRY_APART * FERRY_APART || chosenIsland && !island
                    || chosenIsland == island && distance >= chosenDistance) {
                continue;
            }
            chosen = d;
            chosenIsland = island;
            chosenDistance = distance;
        }
        if (chosen == NONE) {
            ferryRest[v] = 10f;
            return;
        }
        spread(pier[v], pier[chosen], PATH - 1);
        if (stamp[pier[chosen]] != stampNow) {
            ferryRest[v] = 20f; // não há mar que ligue os dois
            return;
        }
        int b = launch(v, Kind.FERRY);
        if (b == NONE || !keepPath(b, pier[chosen])) {
            if (b != NONE) {
                home[b] = NONE;
            }
            ferryRest[v] = 20f;
            return;
        }
        leg[b] = Leg.LOADING;
        time[b] = 0f;
        dest[b] = chosen;
    }

    private void stepBoat(int b, float dt) {
        int v = home[b];
        if (!has(v) || pier[v] == NONE) {
            release(b, true);
            home[b] = NONE;
            return;
        }
        switch (leg[b]) {
            case MOORED:
                time[b] -= dt;
                if (time[b] <= 0f) {
                    if (kind[b] == Kind.FERRY) {
                        home[b] = NONE;
                    } else if (simulation.climate().daylight() < 0.5f && light[v] < 1f) {
                        time[b] = 2f; // sem farol, de noite ninguém sai
                    } else {
                        castOff(b, v);
                    }
                }
                break;
            case OUT:
                if (sail(b, 1, dt)) {
                    leg[b] = Leg.FISHING;
                    time[b] = FISH_SECONDS;
                }
                break;
            case FISHING:
                time[b] -= dt;
                if (time[b] <= 0f) {
                    leg[b] = Leg.BACK;
                }
                break;
            case BACK:
                if (sail(b, -1, dt)) {
                    works.store(v, Works.Good.MEAL, CATCH);
                    caught += CATCH;
                    trips[v]++;
                    leg[b] = Leg.MOORED;
                    time[b] = REST_SECONDS;
                }
                break;
            case LOADING:
                time[b] += dt;
                if (aboard(b) >= SEATS || time[b] >= LOAD_SECONDS) {
                    if (aboard(b) == 0) {
                        home[b] = NONE;
                        ferryRest[v] = 30f;
                    } else {
                        leg[b] = Leg.CROSSING;
                    }
                }
                break;
            case CROSSING:
                if (sail(b, 1, dt)) {
                    int d = dest[b];
                    if (d != NONE && has(d) && dock[d] != NONE && isGround(dock[d])) {
                        land(b, dock[d]);
                        crossings++;
                        leg[b] = Leg.LANDING;
                        time[b] = 2f;
                    } else {
                        leg[b] = Leg.RETURNING; // a vila de lá acabou no caminho: voltam todos
                    }
                }
                break;
            case LANDING:
                time[b] -= dt;
                if (time[b] <= 0f) {
                    leg[b] = Leg.RETURNING;
                }
                break;
            case RETURNING:
                if (sail(b, -1, dt)) {
                    release(b, true);
                    leg[b] = Leg.MOORED;
                    time[b] = 1.5f;
                    ferryRest[v] = FERRY_REST;
                }
                break;
            default:
                break;
        }
    }

    /** Escolhe onde pescar, a alguns tiles do cais, cada vez num lugar. */
    private void castOff(int b, int v) {
        int tail = spread(pier[v], NONE, FISH_FAR);
        int first = 0;
        while (first < tail && depth[queue[first]] < FISH_NEAR) {
            first++;
        }
        if (first >= tail) {
            time[b] = 10f;
            return;
        }
        int pick = first + (int) ((tick * 31L + b * 17L + trips[v] * 7L) % (tail - first));
        if (!keepPath(b, queue[pick])) {
            time[b] = 10f;
            return;
        }
        leg[b] = Leg.OUT;
    }

    /**
     * Anda um pouco ao longo do caminho guardado.
     *
     * @param way +1 para ir, -1 para voltar
     * @return se chegou ao fim
     */
    private boolean sail(int b, int way, float dt) {
        int end = way > 0 ? length[b] - 1 : 0;
        float stride = SPEED * dt;
        int width = world.width();
        while (stride > 0f) {
            if (at[b] == end) {
                return true;
            }
            int next = path[b * PATH + at[b] + way];
            if (!isSea(next)) {
                // O mar gelou ou secou no caminho: o barco aparece de volta no cais.
                x[b] = pier[home[b]] % width + 0.5f;
                y[b] = pier[home[b]] / width + 0.5f;
                at[b] = end = 0;
                release(b, true);
                leg[b] = Leg.MOORED;
                time[b] = REST_SECONDS;
                return false;
            }
            float dx = next % width + 0.5f - x[b];
            float dy = next / width + 0.5f - y[b];
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (dx < -0.01f) {
                left[b] = true;
            } else if (dx > 0.01f) {
                left[b] = false;
            }
            if (distance <= stride) {
                x[b] = next % width + 0.5f;
                y[b] = next / width + 0.5f;
                at[b] += way;
                stride -= distance;
            } else {
                x[b] += dx / distance * stride;
                y[b] += dy / distance * stride;
                stride = 0f;
            }
        }
        return at[b] == end;
    }

    /** Põe em terra quem está a bordo. */
    private void land(int b, int tile) {
        int width = world.width();
        for (int k = 0; k < SEATS; k++) {
            int slot = seat[b * SEATS + k];
            seat[b * SEATS + k] = NONE;
            if (slot == NONE || boatOf[slot] != b) {
                continue;
            }
            boatOf[slot] = (byte) NONE;
            Creature c = pool.bySlot(slot);
            simulation.ferry(c, tile % width + 0.5f, tile / width + 0.5f);
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
        }
    }

    /** Solta quem está a bordo: no cais de casa, se pedido e houver chão; senão, onde estiver. */
    private void release(int b, boolean atHome) {
        int v = home[b];
        if (atHome && v != NONE && dock[v] != NONE && isGround(dock[v])) {
            land(b, dock[v]);
            return;
        }
        for (int k = 0; k < SEATS; k++) {
            int slot = seat[b * SEATS + k];
            seat[b * SEATS + k] = NONE;
            if (slot != NONE && boatOf[slot] == b) {
                boatOf[slot] = (byte) NONE;
            }
        }
    }

    private void dismiss(int v) {
        for (int b = 0; b < CAPACITY; b++) {
            if (home[b] == v) {
                release(b, false);
                home[b] = NONE;
            }
        }
    }

    // ------------------------------------------------------------------ salvar

    void writeTo(DataOutput out) throws IOException {
        out.writeFloat(second);
        out.writeInt(tick);
        out.writeInt(caught);
        out.writeInt(crossings);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(seed[v]);
            out.writeInt(pier[v]);
            out.writeInt(dock[v]);
            out.writeInt(trips[v]);
            out.writeFloat(light[v]);
            out.writeFloat(ferryRest[v]);
        }
        for (int b = 0; b < CAPACITY; b++) {
            out.writeInt(home[b]);
            if (home[b] == NONE) {
                continue;
            }
            out.writeByte(kind[b].ordinal());
            out.writeByte(leg[b].ordinal());
            out.writeFloat(x[b]);
            out.writeFloat(y[b]);
            out.writeBoolean(left[b]);
            out.writeFloat(time[b]);
            out.writeInt(dest[b]);
            out.writeInt(length[b]);
            out.writeInt(at[b]);
            for (int i = 0; i < length[b]; i++) {
                out.writeInt(path[b * PATH + i]);
            }
            for (int k = 0; k < SEATS; k++) {
                int slot = seat[b * SEATS + k];
                out.writeInt(slot != NONE && boatOf[slot] == b ? slot : NONE);
            }
        }
    }

    void readFrom(DataInput in) throws IOException {
        int tiles = world.tileCount();
        second = in.readFloat();
        tick = in.readInt();
        caught = in.readInt();
        crossings = in.readInt();
        landVersion = -1;
        Arrays.fill(boatOf, (byte) NONE);
        Arrays.fill(seat, NONE);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            seed[v] = in.readInt();
            pier[v] = in.readInt();
            dock[v] = in.readInt();
            trips[v] = in.readInt();
            light[v] = in.readFloat();
            ferryRest[v] = in.readFloat();
            if (pier[v] < NONE || pier[v] >= tiles || dock[v] < NONE || dock[v] >= tiles
                    || pier[v] == NONE != (dock[v] == NONE) || trips[v] < 0) {
                throw new IOException("cais da vila " + v + " fora do mundo");
            }
        }
        for (int b = 0; b < CAPACITY; b++) {
            home[b] = in.readInt();
            if (home[b] == NONE) {
                continue;
            }
            int kindIndex = in.readByte();
            int legIndex = in.readByte();
            x[b] = in.readFloat();
            y[b] = in.readFloat();
            left[b] = in.readBoolean();
            time[b] = in.readFloat();
            dest[b] = in.readInt();
            length[b] = in.readInt();
            at[b] = in.readInt();
            if (home[b] < 0 || home[b] >= Villages.CAPACITY || kindIndex < 0 || kindIndex >= Kind.VALUES.length
                    || legIndex < 0 || legIndex >= Leg.VALUES.length || dest[b] < NONE
                    || dest[b] >= Villages.CAPACITY || length[b] < 0 || length[b] > PATH || at[b] < 0
                    || at[b] > Math.max(0, length[b] - 1) || pier[home[b]] == NONE) {
                throw new IOException("barco " + b + " fora do mundo");
            }
            kind[b] = Kind.VALUES[kindIndex];
            leg[b] = Leg.VALUES[legIndex];
            for (int i = 0; i < length[b]; i++) {
                path[b * PATH + i] = in.readInt();
                if (path[b * PATH + i] < 0 || path[b * PATH + i] >= tiles) {
                    throw new IOException("barco " + b + " com caminho fora do mundo");
                }
            }
            for (int k = 0; k < SEATS; k++) {
                int slot = in.readInt();
                if (slot < NONE || slot >= boatOf.length || slot != NONE && (!pool.isAlive(slot) || boatOf[slot] != NONE)) {
                    throw new IOException("barco " + b + " leva quem não existe");
                }
                seat[b * SEATS + k] = slot;
                if (slot != NONE) {
                    boatOf[slot] = (byte) b;
                }
            }
        }
    }
}
