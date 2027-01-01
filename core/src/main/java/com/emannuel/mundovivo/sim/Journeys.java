package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Relations;
import com.emannuel.mundovivo.sim.faction.Treaties;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Quem vai de uma vila a outra: leva comida a quem tem pouca, grão ao moinho
 * que ainda gira, ou a família para morar em outro lugar.
 *
 * <p>Cada um tem o seu caminho, tile por tile, e confere o próximo antes de
 * pisar. Se ele fechou, procura outro; sem outro, volta; sem volta, recua
 * até terra firme e espera. Ninguém com carga entra na água. Por onde passa
 * muita viagem, o chão vira estrada e fica. Ver docs/decisoes/0029.
 */
public final class Journeys {

    public static final int NONE = -1;

    /** Quantos viajam ao mesmo tempo no mundo. */
    static final int CAPACITY = 48;
    private static final int FAMILY = 4;

    /** Para que se viaja. Novas só no fim: o número vai no save. */
    public enum Errand {
        FREE,
        /** Leva comida a uma vila que tem pouca. */
        HELP,
        /** Leva grão ao moinho de outra vila e traz a farinha. */
        MILL,
        /** Vai morar em outra vila. */
        MOVE,
        /** Leva a outro reino a comida que o tratado manda devolver. */
        PAY;

        private static final Errand[] VALUES = values();
    }

    /** Em que pé está a viagem. Novas só no fim. */
    public enum Leg {
        /** Ainda vai buscar a carga no depósito. */
        FETCHING, GOING, RETURNING,
        /** O caminho fechou e não há outro: volta com a carga. */
        TURNED_BACK,
        /** Nem para lá, nem para casa. */
        STRANDED;

        private static final Leg[] VALUES = values();
    }

    /** Por que uma vila com fome trabalha só no que se come. */
    public enum Hardship {
        NONE,
        /** Nenhuma vila do reino tem comida de sobra. */
        NOWHERE_BETTER,
        /** Há, mas não se chega a pé. */
        NO_PATH,
        /** Há, e o caminho custa mais do que ela oferece. */
        NOT_WORTH;

        private static final Hardship[] VALUES = values();
    }

    /** Uma viagem leva tanto, e cada uma tira isto das costas de quem fica. */
    static final int LOAD = 8;
    private static final int SURPLUS = 24;
    private static final int SURPLUS_PER_HEAD = 2;
    private static final int SHORTAGE = 10;
    /** Com esta comida a vila já manda uma parte do que o reino deve. */
    private static final int PAYS_WITH = 12;
    private static final float PAY_TILES = 90f;

    /** Madeira de um tile de ponte, e o tempo de erguê-lo. */
    static final int BRIDGE_WOOD = 4;
    private static final int LONGEST_BRIDGE = 4;
    private static final float BRIDGE_SECONDS = 5f;

    /** Quem está perto do depósito é quem vai. */
    private static final float FETCH_TILES = 9f;
    private static final float FAMILY_TILES = 14f;
    private static final float REACH_TILES = 60f;
    /** Uma vila deste tamanho não perde família nem manda gente. */
    private static final int FEWEST = 5;

    /** Metade da vila com fome, e quantas visitas seguidas assim: aí se pensa em sair. */
    private static final float HUNGRY_SHARE = 0.5f;
    private static final int LEAN_VISITS = 3;
    private static final float REST_SECONDS = 60f;

    /** Pontos de vantagem: por parte da vila com fome, e por refeição guardada para cada um. */
    private static final float PER_HUNGER = 60f;
    private static final float PER_MEAL = 10f;
    private static final float MOST_MEALS = 5f;
    /** E o custo: um por passo, e por pessoa que vai junto. */
    private static final float PER_PERSON = 4f;

    private static final int VILLAGES_PER_SECOND = 4;
    private static final int RETRY_SECONDS = 5;
    private static final int PATIENCE = 60;
    private static final int LONGEST = 240;

    /** Trocas lembradas ao mesmo tempo; a partir de quantas viagens é um acordo. */
    private static final int PAIRS = 48;
    public static final int TRIPS_FOR_TRADE = 3;
    /** Preferência por quem já é de casa, em tiles. */
    private static final float OLD_FRIEND = 15f;
    /** A parte do caminho que precisa ser estrada para se dizer que há uma. */
    private static final float ROAD_SHARE = 0.8f;

    private final Simulation simulation;
    private final World world;
    private final CreaturePool pool;
    private final Villages villages;
    private final Works works;
    private final Relations relations;
    private final Chronicle chronicle;
    private final TrailMap trails;
    private final Paths paths;

    private final Errand[] errand = new Errand[CAPACITY];
    private final Leg[] leg = new Leg[CAPACITY];
    private final int[] slot = new int[CAPACITY];
    private final long[] id = new long[CAPACITY];
    /** Quem leva a família; quem viaja só leva a si mesmo. */
    private final long[] leader = new long[CAPACITY];
    private final int[] from = new int[CAPACITY];
    private final int[] fromName = new int[CAPACITY];
    private final int[] to = new int[CAPACITY];
    private final int[] toName = new int[CAPACITY];
    private final int[] route = new int[CAPACITY * Paths.MOST];
    private final int[] length = new int[CAPACITY];
    private final int[] step = new int[CAPACITY];
    private final boolean[] mayBridge = new boolean[CAPACITY];
    private final float[] leftAt = new float[CAPACITY];
    private final int[] waited = new int[CAPACITY];
    /** A linha da crônica que explica a viagem, ou {@link #NONE}. */
    private final int[] because = new int[CAPACITY];
    /** O que a pessoa viu no caminho e ainda não contou. */
    private final int[] saw = new int[CAPACITY];
    private final int[] sawView = new int[CAPACITY];
    private final int[] sawWay = new int[CAPACITY];
    private final int[] sawTile = new int[CAPACITY];
    private final float[] sawAt = new float[CAPACITY];

