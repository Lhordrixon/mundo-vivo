package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Os costumes de uma vila: a festa, o enterro e o cemitério que cresce, a
 * muralha com portão, a ponte que ela mesma ergue e as crianças que brincam
 * na praça. Tudo nasce do estado do mundo; o jogador não manda em nada disso.
 *
 * <p>Ninguém é obrigado: só quem está à toa atende ao chamado, e a fome, o
 * sono, o trabalho já começado e a guerra passam na frente.
 */
public final class Customs implements Wars.Barrier {

    public static final int NONE = -1;

    /** Para o desenho saber o que a pessoa está fazendo. */
    public static final int IDLE = 0;
    public static final int FEASTING = 1;
    public static final int MOURNING = 2;
    public static final int PLAYING = 3;

    /** Por que a vila festeja. */
    public static final int FEAST_GROWN = 0;
    public static final int FEAST_HARVEST = 1;
    public static final int FEAST_CROWN = 2;
    public static final int FEAST_PEACE = 3;

    public static final int FEAST_HOUSES = 6;
    public static final float FEAST_SECONDS = 26f;
    static final float FEAST_REST = 80f;
    private static final int FEAST_MEALS = 4;
    private static final int BITES_PER_MEAL = 6;
    private static final float BITE = 0.04f;

    /** Até onde o chamado da vila alcança. */
    static final int CALL_TILES = 12;
    static final int HOME_TILES = 14;

    public static final int FUNERALS = 8;
    /** Um cortejo a cada tantas mortes: com um por morte, a vila vivia atrás de uma maca. */
    private static final int DEATHS_PER_FUNERAL = 3;
    public static final int GATHER = 0;
    public static final int WALK = 1;
    public static final int BURY = 2;
    static final float GATHER_SECONDS = 3f;
    static final float BURY_SECONDS = 5f;
    private static final float BIER_SPEED = 1.1f;
    /** O terreno do cemitério: tantas colunas e fileiras de covas, a tantos tiles do centro. */
    public static final int PLOT_WIDE = 5;
    public static final int PLOT_TALL = 4;
    private static final int PLOT_AWAY = 11;

    public static final int WALL_HOUSES = 8;
    public static final int WALL_RADIUS = 8;
    public static final int PERIMETER = 8 * WALL_RADIUS;
    static final float WALL_SECONDS = 40f;
    public static final float GATE_STRENGTH = 60f;
    private static final float BATTER = 1f;
    private static final int MOST_RAMS = 10;
    static final float REPAIR_SECONDS = 45f;
    private static final byte NO_WALL = 0;
    private static final byte RISING = 1;
    private static final byte BUILT = 2;
    private static final byte NO_ROOM = 3;

    public static final int BRIDGE_HOUSES = 4;
    static final float BRIDGE_SECONDS = 24f;
    private static final int LONGEST = 4;
    private static final int BRIDGE_TILES = 10;

    private static final int PLAY_HOUSES = 3;
    private static final int[] RING_X = {2, 2, 1, 0, -1, -2, -2, -2, -1, 0, 1, 2};
    private static final int[] RING_Y = {0, 1, 2, 2, 2, 1, 0, -1, -2, -2, -2, -1};

    private final Simulation simulation;
    private final World world;
    private final Villages villages;
    private final Works works;
    private final Wars wars;
    private final TrailMap trails;
    private final CreatureConfig config;

    private final int[] seed = new int[Villages.CAPACITY];

    private final float[] feast = new float[Villages.CAPACITY];
    private final float[] rest = new float[Villages.CAPACITY];
    private final byte[] reason = new byte[Villages.CAPACITY];
    private final int[] bites = new int[Villages.CAPACITY];
    private final boolean[] grown = new boolean[Villages.CAPACITY];

    private final int[] plot = new int[Villages.CAPACITY];
    private final int[] graves = new int[Villages.CAPACITY];
    private final int[] funeral = new int[Villages.CAPACITY];
    private final int[] fVillage = new int[FUNERALS];
    private final float[] fX = new float[FUNERALS];
    private final float[] fY = new float[FUNERALS];
    private final float[] fTime = new float[FUNERALS];
    private final byte[] fStage = new byte[FUNERALS];

    private final byte[] wall = new byte[Villages.CAPACITY];
    private final int[] wallAround = new int[Villages.CAPACITY];
    private final float[] wallWork = new float[Villages.CAPACITY];
    private final byte[] gateSide = new byte[Villages.CAPACITY];
    private final float[] gate = new float[Villages.CAPACITY];
    private final float[] down = new float[Villages.CAPACITY];
    /** A vila já viu inimigo chegando: é o que a faz querer muralha, se não é capital. */
    private final boolean[] alarmed = new boolean[Villages.CAPACITY];
    private final int[] rams = new int[Villages.CAPACITY];
    private int walls;
    /** As vilas que têm ou erguem muralha, da menor vaga à maior; refeita a cada segundo. */
    private final int[] ringed = new int[Villages.CAPACITY];
    private int ringedCount;
    private float wayX;
    private float wayY;

    private final int[] bridge = new int[Villages.CAPACITY];
    private final byte[] bridgeLength = new byte[Villages.CAPACITY];
    private final byte[] bridgeAxis = new byte[Villages.CAPACITY];
    private final float[] bridgeWork = new float[Villages.CAPACITY];

    private float second;
    private int tick;
    private int seenLine = NONE;
    private int seenSeason = NONE;
    private int feasts;
    private int burials;
    private int gatesFallen;

