package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * As forças da natureza que duram: meteoro que cai, tornado que anda,
 * terremoto, vulcão, lava e a chuva que cura.
 *
 * <p>Cada uma ocupa uma vaga, com lugar e tempo contados, e escreve uma linha
 * na crônica que soma o que ela levou. Quem morre e a vila que acaba apontam
 * para essa linha. Nada aqui fere ou derruba por conta própria: o dano passa
 * por {@link Creature#applyDamage}, e a casa cai em
 * {@link Villages#destroyHouse}. Os números e o porquê:
 * docs/decisoes/0023-forca-da-natureza.md.
 */
public final class Forces {

    /** Novas só no fim: o número vai no save. */
    public enum Kind {
        NONE, METEOR, TORNADO, QUAKE, VOLCANO, HEALING_RAIN;

        static final Kind[] VALUES = values();
    }

    /** Quantas cabem ao mesmo tempo, contando vulcões que dormem. */
    public static final int CAPACITY = 24;

    /** Quanto o meteoro leva para chegar, e até onde ele fere, derruba e acende. */
    public static final float FALL_SECONDS = 4f;
    /** Primeiro se vê e se aponta; quando falta isto, corre-se. */
    public static final float RUN_SECONDS = 2.6f;
    /** Depois da batida: por quantos segundos ainda se corre dela, e por quantos ninguém pensa em outra coisa. */
    public static final float SCATTER_SECONDS = 3.5f;
    public static final float SHOCK_SECONDS = 11f;
    /** Ninguém ergue nada antes disto: correr, voltar e olhar. Depois, só um em cada quatro fica na beira. */
    public static final float GRIEF_SECONDS = 7f;
    /** A brasa no fundo da cratera: enquanto arde, todo mundo passa por fora. */
    public static final float EMBER_SECONDS = 45f;
    /** Três em cada oito não pegam em obra logo: ficam a olhar a cratera até aqui. */
    public static final float WATCH_SECONDS = 24f;
    /** Os outros, menos: o bastante para chegar, olhar e ir à obra. Com o tempo do luto só, voltavam da corrida e já era hora de sair. */
    private static final float GLANCE_SECONDS = 11f;
    private static final float EMBER_TILES = 3.4f;
    /** A beira da cratera esfria primeiro: dali em diante só o meio ainda queima. */
    private static final float CORE_TILES = 2.4f;
    private static final float RIM_HOT_SECONDS = 8f;
    private static final float RIM_COOLS_SECONDS = 6f;
    public static final int CRATER_TILES = 2;
    private static final float BLAST_TILES = 4.5f;
    private static final float DEADLY_TILES = 1.6f;
    private static final float SPARKS = 0.10f;
    private static final int CRATER_HEAT = 9;
    /** O fundo de uma cratera ou de uma fenda. */
    public static final float PIT_HEIGHT = 0.30f;

    static final float TORNADO_SECONDS = 22f;
    private static final float TORNADO_SPEED = 2.2f;
    private static final float TORNADO_TURN = 0.9f;
    private static final float FUNNEL_TILES = 1.7f;
    private static final float FUNNEL_DAMAGE = 0.35f;
    private static final float FUNNEL_PULL = 5f;
    /** Por segundo no funil: tenda, casa de madeira, casa de pedra. */
    private static final float[] BLOWN = {0.9f, 0.5f, 0.12f};
    private static final float UPROOTED = 0.6f;

    static final float QUAKE_SECONDS = 6f;
    static final int QUAKE_TILES = 9;
    public static final int CRACK_TILES = 6;
    /** Por segundo no centro: couro cede e volta; pedra empilhada cai. */
    private static final float[] SHAKEN = {0.05f, 0.15f, 0.24f};
    private static final float RUBBLE_TILES = 1.5f;
    private static final float RUBBLE_DAMAGE = 0.55f;

    static final float ERUPTION_SECONDS = 26f;
    /** Um vulcão dorme isto, em segundos, antes de acordar sozinho. */
    private static final int SHORTEST_SLEEP = 420;
    private static final int LONGEST_SLEEP = 900;
    /** O cone: até onde a terra sobe, e a que altura. */
    public static final int CONE_TILES = 2;
    private static final int CONE_DISC = 5;
    private static final float CRATER_HEIGHT = 0.89f;
    private static final float CONE_HEIGHT = 0.83f;
    private static final int LAVA_PER_SECOND = 3;
    private static final int LONGEST_FLOW = 40;

    /** Lava fica quente isto, e a pedra que ela deixa vira terra boa depois. */
    private static final int HOTTEST = 34;
    private static final int COOLEST = 22;
    private static final int SOIL_AFTER = 110;
    static final float LAVA_DAMAGE = 1.2f;
    private static final float LAVA_LIGHTS = 0.30f;

    static final float HEALING_SECONDS = 14f;
    public static final int HEALING_TILES = 6;
    private static final float HEALING_PER_SECOND = 0.12f;
    private static final float RESTING = 0.02f;

    /** Sozinha, a natureza solta uma força a cada tanto, em média, e nenhuma no começo do mundo. */
    static final float SECONDS_BETWEEN = 600f;
    static final float QUIET_SECONDS = 300f;
    private static final Kind[] NATURAL = {Kind.METEOR, Kind.METEOR, Kind.METEOR,
        Kind.TORNADO, Kind.TORNADO, Kind.TORNADO, Kind.QUAKE, Kind.QUAKE, Kind.QUAKE, Kind.VOLCANO};
    private static final int NATURAL_VOLCANOES = 2;
    private static final int PLACES_TRIED = 80;
    private static final int FAULT_TILES = 8;

    /** De quão longe se foge. */
    private static final float FEAR_OF_METEOR = 10f;
    private static final float BEASTS_FEAR_METEOR = 11f;
    private static final float UNDER_THE_METEOR = 5f;
    /** Quem está debaixo dele corre este tanto antes dos outros. */
    public static final float UNDER_SECONDS = 1.2f;
    /** Corre-se até estar a salvo, e não mais: fugindo todos para fora da vila, a praça ficava vazia com a casa em chamas. */
    private static final float FEAR_OF_BLAST = 10f;
    private static final float FEAR_OF_TORNADO = 5f;
    private static final int FEAR_OF_LAVA = 2;

    private final Simulation simulation;
    private final World world;

    private final Kind[] kind = new Kind[CAPACITY];
    private final float[] x = new float[CAPACITY];
    private final float[] y = new float[CAPACITY];
    /** Quanto falta; para o vulcão que dorme, quanto falta para acordar, em negativo. */
    private final float[] left = new float[CAPACITY];
    private final float[] heading = new float[CAPACITY];
    private final int[] line = new int[CAPACITY];
    /** Foi o jogador que a soltou, e não a natureza. */
    private final boolean[] byPlayer = new boolean[CAPACITY];

    /** Lava: segundos até esfriar. Pedra nova: segundos até virar terra, em negativo. */
    private final byte[] heat;
    private int lavaCount;

    private float awayX;
    private float awayY;
    private int impacts;
    private int impactTile;
    private int impactLine;

    Forces(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.heat = new byte[world.tileCount()];
        Arrays.fill(kind, Kind.NONE);
        Arrays.fill(line, Chronicle.NONE);
    }

    // --------------------------------------------------------------- consultas

    public Kind kindOf(int slot) {
        return kind[slot];
    }

    /** Onde está, em tiles; para o meteoro, onde vai cair. */
    public float xOf(int slot) {
        return x[slot];
    }

    public float yOf(int slot) {
        return y[slot];
    }

    /** Quantos segundos faltam para acabar, ou para o meteoro chegar. */
    public float secondsLeft(int slot) {
        return left[slot];
    }

    /** Acontece agora. O vulcão que dorme e o meteoro que já bateu ocupam a vaga sem estar ativos. */
    public boolean isActive(int slot) {
        return kind[slot] != Kind.NONE && left[slot] > 0f;
    }

    /** O rumo do tornado ou da fenda, em radianos. */
    public float headingOf(int slot) {
        return heading[slot];
    }

    /** De 0 a 1, o quanto a lava do tile ainda está quente. */
    public float glowAt(int tile) {
        return heat[tile] <= 0 ? 0f : Math.min(1f, heat[tile] / (float) COOLEST);
    }

    public int lavaCount() {
        return lavaCount;
    }

    /** Quantos meteoros já bateram, e onde bateu o último: para quem desenha saber a hora. */
    public int impacts() {
        return impacts;
    }

    public int lastImpact() {
        return impactTile;
    }

    /** A linha da crônica da última batida: quem morreu dela está lá. */
    public int lastImpactLine() {
        return impactLine;
    }

    // --------------------------------------------------------------- começar

    /** @return a vaga, ou -1 se não cabe mais nada */
    int start(Kind what, float atX, float atY, boolean player) {
        // Primeiro a vaga vazia: cratera em brasa só perde a sua quando não há outra.
        for (int pass = 0; pass < 2 * CAPACITY; pass++) {
            int slot = pass % CAPACITY;
            if (kind[slot] == Kind.NONE || pass >= CAPACITY && kind[slot] == Kind.METEOR && left[slot] <= 0f) {
                kind[slot] = what;
                x[slot] = atX;
                y[slot] = atY;
                heading[slot] = simulation.rng().nextFloat() * 6.2832f;
                line[slot] = Chronicle.NONE;
                byPlayer[slot] = player;
                begin(slot);
                return slot;
            }
        }
        return -1;
    }

    private void begin(int slot) {
        switch (kind[slot]) {
            case METEOR:
                left[slot] = FALL_SECONDS;
                break;
            case TORNADO:
                left[slot] = TORNADO_SECONDS;
                tell(slot, Chronicle.Cause.TORNADO);
                break;
            case QUAKE:
                left[slot] = QUAKE_SECONDS;
                tell(slot, Chronicle.Cause.QUAKE);
                crack(slot);
                break;
            case VOLCANO:
                raiseCone(slot);
                erupt(slot, byPlayer[slot]);
                break;
            default:
                left[slot] = HEALING_SECONDS;
                break;
        }
    }

    /** O vulcão a até um cone de distância, ou -1. */
    int volcanoNear(int tileX, int tileY) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (kind[slot] == Kind.VOLCANO && Math.abs(x[slot] - 0.5f - tileX) <= CONE_TILES + 1
                    && Math.abs(y[slot] - 0.5f - tileY) <= CONE_TILES + 1) {
                return slot;
            }
        }
        return -1;
    }

    void erupt(int slot, boolean player) {
        byPlayer[slot] = player;
        if (left[slot] <= 0f) {
            tell(slot, Chronicle.Cause.LAVA);
        }
        left[slot] = ERUPTION_SECONDS;
    }

    private void tell(int slot, Chronicle.Cause cause) {
        Chronicle.Entry entry = simulation.chronicle().write(
                Chronicle.Kind.DISASTER, cause, Chronicle.NONE, tileOf(slot));
        entry.village = simulation.villages().nameSeedNear(x[slot], y[slot]);
        entry.second = byPlayer[slot] ? Chronicle.BY_PLAYER : Chronicle.NONE;
        line[slot] = entry.id;
    }

    private int tileOf(int slot) {
        return world.index((int) Math.max(0, Math.min(world.width() - 1, x[slot])),
                (int) Math.max(0, Math.min(world.height() - 1, y[slot])));
    }

    // ---------------------------------------------------------------- o passo

    void step(float dt) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (!isActive(slot)) {
                if (kind[slot] == Kind.METEOR) { // já bateu: o susto ainda dura
                    left[slot] -= dt;
                    if (left[slot] <= -EMBER_SECONDS) {
                        end(slot);
                    }
                }
                continue;
            }
            left[slot] -= dt;
            switch (kind[slot]) {
                case METEOR:
                    if (left[slot] <= 0f) {
                        strike(slot);
                    }
                    break;
                case TORNADO:
                    blow(slot, dt);
                    break;
                case HEALING_RAIN:
                    heal(slot, simulation.creatures(), dt);
                    heal(slot, simulation.wildlife().animals(), dt);
                    break;
                default:
                    break;
            }
            if (left[slot] <= 0f) {
                if (kind[slot] == Kind.METEOR) {
                    left[slot] = 0f;
                } else {
                    end(slot);
                }
            }
        }
    }

    private void end(int slot) {
        if (kind[slot] == Kind.VOLCANO) {
            left[slot] = -simulation.rng().range(SHORTEST_SLEEP, LONGEST_SLEEP);
        } else {
            kind[slot] = Kind.NONE;
            left[slot] = 0f;
        }
    }

    /** Um segundo: o que cai, o que escorre e o que esfria. */
    void update() {
        cool();
        if (simulation.laws().isOn(Laws.Law.DISASTERS) && simulation.elapsedSeconds() >= QUIET_SECONDS
                && simulation.rng().chance(1f / SECONDS_BETWEEN)) {
            happenByItself();
        }
        for (int slot = 0; slot < CAPACITY; slot++) {
            switch (kind[slot]) {
                case TORNADO: wreck(slot); break;
                case QUAKE:   shake(slot); break;
                case VOLCANO: tend(slot); break;
                default:      break;
            }
        }
    }

    // ------------------------------------------------------- por conta própria

    /**
     * Uma força que ninguém pediu. O lugar tem razão de ser: o vulcão nasce
     * em montanha longe de vila, a terra treme perto de montanha e o tornado
     * se forma em campo aberto, na primavera e no verão. O meteoro cai em
     * qualquer terra.
     */
    private void happenByItself() {
        Rng rng = simulation.rng();
        Kind what = NATURAL[rng.nextInt(NATURAL.length)];
        for (int attempt = 0; attempt < PLACES_TRIED; attempt++) {
            int column = rng.nextInt(world.width());
            int row = rng.nextInt(world.height());
            if (couldHappen(what, column, row)) {
                start(what, column + 0.5f, row + 0.5f, false);
                return;
            }
        }
    }

    private boolean couldHappen(Kind what, int column, int row) {
        TileType type = world.tileAtUnsafe(column, row);
        switch (what) {
            case TORNADO:
                Climate.Season season = simulation.climate().season();
                return (type == TileType.GRASSLAND || type == TileType.SAVANNA || type == TileType.DESERT)
                        && (season == Climate.Season.SPRING || season == Climate.Season.SUMMER);
            case QUAKE:
                return type.isFirm() && isNearMountain(column, row);
            case VOLCANO:
                return type == TileType.MOUNTAIN && count(Kind.VOLCANO) < NATURAL_VOLCANOES
                        && simulation.villages().nameSeedNear(column, row) == 0;
            default:
                return type.isLand();
        }
    }

    private boolean isNearMountain(int column, int row) {
        for (int y = Math.max(0, row - FAULT_TILES); y <= Math.min(world.height() - 1, row + FAULT_TILES); y++) {
            for (int x = Math.max(0, column - FAULT_TILES); x <= Math.min(world.width() - 1, column + FAULT_TILES); x++) {
                if (world.tileAtUnsafe(x, y) == TileType.MOUNTAIN) {
                    return true;
                }
            }
        }
        return false;
    }

    private int count(Kind what) {
        int total = 0;
        for (Kind each : kind) {
            total += each == what ? 1 : 0;
        }
        return total;
    }

    // --------------------------------------------------------------- meteoro

    private void strike(int slot) {
        int middleX = (int) x[slot];
        int middleY = (int) y[slot];
        Rng rng = simulation.rng();
        tell(slot, Chronicle.Cause.METEOR);
        impacts++;
        housesDown = 0;
        impactTile = tileOf(slot);
        impactLine = line[slot];
        // Antes do chão: quem está ali morre do meteoro, e não da lava que ele deixa.
        hurtAround(slot, simulation.creatures(), true);
        hurtAround(slot, simulation.wildlife().animals(), false);
        for (int row = middleY - 4; row <= middleY + 4; row++) {
            for (int column = middleX - 4; column <= middleX + 4; column++) {
                if (!world.inBounds(column, row)) {
                    continue;
                }
                int tile = world.index(column, row);
                int distance = (column - middleX) * (column - middleX) + (row - middleY) * (row - middleY);
                if (distance > 5 && (distance <= 8 || isOverTheRim(column - middleX, row - middleY))) {
                    wreckAt(slot, tile, Chronicle.Cause.METEOR); // a onda derruba o que está na beira da cratera
                }
                if (distance <= 5) {
                    wreckAt(slot, tile, Chronicle.Cause.METEOR);
                    simulation.foodMap().consume(tile, Float.MAX_VALUE);
                    if (world.tileAtUnsafe(column, row).isLand()) {
                        if (distance == 0) {
                            world.rawElevation()[tile] = PIT_HEIGHT;
                            melt(tile, CRATER_HEAT);
                        } else if (distance <= 2) {
                            breakGround(tile);
                            if (rng.chance(0.4f)) {
                                simulation.flora().leaveOre(tile);
                            }
                        } else {
                            simulation.flora().clear(tile);
                            simulation.fire().scorchGround(tile);
                        }
                    }
                } else if (rng.chance(SPARKS)) {
                    simulation.fire().ignite(tile, Chronicle.Cause.METEOR);
                }
            }
        }
        shakeDown(slot, middleX, middleY);
        // Onde ficou o buraco não se reergue: a casa dali vai para outro lugar.
        for (int row = Math.max(0, middleY - 2); row <= Math.min(world.height() - 1, middleY + 3); row++) {
            for (int column = Math.max(0, middleX - 3); column <= Math.min(world.width() - 1, middleX + 3); column++) {
                if (isInThePit(column - middleX, row - middleY)) {
                    simulation.villages().ruins().clear(world.index(column, row));
                }
            }
        }
        setRuinsAlight(middleX, middleY);
    }

    /** A casa cujo pé está no buraco, ou que o taparia. */
    private static boolean isInThePit(int dx, int dy) {
        float across = dx / 2.6f;
        float down = (dy - 0.5f) / 2f;
        return across * across + down * down <= 1f;
    }

    /** A onda do golpe: no largo aberto de uma vila a pedra cai longe das casas, e mesmo assim as mais próximas vêm abaixo. */
    private static final int FALL_TOGETHER = 4;
    private static final int WAVE_TILES = 6;
    /** Vila pequena não perde tudo de uma vez. */
    private static final int STILL_STANDING = 4;

    private void shakeDown(int slot, int middleX, int middleY) {
        for (int fallen = housesDown; fallen < FALL_TOGETHER; fallen++) {
            int nearest = -1;
            int best = WAVE_TILES * WAVE_TILES + 1;
            for (int row = Math.max(0, middleY - WAVE_TILES); row <= Math.min(world.height() - 1, middleY + WAVE_TILES); row++) {
                for (int column = Math.max(0, middleX - WAVE_TILES); column <= Math.min(world.width() - 1, middleX + WAVE_TILES); column++) {
                    int distance = (column - middleX) * (column - middleX) + (row - middleY) * (row - middleY) * 3 / 2; // achatada, como o anel do aviso
                    int village = simulation.villages().villageAt(world.index(column, row));
                    if (distance < best && village >= 0 && simulation.villages().housesOf(village) > STILL_STANDING) {
                        best = distance;
                        nearest = world.index(column, row);
                    }
                }
            }
            if (nearest < 0) {
                return;
            }
            wreckAt(slot, nearest, Chronicle.Cause.METEOR);
        }
    }

    /** Quantas casas este golpe já derrubou. */
    private int housesDown;

    /**
     * A casa é mais larga que o tile dela, e mais alta: a que está à frente da
     * cratera e a que encosta no círculo do aviso caem também. De pé, diriam
     * que o golpe errou, e tapariam a marca dele.
     */
    private static boolean isOverTheRim(int dx, int dy) {
        float across = dx / 3.3f;
        float down = (dy - 0.8f) / 3.4f;
        return across * across + down * down <= 1f;
    }

    /** O chão afunda e vira pedra solta, até o mato voltar. */
    private void breakGround(int tile) {
        world.rawElevation()[tile] = PIT_HEIGHT;
        simulation.changeGround(tile, TileType.ROCK);
        simulation.flora().clear(tile);
        heat[tile] = -SOIL_AFTER;
    }

    private void hurtAround(int slot, CreaturePool pool, boolean people) {
        // De trás para frente: quem morre dá o lugar ao último da lista.
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            float distance = (float) StrictMath.hypot(c.x - x[slot], c.y - y[slot]);
            if (distance <= BLAST_TILES) {
                float damage = distance <= DEADLY_TILES ? 1f
                        : 0.9f * (BLAST_TILES - distance) / (BLAST_TILES - DEADLY_TILES);
                hurt(slot, c, damage, Creature.CAUSE_METEOR, people);
            }
        }
    }

    /** Fere, e soma à linha da crônica se era gente e morreu. */
    private void hurt(int slot, Creature c, float damage, String cause, boolean person) {
        c.applyDamage(damage, cause);
        if (c.health > 0f) {
            return;
        }
        simulation.dieOf(c, line[slot]);
        if (person) {
            simulation.chronicle().addLoss(line[slot], 1, 0);
        }
    }

    private void wreckAt(int slot, int tile, Chronicle.Cause cause) {
        if (simulation.villages().destroyHouse(tile, cause, line[slot])) {
            simulation.chronicle().addLoss(line[slot], 0, 1);
            housesDown++;
        }
        simulation.works().crush(tile);
    }

    private static final int RUINS_ALIGHT = 3;

    /** O entulho das casas mais perto pega fogo: é o que se vê de longe, e o que a vila vem apagar. */
    private void setRuinsAlight(int middleX, int middleY) {
        int lit = 0;
        for (int ring = 2; ring <= WAVE_TILES && lit < RUINS_ALIGHT; ring++) {
            for (int row = middleY - ring; row <= middleY + ring && lit < RUINS_ALIGHT; row++) {
                for (int column = middleX - ring; column <= middleX + ring && lit < RUINS_ALIGHT; column++) {
                    if (Math.max(Math.abs(row - middleY), Math.abs(column - middleX)) == ring && world.inBounds(column, row)
                            && simulation.villages().ruins().levelAt(world.index(column, row)) != 0
                            && simulation.fire().kindle(world.index(column, row), Chronicle.Cause.METEOR)) {
                        lit++;
                    }
                }
            }
        }
    }

    // --------------------------------------------------------------- tornado

    private void blow(int slot, float dt) {
        x[slot] += StrictMath.cos(heading[slot]) * TORNADO_SPEED * dt;
        y[slot] += StrictMath.sin(heading[slot]) * TORNADO_SPEED * dt;
        if (x[slot] < 0f || y[slot] < 0f || x[slot] >= world.width() || y[slot] >= world.height()) {
            left[slot] = 0f;
            return;
        }
        swirl(slot, simulation.creatures(), dt, true);
        swirl(slot, simulation.wildlife().animals(), dt, false);
    }

    /** Quem está no funil roda com ele e se fere. */
    private void swirl(int slot, CreaturePool pool, float dt, boolean people) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            float dx = c.x - x[slot];
            float dy = c.y - y[slot];
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance > FUNNEL_TILES) {
                continue;
            }
            float pull = FUNNEL_PULL * dt / Math.max(0.3f, distance);
            simulation.carry(c, c.x - dy * pull, c.y + dx * pull);
            hurt(slot, c, FUNNEL_DAMAGE * dt, Creature.CAUSE_TORNADO, people);
        }
    }

    /** Um segundo por cima das casas e das árvores. */
    private void wreck(int slot) {
        Rng rng = simulation.rng();
        heading[slot] += (rng.nextFloat() - 0.5f) * 2f * TORNADO_TURN;
        for (int row = (int) (y[slot] - 1.5f); row <= (int) (y[slot] + 1.5f); row++) {
            for (int column = (int) (x[slot] - 1.5f); column <= (int) (x[slot] + 1.5f); column++) {
                if (!world.inBounds(column, row)) {
                    continue;
                }
                int tile = world.index(column, row);
                if (isPlant(tile) && rng.chance(UPROOTED)) {
                    simulation.flora().clear(tile);
                }
                shakeHouse(slot, tile, BLOWN, 1f, Chronicle.Cause.TORNADO);
            }
        }
    }

    private boolean isPlant(int tile) {
        FloraMap.Kind what = simulation.flora().kindAt(tile);
        return what == FloraMap.Kind.TREE || what == FloraMap.Kind.BUSH;
    }

    /** @return se a casa do tile caiu; casa grande de madeira, fogueira, depósito, moinho e forja valem como casa de madeira */
    private boolean shakeHouse(int slot, int tile, float[] chances, float strength, Chronicle.Cause cause) {
        Villages villages = simulation.villages();
        boolean house = villages.villageAt(tile) != Villages.NONE;
        if (!house && simulation.works().placeAt(tile) == Works.Place.NONE) {
            return false;
        }
        int level = !house || !villages.isStone(tile) && villages.levelOf(tile) == Villages.BIG_HOUSE
                ? Villages.WOOD_HOUSE : villages.levelOf(tile);
        if (!simulation.rng().chance(chances[level] * strength)) {
            return false;
        }
        wreckAt(slot, tile, cause);
        return house;
    }

    // ------------------------------------------------------------- terremoto

    /** O chão se abre numa linha torta: vira pedra, e o que estava em cima cai. */
    private void crack(int slot) {
        for (int side = -1; side <= 1; side += 2) {
            float atX = x[slot];
            float atY = y[slot];
            float angle = heading[slot];
            for (int i = 0; i < CRACK_TILES; i++) {
                if (world.inBounds((int) atX, (int) atY)) {
                    int tile = world.index((int) atX, (int) atY);
                    TileType type = world.tileAtUnsafe((int) atX, (int) atY);
                    if (type.isFirm() && type != TileType.ROCK) {
                        wreckAt(slot, tile, Chronicle.Cause.QUAKE);
                        breakGround(tile);
                    }
                }
                angle += (simulation.rng().nextFloat() - 0.5f) * 1.2f;
                atX += side * StrictMath.cos(angle);
                atY += side * StrictMath.sin(angle);
            }
        }
    }

    private void shake(int slot) {
        for (int row = (int) y[slot] - QUAKE_TILES; row <= (int) y[slot] + QUAKE_TILES; row++) {
            for (int column = (int) x[slot] - QUAKE_TILES; column <= (int) x[slot] + QUAKE_TILES; column++) {
                float distance = (float) StrictMath.hypot(column + 0.5f - x[slot], row + 0.5f - y[slot]);
                if (distance > QUAKE_TILES || !world.inBounds(column, row)) {
                    continue;
                }
                if (shakeHouse(slot, world.index(column, row), SHAKEN, 1f - 0.7f * distance / QUAKE_TILES,
                        Chronicle.Cause.QUAKE)) {
                    crush(slot, column + 0.5f, row + 0.5f);
                }
            }
        }
    }

    /** A casa que cai fere quem está encostado nela. */
    private void crush(int slot, float atX, float atY) {
        CreaturePool pool = simulation.creatures();
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            float dx = c.x - atX;
            float dy = c.y - atY;
            if (dx * dx + dy * dy <= RUBBLE_TILES * RUBBLE_TILES) {
                hurt(slot, c, RUBBLE_DAMAGE, Creature.CAUSE_QUAKE, true);
            }
        }
    }

    // --------------------------------------------------------- vulcão e lava

    private void raiseCone(int slot) {
        int middleX = (int) x[slot];
        int middleY = (int) y[slot];
        for (int dy = -CONE_TILES; dy <= CONE_TILES; dy++) {
            for (int dx = -CONE_TILES; dx <= CONE_TILES; dx++) {
                int distance = dx * dx + dy * dy;
                if (distance > CONE_DISC || !world.inBounds(middleX + dx, middleY + dy)) {
                    continue;
                }
                int tile = world.index(middleX + dx, middleY + dy);
                world.rawElevation()[tile] = Math.max(world.rawElevation()[tile],
                        distance <= 1 ? CRATER_HEIGHT - 0.02f * distance : CONE_HEIGHT - 0.005f * distance);
                simulation.changeGround(tile, TileType.MOUNTAIN);
                simulation.flora().clear(tile);
                heat[tile] = 0;
            }
        }
    }

    /** Um segundo de vulcão: dorme, ou cospe lava. */
    private void tend(int slot) {
        int crater = tileOf(slot);
        TileType ground = typeAt(crater);
        if (ground != TileType.MOUNTAIN && ground != TileType.SNOW_PEAK && ground != TileType.LAVA) {
            kind[slot] = Kind.NONE; // o jogador desmanchou a montanha
            left[slot] = 0f;
            return;
        }
        if (left[slot] <= 0f) {
            if (!simulation.laws().isOn(Laws.Law.DISASTERS)) {
                return;
            }
            left[slot] = Math.min(0f, left[slot] + 1f);
            if (left[slot] == 0f) {
                erupt(slot, false);
            }
            return;
        }
        melt(crater, 3);
        for (int i = 0; i < LAVA_PER_SECOND; i++) {
            pour(slot, crater);
        }
    }

    /** Um punhado de lava desce da cratera pelo ponto mais baixo em volta, até achar chão frio. */
    private void pour(int slot, int from) {
        int tile = from;
        int before = -1;
        for (int i = 0; i < LONGEST_FLOW; i++) {
            int next = lowestAround(tile, before);
            if (next < 0) {
                return;
            }
            TileType type = typeAt(next);
            if (type != TileType.LAVA) {
                if (type.isWater()) {
                    // Na água a lava vira pedra na hora, e a terra avança.
                    simulation.changeGround(next, TileType.ROCK);
                    heat[next] = -SOIL_AFTER;
                } else {
                    wreckAt(slot, next, Chronicle.Cause.LAVA);
                    melt(next, simulation.rng().range(COOLEST, HOTTEST));
                }
                return;
            }
            before = tile;
            tile = next;
        }
    }

    private int lowestAround(int tile, int except) {
        int column = tile % world.width();
        int row = tile / world.width();
        int best = -1;
        float lowest = Float.MAX_VALUE;
        for (int side = 0; side < 4; side++) {
            int nextX = column + (side == 0 ? 1 : side == 1 ? -1 : 0);
            int nextY = row + (side == 2 ? 1 : side == 3 ? -1 : 0);
            if (!world.inBounds(nextX, nextY)) {
                continue;
            }
            int next = world.index(nextX, nextY);
            // Um pouco de acaso abre a corrente; lava por cima de lava sobe um pouco.
            float height = world.rawElevation()[next] + 0.05f * simulation.rng().nextFloat()
                    + (typeAt(next) == TileType.LAVA ? 0.03f : 0f);
            if (next != except && height < lowest) {
                lowest = height;
                best = next;
            }
        }
        return best;
    }

    private void melt(int tile, int seconds) {
        if (typeAt(tile) != TileType.LAVA) {
            simulation.changeGround(tile, TileType.LAVA);
            lavaCount++;
        }
        heat[tile] = (byte) seconds;
    }

    /** O chão do tile mudou por outra mão: a conta da lava segue junto. */
    void retile(int tile, TileType before) {
        if (before == TileType.LAVA && typeAt(tile) != TileType.LAVA) {
            lavaCount--;
        }
        heat[tile] = 0;
    }

    /** A borracha passou: o vulcão que nasceu neste tile deixa de existir. */
    void calmAt(int tile) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (kind[slot] == Kind.VOLCANO && tileOf(slot) == tile) {
                kind[slot] = Kind.NONE;
                left[slot] = 0f;
            }
        }
    }

    /** A chuva esfria a lava. */
    void water(int tile) {
        if (heat[tile] > 0) {
            harden(tile);
        }
    }

    private void harden(int tile) {
        simulation.changeGround(tile, world.rawElevation()[tile] > 0.80f ? TileType.MOUNTAIN : TileType.ROCK);
        simulation.flora().clear(tile);
        heat[tile] = (byte) (typeAt(tile) == TileType.ROCK ? -SOIL_AFTER : 0);
    }

    /** Lava esfria e acende o que está encostado; pedra nova vira terra, e boa. */
    private void cool() {
        for (int tile = 0; tile < heat.length; tile++) {
            if (heat[tile] == 0) {
                continue;
            }
            if (heat[tile] < 0) {
                if (++heat[tile] == 0 && typeAt(tile) == TileType.ROCK) {
                    simulation.changeGround(tile, soilAround(tile));
                }
                continue;
            }
            lightAround(tile);
            if (--heat[tile] == 0) {
                harden(tile);
            }
        }
    }

    private void lightAround(int tile) {
        if (simulation.rng().chance(LAVA_LIGHTS)) {
            int side = simulation.rng().nextInt(4);
            int nextX = tile % world.width() + (side == 0 ? 1 : side == 1 ? -1 : 0);
            int nextY = tile / world.width() + (side == 2 ? 1 : side == 3 ? -1 : 0);
            if (world.inBounds(nextX, nextY)) {
                simulation.fire().ignite(world.index(nextX, nextY), Chronicle.Cause.LAVA);
            }
        }
    }

    /** A cinza do vulcão aduba: a pedra vira o melhor chão que há em volta. */
    private TileType soilAround(int tile) {
        TileType best = TileType.TUNDRA;
        for (int row = tile / world.width() - 4; row <= tile / world.width() + 4; row++) {
            for (int column = tile % world.width() - 4; column <= tile % world.width() + 4; column++) {
                if (world.inBounds(column, row)) {
                    TileType type = world.tileAtUnsafe(column, row);
                    best = type.isFirm() && type.fertility() > best.fertility() ? type : best;
                }
            }
        }
        return best;
    }

    private TileType typeAt(int tile) {
        return world.tileAtUnsafe(tile % world.width(), tile / world.width());
    }

    // ------------------------------------------------------------ chuva de cura

    private void heal(int slot, CreaturePool pool, float dt) {
        for (int i = 0, n = pool.activeCount(); i < n; i++) {
            Creature c = pool.activeAt(i);
            float dx = c.x - x[slot];
            float dy = c.y - y[slot];
            if (dx * dx + dy * dy <= HEALING_TILES * HEALING_TILES && c.health > 0f) {
                c.health = Math.min(1f, c.health + HEALING_PER_SECOND * dt);
                c.hunger = Math.max(0f, c.hunger - RESTING * dt);
            }
        }
    }

    // --------------------------------------------------------- quem está perto

    /** Passado o susto, quem viu cair vem ver o buraco: até onde se vê, e a que distância dele se para. */
    private static final float COMES_TO_SEE = 16f;
    /** Os lugares em volta do buraco, dos lados e à frente: atrás dele a fumaça e as casas tapam. */
    private static final int[] SEAT_X = {-5, 5, -4, 4, -3, 3, -1, 1, -6, 6, -5, 5, -7, 7, -5, 5};
    private static final int[] SEAT_Y = {0, 0, 2, 2, 4, 4, 5, 5, 2, 2, 4, 4, 0, 0, -2, -2};

    /** @return o tile a caminho da beira da cratera; {@code -2}, já está nela: para e olha; -1, não há o que ver */
    int rimFor(Creature c) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            // Enquanto cai, e logo que bate, quem está a salvo para onde está e olha.
            if (kind[slot] == Kind.METEOR && left[slot] > -SCATTER_SECONDS) {
                if (Math.hypot(c.x - x[slot], c.y - y[slot]) <= COMES_TO_SEE && !guest(slot, c)
                        && simulation.isInSight(world.index(c.tileX(), c.tileY()))) {
                    return -2;
                }
                continue;
            }
            // Quem correu longe demora a voltar: a roda fica até o luto acabar, e se desfaz aos poucos.
            if (kind[slot] != Kind.METEOR
                    || left[slot] < (((c.id & 3L) == 3L || (c.id & 7L) == 0L) && !simulation.climate().isLate(c.id) ? -WATCH_SECONDS : -GLANCE_SECONDS) // à noite, parados no escuro, pareciam esquecidos ali
                    || guest(slot, c)) {
                continue;
            }
            float dx = c.x - x[slot];
            float dy = (c.y - y[slot]) * 1.3f; // a roda é achatada, como a cratera
            float away = (float) Math.sqrt(dx * dx + dy * dy);
            if (away > COMES_TO_SEE) {
                continue;
            }
            if (away > NEAR_RIM && away < FAR_RIM && isSeat(c.tileX(), c.tileY(), c)) {
                return -2; // daqui já se vê: para onde está
            }
            int seat = seatFor(c, slot);
            return seat == world.index(c.tileX(), c.tileY()) ? -2 : seat;
        }
        return -1;
    }

    private static final float NEAR_RIM = 5f;
    private static final float FAR_RIM = 8.5f;

    /** Dá para parar aqui a olhar: chão firme e frio, à vista e sem ninguém. */
    private boolean isSeat(int x, int y, Creature c) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).isFirm() && simulation.isInSight(world.index(x, y))
                && !isEmber(x + 0.5f, y + 0.5f) && !simulation.isForBuilders(c, x, y) && !simulation.isTaken(x, y, c);
    }

    /** O lugar desta pessoa na roda, à vista e sem ninguém nele, ou -1: todos no mesmo ponto, só se via um. */
    private int seatFor(Creature c, int slot) {
        for (int turn = 0; turn < SEAT_X.length; turn++) {
            int seat = (int) ((c.id >> 2) % SEAT_X.length + turn) % SEAT_X.length;
            int seatX = (int) x[slot] + SEAT_X[seat];
            int seatY = (int) y[slot] + SEAT_Y[seat];
            if (isSeat(seatX, seatY, c)) {
                return world.index(seatX, seatY);
            }
        }
        return -1;
    }

    /** Gente de outro reino, com a cratera em terra alheia: vê de longe e segue a vida. */
    private boolean guest(int slot, Creature c) {
        int owner = simulation.territory().ownerAt(tileOf(slot));
        return owner >= 0 && owner != c.factionId;
    }

    private static final float STILLS_THE_WAR = 16f;

    /** O céu acabou de cair, ou está caindo: amigo e inimigo param de brigar enquanto olham. Só olha. */
    boolean stillsTheWar(Creature c) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            float dx = c.x - x[slot];
            float dy = c.y - y[slot];
            if (kind[slot] == Kind.METEOR && left[slot] > -WATCH_SECONDS && dx * dx + dy * dy < STILLS_THE_WAR * STILLS_THE_WAR) {
                return true;
            }
        }
        return false;
    }

    /** Um meteoro desce aqui, ou acabou de bater: ninguém brinca. Só olha. */
    public boolean isShaken(float atX, float atY) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            float dx = atX - x[slot];
            float dy = atY - y[slot];
            if (isShaking(slot) && dx * dx + dy * dy < 400f) {
                return true;
            }
        }
        return false;
    }

    /**
     * Logo depois de um golpe ninguém morre de velho, e depois cada um vai na
     * sua vez: soltos todos no mesmo instante, pareciam mortos pelo meteoro.
     */
    boolean holdsTheOld(Creature c) {
        return isShaken(c.x, c.y) || sinceStrike(c.x, c.y) >= 0f && sinceStrike(c.x, c.y) < FIRST_OLD + c.id % OLD_TURNS;
    }

    private static final float FIRST_OLD = 14f;
    private static final int OLD_TURNS = 30; // cabe no tempo da brasa

    /** Uma cratera ainda em brasa por perto, ou um meteoro a caminho: não é hora de festa nem de praça. */
    boolean isMournful(float atX, float atY) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            float dx = atX - x[slot];
            float dy = atY - y[slot];
            if (kind[slot] == Kind.METEOR && dx * dx + dy * dy < MOURNFUL_TILES * MOURNFUL_TILES) {
                return true;
            }
        }
        return false;
    }

    /** O meteoro bateu há tão pouco que o fogo dele ainda é dele. */
    boolean isFreshStrike(int tile) {
        float since = sinceStrike(tile % world.width() + 0.5f, tile / world.width() + 0.5f);
        return since >= 0f && since < RAIN_WAITS_SECONDS;
    }

    private static final float RAIN_WAITS_SECONDS = 20f;

    /** Há quantos segundos bateu o meteoro cuja brasa ainda arde por perto, ou -1. */
    float sinceStrike(float atX, float atY) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            float dx = atX - x[slot];
            float dy = atY - y[slot];
            if (kind[slot] == Kind.METEOR && left[slot] <= 0f && dx * dx + dy * dy < MOURNFUL_TILES * MOURNFUL_TILES) {
                return -left[slot];
            }
        }
        return -1f;
    }

    private static final float MOURNFUL_TILES = 24f;

    /** O meteoro desta vaga ainda desce ou bateu há pouco; depois disso só resta a brasa. */
    public boolean isShaking(int slot) {
        return kind[slot] == Kind.METEOR && left[slot] > -SHOCK_SECONDS;
    }

    /** Até que distância do centro de uma vila o golpe a faz parar tudo, em tiles. */
    private static final float GRIEF_TILES = 11f;

    /** Um meteoro acabou de bater aqui perto: a vila olha o que perdeu antes de erguer de novo. */
    boolean grieves(int tile) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (isShaking(slot) && left[slot] > -GRIEF_SECONDS && awayFrom(slot, tile % world.width() + 0.5f, tile / world.width() + 0.5f) < GRIEF_TILES) {
                return true;
            }
        }
        return false;
    }

    /** Aqui é cratera em brasa. */
    public boolean isEmber(float atX, float atY) {
        return embersAt(atX, atY) >= 0;
    }

    private float hotTiles(int slot) {
        float cooled = (-left[slot] - RIM_HOT_SECONDS) / RIM_COOLS_SECONDS;
        return EMBER_TILES - (EMBER_TILES - CORE_TILES) * Math.max(0f, Math.min(1f, cooled));
    }

    private int embersAt(float atX, float atY) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (kind[slot] == Kind.METEOR && left[slot] <= 0f && awayFrom(slot, atX, atY) < hotTiles(slot)) {
                return slot;
            }
        }
        return -1;
    }

    /** A distância até o meio da cratera, que na tela é achatada. */
    private float awayFrom(int slot, float atX, float atY) {
        float dx = atX - x[slot];
        float dy = (atY - y[slot]) * 1.3f;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Quem ia pisar na brasa contorna a cratera pela beira, para o lado em que
     * já ia. Quem está dentro dela sai. O desvio fica em {@link #awayX()} e {@link #awayY()}.
     *
     * @return se este passo precisa de desvio
     */
    boolean turnsAside(Creature c, float toX, float toY) {
        int slot = embersAt(toX, toY);
        if (slot < 0) {
            return false;
        }
        float now = awayFrom(slot, c.x, c.y);
        if (awayFrom(slot, toX, toY) >= now && now > 0.05f) {
            return false;
        }
        float stepX = toX - c.x;
        float stepY = toY - c.y;
        float step = (float) Math.sqrt(stepX * stepX + stepY * stepY);
        float outX = now > 0.05f ? (c.x - x[slot]) / now : 1f;
        float outY = now > 0.05f ? (c.y - y[slot]) / now : 0f;
        // O lado sai de aonde se quer chegar, e não deste passo: a trilha batida puxava o passo para
        // um lado e o desvio para o outro, e um monte de gente ia e vinha no mesmo ponto até ter fome.
        float goalX = c.targetTile >= 0 ? c.targetTile % world.width() + 0.5f - c.x : stepX;
        float goalY = c.targetTile >= 0 ? c.targetTile / world.width() + 0.5f - c.y : stepY;
        float side = outX * goalY - outY * goalX;
        float turn = Math.abs(side) < 0.1f * (float) Math.sqrt(goalX * goalX + goalY * goalY) ? (c.id & 1L) == 0L ? 1f : -1f : Math.signum(side);
        float out = now < hotTiles(slot) - 0.3f ? 1f : 0f;
        if (out == 0f && c.targetTile >= 0 && awayFrom(slot, c.targetTile % world.width() + 0.5f, c.targetTile / world.width() + 0.5f) < hotTiles(slot)) {
            awayX = c.x; // o que queria está no meio da brasa: em vez de dar voltas, desiste
            if (c.state == CreatureState.WANDERING || c.state == CreatureState.SEEKING_FOOD) {
                c.targetTile = -1; // quem tinha fome ficava ali até morrer, olhando o capim do outro lado
            }
            awayY = c.y;
            return true;
        }
        awayX = c.x + step * (out > 0f ? outX : -outY * turn);
        awayY = c.y + step * (out > 0f ? outY : outX * turn);
        return true;
    }

    /** Para onde fugir, em {@link #awayX()} e {@link #awayY()}. @return se há perigo perto */
    boolean threatens(Creature c) {
        for (int slot = 0; slot < CAPACITY; slot++) {
            // O bicho dispara assim que a sombra aparece; a gente primeiro olha, a não ser quem está debaixo.
            float fear = kind[slot] == Kind.METEOR ? left[slot] < -SCATTER_SECONDS ? 0f
                    : c.species.isAnimal() && left[slot] > 0f ? BEASTS_FEAR_METEOR
                    : left[slot] > RUN_SECONDS + UNDER_SECONDS ? 0f : left[slot] > RUN_SECONDS ? UNDER_THE_METEOR
                    : left[slot] > 0f ? simulation.canHelp(c) ? FEAR_OF_METEOR - 2f : FEAR_OF_METEOR
                    : simulation.canHelp(c) ? FEAR_OF_BLAST - 3f : FEAR_OF_BLAST // quem vai com o balde não corre tão longe
                    : kind[slot] == Kind.TORNADO ? FEAR_OF_TORNADO : 0f;
            float dx = c.x - x[slot];
            float dy = c.y - y[slot];
            if (fear > 0f && dx * dx + dy * dy < fear * fear) {
                return flee(c, dx, dy);
            }
        }
        if (lavaCount == 0) {
            return false;
        }
        float sumX = 0f;
        float sumY = 0f;
        boolean near = false;
        for (int row = Math.max(0, c.tileY() - FEAR_OF_LAVA);
                row <= Math.min(world.height() - 1, c.tileY() + FEAR_OF_LAVA); row++) {
            for (int column = Math.max(0, c.tileX() - FEAR_OF_LAVA);
                    column <= Math.min(world.width() - 1, c.tileX() + FEAR_OF_LAVA); column++) {
                if (heat[world.index(column, row)] > 0) {
                    sumX += c.x - column - 0.5f;
                    sumY += c.y - row - 0.5f;
                    near = true;
                }
            }
        }
        return near && flee(c, sumX, sumY);
    }

    private boolean flee(Creature c, float dx, float dy) {
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01f) {
            dx = (c.id & 1L) == 0L ? 1f : -1f;
            length = 1f;
        }
        awayX = dx / length;
        awayY = dy / length;
        return true;
    }

    /** A linha do vulcão mais perto de quem a lava matou, já com essa morte somada. */
    int blameFor(Creature c) {
        int best = -1;
        float nearest = Float.MAX_VALUE;
        for (int slot = 0; slot < CAPACITY; slot++) {
            float distance = (float) StrictMath.hypot(c.x - x[slot], c.y - y[slot]);
            if (kind[slot] == Kind.VOLCANO && distance < nearest) {
                nearest = distance;
                best = slot;
            }
        }
        if (best < 0) {
            return Chronicle.NONE;
        }
        if (c.species.isPerson()) {
            simulation.chronicle().addLoss(line[best], 1, 0);
        }
        return simulation.chronicle().find(line[best]) == null ? Chronicle.NONE : line[best];
    }

    float awayX() {
        return awayX;
    }

    float awayY() {
        return awayY;
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        for (int slot = 0; slot < CAPACITY; slot++) {
            out.writeByte(kind[slot].ordinal());
            if (kind[slot] != Kind.NONE) {
                out.writeFloat(x[slot]);
                out.writeFloat(y[slot]);
                out.writeFloat(left[slot]);
                out.writeFloat(heading[slot]);
                out.writeInt(line[slot]);
                out.writeBoolean(byPlayer[slot]);
            }
        }
        out.write(heat);
    }

    /** @param version a do save: até a 13 toda força era do jogador */
    void readFrom(DataInput in, int version) throws IOException {
        for (int slot = 0; slot < CAPACITY; slot++) {
            kind[slot] = Kind.VALUES[in.readByte()];
            if (kind[slot] != Kind.NONE) {
                x[slot] = in.readFloat();
                y[slot] = in.readFloat();
                left[slot] = in.readFloat();
                heading[slot] = in.readFloat();
                line[slot] = in.readInt();
                byPlayer[slot] = version < 14 || in.readBoolean();
                if (!(x[slot] >= 0f && x[slot] < world.width() && y[slot] >= 0f && y[slot] < world.height())) {
                    throw new IOException("força da natureza fora do mapa no save");
                }
            }
        }
        in.readFully(heat);
        for (int tile = 0; tile < heat.length; tile++) {
            boolean lava = typeAt(tile) == TileType.LAVA;
            if (lava != heat[tile] > 0) {
                throw new IOException("lava impossível no save");
            }
            lavaCount += lava ? 1 : 0;
        }
    }
}
