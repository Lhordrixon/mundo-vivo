package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * A água dos rios: de onde vem, por onde vai, quem a bebe e quem a segura.
 *
 * <p>Cada tile de rio sabe o tile seguinte até o mar, e isso fica guardado:
 * mexer num ponto muda só dali para baixo. De tempos em tempos corre um
 * balanço em números inteiros, da nascente ao mar, e nele nada se cria nem
 * se perde: o que entrou está no mar, foi bebido, entrou na terra ou está
 * parado em alguma represa. Ver docs/decisoes/0028-a-agua-tem-dono.md.
 */
public final class Waters {

    public static final int NONE = -1;

    /** De quanto em quanto tempo a água é contada. */
    public static final int INTERVAL_SECONDS = 5;

    /** O que cada nascente dá, e o que uma roda de moinho precisa para girar. */
    public static final int SPRING = 40;
    public static final int WHEEL = 20;

    /** Quanto cabe atrás de uma barragem, e atrás de terra solta. */
    public static final int RESERVOIR = 60;
    private static final int LOOSE_EARTH = 20;

    /** O que uma vila bebe, no máximo, e o que o canal leva para as lavouras. */
    private static final int DRINK = 8;
    private static final int PEOPLE_PER_DRINK = 4;
    private static final int CHANNEL = 2;
    private static final int INTAKE_TILES = 8;

    /** A comporta: quanto passa por intervalo em cada posição. A última deixa passar tudo. */
    private static final int[] GATE = {0, 12, WHEEL + CHANNEL};
    public static final int GATES = GATE.length + 1;
    private static final int DRAINING = 12;

    /** Quantas barragens e cortes o mundo aguenta de uma vez. */
    public static final int CAPACITY = 24;

    /** O lago cobre um tile de terra a cada tanto de água, até {@link #POND} tiles ao todo. */
    private static final int WATER_PER_TILE = 3;
    private static final int POND_LAND = RESERVOIR / WATER_PER_TILE;
    private static final int POND = 48;
    private static final int ROUTE = 96;

    /** O quanto a barragem é mais alta que o leito, na medida da elevação; terra solta cede antes. */
    private static final float CREST = 0.06f;
    private static final float LOOSE_CREST = 0.01f;

    /** Um ramo mais curto que isto é largura do rio, e não uma nascente. */
    private static final int SHORTEST_BRANCH = 6;

    /** O leito novo não corre encostado no antigo. */
    private static final int APART = 2;

    /** Quanto tempo um leito aberto pela represa fica seco antes de virar terra de novo. */
    private static final int BED_SECONDS = 60;

    /** O que há numa vaga: nada, uma barragem, terra que tapou o rio, ou só o leito que ela deixou. */
    private enum Block {
        FREE, DAM, EARTH, LEFTOVER;

        private static final Block[] VALUES = values();
    }

    private final Simulation simulation;
    private final World world;
    private final int width;

    /** O tile seguinte no caminho do mar; ele mesmo, se a água morre ali; {@link #NONE} fora do rio. */
    private final int[] next;
    private final boolean[] spring;
    /** Abaixo de alguma nascente. O resto é a margem larga de um rio. */
    private final boolean[] fed;
    /** O chão antes de a água o cobrir, mais 1; zero no rio de nascença. */
    private final byte[] under;
    /** O que passou pelo tile no último balanço. */
    private final short[] flow;
    /** De que vaga é o lago que cobre o tile, mais 1. */
    private final byte[] pond;
    /** Água à espera do próximo balanço neste tile. */
    private final int[] waiting;

    /** Os tiles do rio, da nascente para o mar. */
    private final int[] order;
    private int count;
    private boolean orderIsOld;
    private boolean isMoving;

    private final Block[] block = new Block[CAPACITY];
    private final int[] at = new int[CAPACITY];
    private final int[] stored = new int[CAPACITY];
    private final int[] gate = new int[CAPACITY];
    private final int[] entering = new int[CAPACITY];
    private final int[] leaving = new int[CAPACITY];
    private final int[] spilling = new int[CAPACITY];
    private final int[] idle = new int[CAPACITY];
    /** A linha da crônica em que cada barragem subiu; ou, da que já foi, a em que ela caiu. */
    private final int[] line = new int[CAPACITY];
    /** É a mão do jogador que a derruba agora. */
    private boolean byPlayer;
    private final int[] pondCount = new int[CAPACITY];
    private final int[] covered = new int[CAPACITY];
    private final int[] pondTiles = new int[CAPACITY * POND];
    private final int[] routeCount = new int[CAPACITY];
    private final int[] opened = new int[CAPACITY];
    private final int[] routeTiles = new int[CAPACITY * ROUTE];
    /** O rio ou o mar em que o leito novo acaba. */
    private final int[] routeEnd = new int[CAPACITY];

    private final int[] intake = new int[Villages.CAPACITY];
    private final int[] drunkBy = new int[Villages.CAPACITY];

    private int seconds;
    private int version;
    private long entered;
    private long toSea;
    private long drunk;
    private long soaked;

    private final Plan plan = new Plan();
    private final int[] settled = new int[5];

    // Rascunho das contas; nada daqui dura nem vai no save.
    private final int[] pending;
    private final int[] degree;
    private final boolean[] listed;
    private final byte[] mark;
    private final float[] level;
    private final int[] from;
    private final int[] heap;
    private int heapSize;

    Waters(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.width = world.width();
        int size = world.tileCount();
        next = new int[size];
        spring = new boolean[size];
        fed = new boolean[size];
        under = new byte[size];
        flow = new short[size];
        pond = new byte[size];
        waiting = new int[size];
        order = new int[size];
        pending = new int[size];
        degree = new int[size];
        listed = new boolean[size];
        mark = new byte[size];
        level = new float[size];
        from = new int[size];
        heap = new int[size];
        Arrays.fill(next, NONE);
        Arrays.fill(block, Block.FREE);
        Arrays.fill(at, NONE);
        Arrays.fill(line, NONE);
        Arrays.fill(intake, NONE);
    }