    Customs(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.villages = simulation.villages();
        this.works = simulation.works();
        this.wars = simulation.wars();
        this.trails = simulation.trails();
        this.config = simulation.config();
        Arrays.fill(seed, Integer.MIN_VALUE);
        Arrays.fill(plot, NONE);
        Arrays.fill(wallAround, NONE);
        Arrays.fill(funeral, NONE);
        Arrays.fill(fVillage, NONE);
        Arrays.fill(bridge, NONE);
        wars.setBarrier(this);
        villages.setWalls(this::crowds);
    }

    /** Mundo de antes dos costumes: não festeja o que já passou. */
    void startFrom() {
        seenLine = newestLine();
        seenSeason = simulation.climate().season().ordinal();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v)) {
                claim(v);
                grown[v] = villages.housesOf(v) >= FEAST_HOUSES;
            }
        }
    }

    // --------------------------------------------------------------- consultas

    /** Se o que se guarda nesta vaga é desta vila mesmo. */
    public boolean has(int village) {
        return village >= 0 && villages.exists(village) && seed[village] == villages.nameSeedOf(village);
    }

    public boolean isFeasting(int village) {
        return has(village) && feast[village] > 0f;
    }

    public float feastLeft(int village) {
        return has(village) ? feast[village] : 0f;
    }

    public int feastReason(int village) {
        return reason[village];
    }

    /** O tile do meio do cemitério, ou {@link #NONE}. */
    public int plotOf(int village) {
        return has(village) ? plot[village] : NONE;
    }

    public int gravesOf(int village) {
        return has(village) ? graves[village] : 0;
    }

    public boolean isFuneral(int slot) {
        return fVillage[slot] != NONE;
    }

    public int funeralVillage(int slot) {
        return fVillage[slot];
    }

    public float funeralX(int slot) {
        return fX[slot];
    }

    public float funeralY(int slot) {
        return fY[slot];
    }

    public int funeralStage(int slot) {
        return fStage[slot];
    }

    public boolean hasWall(int village) {
        return has(village) && (wall[village] == RISING || wall[village] == BUILT);
    }

    public boolean isWalled(int village) {
        return has(village) && wall[village] == BUILT;
    }

    /** De 0, só o alicerce, a 1, muralha fechada. */
    public float wallWork(int village) {
        return wall[village] == BUILT ? 1f : wallWork[village];
    }

    /**
     * O meio da muralha: o centro que a vila tinha quando começou a erguê-la.
     * A casa principal pode cair e outra tomar o lugar dela; pedra não anda.
     */
    public int wallCenter(int village) {
        return wallAround[village] != NONE ? wallAround[village] : villages.centerOf(village);
    }

    public int gateTile(int village) {
        int c = wallCenter(village);
        int side = gateSide[village];
        int x = c % world.width() + (side == 1 ? WALL_RADIUS : side == 3 ? -WALL_RADIUS : 0);
        int y = c / world.width() + (side == 2 ? WALL_RADIUS : side == 0 ? -WALL_RADIUS : 0);
        return world.inBounds(x, y) ? world.index(x, y) : NONE;
    }

    /** 0 norte, 1 leste, 2 sul, 3 oeste. */
    public int gateSide(int village) {
        return gateSide[village];
    }

    public boolean gateStands(int village) {
        return isWalled(village) && gate[village] > 0f;
    }

    public float gateStrength(int village) {
        return gate[village];
    }

    /** Fechado só quando o inimigo já foi visto a caminho. */
    public boolean gateClosed(int village) {
        return gateStands(village) && wars.isThreatened(village);
    }

    /** Há um pedaço de muralha de pé neste tile (o portão não conta). */
    public boolean isWall(int village, int x, int y) {
        if (!hasWall(village)) {
            return false;
        }
        int width = world.width();
        int c = wallCenter(village);
        int dx = x - c % width;
        int dy = y - c / width;
        if (Math.max(Math.abs(dx), Math.abs(dy)) != WALL_RADIUS || !world.inBounds(x, y)
                || world.index(x, y) == gateTile(village) || !isGround(x, y)) {
            return false;
        }
        return wall[village] == BUILT || placeOnRing(dx, dy) < wallWork[village] * PERIMETER;
    }

    /** A posição ao longo da volta, de 0 a {@link #PERIMETER} - 1, no sentido do relógio a partir do canto de cima. */
    public static int placeOnRing(int dx, int dy) {
        int r = WALL_RADIUS;
        if (dy == -r) {
            return dx + r;
        }
        if (dx == r) {
            return 2 * r + dy + r;
        }
        if (dy == r) {
            return 4 * r + r - dx;
        }
        return 6 * r + r - dy;
    }

    /** O primeiro tile da ponte da vila, ou {@link #NONE}. */
    public int bridgeOf(int village) {
        return has(village) ? bridge[village] : NONE;
    }

    public int bridgeLength(int village) {
        return bridgeLength[village];
    }

    /** 0 se ela vai de oeste a leste, 1 se de norte a sul. */
    public int bridgeAxis(int village) {
        return bridgeAxis[village];
    }

    public float bridgeWork(int village) {
        return bridgeWork[village];
    }

    public int feasts() {
        return feasts;
    }

    public int burials() {
        return burials;
    }

    public int gatesFallen() {
        return gatesFallen;
    }

    /** Se as crianças desta vila estão na praça agora. */
    public boolean plays(int village) {
        return has(village) && villages.housesOf(village) >= PLAY_HOUSES && feast[village] <= 0f
                && funeral[village] == NONE && simulation.climate().daylight() >= 1f
                && !wars.isThreatened(village) && works.fireOf(village) >= 0 && !isMournful(village);
    }

    /** O que a pessoa faz agora, para o desenho: {@link #FEASTING}, {@link #MOURNING}, {@link #PLAYING} ou nada. */
    public int moodOf(Creature c) {
        if (c.factionId < 0 || !c.species.isPerson() || c.state != CreatureState.WANDERING) {
            return IDLE;
        }
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE || !has(v)) {
            return IDLE;
        }
        int width = world.width();
        int f = funeral[v];
        if (f != NONE && c.isAdult(config) && follows(c, f)) {
            float dx = fX[f] - c.x;
            float dy = fY[f] - c.y;
            return dx * dx + dy * dy <= 9f ? MOURNING : IDLE;
        }
        int fire = works.fireOf(v);
        if (fire < 0) {
            return IDLE;
        }
        float dx = fire % width + 0.5f - c.x;
        float dy = fire / width + 0.5f - c.y;
        float near = dx * dx + dy * dy;
        if (feast[v] > 0f) {
            return near <= 16f ? FEASTING : IDLE;
        }
        return !c.isAdult(config) && near <= 25f && plays(v) ? PLAYING : IDLE;
    }

    private static boolean follows(Creature c, int slot) {
        return (c.id + slot & 1L) == 0L;
    }

    // ------------------------------------------------------------- o chamado

    /**
     * Para onde a vila chama quem está à toa: atrás do cortejo, para a roda
     * da festa, ou, se é criança e é dia, para a praça.
     *
     * @return o tile, ou {@link #NONE} se ninguém chama
     */
    int callFor(Creature c) {
        if (c.factionId < 0 || !c.species.isPerson()) {
            return NONE;
        }
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE || !has(v)
                || villages.squaredDistance(v, c.x, c.y) > CALL_TILES * CALL_TILES) {
            return NONE;
        }
        boolean adult = c.isAdult(config);
        int f = funeral[v];
        if (f != NONE && adult && follows(c, f)) {
            int k = (int) (c.id % 6L);
            int tile = ground((int) fX[f] + k % 3 - 1, (int) fY[f] + k / 3);
            return tile != NONE ? tile : ground((int) fX[f], (int) fY[f]);
        }
        int fire = works.fireOf(v);
        if (fire < 0) {
            return NONE;
        }
        int width = world.width();
        int turn = (int) (simulation.elapsedSeconds() * 0.5f);
        if (feast[v] > 0f) {
            float dx = fire % width + 0.5f - c.x;
            float dy = fire / width + 0.5f - c.y;
            if (bites[v] > 0 && dx * dx + dy * dy <= 16f && c.hunger > BITE) {
                // Come da mesa da festa: a comida saiu do depósito quando ela começou.
                c.hunger -= BITE;
                bites[v]--;
            }
            int place = (int) ((c.id * 5L + turn) % RING_X.length);
            int tile = ground(fire % width + RING_X[place], fire / width + RING_Y[place]);
            return tile != NONE ? tile : fire;
        }
        if (!adult && plays(v)) {
            // Correm em roda, um atrás do outro.
            int place = (int) ((c.id * 5L + turn * 2L) % RING_X.length);
            int tile = ground(fire % width + RING_X[place] * 3 / 2, fire / width + RING_Y[place] * 3 / 2);
            return tile != NONE ? tile : NONE;
        }
        return NONE;
    }

    private int ground(int x, int y) {
        return world.inBounds(x, y) && isGround(x, y) ? world.index(x, y) : NONE;
    }

    private boolean isGround(int x, int y) {
        TileType type = world.tileAtUnsafe(x, y);
        return type.walkable() && type != TileType.RIVER && type != TileType.DAM;
    }

    // ------------------------------------------------------------- o enterro

    /** Alguém da vila morreu perto de casa: sai o cortejo, se der; a cova é certa. */
    void mourn(Creature c) {
        if (c.factionId < 0) {
            return;
        }
        int v = villages.nearestOf(c.factionId, c.x, c.y);
        if (v == Villages.NONE || villages.squaredDistance(v, c.x, c.y) > HOME_TILES * HOME_TILES) {
            return;
        }
        claim(v);
        if (plot[v] == NONE) {
            plot[v] = findPlot(v);
        }
        int slot = freeFuneral();
        if (plot[v] == NONE || funeral[v] != NONE || slot == NONE || wars.isThreatened(v)
                || graves[v] % DEATHS_PER_FUNERAL != 0 || simulation.forces().isMournful(c.x, c.y)) {
            // Sem cortejo: enterram depressa. O cemitério cresce do mesmo jeito.
            graves[v]++;
            return;
        }
        fVillage[slot] = v;
        fX[slot] = c.x;
        fY[slot] = c.y;
        fTime[slot] = 0f;
        fStage[slot] = GATHER;
        funeral[v] = slot;
    }

    private int freeFuneral() {
        for (int i = 0; i < FUNERALS; i++) {
            if (fVillage[i] == NONE) {
                return i;
            }
        }
        return NONE;
    }

    /** Um terreno livre fora da muralha, o primeiro que servir a partir de um lado que a vila escolhe. */
    private int findPlot(int v) {
        int width = world.width();
        int c = villages.centerOf(v);
        int cx = c % width;
        int cy = c / width;
        int first = seed[v] & 7;
        for (int k = 0; k < 8; k++) {
            int side = first + k & 7;
            int x = cx + SIDE_X[side] * PLOT_AWAY;
            int y = cy + SIDE_Y[side] * PLOT_AWAY;
            if (fitsPlot(v, x, y)) {
                return world.index(x, y);
            }
        }
        return NONE;
    }

    private static final int[] SIDE_X = {1, 0, -1, 0, 1, -1, -1, 1};
    private static final int[] SIDE_Y = {0, 1, 0, -1, 1, 1, -1, -1};

    private boolean fitsPlot(int v, int x, int y) {
        for (int dy = -PLOT_TALL / 2; dy <= PLOT_TALL / 2; dy++) {
            for (int dx = -PLOT_WIDE / 2; dx <= PLOT_WIDE / 2; dx++) {
                if (!world.inBounds(x + dx, y + dy) || !isGround(x + dx, y + dy)) {
                    return false;
                }
            }
        }
        // Nem dentro da muralha de um vizinho.
        for (int other = 0; other < Villages.CAPACITY; other++) {
            if (other != v && villages.exists(other)
                    && villages.squaredDistance(other, x + 0.5f, y + 0.5f) < (WALL_RADIUS + 2) * (WALL_RADIUS + 2)) {
                return false;
            }
        }
        return true;
    }

    private void stepFuneral(int slot, float dt) {
        int v = fVillage[slot];
        if (!has(v) || plot[v] == NONE) {
            endFuneral(slot);
            return;
        }
        fTime[slot] += dt;
        if (fStage[slot] == GATHER) {
            if (fTime[slot] >= GATHER_SECONDS) {
                fStage[slot] = WALK;
            }
            return;
        }
        if (fStage[slot] == BURY) {
            if (fTime[slot] >= BURY_SECONDS) {
                graves[v]++;
                burials++;
                endFuneral(slot);
            }
            return;
        }
        float goalX = plot[v] % world.width() + 0.5f;
        float goalY = plot[v] / world.width() + PLOT_TALL / 2 + 1.5f;
        float dx = goalX - fX[slot];
        float dy = goalY - fY[slot];
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        float stride = BIER_SPEED * dt;
        if (findWay(fX[slot], fY[slot], goalX, goalY, NONE)) { // o cortejo também sai pela porta
            dx = wayX - fX[slot];
            dy = wayY - fY[slot];
            distance = Math.max(stride, (float) Math.sqrt(dx * dx + dy * dy));
        } else if (distance <= stride) {
            fX[slot] = goalX;
            fY[slot] = goalY;
            fStage[slot] = BURY;
            fTime[slot] = 0f;
            return;
        }
        fX[slot] += dx / distance * stride;
        fY[slot] += dy / distance * stride;
    }

    private void endFuneral(int slot) {
        int v = fVillage[slot];
        if (v >= 0 && funeral[v] == slot) {
            funeral[v] = NONE;
        }
        fVillage[slot] = NONE;
    }

    // --------------------------------------------------------------- a festa

    /** O meteoro acabou de cair aqui: ninguém dança ao lado da cratera. */
    private boolean isMournful(int v) {
        int middle = villages.centerOf(v);
        return simulation.forces().isMournful(middle % world.width(), middle / world.width());
    }

    /** @return se a festa começou */
    boolean celebrate(int v, int why) {
        if (!villages.exists(v)) {
            return false;
        }
        claim(v);
        if (feast[v] > 0f || rest[v] > 0f || villages.residentsOf(v) < 3 || wars.isThreatened(v) || isMournful(v)
                || works.fireOf(v) < 0) {
            return false;
        }
        int meals = 0;
        while (meals < FEAST_MEALS && works.takeOut(v, Works.Good.MEAL, 1)) {
            meals++;
        }
        feast[v] = FEAST_SECONDS;
        rest[v] = FEAST_REST;
        reason[v] = (byte) why;
        bites[v] = meals * BITES_PER_MEAL;
        feasts++;
        return true;
    }

    private int newestLine() {
        Chronicle chronicle = simulation.chronicle();
        Chronicle.Entry a = chronicle.history(0);
        Chronicle.Entry b = chronicle.life(0);
        return Math.max(a == null ? NONE : a.id, b == null ? NONE : b.id);
    }

    /** Coroação e paz assinada viram festa na capital. */
    private void readChronicle() {
        Chronicle chronicle = simulation.chronicle();
        int newest = seenLine;
        for (int back = 0; back < 64; back++) {
            Chronicle.Entry e = chronicle.history(back);
            if (e == null || e.id <= seenLine) {
                break;
            }
            newest = Math.max(newest, e.id);
            if (e.kind == Chronicle.Kind.KING_CROWNED) {
                feastInCapital(e.kingdom, FEAST_CROWN);
            } else if (e.kind == Chronicle.Kind.TREATY_SIGNED) {
                feastInCapital(e.kingdom, FEAST_PEACE);
                feastInCapital(e.other, FEAST_PEACE);
            }
        }
        seenLine = Math.max(newest, newestLine());
    }

    private void feastInCapital(int kingdom, int why) {
        if (kingdom < 0 || kingdom >= simulation.factions().factionCount()) {
            return;
        }
        int capital = villages.capitalOf(kingdom);
        if (capital != Villages.NONE) {
            celebrate(capital, why);
        }
    }

    // -------------------------------------------------------------- a muralha

    private void stepWall(int v, int houses, boolean threatened) {
        alarmed[v] |= threatened;
        if (wall[v] == NO_WALL && houses >= WALL_HOUSES
                && (alarmed[v] || villages.capitalOf(villages.factionOf(v)) == v)) {
            int side = chooseGate(v);
            if (side == NONE) {
                wall[v] = NO_ROOM;
            } else {
                gateSide[v] = (byte) side;
                wall[v] = RISING;
                wallAround[v] = villages.centerOf(v);
                wallWork[v] = 0f;
            }
        } else if (wall[v] == RISING) {
            // Com pedra no depósito a obra anda o dobro.
            boolean stone = tick % 8 == 0 && works.takeOut(v, Works.Good.STONE, 1);
            wallWork[v] += (stone ? 4f : 1f) / WALL_SECONDS;
            if (wallWork[v] >= 1f) {
                wall[v] = BUILT;
                wallWork[v] = 1f;
                gate[v] = GATE_STRENGTH;
                down[v] = 0f;
                walls++;
                wars.forgetFields();
            }
        } else if (wall[v] == BUILT && gate[v] <= 0f && !threatened) {
            down[v] += 1f;
            if (down[v] >= REPAIR_SECONDS) {
                gate[v] = GATE_STRENGTH;
                down[v] = 0f;
            }
        }
    }

    /** O portão olha para a vila mais próxima; se ali não há chão, para o lado seguinte. */
    private int chooseGate(int v) {
        int width = world.width();
        int c = villages.centerOf(v);
        float cx = c % width + 0.5f;
        float cy = c / width + 0.5f;
        int nearest = Villages.NONE;
        float best = Float.MAX_VALUE;
        for (int other = 0; other < Villages.CAPACITY; other++) {
            if (other != v && villages.exists(other) && villages.squaredDistance(other, cx, cy) < best) {
                best = villages.squaredDistance(other, cx, cy);
                nearest = other;
            }
        }
        int first = 2;
        if (nearest != Villages.NONE) {
            int o = villages.centerOf(nearest);
            float dx = o % width + 0.5f - cx;
            float dy = o / width + 0.5f - cy;
            first = Math.abs(dx) > Math.abs(dy) ? dx > 0f ? 1 : 3 : dy > 0f ? 2 : 0;
        }
        for (int k = 0; k < 4; k++) {
            int side = first + k & 3;
            int x = (int) cx + (side == 1 ? WALL_RADIUS : side == 3 ? -WALL_RADIUS : 0);
            int y = (int) cy + (side == 2 ? WALL_RADIUS : side == 0 ? -WALL_RADIUS : 0);
            if (world.inBounds(x, y) && isGround(x, y)) {
                return side;
            }
        }
        return NONE;
    }

    /**
     * A muralha só barra o soldado que marcha contra a vila: gente da casa,
     * viajante e aliado passam pelas portinholas.
     *
     * @return se o passo para este tile foi barrado
     */
    boolean bars(Creature c, int x, int y) {
        if (walls == 0 || !c.soldier || c.factionId < 0) {
            return false;
        }
        int march = wars.marchOf(c.factionId);
        if (march == Wars.NONE || wars.isRelief(march)) {
            return false;
        }
        int v = wars.targetOf(march);
        if (v < 0 || !isWalled(v) || villages.factionOf(v) == c.factionId) {
            return false;
        }
        int width = world.width();
        int center = wallCenter(v);
        if (Math.max(Math.abs(x - center % width), Math.abs(y - center / width)) != WALL_RADIUS) {
            return false;
        }
        if (world.index(x, y) == gateTile(v)) {
            if (gate[v] > 0f && wars.isThreatened(v)) {
                rams[v]++;
                return true;
            }
            return false;
        }
        return isGround(x, y);
    }

    private void listWalls() {
        ringedCount = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (hasWall(v)) {
                ringed[ringedCount++] = v;
            }
        }
    }

    /** A portinhola: no meio de cada lado que não é o do portão. Só a gente passa por ela. */
    public boolean isPostern(int v, int x, int y) {
        int c = wallCenter(v);
        int dx = Math.abs(x - c % world.width());
        int dy = Math.abs(y - c / world.width());
        return (dx == 0 && dy == WALL_RADIUS || dy == 0 && dx == WALL_RADIUS) && isWall(v, x, y);
    }

    /** Há muralha pronta neste tile, e não é porta. */
    boolean isStone(int tile) {
        int width = world.width();
        int x = tile % width;
        int y = tile / width;
        for (int i = 0; i < ringedCount; i++) {
            if (blocks(ringed[i], tile) && !isPostern(ringed[i], x, y)) {
                return true;
            }
        }
        return false;
    }

    /** Casa nova não encosta no muro. */
    private boolean crowds(int x, int y) {
        int width = world.width();
        for (int i = 0; i < ringedCount; i++) {
            int v = ringed[i];
            if (!hasWall(v)) {
                continue;
            }
            int dx = Math.abs(x - wallCenter(v) % width);
            int dy = y - wallCenter(v) / width;
            if (dx <= WALL_RADIUS + 1 && Math.abs(dy) <= WALL_RADIUS + 2
                    && (dx >= WALL_RADIUS - 1 || dy <= -WALL_RADIUS || dy >= WALL_RADIUS)) {
                return true;
            }
        }
        return false;
    }

    /** O bicho não entra em vila murada; quem já está dentro pode sair. */
    boolean keepsOut(Creature c, int x, int y) {
        if (walls == 0) {
            return false;
        }
        int width = world.width();
        for (int i = 0; i < ringedCount; i++) {
            int v = ringed[i];
            if (isWalled(v) && ringOf(v, x, y, width) == WALL_RADIUS
                    && ringOf(v, c.tileX(), c.tileY(), width) > WALL_RADIUS) {
                return true;
            }
        }
        return false;
    }

    private int ringOf(int v, int x, int y, int width) {
        int c = wallCenter(v);
        return Math.max(Math.abs(x - c % width), Math.abs(y - c / width));
    }

    /**
     * Entre quem anda e o lugar aonde vai há uma muralha: o caminho é pela
     * porta, e não por cima dela. Só olha quem já chegou perto.
     *
     * @param enemyOf a vila que esta pessoa ataca: para ela não há porta, há {@link #bars}
     * @return se há desvio; o ponto fica em {@link #wayX} e {@link #wayY}
     */
    boolean findWay(float x, float y, float goalX, float goalY, int enemyOf) {
        if (walls == 0) {
            return false;
        }
        int width = world.width();
        for (int i = 0; i < ringedCount; i++) {
            int v = ringed[i];
            if (v == enemyOf || !isWalled(v)) {
                continue;
            }
            int here = ringOf(v, (int) x, (int) y, width);
            int there = ringOf(v, (int) goalX, (int) goalY, width);
            if (here > WALL_RADIUS + 2 || there == WALL_RADIUS || here < WALL_RADIUS && there < WALL_RADIUS) {
                continue;
            }
            int c = wallCenter(v);
            float cx = c % width + 0.5f;
            float cy = c / width + 0.5f;
            if (here == WALL_RADIUS) {
                if (there > WALL_RADIUS && world.index((int) x, (int) y) != gateTile(v) && !isPostern(v, (int) x, (int) y)) {
                    // Parou em cima do muro: desce para o lado em que está o que quer, e não para o de onde veio.
                    boolean onSide = Math.abs(goalX - cx) > Math.abs(goalY - cy);
                    wayX = onSide ? cx + Math.signum(goalX - cx) * (WALL_RADIUS + 1) : x;
                    wayY = onSide ? y : cy + Math.signum(goalY - cy) * (WALL_RADIUS + 1);
                    return true;
                }
                // Quem só está de passagem entra por uma porta e sai por outra.
                stepOff(x, y, cx, cy, false);
                if (there < WALL_RADIUS || crosses(wayX - cx, wayY - cy, goalX - cx, goalY - cy, INSIDE)) {
                    stepOff(x, y, cx, cy, true);
                }
                return true;
            }
            if (here > WALL_RADIUS && there > WALL_RADIUS && !crosses(x - cx, y - cy, goalX - cx, goalY - cy, OUTSIDE)) {
                continue;
            }
            if (here > WALL_RADIUS && there > WALL_RADIUS && !crosses(x - cx, y - cy, goalX - cx, goalY - cy, INSIDE)) {
                // Só raspa a quina: contorna por fora. Mandado à porta, entrava e saía por ela sem fim.
                boolean above = Math.abs(y - cy) > OUTSIDE;
                wayX = above ? goalX : x;
                wayY = above ? y : goalY;
                return true;
            }
            int side = chooseDoor(x - cx, y - cy, goalX - cx, goalY - cy, here < WALL_RADIUS, c, width);
            if (side == NONE) {
                continue;
            }
            goTo(side, x, y, cx, cy, here < WALL_RADIUS);
            return true;
        }
        return false;
    }

    float wayX() {
        return wayX;
    }

    float wayY() {
        return wayY;
    }

    /** Em cima do muro não se anda: desce para o lado aonde se vai. */
    private void stepOff(float x, float y, float cx, float cy, boolean inward) {
        float by = inward ? WALL_RADIUS - 1 : WALL_RADIUS + 1;
        boolean onSide = Math.abs(x - cx) > Math.abs(y - cy);
        wayX = onSide ? cx + Math.signum(x - cx) * by : x;
        wayY = onSide ? y : cy + Math.signum(y - cy) * by;
    }

    /** A porta que faz a volta menor, entre as que dão para o lado de fora em questão. */
    private int chooseDoor(float x, float y, float goalX, float goalY, boolean leaving, int c, int width) {
        int best = NONE;
        float bestWay = Float.MAX_VALUE;
        for (int side = 0; side < 4; side++) {
            int nx = side == 1 ? 1 : side == 3 ? -1 : 0;
            int ny = side == 2 ? 1 : side == 0 ? -1 : 0;
            float out = leaving ? goalX * nx + goalY * ny : x * nx + y * ny;
            if (out < WALL_RADIUS) {
                continue;
            }
            boolean clear = true;
            for (int r = WALL_RADIUS - 1; r <= WALL_RADIUS + 1 && clear; r++) {
                int tx = c % width + nx * r;
                int ty = c / width + ny * r;
                clear = world.inBounds(tx, ty) && world.tileAtUnsafe(tx, ty).walkable();
            }
            float fromX = nx * WALL_RADIUS - x;
            float fromY = ny * WALL_RADIUS - y;
            float toX = nx * WALL_RADIUS - goalX;
            float toY = ny * WALL_RADIUS - goalY;
            float way = (float) (Math.sqrt(fromX * fromX + fromY * fromY) + Math.sqrt(toX * toX + toY * toY));
            if (clear && way < bestWay) {
                bestWay = way;
                best = side;
            }
        }
        return best;
    }

    /** Primeiro a frente da porta, depois a porta: em linha reta se entraria pelo muro ao lado. */
    private void goTo(int side, float x, float y, float cx, float cy, boolean inside) {
        int nx = side == 1 ? 1 : side == 3 ? -1 : 0;
        int ny = side == 2 ? 1 : side == 0 ? -1 : 0;
        float along = nx != 0 ? Math.abs(y - cy) : Math.abs(x - cx);
        float r = along < 0.4f ? WALL_RADIUS : inside ? WALL_RADIUS - 1 : WALL_RADIUS + 1;
        wayX = cx + nx * r;
        wayY = cy + ny * r;
    }

    /** Do centro da muralha à face de fora dela, e à de dentro. */
    private static final float OUTSIDE = WALL_RADIUS + 0.5f;
    private static final float INSIDE = WALL_RADIUS - 0.5f;

    /** O trecho reto passa por dentro de um quadrado de meio lado {@code r}. Tudo a partir do centro da muralha. */
    private static boolean crosses(float x, float y, float toX, float toY, float r) {
        float from = 0f;
        float to = 1f;
        for (int axis = 0; axis < 2; axis++) {
            float p = axis == 0 ? x : y;
            float d = axis == 0 ? toX - x : toY - y;
            if (Math.abs(d) < 1e-4f) {
                if (Math.abs(p) >= r) {
                    return false;
                }
                continue;
            }
            float a = (-r - p) / d;
            float b = (r - p) / d;
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
        }
        return from < to;
    }

    @Override
    public boolean blocks(int village, int tile) {
        return walls > 0 && isWalled(village) && tile != gateTile(village)
                && isWall(village, tile % world.width(), tile / world.width());
    }

    // ---------------------------------------------------------------- a ponte

    private void stepBridge(int v, int houses) {
        if (bridge[v] == NONE) {
            if (houses >= BRIDGE_HOUSES && (tick + v) % 12 == 0) {
                findCrossing(v);
            }
            return;
        }
        int width = world.width();
        int step = bridgeAxis[v] == 0 ? 1 : width;
        for (int k = 0; k < bridgeLength[v]; k++) {
            int tile = bridge[v] + k * step;
            if (world.tileAtUnsafe(tile % width, tile / width) != TileType.RIVER
                    || bridgeWork[v] >= 1f && !trails.isRoad(tile)) {
                // O rio mudou, ou a ponte caiu: procura outro lugar mais tarde.
                bridge[v] = NONE;
                bridgeWork[v] = 0f;
                return;
            }
        }
        if (bridgeWork[v] >= 1f) {
            return;
        }
        bridgeWork[v] = Math.min(1f, bridgeWork[v] + 1f / BRIDGE_SECONDS);
        for (int k = 0; k < bridgeLength[v]; k++) {
            if (bridgeWork[v] * bridgeLength[v] >= k + 1 && !trails.isRoad(bridge[v] + k * step)) {
                trails.layRoad(bridge[v] + k * step);
            }
        }
    }

    /** O trecho de rio mais perto do centro que dá para cruzar em linha reta, com chão firme nas duas pontas. */
    private void findCrossing(int v) {
        int width = world.width();
        int c = villages.centerOf(v);
        int cx = c % width;
        int cy = c / width;
        int best = NONE;
        int bestLength = 0;
        int bestAxis = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int dy = -BRIDGE_TILES; dy <= BRIDGE_TILES; dy++) {
            for (int dx = -BRIDGE_TILES; dx <= BRIDGE_TILES; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (!world.inBounds(x, y) || world.tileAtUnsafe(x, y) != TileType.RIVER) {
                    continue;
                }
                for (int axis = 0; axis < 2; axis++) {
                    int sx = axis == 0 ? 1 : 0;
                    int sy = 1 - sx;
                    if (!world.inBounds(x - sx, y - sy) || !isGround(x - sx, y - sy)) {
                        continue; // só conta a partir da margem
                    }
                    int length = 1;
                    while (length <= LONGEST && world.inBounds(x + sx * length, y + sy * length)
                            && world.tileAtUnsafe(x + sx * length, y + sy * length) == TileType.RIVER) {
                        length++;
                    }
                    if (length > LONGEST || !world.inBounds(x + sx * length, y + sy * length)
                            || !isGround(x + sx * length, y + sy * length)) {
                        continue;
                    }
                    float mx = dx + sx * (length - 1) * 0.5f;
                    float my = dy + sy * (length - 1) * 0.5f;
                    float distance = mx * mx + my * my;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = world.index(x, y);
                        bestLength = length;
                        bestAxis = axis;
                    }
                }
            }
        }
        if (best == NONE) {
            return;
        }
        bridge[v] = best;
        bridgeLength[v] = (byte) bestLength;
        bridgeAxis[v] = (byte) bestAxis;
        bridgeWork[v] = 0f;
        boolean ready = true;
        for (int k = 0; k < bestLength; k++) {
            ready &= trails.isRoad(best + k * (bestAxis == 0 ? 1 : width));
        }
        if (ready) {
            bridgeWork[v] = 1f; // alguém já tinha erguido uma ali: a vila a adota
        }
    }

    // ---------------------------------------------------------------- o passo

    void step(float dt) {
        for (int i = 0; i < FUNERALS; i++) {
            if (fVillage[i] != NONE) {
                stepFuneral(i, dt);
            }
        }
        if (walls > 0) {
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (rams[v] > 0) {
                    if (gate[v] > 0f && isWalled(v)) {
                        gate[v] -= Math.min(rams[v], MOST_RAMS) * BATTER * dt;
                        if (gate[v] <= 0f) {
                            gate[v] = 0f;
                            down[v] = 0f;
                            gatesFallen++;
                        }
                    }
                    rams[v] = 0;
                }
            }
        }
        second += dt;
        if (second < 1f) {
            return;
        }
        second -= 1f;
        tick++;
        if (seenLine == NONE && seenSeason == NONE) {
            seenLine = newestLine();
            seenSeason = simulation.climate().season().ordinal();
        }
        int season = simulation.climate().season().ordinal();
        boolean harvest = season != seenSeason && season == Climate.Season.AUTUMN.ordinal();
        seenSeason = season;
        int built = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!villages.exists(v)) {
                continue;
            }
            claim(v);
            int houses = villages.housesOf(v);
            boolean threatened = wars.isThreatened(v);
            if (feast[v] > 0f) {
                // Inimigo à porta ou pedra caindo do céu: a música para.
                feast[v] = threatened || isMournful(v) ? 0f : Math.max(0f, feast[v] - 1f);
            } else if (rest[v] > 0f) {
                rest[v] -= 1f;
            }
            if (!grown[v] && houses >= FEAST_HOUSES) {
                grown[v] = celebrate(v, FEAST_GROWN) || grown[v];
            }
            if (harvest && villages.residentsOf(v) >= 6
                    && works.stockOf(v, Works.Good.MEAL) + works.stockOf(v, Works.Good.GRAIN) >= 4) {
                celebrate(v, FEAST_HARVEST);
            }
            stepWall(v, houses, threatened);
            stepBridge(v, houses);
            if (wall[v] == BUILT) {
                built++;
            }
        }
        walls = built;
        listWalls();
        readChronicle();
    }

    /** A vaga pode ter mudado de dono: o que era da vila antiga não passa para a nova. */
    private void claim(int v) {
        int name = villages.nameSeedOf(v);
        if (seed[v] == name) {
            return;
        }
        seed[v] = name;
        feast[v] = 0f;
        rest[v] = 0f;
        reason[v] = 0;
        bites[v] = 0;
        grown[v] = false;
        plot[v] = NONE;
        graves[v] = 0;
        if (funeral[v] != NONE) {
            fVillage[funeral[v]] = NONE;
            funeral[v] = NONE;
        }
        wall[v] = NO_WALL;
        wallAround[v] = NONE;
        wallWork[v] = 0f;
        gateSide[v] = 0;
        gate[v] = 0f;
        down[v] = 0f;
        alarmed[v] = false;
        rams[v] = 0;
        bridge[v] = NONE;
        bridgeLength[v] = 0;
        bridgeAxis[v] = 0;
        bridgeWork[v] = 0f;
    }

    // ------------------------------------------------------------------ salvar

    void writeTo(DataOutput out) throws IOException {
        out.writeFloat(second);
        out.writeInt(tick);
        out.writeInt(seenLine);
        out.writeInt(seenSeason);
        out.writeInt(feasts);
        out.writeInt(burials);
        out.writeInt(gatesFallen);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            out.writeInt(seed[v]);
            out.writeFloat(feast[v]);
            out.writeFloat(rest[v]);
            out.writeByte(reason[v]);
            out.writeInt(bites[v]);
            out.writeBoolean(grown[v]);
            out.writeInt(plot[v]);
            out.writeInt(graves[v]);
            out.writeByte(wall[v]);
            out.writeInt(wallAround[v]);
            out.writeFloat(wallWork[v]);
            out.writeByte(gateSide[v]);
            out.writeFloat(gate[v]);
            out.writeFloat(down[v]);
            out.writeBoolean(alarmed[v]);
            out.writeInt(bridge[v]);
            out.writeByte(bridgeLength[v]);
            out.writeByte(bridgeAxis[v]);
            out.writeFloat(bridgeWork[v]);
        }
        for (int i = 0; i < FUNERALS; i++) {
            out.writeInt(fVillage[i]);
            out.writeFloat(fX[i]);
            out.writeFloat(fY[i]);
            out.writeFloat(fTime[i]);
            out.writeByte(fStage[i]);
        }
    }

    void readFrom(DataInput in, int version) throws IOException {
        int tiles = world.tileCount();
        second = in.readFloat();
        tick = in.readInt();
        seenLine = in.readInt();
        seenSeason = in.readInt();
        feasts = in.readInt();
        burials = in.readInt();
        gatesFallen = in.readInt();
        walls = 0;
        Arrays.fill(funeral, NONE);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            seed[v] = in.readInt();
            feast[v] = in.readFloat();
            rest[v] = in.readFloat();
            reason[v] = in.readByte();
            bites[v] = in.readInt();
            grown[v] = in.readBoolean();
            plot[v] = in.readInt();
            graves[v] = in.readInt();
            wall[v] = in.readByte();
            wallAround[v] = version >= 26 ? in.readInt()
                    : villages.exists(v) && (wall[v] == RISING || wall[v] == BUILT) ? villages.centerOf(v) : NONE;
            wallWork[v] = in.readFloat();
            gateSide[v] = in.readByte();
            gate[v] = in.readFloat();
            down[v] = in.readFloat();
            alarmed[v] = in.readBoolean();
            bridge[v] = in.readInt();
            bridgeLength[v] = in.readByte();
            bridgeAxis[v] = in.readByte();
            bridgeWork[v] = in.readFloat();
            rams[v] = 0;
            if (plot[v] < NONE || plot[v] >= tiles || graves[v] < 0 || wall[v] < NO_WALL || wall[v] > NO_ROOM
                    || wallAround[v] < NONE || wallAround[v] >= tiles
                    || gateSide[v] < 0 || gateSide[v] > 3 || bridge[v] < NONE || bridge[v] >= tiles
                    || bridgeLength[v] < 0 || bridgeLength[v] > LONGEST || bridgeAxis[v] < 0 || bridgeAxis[v] > 1
                    || bites[v] < 0) {
                throw new IOException("costumes da vila " + v + " fora do mundo");
            }
            if (wall[v] == BUILT && villages.exists(v) && seed[v] == villages.nameSeedOf(v)) {
                walls++;
            }
        }
        listWalls();
        for (int i = 0; i < FUNERALS; i++) {
            fVillage[i] = in.readInt();
            fX[i] = in.readFloat();
            fY[i] = in.readFloat();
            fTime[i] = in.readFloat();
            fStage[i] = in.readByte();
            if (fVillage[i] < NONE || fVillage[i] >= Villages.CAPACITY || fStage[i] < GATHER || fStage[i] > BURY
                    || fVillage[i] != NONE && funeral[fVillage[i]] != NONE) {
                throw new IOException("cortejo " + i + " fora do mundo");
            }
            if (fVillage[i] != NONE) {
                funeral[fVillage[i]] = i;
            }
        }
    }
}