    /** Por lugar do pool: a viagem de quem está nele, mais 1. Refeito ao abrir o save. */
    private final byte[] of;

    private final int[] pairA = new int[PAIRS];
    private final int[] pairB = new int[PAIRS];
    private final int[] trips = new int[PAIRS];
    private final float[] tradeSince = new float[PAIRS];
    private final boolean[] roadTold = new boolean[PAIRS];

    private final int[] name = new int[Villages.CAPACITY];
    private final int[] lean = new int[Villages.CAPACITY];
    private final Hardship[] hardship = new Hardship[Villages.CAPACITY];
    private final float[] restUntil = new float[Villages.CAPACITY];

    private int cursor;
    private long arrived;
    private long detours;
    private long turnedBack;
    private long moved;
    private long eatenOnTheWay;

    // Rascunho.
    private final int[] family = new int[FAMILY];
    private final int[] back = new int[Paths.MOST];
    private final float[] hungryShare = new float[Villages.CAPACITY];

    Journeys(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.pool = simulation.creatures();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.relations = simulation.relations();
        this.chronicle = simulation.chronicle();
        this.trails = simulation.trails();
        this.paths = new Paths(world, trails, simulation.waters(), simulation);
        of = new byte[pool.capacity()];
        Arrays.fill(errand, Errand.FREE);
        Arrays.fill(leg, Leg.GOING);
        Arrays.fill(saw, NONE);
        Arrays.fill(hardship, Hardship.NONE);
    }

    // --------------------------------------------------------------- consultas

    /** A viagem da pessoa, ou {@link #NONE}. */
    public int of(Creature c) {
        int j = of[c.slot()] - 1;
        return j >= 0 && id[j] == c.id ? j : NONE;
    }

    public Errand errandOf(int journey) {
        return errand[journey];
    }

    public Leg legOf(int journey) {
        return leg[journey];
    }

    /** O nome, em número, da vila de onde saiu e o daquela para onde ia. */
    public int homeNameOf(int journey) {
        return fromName[journey];
    }

    public int goalNameOf(int journey) {
        return toName[journey];
    }

    /** Quantos passos ainda faltam no caminho escolhido. */
    public int stepsLeftOf(int journey) {
        return length[journey] - step[journey];
    }

    /** O tile do caminho escolhido, contando de onde a pessoa está. */
    public int tileAhead(int journey, int steps) {
        return route[journey * Paths.MOST + step[journey] + steps];
    }

    /** Por que a vila está poupando, ou {@link Hardship#NONE}. */
    public Hardship hardshipOf(int village) {
        return name[village] == villages.nameSeedOf(village) ? hardship[village] : Hardship.NONE;
    }

    /** Quantos estão na estrada agora. */
    public int travellers() {
        int count = 0;
        for (Errand e : errand) {
            count += e == Errand.FREE ? 0 : 1;
        }
        return count;
    }

    /** Viagens que chegaram, desvios no meio do caminho, voltas sem chegar e famílias que se mudaram. */
    public long arrived() {
        return arrived;
    }

    public long detours() {
        return detours;
    }

    public long turnedBack() {
        return turnedBack;
    }

    public long moved() {
        return moved;
    }

    public long eatenOnTheWay() {
        return eatenOnTheWay;
    }

    public Paths paths() {
        return paths;
    }

    /** Uma troca entre duas vilas, de 0 a {@link #pairCount} - 1; zero viagens num lugar vago. */
    public int pairCount() {
        return PAIRS;
    }

    public int tripsOf(int pair) {
        return trips[pair];
    }

    /** O nome da outra vila na troca, ou zero se esta não faz parte dela. */
    public int partnerIn(int pair, int villageName) {
        return trips[pair] == 0 ? 0 : pairA[pair] == villageName ? pairB[pair] : pairB[pair] == villageName ? pairA[pair] : 0;
    }

    public float tradeSince(int pair) {
        return tradeSince[pair];
    }

    // ------------------------------------------------------------- um segundo

    /** Chamar depois da água, das obras e das vilas. */
    void update() {
        for (int j = 0; j < CAPACITY; j++) {
            if (errand[j] == Errand.FREE) {
                continue;
            }
            Creature c = travellerOf(j);
            if (c == null || c.soldier) {
                free(j);
            } else if (simulation.elapsedSeconds() - leftAt[j] > LONGEST) {
                giveUp(j, c);
            } else if (leg[j] == Leg.STRANDED && c.state == CreatureState.TRAVELLING) {
                waitForAWay(j, c);
            }
        }
        for (int i = 0; i < VILLAGES_PER_SECOND; i++) {
            int v = cursor;
            cursor = (cursor + 1) % Villages.CAPACITY;
            if (villages.exists(v)) {
                consider(v);
            }
        }
    }

    private Creature travellerOf(int j) {
        return pool.isAlive(slot[j]) && pool.bySlot(slot[j]).id == id[j] ? pool.bySlot(slot[j]) : null;
    }