    /** Acha os rios do chão de agora: num mundo novo, ou num salvo de antes de a água ser contada. */
    void begin() {
        int last = 0;
        for (int tile = 0; tile < next.length; tile++) {
            for (int side = 0; side < 4 && isRiver(tile) && next[tile] == NONE; side++) {
                int sea = beside(tile, side);
                if (sea != NONE && isSea(sea)) {
                    next[tile] = sea;
                    order[last++] = tile;
                }
            }
        }
        last = climb(0, last);
        // Rio que não chega ao mar corre para o ponto mais baixo dele, e ali a terra bebe.
        for (int tile = 0; tile < next.length; tile++) {
            if (isRiver(tile) && next[tile] == NONE) {
                int sink = lowestAround(tile, last);
                next[sink] = sink;
                order[last] = sink;
                last = climb(last, last + 1);
            }
        }
        findSprings();
        sortFromTheSprings();
        for (int tile = 0; tile < next.length; tile++) {
            if (isRiver(tile) && mainOf(tile) == NONE && isHead(tile)) {
                spring[tile] = true; // rio curto demais para ter braço ainda é um rio
                sortFromTheSprings();
            }
        }
        balance();
    }

    /** Do fim do rio para cima, um tile por vez: todo tile sai pelo caminho mais curto. */
    private int climb(int from, int last) {
        for (int i = from; i < last; i++) {
            for (int side = 0; side < 4; side++) {
                int above = beside(order[i], side);
                if (above != NONE && isRiver(above) && next[above] == NONE) {
                    next[above] = order[i];
                    order[last++] = above;
                }
            }
        }
        return last;
    }

    /** O tile mais baixo do rio que passa por ali. Usa {@code order} de {@code from} em diante. */
    private int lowestAround(int tile, int from) {
        int last = from;
        int lowest = tile;
        next[tile] = tile;
        order[last++] = tile;
        for (int i = from; i < last; i++) {
            if (world.rawElevation()[order[i]] < world.rawElevation()[lowest]) {
                lowest = order[i];
            }
            for (int side = 0; side < 4; side++) {
                int other = beside(order[i], side);
                if (other != NONE && isRiver(other) && next[other] == NONE) {
                    next[other] = other;
                    order[last++] = other;
                }
            }
        }
        for (int i = from; i < last; i++) {
            next[order[i]] = NONE;
        }
        return lowest;
    }

    private boolean isHead(int tile) {
        for (int side = 0; side < 4; side++) {
            int above = beside(tile, side);
            if (above != NONE && above != tile && next[above] == tile) {
                return false;
            }
        }
        return true;
    }

    private void findSprings() {
        countUpstream();
        for (int tile = 0; tile < next.length; tile++) {
            if (next[tile] == NONE || degree[tile] > 0) {
                continue;
            }
            int length = 1;
            for (int t = tile; length < SHORTEST_BRANCH && isBed(next[t]) && next[t] != t
                    && degree[next[t]] == 1; t = next[t]) {
                length++;
            }
            spring[tile] = length >= SHORTEST_BRANCH;
        }
    }

    private void countUpstream() {
        Arrays.fill(degree, 0);
        for (int tile = 0; tile < next.length; tile++) {
            if (next[tile] != NONE && next[tile] != tile && isBed(next[tile])) {
                degree[next[tile]]++;
            }
        }
        for (int s = 0; s < CAPACITY; s++) {
            if (hasArm(s)) {
                degree[routeTiles[s * ROUTE]]++;
            }
        }
    }

    /** Quem está mais alto vem antes: quando chega a vez de um tile, tudo que cai nele já caiu. */
    private void sortFromTheSprings() {
        countUpstream();
        count = 0;
        for (int tile = 0; tile < next.length; tile++) {
            fed[tile] = spring[tile];
            listed[tile] = false;
            if (next[tile] != NONE && degree[tile] == 0) {
                order[count++] = tile;
            }
        }
        for (int i = 0; i < count; i++) {
            int tile = order[i];
            int s = slotAt(tile);
            listed[tile] = true;
            if (s != NONE && hasArm(s)) {
                follow(tile, routeTiles[s * ROUTE]);
            }
            if (next[tile] != tile && isBed(next[tile])) {
                follow(tile, next[tile]);
            }
        }
        orderIsOld = false;
    }

    private void follow(int tile, int below) {
        fed[below] |= fed[tile];
        if (--degree[below] == 0) {
            order[count++] = below;
        }
    }

    // --------------------------------------------------------------- consultas

    /** O tile é de um rio, com água ou sem, ou de uma barragem nele. */
    public boolean isBed(int tile) {
        return next[tile] != NONE;
    }

    /** Há água no tile: corrente, ou parada num lago. */
    public boolean isWet(int tile) {
        return isRiver(tile) && (pond[tile] != 0 || flowAt(tile) > 0);
    }

    /** Leito de rio por onde não passa nada. */
    public boolean isDry(int tile) {
        return isRiver(tile) && !isWet(tile);
    }

    public boolean isPond(int tile) {
        return pond[tile] != 0;
    }

    /** Quanta água passa por aqui a cada {@link #INTERVAL_SECONDS} segundos. */
    public int flowAt(int tile) {
        int main = mainOf(tile);
        return main == NONE ? 0 : flow[main];
    }

    /** O tile seguinte rio abaixo, ou {@link #NONE}. */
    public int nextOf(int tile) {
        return next[tile];
    }

    /** O meio do rio, visto da margem dele. */
    private int mainOf(int tile) {
        int main = isAbandoned(tile) ? NONE : tile;
        for (int i = 0; i < 2 * SHORTEST_BRANCH && main != NONE && !fed[main]; i++) {
            main = next[main] == main || next[main] == NONE || !isBed(next[main]) ? NONE : next[main];
        }
        return main != NONE && fed[main] ? main : NONE;
    }

    /** Leito que uma represa abriu e deixou: só espera virar terra. */
    private boolean isAbandoned(int tile) {
        return isBed(tile) && !fed[tile] && under[tile] != 0;
    }

    /** A maior corrente encostada no tile: é ela que empurra uma roda. Água parada não empurra. */
    public int flowBeside(int tile) {
        int side = sideOfWater(tile);
        return side == NONE ? 0 : strengthAt(beside(tile, side));
    }

    /** De que lado (0 direita, 1 esquerda, 2 baixo, 3 cima) passa mais água, ou {@link #NONE} se não há rio. */
    public int sideOfWater(int tile) {
        int best = NONE;
        for (int side = 0; side < 4; side++) {
            int there = beside(tile, side);
            if (there != NONE && isRiver(there) && isBed(there)
                    && (best == NONE || strengthAt(there) > strengthAt(beside(tile, best)))) {
                best = side;
            }
        }
        return best;
    }