    private void free(int j) {
        errand[j] = Errand.FREE;
        saw[j] = NONE;
        of[slot[j]] = 0;
    }

    private void giveUp(int j, Creature c) {
        free(j);
        Labour.drop(c);
        c.work = 0f;
        c.targetTile = -1;
        if (c.state == CreatureState.TRAVELLING) {
            c.state = CreatureState.WANDERING;
        }
    }

    // ------------------------------------------------------- a vila decide

    private void consider(int v) {
        if (name[v] != villages.nameSeedOf(v)) {
            name[v] = villages.nameSeedOf(v);
            lean[v] = 0;
            hardship[v] = Hardship.NONE;
            restUntil[v] = 0f;
        }
        hungryShare[v] = countHungry(v);
        boolean busy = villages.isUnderSiege(v) || works.depotOf(v) == Villages.NONE
                || villages.residentsOf(v) < FEWEST || isAway(v);
        if (hungryShare[v] >= HUNGRY_SHARE && mealsPerHead(v) < 1f) {
            lean[v]++;
        } else {
            lean[v] = 0;
            hardship[v] = Hardship.NONE;
        }
        if (busy) {
            return;
        }
        if (foodOf(v) >= PAYS_WITH && payDebt(v)) {
            return;
        }
        if (works.millStateOf(v) == Works.MillState.NO_WATER && works.stockOf(v, Works.Good.GRAIN) >= LOAD
                && send(v, Errand.MILL)) {
            return;
        }
        if (lean[v] >= LEAN_VISITS) {
            thinkOfLeaving(v);
        } else if (foodOf(v) >= SURPLUS && mealsPerHead(v) >= SURPLUS_PER_HEAD) {
            send(v, Errand.HELP);
        }
    }