    private int strengthAt(int tile) {
        return pond[tile] != 0 ? 0 : flowAt(tile);
    }

    /** O rio com água mais perto de um ponto, a até {@code reach} tiles, ou {@link #NONE}. */
    public int riverNear(int x, int y, int reach) {
        int found = NONE;
        int nearest = Integer.MAX_VALUE;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                if (world.inBounds(x + dx, y + dy) && dx * dx + dy * dy < nearest
                        && isWet(world.index(x + dx, y + dy))) {
                    nearest = dx * dx + dy * dy;
                    found = world.index(x + dx, y + dy);
                }
            }
        }
        return found;
    }

    /** O tile do rio de que a vila bebe, ou {@link #NONE} se não há rio perto. */
    public int intakeOf(int village) {
        return intake[village];
    }

    /** Quanto a vila tirou do rio no último balanço, com o canal das lavouras. */
    public int drunkBy(int village) {
        return drunkBy[village];
    }

    /** A barragem deste tile, ou {@link #NONE}. O número vale até ela cair. */
    public int damAt(int tile) {
        int s = tile == NONE ? NONE : slotAt(tile);
        return s != NONE && block[s] == Block.DAM ? s : NONE;
    }

    /** A barragem a que o tile pertence: o meio, uma das pontas ou o lago dela. */
    public int damNear(int tile) {
        if (pond[tile] != 0) {
            return block[pond[tile] - 1] == Block.DAM ? pond[tile] - 1 : NONE;
        }
        int dam = damAt(tile);
        for (int side = 0; side < 4 && dam == NONE && typeAt(tile) == TileType.DAM; side++) {
            dam = damAt(beside(tile, side));
        }
        return dam;
    }

    public int damTile(int dam) {
        return at[dam];
    }

    public int storedIn(int dam) {
        return stored[dam];
    }

    /** A linha da crônica em que ela subiu, ou {@link #NONE} se foi antes de haver essa linha. */
    public int lineOf(int dam) {
        return line[dam];
    }

    /** O tile da barragem de uma vaga, de 0 a {@link #CAPACITY} - 1, ou {@link #NONE} se não há. */
    int damInPlace(int slot) {
        return block[slot] == Block.DAM ? at[slot] : NONE;
    }

    /** O tile de rio que empurra uma roda neste tile, ou {@link #NONE}. */
    int besideOf(int tile) {
        int side = sideOfWater(tile);
        return side == NONE ? NONE : beside(tile, side);
    }

    /**
     * Quem tirou deste tile a água que moveria uma roda: a barragem, ou a
     * terra no rio, que mais deixa de passar adiante, se o que todas seguram
     * bastaria; ou a que caiu e deixou seco o leito que tinha aberto.
     * {@link #NONE} se ninguém.
     */
    int holderAbove(int tile) {
        if (pond[tile] != 0) {
            return pond[tile] - 1; // a roda ficou dentro do lago, onde nada corre
        }
        int most = NONE;
        int all = 0;
        for (int s = 0; s < CAPACITY; s++) {
            if (block[s] == Block.LEFTOVER) {
                if (holds(s, tile)) {
                    return s;
                }
            } else if (block[s] != Block.FREE && entering[s] > leaving[s] && leadsTo(at[s], tile)) {
                all += entering[s] - leaving[s];
                most = most == NONE || entering[s] - leaving[s] > entering[most] - leaving[most] ? s : most;
            }
        }
        return flow[tile] + all >= WHEEL ? most : NONE;
    }

    /** A vila que mais bebe do rio antes deste tile, se sem ela e as outras a água daria para uma roda; ou {@link #NONE}. */
    int drinkerAbove(int tile) {
        int most = NONE;
        int all = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (intake[v] != NONE && drunkBy[v] > 0 && leadsTo(intake[v], tile)) {
                all += drunkBy[v];
                most = most == NONE || drunkBy[v] > drunkBy[most] ? v : most;
            }
        }
        return flow[tile] + all >= WHEEL ? most : NONE;
    }

    /** O que chegou, o que passou pela comporta ou por cima, e o que foi pelo leito novo. */
    public int enteringAt(int dam) {
        return entering[dam];
    }

    public int leavingAt(int dam) {
        return leaving[dam];
    }

    public int spillingAt(int dam) {
        return spilling[dam];
    }

    /** De 0, fechada, a {@link #GATES} - 1, aberta. */
    public int gateOf(int dam) {
        return gate[dam];
    }

    /** O que a comporta deixa passar nesta posição; -1 é tudo. */
    public static int passing(int position) {
        return position < GATE.length ? GATE[position] : -1;
    }

    /** Onde acaba o leito que a represa abriu, ou {@link #NONE} se ela não abriu nenhum. */
    public int newMouthOf(int dam) {
        return hasArm(dam) ? routeEnd[dam] : NONE;
    }

    /** Muda quando a água cobre, deixa ou volta a um tile, e quando uma barragem sobe ou cai. */
    public int version() {
        return version;
    }

    // A conta inteira: o que entrou é igual à soma do resto.

    public long entered() {
        return entered;
    }

    public long toSea() {
        return toSea;
    }

    public long drunk() {
        return drunk;
    }

    public long soaked() {
        return soaked;
    }

    public long held() {
        long held = 0;
        for (int water : stored) {
            held += water;
        }
        for (int water : waiting) {
            held += water;
        }
        return held;
    }

    // --------------------------------------------------------------- a represa

    /**
     * O balanço de uma represa num intervalo.
     *
     * @param in      o que chega
     * @param hold    quanto disso ela segura
     * @param release quanto ela solta do que tinha
     * @param draw    o que a vila de cima bebe, do que está guardado
     * @param channel o que o canal tira do que passou
     * @param out     recebe o estoque, o que segue rio abaixo, o que não coube, o bebido e o do canal
     */
    static void settle(int in, int stored, int room, int hold, int release, int draw, int channel, int[] out) {
        int kept = Math.min(in, hold);
        int left = stored + kept;
        int drawn = Math.min(left, draw);
        left -= drawn;
        int released = Math.min(left, release);
        left -= released;
        int passed = in - kept + released;
        int irrigated = Math.min(passed, channel);
        int over = Math.max(0, left - room);
        out[0] = left - over;
        out[1] = passed - irrigated;
        out[2] = over;
        out[3] = drawn;
        out[4] = irrigated;
    }

    // ------------------------------------------------------------- um segundo

    /** Chamar uma vez por segundo, depois de as vilas se atualizarem. */
    void update() {
        isMoving = true;
        seconds++;
        if (seconds % INTERVAL_SECONDS == 0) {
            balance();
        }
        for (int s = 0; s < CAPACITY; s++) {
            if (block[s] != Block.FREE) {
                moveWater(s);
            }
        }
        isMoving = false;
        if (orderIsOld) {
            sortFromTheSprings();
        }
    }

    /** A ordem se refaz logo, menos no meio de um balanço: aí, no fim dele. */
    private void linksChanged() {
        orderIsOld = true;
        if (!isMoving) {
            sortFromTheSprings();
        }
    }

    private void balance() {
        if (orderIsOld) {
            sortFromTheSprings();
        }
        findIntakes();
        for (int i = 0; i < count; i++) {
            int tile = order[i];
            int water = pending[tile] + waiting[tile];
            pending[tile] = 0;
            waiting[tile] = 0;
            if (spring[tile]) {
                water += SPRING;
                entered += SPRING;
            }
            int s = slotAt(tile);
            if (s != NONE) {
                water = holdBack(s, water);
            } else if (isSea(tile)) {
                toSea += water;
                water = 0;
            } else if (!isRiver(tile) && water > 0) {
                s = typeAt(tile) == TileType.LAVA ? NONE : blockWithEarth(tile);
                if (s == NONE) {
                    soaked += water; // na lava ela vira vapor
                    water = 0;
                } else {
                    water = holdBack(s, water);
                }
            } else if (pond[tile] == 0) {
                water = drinkFrom(tile, water);
            }
            if (water == 0 && isStray(tile)) {
                next[tile] = NONE;
                flow[tile] = 0;
                dryUp(tile);
                linksChanged();
                continue;
            }
            version += (flow[tile] == 0) == (water == 0) ? 0 : 1; // secou, ou voltou a correr
            flow[tile] = (short) Math.min(Short.MAX_VALUE, water);
            send(tile, next[tile], water);
        }
    }

    /** Resto de uma água que se foi: tile alagado em que nada entra e de que ninguém cuida. */
    private boolean isStray(int tile) {
        if (under[tile] == 0 || next[tile] != tile || pond[tile] != 0 || !isRiver(tile) || !isHead(tile)) {
            return false;
        }
        for (int s = 0; s < CAPACITY; s++) {
            for (int i = 0; i < opened[s]; i++) {
                if (routeTiles[s * ROUTE + i] == tile) {
                    return false;
                }
            }
        }
        return true;
    }

    private void send(int tile, int to, int water) {
        if (water == 0) {
            return;
        }
        if (to == tile) {
            soaked += water;
        } else if (isSea(to)) {
            toSea += water;
        } else if (isBed(to) && listed[to]) {
            pending[to] += water;
        } else {
            // A foz foi aterrada: a água para ali, e no próximo balanço procura outra saída.
            next[to] = isBed(to) ? next[to] : to;
            waiting[to] += water;
            linksChanged();
        }
    }

    /** @return o que segue rio abaixo */
    private int holdBack(int s, int water) {
        int draw = 0;
        int channel = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (intake[v] != NONE && (intake[v] == at[s] || pond[intake[v]] == s + 1)) {
                draw += thirstOf(v);
                channel += channelOf(v);
            }
        }
        boolean open = gate[s] == GATES - 1;
        int wanted = open ? water + DRAINING : GATE[gate[s]];
        settle(water, stored[s], roomIn(s), Math.max(0, water - wanted), Math.max(0, wanted - water),
                draw, channel, settled);
        entering[s] = water;
        stored[s] = settled[0];
        drunk += settled[3] + settled[4];
        shareAmong(s, settled[3], settled[4]);
        int passed = settled[1];
        int over = settled[2];
        spilling[s] = 0;
        if (over > 0) {
            if (hasArm(s)) {
                spilling[s] = over;
                send(at[s], routeTiles[s * ROUTE], over);
            } else if (hasWayOut(s)) {
                spilling[s] = over;
                soaked += over; // a frente da água ainda está abrindo o leito
            } else if (block[s] == Block.DAM || next[at[s]] == at[s]) {
                passed += over;
            } else {
                passed += over;
                washAway(s);
            }
        }
        leaving[s] = passed;
        return passed;
    }

    private void shareAmong(int s, int draw, int channel) {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (intake[v] != NONE && (intake[v] == at[s] || pond[intake[v]] == s + 1)) {
                int drink = Math.min(draw, thirstOf(v));
                int field = Math.min(channel, channelOf(v));
                draw -= drink;
                channel -= field;
                drunkBy[v] = drink + field;
            }
        }
    }

    private int drinkFrom(int tile, int water) {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (intake[v] == tile) {
                drunkBy[v] = Math.min(water, thirstOf(v) + channelOf(v));
                water -= drunkBy[v];
                drunk += drunkBy[v];
            }
        }
        return water;
    }

    private int thirstOf(int v) {
        return Math.min(DRINK, (simulation.villages().residentsOf(v) + PEOPLE_PER_DRINK - 1) / PEOPLE_PER_DRINK);
    }

    private int channelOf(int v) {
        return simulation.works().plotOf(v, 0) == Villages.NONE ? 0 : CHANNEL;
    }

    /** Cada vila bebe do ponto de rio mais perto do meio dela. */
    private void findIntakes() {
        Villages villages = simulation.villages();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            intake[v] = NONE;
            drunkBy[v] = 0;
            if (!villages.exists(v)) {
                continue;
            }
            int centerX = villages.centerOf(v) % width;
            int centerY = villages.centerOf(v) / width;
            int nearest = Integer.MAX_VALUE;
            for (int y = Math.max(0, centerY - INTAKE_TILES); y <= Math.min(world.height() - 1, centerY + INTAKE_TILES); y++) {
                for (int x = Math.max(0, centerX - INTAKE_TILES); x <= Math.min(width - 1, centerX + INTAKE_TILES); x++) {
                    int tile = world.index(x, y);
                    int away = (x - centerX) * (x - centerX) + (y - centerY) * (y - centerY);
                    if (away < nearest && fed[tile] && isRiver(tile)) {
                        nearest = away;
                        intake[v] = tile;
                    }
                }
            }
        }
    }

    // ---------------------------------------------------- o lago e o leito novo

    private void moveWater(int s) {
        fitPond(s);
        if (spilling[s] > 0) {
            idle[s] = 0;
            if (hasWayOut(s) && !hasArm(s)) {
                openRoute(s);
            }
        } else if (opened[s] > 0 && ++idle[s] > BED_SECONDS) {
            closeRoute(s);
        } else if (block[s] == Block.EARTH && next[at[s]] == at[s] && entering[s] == 0 && opened[s] == 0
                && ++idle[s] > BED_SECONDS) {
            sinkIn(s);
        }
        if (block[s] == Block.LEFTOVER && covered[s] == 0 && opened[s] == 0) {
            block[s] = Block.FREE;
            routeCount[s] = 0;
            pondCount[s] = 0;
        }
    }

    /** Poça sem rio que a encha: a terra bebe o resto. */
    private void sinkIn(int s) {
        soaked += stored[s] + waiting[at[s]];
        stored[s] = 0;
        waiting[at[s]] = 0;
        next[at[s]] = NONE;
        at[s] = NONE;
        block[s] = Block.LEFTOVER;
        linksChanged();
    }

    /** O lago cresce e mingua com o que está guardado, uns tiles por segundo. */
    private void fitPond(int s) {
        int land = (stored[s] + WATER_PER_TILE - 1) / WATER_PER_TILE;
        int wanted = 0;
        while (wanted < pondCount[s] && stored[s] > 0 && (land > 0 || isOldBed(pondTiles[s * POND + wanted]))) {
            land -= isOldBed(pondTiles[s * POND + wanted]) ? 0 : 1;
            wanted++;
        }
        for (int i = 0; i < 3 && covered[s] < wanted; i++) {
            int tile = pondTiles[s * POND + covered[s]++];
            if (pond[tile] == 0 && slotAt(tile) == NONE) {
                pond[tile] = (byte) (s + 1);
                flood(tile);
            }
        }
        for (int i = 0; i < 3 && covered[s] > wanted; i++) {
            int tile = pondTiles[s * POND + --covered[s]];
            if (pond[tile] == s + 1) {
                pond[tile] = 0;
                if (next[tile] == NONE) {
                    dryUp(tile);
                }
                version++;
            }
        }
    }

    private boolean isOldBed(int tile) {
        return next[tile] != NONE;
    }

    private void flood(int tile) {
        if (!isRiver(tile) && !isSea(tile) && typeAt(tile) != TileType.DAM) {
            byte ground = (byte) (typeAt(tile) == TileType.LAVA ? TileType.ROCK.ordinal() + 1
                    : typeAt(tile).ordinal() + 1);
            simulation.changeGround(tile, TileType.RIVER);
            under[tile] = ground;
        }
        version++;
    }

    /** A água saiu: volta o chão que estava embaixo dela. */
    private void dryUp(int tile) {
        if (under[tile] != 0 && isRiver(tile)) {
            simulation.changeGround(tile, TileType.VALUES[under[tile] - 1]);
        }
        under[tile] = 0;
        version++;
    }

    /** A água que não coube avança um tile. */
    private void openRoute(int s) {
        int tile = routeTiles[s * ROUTE + opened[s]];
        if (isBed(tile) || isSea(tile)) {
            // Outro rio ou o mar chegou aqui antes: o leito novo acaba nele, se isso não fechar um círculo.
            if (opened[s] == 0 || isBed(tile) && reaches(tile, at[s])) {
                routeEnd[s] = NONE;
                return;
            }
            routeCount[s] = opened[s];
            routeEnd[s] = tile;
        } else {
            flood(tile);
            next[tile] = tile;
            if (opened[s] > 0) {
                next[routeTiles[s * ROUTE + opened[s] - 1]] = tile;
            }
            opened[s]++;
        }
        if (hasArm(s)) {
            int end = routeEnd[s];
            boolean circle = isBed(end) && reaches(end, at[s]);
            int last = routeTiles[s * ROUTE + opened[s] - 1];
            next[last] = circle || !isBed(end) && !isSea(end) ? last : end;
            linksChanged();
        }
    }

    /** O leito que secou volta a ser terra, da ponta para trás. */
    private void closeRoute(int s) {
        if (hasArm(s)) {
            linksChanged();
        }
        if (opened[s] == 0) {
            return;
        }
        int tile = routeTiles[s * ROUTE + --opened[s]];
        if (opened[s] > 0) {
            next[routeTiles[s * ROUTE + opened[s] - 1]] = routeTiles[s * ROUTE + opened[s] - 1];
        }
        if (slotAt(tile) != NONE) {
            release(slotAt(tile)); // uma barragem num leito que acabou
        }
        soaked += waiting[tile] + pending[tile];
        waiting[tile] = 0;
        pending[tile] = 0;
        next[tile] = NONE;
        flow[tile] = 0;
        fed[tile] = false;
        if (typeAt(tile) == TileType.DAM) {
            simulation.changeGround(tile, under[tile] == 0 ? TileType.ROCK : TileType.VALUES[under[tile] - 1]);
            under[tile] = 0;
        } else if (pond[tile] == 0) {
            dryUp(tile);
        }
        linksChanged();
    }

    /** O leito novo está aberto até o fim. */
    private boolean hasArm(int s) {
        return hasWayOut(s) && opened[s] == routeCount[s];
    }

    /** Há por onde a água desviar, aberto ou por abrir. */
    private boolean hasWayOut(int s) {
        return routeCount[s] > 0 && routeEnd[s] != NONE && block[s] != Block.LEFTOVER;
    }

    /** A água que passa por um tile chega ao outro? */
    public boolean leadsTo(int tile, int goal) {
        int main = mainOf(tile);
        int end = mainOf(goal);
        return main != NONE && end != NONE && reaches(main, end);
    }

    private boolean reaches(int tile, int goal) {
        for (int steps = 0; steps < next.length && tile != NONE; steps++) {
            if (tile == goal) {
                return true;
            }
            int s = slotAt(tile);
            if (s != NONE && hasArm(s) && routeTiles[s * ROUTE] != tile && reaches(routeTiles[s * ROUTE], goal)) {
                return true;
            }
            int below = next[tile];
            tile = below == tile || below != NONE && !isBed(below) ? NONE : below;
        }
        return false;
    }

    // ---------------------------------------------------------- erguer e derrubar

    /** O que acontece se o rio for tapado num tile. Um só, reaproveitado a cada pergunta. */
    public final class Plan {

        /** Por que não dá, ou {@link Refusal#NONE}. */
        public Refusal refusal = Refusal.NO_RIVER;
        /** O tile em que ela fica: o meio do rio. */
        public int tile = Waters.NONE;
        /** Quantos dos primeiros {@link #pond} a água cobre. */
        public int pondCount;
        public final int[] pond = new int[POND];
        /** O leito novo; vazio quando a água enche e passa por cima. */
        public int routeCount;
        public final int[] route = new int[ROUTE];
        /** O rio ou o mar onde ele acaba. */
        public int end = Waters.NONE;
        /** O trecho que seca, do tile de baixo até a próxima água. */
        public int dryCount;
        public final int[] dry = new int[ROUTE];
        /** Construções no caminho da água, e rodas que param. */
        public int buildings;
        public int wheels;

        private Plan() {
        }

        private void clear() {
            pondCount = 0;
            routeCount = 0;
            dryCount = 0;
            buildings = 0;
            wheels = 0;
            end = Waters.NONE;
        }
    }

    public enum Refusal { NONE, NO_RIVER, TOO_MANY, ALREADY }

    /** Só olha: nada muda no mundo. O resultado vale até a próxima pergunta. */
    public Plan plan(int tile) {
        plan.tile = tile;
        plan.clear();
        plan.refusal = Refusal.NONE;
        if (orderIsOld) {
            sortFromTheSprings();
        }
        int main = isRiver(tile) || typeAt(tile) == TileType.DAM ? mainOf(tile) : NONE;
        if (typeAt(tile) == TileType.DAM || main != NONE && (pond[main] != 0 || slotAt(main) != NONE)) {
            plan.refusal = Refusal.ALREADY;
        } else if (main == NONE) {
            plan.refusal = Refusal.NO_RIVER;
        } else if (freeSlot() == NONE) {
            plan.refusal = Refusal.TOO_MANY;
        } else {
            plan.tile = main;
            think(main, CREST);
            countLosses();
        }
        return plan;
    }

    /**
     * Ergue a barragem que {@link #plan} mostrou, com a comporta fechada.
     *
     * @return se ergueu
     */
    boolean raiseDam(int tile) {
        plan(tile);
        if (plan.refusal != Refusal.NONE) {
            return false;
        }
        int s = freeSlot();
        int main = plan.tile;
        take(s, Block.DAM, main);
        for (int side = 0; side < 4; side++) {
            int bank = beside(main, side);
            if (bank != NONE && isRiver(bank) && isBed(bank) && !fed[bank] && pond[bank] == 0) {
                simulation.changeGround(bank, TileType.DAM);
            }
        }
        simulation.changeGround(main, TileType.DAM);
        version++;
        line[s] = simulation.tales().damRaised(main);
        return true;
    }

    /** Guarda na vaga o que {@link #think} achou. */
    private void take(int s, Block what, int tile) {
        for (int i = 0; i < plan.routeCount; i++) {
            for (int old = 0; old < CAPACITY && isAbandoned(plan.route[i]); old++) {
                while (block[old] == Block.LEFTOVER && opened[old] > 0 && holds(old, plan.route[i])) {
                    closeRoute(old);
                }
            }
        }
        block[s] = what;
        line[s] = NONE;
        at[s] = tile;
        stored[s] = 0;
        gate[s] = 0;
        entering[s] = 0;
        leaving[s] = 0;
        spilling[s] = 0;
        idle[s] = 0;
        covered[s] = 0;
        opened[s] = 0;
        pondCount[s] = plan.pondCount;
        System.arraycopy(plan.pond, 0, pondTiles, s * POND, plan.pondCount);
        routeCount[s] = plan.routeCount;
        System.arraycopy(plan.route, 0, routeTiles, s * ROUTE, plan.routeCount);
        routeEnd[s] = plan.end;
    }

    private boolean holds(int s, int tile) {
        for (int i = 0; i < opened[s]; i++) {
            if (routeTiles[s * ROUTE + i] == tile) {
                return true;
            }
        }
        return false;
    }

    void setGate(int dam, int position) {
        if (block[dam] == Block.DAM && position >= 0 && position < GATES) {
            gate[dam] = position;
        }
    }

    /** Derruba a barragem: a água guardada desce de uma vez, e o rio volta. */
    void breakDam(int dam) {
        if (dam != NONE && block[dam] == Block.DAM) {
            byPlayer = true;
            simulation.changeGround(at[dam], TileType.RIVER);
            byPlayer = false;
        }
    }

    /** Terra, pedra ou um desastre tapou o rio. @return a vaga, ou {@link #NONE} se não há */
    private int blockWithEarth(int tile) {
        int s = freeSlot();
        if (s != NONE) {
            think(tile, next[tile] == tile ? Float.MAX_VALUE / 2f : LOOSE_CREST);
            take(s, Block.EARTH, tile);
        }
        return s;
    }

    /** A água passou por cima da terra solta e a levou. */
    private void washAway(int s) {
        simulation.changeGround(at[s], TileType.RIVER);
    }

    /** O que estava guardado desce, e a vaga fica só com o que ainda há para secar. */
    private void release(int s) {
        int water = stored[s];
        boolean wasDam = block[s] == Block.DAM;
        waiting[at[s]] += stored[s];
        stored[s] = 0;
        spilling[s] = 0;
        block[s] = Block.LEFTOVER;
        idle[s] = Math.min(idle[s], BED_SECONDS);
        linksChanged();
        version++;
        int tile = at[s];
        at[s] = NONE;
        for (int side = 0; side < 4; side++) {
            int bank = beside(tile, side);
            if (bank != NONE && typeAt(bank) == TileType.DAM && slotAt(bank) == NONE) {
                simulation.changeGround(bank, TileType.RIVER);
            }
        }
        if (wasDam) {
            // Dali em diante, o que o leito novo perder é por causa da queda.
            line[s] = simulation.tales().damFell(tile, water, line[s],
                    byPlayer ? Chronicle.Cause.PLAYER : Chronicle.Cause.TERRAIN);
        }
    }

    /** O chão mudou: por outra mão, ou por esta mesma. */
    void retile(int tile) {
        TileType type = typeAt(tile);
        int s = slotAt(tile);
        if (s != NONE && type == TileType.RIVER) {
            release(s);
        } else if (s != NONE && type != TileType.DAM && block[s] == Block.DAM) {
            block[s] = Block.EARTH;
            gate[s] = 0;
        }
        if (type != TileType.RIVER && type != TileType.DAM) {
            under[tile] = 0;
            pond[tile] = 0;
        }
        version++;
    }

    private int slotAt(int tile) {
        for (int s = 0; s < CAPACITY; s++) {
            if (at[s] == tile) {
                return s;
            }
        }
        return NONE;
    }

    private int freeSlot() {
        for (int s = 0; s < CAPACITY; s++) {
            if (block[s] == Block.FREE) {
                return s;
            }
        }
        return NONE;
    }

    private int roomIn(int s) {
        return block[s] == Block.DAM ? RESERVOIR : LOOSE_EARTH;
    }

    // --------------------------------------------- para onde a água vai se parar

    private static final byte ABOVE = 1;
    private static final byte BELOW = 2;
    private static final byte NEAR_BELOW = 3;
    private static final byte SEEN = 4;

    /**
     * Enche a terra em volta do ponto tapado do mais baixo para o mais alto,
     * como a água faria. Os primeiros tiles são o lago. O primeiro que
     * encostar no mar, ou em outro rio, mostra por onde ela sai, desde que
     * isso aconteça antes de ela passar por cima de {@code crest}.
     */
    private void think(int tile, float crest) {
        plan.clear();
        Arrays.fill(mark, (byte) 0);
        markBelow(tile);
        for (int i = count - 1; i >= 0; i--) {
            int t = order[i];
            int s = slotAt(t);
            boolean above = t == tile || isBed(next[t]) && next[t] != t && mark[next[t]] == ABOVE
                    || s != NONE && hasArm(s) && mark[routeTiles[s * ROUTE]] == ABOVE;
            if (above) {
                mark[t] = ABOVE;
            }
        }
        float limit = world.rawElevation()[tile] + crest;
        heapSize = 0;
        for (int side = 0; side < 4; side++) {
            int above = beside(tile, side);
            if (above != NONE && mark[above] == ABOVE && isRiver(above)) {
                reach(above, tile);
            }
        }
        if (heapSize == 0) {
            // Nada chega por cima: é a foz aterrada, e a água para no próprio tile.
            for (int side = 0; side < 4; side++) {
                if (beside(tile, side) != NONE) {
                    reach(beside(tile, side), tile);
                }
            }
        }
        mark[tile] = SEEN;
        int land = 0;
        int seen = 0;
        while (heapSize > 0) {
            int t = pop();
            if (level[t] > limit || ++seen > next.length / 4) {
                break;
            }
            boolean bed = isBed(t) && !isAbandoned(t);
            if (plan.pondCount < POND && (bed || land < POND_LAND)) {
                plan.pond[plan.pondCount++] = t;
                land += bed ? 0 : 1;
            }
            for (int side = 0; side < 4; side++) {
                int there = beside(t, side);
                if (there == NONE || mark[there] == SEEN || pond[there] != 0 || slotAt(there) != NONE) {
                    continue;
                }
                boolean free = !isBed(there) || isAbandoned(there);
                if (isSea(there) || mark[there] == 0 && !free && mainOf(there) != NONE && mark[mainOf(there)] == 0) {
                    if (traceBack(t, tile)) {
                        plan.end = there;
                        dropRouteFromPond();
                        return;
                    }
                } else if (mark[there] == 0 && free || mark[there] == ABOVE) {
                    reach(there, t);
                }
            }
        }
    }

    private void markBelow(int tile) {
        boolean shared = false;
        for (int t = next[tile]; t != NONE && isBed(t) && mark[t] != BELOW; t = next[t]) {
            shared |= spring[t] || meetsOther(t, tile);
            if (!shared && plan.dryCount < ROUTE) {
                plan.dry[plan.dryCount++] = t;
            }
            mark[t] = BELOW;
            int x = t % width;
            int y = t / width;
            for (int row = Math.max(0, y - APART); row <= Math.min(world.height() - 1, y + APART); row++) {
                for (int column = Math.max(0, x - APART); column <= Math.min(width - 1, x + APART); column++) {
                    if (mark[world.index(column, row)] == 0) {
                        mark[world.index(column, row)] = NEAR_BELOW;
                    }
                }
            }
        }
    }

    /** Outra água com nascente entra neste tile, além da que vem de {@code above}. */
    private boolean meetsOther(int t, int above) {
        for (int side = 0; side < 4; side++) {
            int other = beside(t, side);
            if (other != NONE && other != above && next[other] == t && fed[other] && mark[other] != BELOW) {
                return true;
            }
        }
        return false;
    }

    /** O caminho de volta até a água de cima; falso se é comprido demais ou se não há terra a abrir. */
    private boolean traceBack(int last, int start) {
        int length = 0;
        for (int t = last; t != start && (!isBed(t) || isAbandoned(t)); t = from[t]) {
            length++;
        }
        if (length == 0 || length > ROUTE) {
            return false;
        }
        plan.routeCount = length;
        for (int t = last; length > 0; t = from[t]) {
            plan.route[--length] = t;
        }
        return true;
    }

    private void dropRouteFromPond() {
        int kept = 0;
        for (int i = 0; i < plan.pondCount; i++) {
            boolean inRoute = false;
            for (int r = 0; r < plan.routeCount && !inRoute; r++) {
                inRoute = plan.route[r] == plan.pond[i];
            }
            if (!inRoute) {
                plan.pond[kept++] = plan.pond[i];
            }
        }
        plan.pondCount = kept;
    }

    private void countLosses() {
        for (int i = 0; i < plan.pondCount + plan.routeCount; i++) {
            int tile = i < plan.pondCount ? plan.pond[i] : plan.route[i - plan.pondCount];
            Works.Place place = simulation.works().placeAt(tile);
            plan.buildings += simulation.villages().villageAt(tile) != Villages.NONE
                    || place != Works.Place.NONE && place != Works.Place.FIELD ? 1 : 0;
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            int mill = simulation.villages().exists(v) ? simulation.works().waterMillOf(v) : Villages.NONE;
            int side = mill == Villages.NONE ? NONE : sideOfWater(mill);
            int water = side == NONE ? NONE : mainOf(beside(mill, side));
            for (int i = 0; i < plan.dryCount && flowBeside(Math.max(0, mill)) >= WHEEL; i++) {
                if (plan.dry[i] == water) {
                    plan.wheels++;
                    break;
                }
            }
        }
    }

    // O mais baixo primeiro; o número do tile desempata, e o plano sai sempre igual.

    private void reach(int tile, int before) {
        level[tile] = Math.max(world.rawElevation()[tile], before == tile ? 0f : mark[before] == SEEN ? level[before] : 0f);
        from[tile] = before;
        mark[tile] = SEEN;
        int hole = heapSize++;
        while (hole > 0 && lower(tile, heap[(hole - 1) / 2])) {
            heap[hole] = heap[(hole - 1) / 2];
            hole = (hole - 1) / 2;
        }
        heap[hole] = tile;
    }

    private int pop() {
        int top = heap[0];
        int last = heap[--heapSize];
        int hole = 0;
        while (2 * hole + 1 < heapSize) {
            int child = 2 * hole + 1;
            if (child + 1 < heapSize && lower(heap[child + 1], heap[child])) {
                child++;
            }
            if (!lower(heap[child], last)) {
                break;
            }
            heap[hole] = heap[child];
            hole = child;
        }
        heap[hole] = last;
        return top;
    }

    private boolean lower(int a, int b) {
        return level[a] < level[b] || level[a] == level[b] && a < b;
    }

    // ------------------------------------------------------------------- tiles

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % width, tile / width);
    }

    private boolean isRiver(int tile) {
        return typeAt(tile) == TileType.RIVER;
    }

    private boolean isSea(int tile) {
        return typeAt(tile).isWater() && !isRiver(tile);
    }

    /** O vizinho de um lado (0 direita, 1 esquerda, 2 baixo, 3 cima), ou {@link #NONE} na beira do mundo. */
    public int beside(int tile, int side) {
        int x = tile % width + (side == 0 ? 1 : side == 1 ? -1 : 0);
        int y = tile / width + (side == 2 ? 1 : side == 3 ? -1 : 0);
        return world.inBounds(x, y) ? world.index(x, y) : NONE;
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(seconds);
        out.writeLong(entered);
        out.writeLong(toSea);
        out.writeLong(drunk);
        out.writeLong(soaked);
        int beds = 0;
        for (int tile = 0; tile < next.length; tile++) {
            beds += isKept(tile) ? 1 : 0;
        }
        out.writeInt(beds);
        for (int tile = 0; tile < next.length; tile++) {
            if (isKept(tile)) {
                out.writeInt(tile);
                out.writeInt(next[tile]);
                out.writeBoolean(spring[tile]);
                out.writeByte(under[tile]);
                out.writeByte(pond[tile]);
                out.writeShort(flow[tile]);
                out.writeInt(waiting[tile]);
            }
        }
        for (int s = 0; s < CAPACITY; s++) {
            out.writeByte(block[s].ordinal());
            if (block[s] == Block.FREE) {
                continue;
            }
            out.writeInt(at[s]);
            out.writeInt(stored[s]);
            out.writeByte(gate[s]);
            out.writeInt(entering[s]);
            out.writeInt(leaving[s]);
            out.writeInt(spilling[s]);
            out.writeInt(idle[s]);
            writeTiles(out, pondTiles, s * POND, pondCount[s]);
            out.writeInt(covered[s]);
            writeTiles(out, routeTiles, s * ROUTE, routeCount[s]);
            out.writeInt(opened[s]);
            out.writeInt(routeEnd[s]);
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(intake[v]);
            out.writeInt(drunkBy[v]);
        }
    }

    private boolean isKept(int tile) {
        return next[tile] != NONE || under[tile] != 0 || pond[tile] != 0;
    }

    private static void writeTiles(DataOutput out, int[] tiles, int first, int count) throws IOException {
        out.writeInt(count);
        for (int i = 0; i < count; i++) {
            out.writeInt(tiles[first + i]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        seconds = in.readInt();
        entered = in.readLong();
        toSea = in.readLong();
        drunk = in.readLong();
        soaked = in.readLong();
        for (int left = in.readInt(); left > 0; left--) {
            int tile = readTile(in);
            require(tile != NONE);
            next[tile] = readTile(in);
            spring[tile] = in.readBoolean();
            under[tile] = in.readByte();
            pond[tile] = in.readByte();
            flow[tile] = in.readShort();
            waiting[tile] = in.readInt();
            require(under[tile] >= 0 && under[tile] <= TileType.VALUES.length && flow[tile] >= 0 && waiting[tile] >= 0
                    && pond[tile] >= 0 && pond[tile] <= CAPACITY);
        }
        for (int s = 0; s < CAPACITY; s++) {
            int what = in.readByte();
            require(what >= 0 && what < Block.VALUES.length);
            block[s] = Block.VALUES[what];
            if (block[s] == Block.FREE) {
                continue;
            }
            at[s] = readTile(in);
            stored[s] = in.readInt();
            gate[s] = in.readByte();
            entering[s] = in.readInt();
            leaving[s] = in.readInt();
            spilling[s] = in.readInt();
            idle[s] = in.readInt();
            pondCount[s] = readTiles(in, pondTiles, s * POND, POND);
            covered[s] = in.readInt();
            routeCount[s] = readTiles(in, routeTiles, s * ROUTE, ROUTE);
            opened[s] = in.readInt();
            routeEnd[s] = readTile(in);
            require(stored[s] >= 0 && gate[s] >= 0 && gate[s] < GATES && covered[s] >= 0 && covered[s] <= pondCount[s]
                    && opened[s] >= 0 && opened[s] <= routeCount[s]
                    && (at[s] != NONE) == (block[s] != Block.LEFTOVER));
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            intake[v] = readTile(in);
            drunkBy[v] = in.readInt();
        }
        sortFromTheSprings();
        version++;
    }

    private int readTiles(DataInput in, int[] tiles, int first, int room) throws IOException {
        int amount = in.readInt();
        require(amount >= 0 && amount <= room);
        for (int i = 0; i < amount; i++) {
            tiles[first + i] = readTile(in);
            require(tiles[first + i] != NONE);
        }
        return amount;
    }

    private int readTile(DataInput in) throws IOException {
        int tile = in.readInt();
        require(tile >= NONE && tile < next.length);
        return tile;
    }

    void writeLines(DataOutput out) throws IOException {
        for (int l : line) {
            out.writeInt(l);
        }
    }

    void readLines(DataInput in) throws IOException {
        for (int s = 0; s < CAPACITY; s++) {
            line[s] = in.readInt();
        }
    }

    private static void require(boolean condition) throws IOException {
        if (!condition) {
            throw new IOException("água impossível no save");
        }
    }
}