    private float countHungry(int v) {
        int hungry = 0;
        int all = 0;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            if (c.factionId == villages.factionOf(v) && villages.squaredDistance(v, c.x, c.y) <= FAMILY_TILES * FAMILY_TILES
                    && villages.homeOf(c.factionId, c.x, c.y) == v) {
                all++;
                hungry += c.hunger >= simulation.config().hungerSeekThreshold ? 1 : 0;
            }
        }
        return all == 0 ? 0f : hungry / (float) all;
    }

    /** Alguém desta vila já está na estrada. */
    private boolean isAway(int v) {
        for (int j = 0; j < CAPACITY; j++) {
            if (errand[j] != Errand.FREE && from[j] == v && fromName[j] == name[v]) {
                return true;
            }
        }
        return false;
    }

    private int foodOf(int v) {
        return works.stockOf(v, Works.Good.MEAL) + works.stockOf(v, Works.Good.GRAIN);
    }

    private float mealsPerHead(int v) {
        return foodOf(v) / (float) Math.max(1, villages.residentsOf(v));
    }

    /** Do mesmo reino, ou de um aliado. */
    private boolean areFriends(int a, int b) {
        return a == b || relations.allied(a, b);
    }

    private float tilesBetween(int v, int other) {
        int center = villages.centerOf(other);
        return (float) Math.sqrt(villages.squaredDistance(v, center % world.width() + 0.5f, center / world.width() + 0.5f));
    }

    /** @return se alguém saiu */
    private boolean send(int v, Errand what) {
        int goal = NONE;
        float best = REACH_TILES;
        for (int other = 0; other < Villages.CAPACITY; other++) {
            if (other == v || !villages.exists(other) || !areFriends(villages.factionOf(v), villages.factionOf(other))
                    || works.depotOf(other) == Villages.NONE || villages.isUnderSiege(other) || !wants(other, what)) {
                continue;
            }
            int pair = pairOf(villages.nameSeedOf(v), villages.nameSeedOf(other));
            float tiles = tilesBetween(v, other) - (pair != NONE && trips[pair] >= TRIPS_FOR_TRADE ? OLD_FRIEND : 0f);
            if (tiles < best) {
                best = tiles;
                goal = other;
            }
        }
        int j = goal == NONE ? NONE : freePlace();
        Creature c = j == NONE ? null : carrierNear(v);
        if (c == null || !paths.find(works.depotOf(v), works.depotOf(goal), true) || !canBridge(v)) {
            return false;
        }
        begin(j, c, what, v, goal, c.id);
        leg[j] = Leg.FETCHING;
        because[j] = what == Errand.MILL ? simulation.tales().stoppedLineOf(v) : NONE;
        return true;
    }

    private int dueBetween(int from, int to) {
        return simulation.wars().treaties().dueBetween(from, to);
    }

    /** Manda uma parte do que o reino deve à vila mais perto de quem espera. @return se alguém saiu */
    private boolean payDebt(int v) {
        Treaties treaties = simulation.wars().treaties();
        int f = villages.factionOf(v);
        for (int t = treaties.nextDebt(f, 0); t != Treaties.NONE; t = treaties.nextDebt(f, t + 1)) {
            int to = treaties.creditorOf(t);
            int goal = NONE;
            float best = PAY_TILES;
            for (int other = 0; other < Villages.CAPACITY; other++) {
                if (villages.exists(other) && villages.factionOf(other) == to && works.depotOf(other) != Villages.NONE
                        && !villages.isUnderSiege(other) && tilesBetween(v, other) < best) {
                    best = tilesBetween(v, other);
                    goal = other;
                }
            }
            int j = goal == NONE || dueBetween(f, to) <= payingNow(f, to) ? NONE : freePlace();
            Creature c = j == NONE ? null : carrierNear(v);
            if (c != null && paths.find(works.depotOf(v), works.depotOf(goal), true) && canBridge(v)) {
                begin(j, c, Errand.PAY, v, goal, c.id);
                leg[j] = Leg.FETCHING;
                because[j] = treaties.lineOf(t);
                return true;
            }
        }
        return false;
    }

    /** Quanto já vai a caminho de quem espera, contando inteira a carga de quem ainda foi buscar. */
    private int payingNow(int f, int to) {
        int meals = 0;
        for (int j = 0; j < CAPACITY; j++) {
            Creature c = errand[j] == Errand.PAY ? travellerOf(j) : null;
            if (c != null && c.factionId == f && villages.exists(this.to[j]) && villages.factionOf(this.to[j]) == to
                    && (leg[j] == Leg.FETCHING || leg[j] == Leg.GOING)) {
                meals += leg[j] == Leg.FETCHING ? LOAD : c.cargoAmount;
            }
        }
        return meals;
    }

    private boolean wants(int village, Errand what) {
        return what == Errand.MILL ? works.isMillTurning(village) && works.stockOf(village, Works.Good.MEAL) >= 2 * LOAD
                && works.stockOf(village, Works.Good.GRAIN) + LOAD <= Works.roomFor(Works.Good.GRAIN)
                : foodOf(village) <= SHORTAGE && mealsPerHead(village) < 1f && villages.residentsOf(village) > 2;
    }

    /** O último caminho achado pede pontes que a vila aguenta erguer? */
    private boolean canBridge(int v) {
        return paths.fords() <= LONGEST_BRIDGE
                && works.stockOf(v, Works.Good.WOOD) >= paths.fords() * BRIDGE_WOOD;
    }

    private int freePlace() {
        for (int j = 0; j < CAPACITY; j++) {
            if (errand[j] == Errand.FREE) {
                return j;
            }
        }
        return NONE;
    }

    /**
     * O adulto à toa mais perto do depósito, com caminho reto até ele. Sem
     * ninguém à toa, vai quem ainda está só a caminho do serviço: a fome do
     * vizinho não espera a vila ficar sem o que fazer.
     */
    private Creature carrierNear(int v) {
        int depot = works.depotOf(v);
        Creature best = null;
        float nearest = 2f * FETCH_TILES * FETCH_TILES;
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            boolean idle = c.state == CreatureState.WANDERING;
            float away = squared(c, depot);
            if (away >= FETCH_TILES * FETCH_TILES || !idle && (c.state != CreatureState.WORKING || c.work > 0f)) {
                continue;
            }
            away += idle ? 0f : FETCH_TILES * FETCH_TILES;
            if (away < nearest && isFit(c, villages.factionOf(v)) && c.isAdult(simulation.config())
                    && simulation.labour().isClear(c.tileX(), c.tileY(), depot)) {
                nearest = away;
                best = c;
            }
        }
        return best;
    }

    /** Quem se muda larga o serviço: numa vila que trabalha, esperar alguém à toa era não sair nunca. */
    private boolean mayLeave(Creature c, int faction) {
        return isFit(c, faction) && (c.state == CreatureState.WANDERING || c.state == CreatureState.WORKING);
    }

    private boolean isFit(Creature c, int faction) {
        return c.factionId == faction && !c.soldier && of(c) == NONE
                && c.cargo == Works.Good.NONE && !simulation.crowns().isKing(c)
                && c.hunger < simulation.config().hungerSeekThreshold;
    }

    private float squared(Creature c, int tile) {
        float dx = tile % world.width() + 0.5f - c.x;
        float dy = tile / world.width() + 0.5f - c.y;
        return dx * dx + dy * dy;
    }

    private void begin(int j, Creature c, Errand what, int v, int goal, long head) {
        errand[j] = what;
        leg[j] = Leg.GOING;
        slot[j] = c.slot();
        id[j] = c.id;
        leader[j] = head;
        from[j] = v;
        fromName[j] = villages.nameSeedOf(v);
        to[j] = goal;
        toName[j] = villages.nameSeedOf(goal);
        length[j] = 0;
        step[j] = 0;
        mayBridge[j] = false;
        leftAt[j] = simulation.elapsedSeconds();
        waited[j] = 0;
        because[j] = NONE;
        saw[j] = NONE;
        of[c.slot()] = (byte) (j + 1);
        c.state = CreatureState.TRAVELLING;
        c.targetTile = -1;
        c.targetMateSlot = -1;
        c.work = 0f;
    }

    // ------------------------------------------------------------- a mudança

    /** Uma família sai, se houver para onde e valer mais do que custa. Senão, a vila poupa. */
    private void thinkOfLeaving(int v) {
        int goal = NONE;
        float best = 0f;
        boolean better = false;
        boolean reachable = false;
        for (int other = 0; other < Villages.CAPACITY; other++) {
            if (other == v || !villages.exists(other) || !areFriends(villages.factionOf(v), villages.factionOf(other))
                    || works.depotOf(other) == Villages.NONE || villages.isUnderSiege(other)) {
                continue;
            }
            float gain = PER_HUNGER * (hungryShare[v] - hungryShare[other])
                    + PER_MEAL * (Math.min(MOST_MEALS, mealsPerHead(other)) - mealsPerHead(v));
            if (gain <= 0f) {
                continue;
            }
            better = true;
            // O caminho nunca é mais curto que a linha reta: só se procura o que ainda pode valer.
            if (gain - tilesBetween(v, other) <= best && reachable
                    || tilesBetween(v, other) > REACH_TILES || !paths.find(works.depotOf(v), works.depotOf(other), false)) {
                continue;
            }
            reachable = true;
            if (gain - paths.length() > best) {
                best = gain - paths.length();
                goal = other;
            }
        }
        Hardship now = !better ? Hardship.NOWHERE_BETTER : !reachable ? Hardship.NO_PATH
                : goal == NONE ? Hardship.NOT_WORTH : Hardship.NONE;
        if (goal != NONE && simulation.elapsedSeconds() >= restUntil[v]) {
            leave(v, goal, best);
        }
        if (now != Hardship.NONE && hardship[v] == Hardship.NONE) {
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.VILLAGE_SPARES,
                    now == Hardship.NO_PATH ? Chronicle.Cause.NO_PATH : now == Hardship.NOT_WORTH
                            ? Chronicle.Cause.NOT_WORTH : Chronicle.Cause.HUNGER,
                    villages.factionOf(v), villages.centerOf(v));
            entry.village = villages.nameSeedOf(v);
            entry.because = blameOf(v);
        }
        hardship[v] = now;
    }

    /** A água só leva a culpa da fome se havia grão, e era a roda que faltava. */
    private int blameOf(int v) {
        return works.millStateOf(v) == Works.MillState.NO_WATER && works.stockOf(v, Works.Good.GRAIN) > 0
                ? simulation.tales().stoppedLineOf(v) : NONE;
    }

    private void leave(int v, int goal, float advantage) {
        Creature head = null;
        for (int i = 0, n = pool.activeCount(); i < n && head == null; i++) {
            Creature c = pool.activeAt(i);
            if (mayLeave(c, villages.factionOf(v)) && c.isAdult(simulation.config())
                    && villages.homeOf(c.factionId, c.x, c.y) == v) {
                head = c;
            }
        }
        if (head == null) {
            return;
        }
        int members = gather(head, v);
        if (advantage - PER_PERSON * (members - 1) <= 0f || villages.residentsOf(v) - members < FEWEST - 1) {
            return;
        }
        int line = blameOf(v);
        for (int i = 0; i < members; i++) {
            int j = freePlace();
            Creature c = pool.bySlot(family[i]);
            if (j == NONE || !paths.find(tileOf(c), works.depotOf(goal), false)) {
                continue;
            }
            begin(j, c, Errand.MOVE, v, goal, head.id);
            because[j] = line;
            takeRoute(j);
        }
        restUntil[v] = simulation.elapsedSeconds() + REST_SECONDS;
        lean[v] = 0;
    }

    /** Quem parte, os filhos pequenos e o outro pai ou mãe deles. @return quantos */
    private int gather(Creature head, int v) {
        int members = 1;
        family[0] = head.slot();
        long partner = NONE;
        for (int i = 0, n = pool.activeCount(); i < n && members < FAMILY - 1; i++) {
            Creature c = pool.activeAt(i);
            if (!c.isAdult(simulation.config()) && (c.firstParent == head.id || c.secondParent == head.id)
                    && mayLeave(c, head.factionId) && villages.homeOf(c.factionId, c.x, c.y) == v) {
                family[members++] = c.slot();
                partner = c.firstParent == head.id ? c.secondParent : c.firstParent;
            }
        }
        for (int i = 0, n = pool.activeCount(); i < n && partner != NONE; i++) {
            Creature c = pool.activeAt(i);
            if (c.id == partner && mayLeave(c, head.factionId) && villages.homeOf(c.factionId, c.x, c.y) == v) {
                family[members++] = c.slot();
                partner = NONE;
            }
        }
        return members;
    }

    // --------------------------------------------------------------- um passo

    void step(Creature c, float dt) {
        int j = of(c);
        if (j == NONE) {
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
            return;
        }
        if (c.hunger >= simulation.config().hungerSeekThreshold && !eatFromLoad(c)) {
            c.state = CreatureState.SEEKING_FOOD;
            c.targetTile = -1;
            c.work = 0f;
            return;
        }
        if (leg[j] == Leg.FETCHING) {
            fetch(j, c, dt);
            return;
        }
        if (step[j] >= length[j]) {
            if (leg[j] != Leg.STRANDED) {
                arrive(j, c);
            }
            return;
        }
        int next = route[j * Paths.MOST + step[j]];
        if (squared(c, next) > 4f) {
            // Saiu do caminho para comer ou para fugir: acha outro daqui.
            reroute(j, c);
            return;
        }
        if (!paths.isOpen(next) && !paths.isFord(tileOf(c))) {
            if (mayBridge[j] && paths.isFord(next)) {
                raiseBridge(j, c, next, dt);
            } else {
                detours++;
                reroute(j, c);
            }
            return;
        }
        c.targetTile = next;
        if (simulation.moveToTile(c, next, dt)) {
            step[j]++;
            trails.carry(next);
        } else if (c.targetTile < 0) {
            reroute(j, c);
        }
    }

    /** O que se leva é também o que se come no caminho, e por isso chega menos. */
    private boolean eatFromLoad(Creature c) {
        if (c.cargo != Works.Good.MEAL && c.cargo != Works.Good.GRAIN || c.cargoAmount == 0) {
            return false;
        }
        c.hunger = simulation.config().hungerFullThreshold;
        eatenOnTheWay++;
        if (--c.cargoAmount == 0) {
            c.cargo = Works.Good.NONE;
        }
        return true;
    }

    private void fetch(int j, Creature c, float dt) {
        int v = from[j];
        int depot = isStill(j, v, fromName[j], c.factionId) ? works.depotOf(v) : Villages.NONE;
        if (depot == Villages.NONE) {
            giveUp(j, c);
            return;
        }
        c.targetTile = depot;
        if (!simulation.moveToTile(c, depot, dt)) {
            if (c.targetTile < 0) {
                giveUp(j, c);
            }
            return;
        }
        Works.Good good = errand[j] == Errand.MILL || works.stockOf(v, Works.Good.MEAL) < LOAD
                ? Works.Good.GRAIN : Works.Good.MEAL;
        if (!isStill(j, to[j], toName[j], c.factionId) || !paths.find(depot, works.depotOf(to[j]), true) || !canBridge(v)
                || !works.takeOut(v, good, LOAD)) {
            giveUp(j, c);
            return;
        }
        if (paths.fords() > 0) {
            works.takeOut(v, Works.Good.WOOD, paths.fords() * BRIDGE_WOOD);
        }
        c.cargo = good;
        c.cargoAmount = LOAD;
        mayBridge[j] = paths.fords() > 0;
        leg[j] = Leg.GOING;
        leftAt[j] = simulation.elapsedSeconds();
        takeRoute(j);
    }

    /** A vila ainda é a mesma, tem depósito, e é amiga ou tem a receber. */
    private boolean isStill(int j, int v, int nameThen, int faction) {
        return villages.exists(v) && villages.nameSeedOf(v) == nameThen && (areFriends(faction, villages.factionOf(v))
                || errand[j] == Errand.PAY && dueBetween(faction, villages.factionOf(v)) > 0)
                && works.depotOf(v) != Villages.NONE;
    }

    private void takeRoute(int j) {
        length[j] = paths.length();
        step[j] = 0;
        for (int i = 0; i < length[j]; i++) {
            route[j * Paths.MOST + i] = paths.tileAt(i);
        }
    }

    private void raiseBridge(int j, Creature c, int tile, float dt) {
        c.targetTile = tile;
        c.work += dt * c.species.building;
        if (c.work < BRIDGE_SECONDS) {
            return;
        }
        c.work = 0f;
        boolean first = step[j] == 0 || !isRiver(route[j * Paths.MOST + step[j] - 1]);
        trails.layRoad(tile);
        if (first) {
            Chronicle.Entry entry = chronicle.write(Chronicle.Kind.BRIDGE_BUILT, Chronicle.Cause.GATHERING,
                    c.factionId, tile);
            entry.person = c.id;
            entry.village = fromName[j];
            entry.amount = toName[j];
            entry.because = because[j];
        }
    }

    /** As tábuas caem. Quem vinha por ali vê ao chegar. @return se havia ponte */
    boolean breakBridge(int tile, Chronicle.Cause cause) {
        if (!isRiver(tile) || !world.tileAtUnsafe(tile % world.width(), tile / world.width()).isWater()
                || !trails.isPassage(tile)) {
            return false;
        }
        trails.clear(tile);
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.BRIDGE_FELL, cause, NONE, tile);
        entry.village = villages.nameSeedNear(tile % world.width(), tile / world.width());
        return true;
    }

    private boolean isRiver(int tile) {
        return simulation.waters().isBed(tile);
    }

    private int tileOf(Creature c) {
        return world.index(c.tileX(), c.tileY());
    }

    /** O tile seguinte fechou: outro caminho; sem ele, para casa; sem casa, terra firme. */
    private void reroute(int j, Creature c) {
        c.work = 0f;
        c.targetTile = -1;
        mayBridge[j] = false;
        boolean homeward = leg[j] == Leg.RETURNING || leg[j] == Leg.TURNED_BACK;
        if (findTo(j, c, homeward)) {
            takeRoute(j);
        } else if (!homeward && findTo(j, c, true)) {
            leg[j] = Leg.TURNED_BACK;
            turnedBack++;
            takeRoute(j);
        } else {
            recoil(j, c);
        }
    }

    private boolean findTo(int j, Creature c, boolean home) {
        int v = home ? from[j] : to[j];
        return isStill(j, v, home ? fromName[j] : toName[j], c.factionId)
                && paths.find(tileOf(c), works.depotOf(v), false);
    }

    /** Volta pelos próprios passos até a primeira terra firme, e ali espera. */
    private void recoil(int j, Creature c) {
        leg[j] = Leg.STRANDED;
        waited[j] = 0;
        int first = j * Paths.MOST;
        int last = step[j] - 1;
        int steps = 0;
        if (last >= 0 && squared(c, route[first + last]) <= 2f) {
            for (int i = last - 1; i >= 0 && isRiver(route[first + i + 1]) && paths.isOpen(route[first + i]); i--) {
                back[steps++] = route[first + i];
            }
        }
        System.arraycopy(back, 0, route, first, steps);
        length[j] = steps;
        step[j] = 0;
    }

    private void waitForAWay(int j, Creature c) {
        if (++waited[j] >= PATIENCE) {
            giveUp(j, c);
        } else if (waited[j] % RETRY_SECONDS == 0 && step[j] >= length[j]) {
            if (findTo(j, c, false)) {
                leg[j] = Leg.GOING;
                takeRoute(j);
            } else if (findTo(j, c, true)) {
                leg[j] = Leg.TURNED_BACK;
                turnedBack++;
                takeRoute(j);
            }
        }
    }

    // --------------------------------------------------------------- a chegada

    private void arrive(int j, Creature c) {
        boolean home = leg[j] == Leg.RETURNING || leg[j] == Leg.TURNED_BACK;
        int v = home ? from[j] : to[j];
        if (!isStill(j, v, home ? fromName[j] : toName[j], c.factionId)) {
            if (home || !findTo(j, c, true)) {
                giveUp(j, c);
            } else {
                leg[j] = Leg.TURNED_BACK;
                turnedBack++;
                takeRoute(j);
            }
            return;
        }
        if (squared(c, works.depotOf(v)) > 4f) {
            reroute(j, c); // mudaram o depósito de lugar
            return;
        }
        tellWhatWasSeen(j, c, v, home);
        if (home) {
            if (c.cargo != Works.Good.NONE) {
                works.store(v, c.cargo, c.cargoAmount);
            }
            giveUp(j, c);
            return;
        }
        arrived++;
        if (errand[j] == Errand.MOVE) {
            if (leader[j] == c.id) {
                settle(j, c, v);
            }
            giveUp(j, c);
            return;
        }
        int brought = c.cargoAmount;
        if (errand[j] == Errand.PAY) {
            simulation.wars().treaties().pay(c.factionId, villages.factionOf(v), brought);
        } else {
            countTrip(j);
        }
        if (brought > 0) {
            works.store(v, c.cargo, brought);
        }
        Labour.drop(c);
        if (errand[j] == Errand.MILL && brought > 0) {
            int flour = Math.min(2 * brought, works.stockOf(v, Works.Good.MEAL));
            if (flour > 0 && works.takeOut(v, Works.Good.MEAL, flour)) {
                c.cargo = Works.Good.MEAL;
                c.cargoAmount = flour;
            }
        }
        leg[j] = Leg.RETURNING;
        leftAt[j] = simulation.elapsedSeconds();
        if (findTo(j, c, true)) {
            takeRoute(j);
        } else {
            recoil(j, c);
        }
    }

    private void settle(int j, Creature c, int v) {
        int members = 0;
        for (int other = 0; other < CAPACITY; other++) {
            members += errand[other] == Errand.MOVE && leader[other] == c.id ? 1 : 0;
        }
        moved++;
        Chronicle.Entry entry = chronicle.write(Chronicle.Kind.FAMILY_MOVED, Chronicle.Cause.HUNGER, c.factionId,
                works.depotOf(v));
        entry.person = c.id;
        entry.village = villages.nameSeedOf(v);
        entry.amount = fromName[j];
        entry.otherAmount = members;
        entry.because = because[j];
    }

    // ------------------------------------------------------- o que se conta

    /** Algo aconteceu perto de um viajante: ele guarda até chegar a uma vila. */
    void witness(int event, Tales.View what, int tile, float reach) {
        for (int j = 0; j < CAPACITY; j++) {
            Creature c = errand[j] == Errand.FREE ? null : travellerOf(j);
            if (c != null && saw[j] != event && squared(c, tile) <= reach * reach) {
                see(j, event, what, reach > 4f ? Tales.Way.SAW : Tales.Way.FOUND, tile, simulation.elapsedSeconds());
            }
        }
    }

    private void see(int j, int event, Tales.View what, Tales.Way how, int tile, float when) {
        saw[j] = event;
        sawView[j] = what.ordinal();
        sawWay[j] = how.ordinal();
        sawTile[j] = tile;
        sawAt[j] = when;
    }

    private void tellWhatWasSeen(int j, Creature c, int v, boolean home) {
        Tales tales = simulation.tales();
        if (home && leg[j] == Leg.RETURNING) {
            tales.tell(to[j], toName[j], leftAt[j], v, c.id);
        } else if (!home) {
            tales.tell(from[j], fromName[j], leftAt[j], v, c.id);
        }
        if (saw[j] != NONE) {
            tales.learn(v, saw[j], Tales.View.VALUES[sawView[j]], home ? Tales.Way.VALUES[sawWay[j]] : Tales.Way.HEARD,
                    sawAt[j], sawTile[j], c.id, home ? 0 : fromName[j]);
        }
        int mark = home || saw[j] != NONE ? Tales.NONE : tales.markIn(v);
        if (mark != Tales.NONE) {
            see(j, tales.eventOfMark(mark), Tales.View.FLOOD, Tales.Way.FOUND, tales.markDamTile(mark), tales.markedAt(mark));
        } else if (home) {
            saw[j] = NONE;
        }
    }

    // --------------------------------------------------------- troca e estrada

    private int pairOf(int a, int b) {
        for (int p = 0; p < PAIRS; p++) {
            if (trips[p] > 0 && (pairA[p] == a && pairB[p] == b || pairA[p] == b && pairB[p] == a)) {
                return p;
            }
        }
        return NONE;
    }

    /** Mais uma viagem entre as duas: na terceira é um acordo, e um dia o caminho é estrada. */
    private void countTrip(int j) {
        int p = pairOf(fromName[j], toName[j]);
        if (p == NONE) {
            p = 0;
            for (int i = 0; i < PAIRS; i++) {
                if (trips[i] < trips[p]) {
                    p = i;
                }
            }
            pairA[p] = fromName[j];
            pairB[p] = toName[j];
            trips[p] = 0;
            tradeSince[p] = 0f;
            roadTold[p] = false;
        }
        trips[p]++;
        if (trips[p] == TRIPS_FOR_TRADE) {
            tradeSince[p] = simulation.elapsedSeconds();
            tellBetween(j, Chronicle.Kind.TRADE_BEGAN).because = because[j];
        }
        int road = 0;
        for (int i = 0; i < length[j]; i++) {
            road += trails.isRoad(route[j * Paths.MOST + i]) ? 1 : 0;
        }
        if (!roadTold[p] && length[j] > 0 && road >= ROAD_SHARE * length[j]) {
            roadTold[p] = true;
            tellBetween(j, Chronicle.Kind.ROAD_MADE).otherAmount = length[j];
        }
    }

    private Chronicle.Entry tellBetween(int j, Chronicle.Kind what) {
        Chronicle.Entry entry = chronicle.write(what, Chronicle.Cause.GATHERING, villages.factionOf(from[j]),
                works.depotOf(to[j]));
        entry.village = fromName[j];
        entry.amount = toName[j];
        return entry;
    }

    // ------------------------------------------------------- salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(cursor);
        out.writeLong(arrived);
        out.writeLong(detours);
        out.writeLong(turnedBack);
        out.writeLong(moved);
        out.writeLong(eatenOnTheWay);
        for (int j = 0; j < CAPACITY; j++) {
            out.writeByte(errand[j].ordinal());
            if (errand[j] == Errand.FREE) {
                continue;
            }
            out.writeByte(leg[j].ordinal());
            out.writeInt(slot[j]);
            out.writeLong(id[j]);
            out.writeLong(leader[j]);
            out.writeInt(from[j]);
            out.writeInt(fromName[j]);
            out.writeInt(to[j]);
            out.writeInt(toName[j]);
            out.writeInt(length[j]);
            for (int i = 0; i < length[j]; i++) {
                out.writeInt(route[j * Paths.MOST + i]);
            }
            out.writeInt(step[j]);
            out.writeBoolean(mayBridge[j]);
            out.writeFloat(leftAt[j]);
            out.writeInt(waited[j]);
            out.writeInt(because[j]);
            out.writeInt(saw[j]);
            if (saw[j] != NONE) {
                out.writeByte(sawView[j]);
                out.writeByte(sawWay[j]);
                out.writeInt(sawTile[j]);
                out.writeFloat(sawAt[j]);
            }
        }
        for (int p = 0; p < PAIRS; p++) {
            out.writeInt(trips[p]);
            if (trips[p] > 0) {
                out.writeInt(pairA[p]);
                out.writeInt(pairB[p]);
                out.writeFloat(tradeSince[p]);
                out.writeBoolean(roadTold[p]);
            }
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(name[v]);
            out.writeInt(lean[v]);
            out.writeByte(hardship[v].ordinal());
            out.writeFloat(restUntil[v]);
            out.writeFloat(hungryShare[v]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        cursor = in.readInt();
        require(cursor >= 0 && cursor < Villages.CAPACITY);
        arrived = in.readLong();
        detours = in.readLong();
        turnedBack = in.readLong();
        moved = in.readLong();
        eatenOnTheWay = in.readLong();
        for (int j = 0; j < CAPACITY; j++) {
            errand[j] = Errand.VALUES[in.readByte()];
            if (errand[j] == Errand.FREE) {
                continue;
            }
            leg[j] = Leg.VALUES[in.readByte()];
            slot[j] = in.readInt();
            id[j] = in.readLong();
            leader[j] = in.readLong();
            from[j] = readVillage(in);
            fromName[j] = in.readInt();
            to[j] = readVillage(in);
            toName[j] = in.readInt();
            length[j] = in.readInt();
            require(slot[j] >= 0 && slot[j] < of.length && length[j] >= 0 && length[j] <= Paths.MOST);
            for (int i = 0; i < length[j]; i++) {
                route[j * Paths.MOST + i] = readTile(in);
            }
            step[j] = in.readInt();
            require(step[j] >= 0 && step[j] <= length[j]);
            mayBridge[j] = in.readBoolean();
            leftAt[j] = in.readFloat();
            waited[j] = in.readInt();
            because[j] = in.readInt();
            saw[j] = in.readInt();
            if (saw[j] != NONE) {
                sawView[j] = in.readByte();
                sawWay[j] = in.readByte();
                sawTile[j] = readTile(in);
                sawAt[j] = in.readFloat();
                require(sawView[j] >= 0 && sawView[j] < Tales.View.VALUES.length
                        && sawWay[j] >= 0 && sawWay[j] < Tales.Way.VALUES.length);
            }
            of[slot[j]] = (byte) (j + 1);
        }
        for (int p = 0; p < PAIRS; p++) {
            trips[p] = in.readInt();
            if (trips[p] > 0) {
                pairA[p] = in.readInt();
                pairB[p] = in.readInt();
                tradeSince[p] = in.readFloat();
                roadTold[p] = in.readBoolean();
            }
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            name[v] = in.readInt();
            lean[v] = in.readInt();
            hardship[v] = Hardship.VALUES[in.readByte()];
            restUntil[v] = in.readFloat();
            hungryShare[v] = in.readFloat();
        }
    }

    private int readVillage(DataInput in) throws IOException {
        int v = in.readInt();
        require(v >= 0 && v < Villages.CAPACITY);
        return v;
    }

    private int readTile(DataInput in) throws IOException {
        int tile = in.readInt();
        require(tile >= 0 && tile < world.tileCount());
        return tile;
    }

    private static void require(boolean condition) throws IOException {
        if (!condition) {
            throw new IOException("viagem impossível no save");
        }
    }
}
