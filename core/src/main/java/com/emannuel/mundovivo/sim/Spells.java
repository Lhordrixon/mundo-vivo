package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * As bênçãos e as maldições do jogador, e as misturas: o que acontece quando
 * um poder encontra outro, um chão, o tempo ou um ser. Umas agem na hora,
 * outras ficam um tempo no lugar. Só o jogador as solta.
 */
public final class Spells {

    /** O que o jogador solta. As seis primeiras são bênçãos; as outras, maldições. */
    public enum Kind {
        /** A comida, os arbustos e a lavoura ficam cheios. */
        FARTURA(6, 0f),
        /** Os adultos ficam sãos, fartos e prontos para ter filho. */
        BERCO(5, 0f),
        /** Ali o fogo não pega, o granizo não fere e monstro nenhum machuca ou derruba. */
        ESCUDO(6, 90f),
        /** A neve derrete, a areia vira capim e nascem mudas. */
        PRIMAVERA(6, 0f),
        /** Quem está ali anda mais depressa. */
        VIGOR(6, 60f),
        /** As casas dali sobem um degrau. */
        MUTIRAO(6, 0f),

        /** Quem fica ali vai perdendo a vida. */
        PESTE(4, 60f),
        /** A comida some, o capim vira savana e a savana, areia. */
        SECA(6, 45f),
        /** Uma nuvem que anda atrás de comida e come tudo. */
        GAFANHOTOS(3, 40f),
        /** Quem está ali dorme em pé. */
        SONO(5, 30f),
        /** Neve funda, mar que gela e fogo que apaga. */
        NEVASCA(6, 40f),
        /** Pedra de gelo do céu: fere, apaga o fogo e estraga a lavoura. */
        GRANIZO(4, 12f);

        public static final Kind[] VALUES = values();
        public static final int BLESSINGS = 6;

        /** Até onde pega, em tiles. */
        public final int reach;
        /** Quanto fica; zero para o que age na hora e acabou. */
        public final float seconds;

        Kind(int reach, float seconds) {
            this.reach = reach;
            this.seconds = seconds;
        }

        public boolean isBlessing() {
            return ordinal() < BLESSINGS;
        }
    }

    /** O que nenhum poder dá sozinho. */
    public enum Mix {
        /** Chuva em cima de fogo ou lava: névoa que rega longe e não deixa nada pegar fogo. */
        NEVOA,
        /** Raio na areia: minério. */
        MINERIO,
        /** Tornado no mar: chove peixe, e quem está perto come. */
        TROMBA,
        /** Tornado no fogo: um redemoinho que leva o fogo por onde passa. */
        REDEMOINHO,
        /** Meteoro no mar: uma onda cobre a beira e depois volta. */
        ONDA,
        /** Nevasca no mar: o gelo dá passagem a pé. */
        PONTE_DE_GELO,
        /** Chuva de cura na peste: acaba a peste e ali ninguém mais adoece. */
        IMUNIDADE,
        /** Fogo nos gafanhotos: assados, viram comida. */
        ASSADO,
        /** Raio no trolho de pedra: ele se parte e vira pedreira. */
        PEDREIRA,
        /** Primavera na cinza: a mata volta adulta e em flor. */
        BOSQUE;

        public static final Mix[] VALUES = values();
    }

    public static final int CAPACITY = 32;

    /** O que não se solta: fica onde uma mistura aconteceu. */
    public static final int FOG = Kind.VALUES.length;
    public static final int IMMUNE = FOG + 1;
    private static final int KINDS = IMMUNE + 1;

    public static final int FOG_REACH = 8;
    public static final float FOG_SECONDS = 25f;
    public static final float IMMUNE_SECONDS = 150f;
    public static final float WHIRL_SECONDS = 14f;
    public static final int WAVE_REACH = 9;
    private static final float WAVE_SECONDS = 22f;

    private static final float TICK = 0.5f;
    private static final float PLAGUE_PER_SECOND = 0.035f;
    private static final float HAIL_PER_SECOND = 0.06f;
    private static final float VIGOR_PACE = 1.5f;
    private static final float SWARM_PACE = 1.4f;
    private static final int MOST_HOUSES = 8;
    /** A mesma mistura não se repete no mesmo lugar antes disso. */
    private static final float SAME_MIX = 12f;

    private final Simulation simulation;
    private final World world;

    private final int[] kind = new int[CAPACITY];
    private final float[] x = new float[CAPACITY];
    private final float[] y = new float[CAPACITY];
    private final float[] since = new float[CAPACITY];
    private final float[] until = new float[CAPACITY];
    private final float[] goX = new float[CAPACITY];
    private final float[] goY = new float[CAPACITY];
    private final boolean[] active = new boolean[CAPACITY];
    private final int[] held = new int[KINDS];

    private final float[] whirlUntil = new float[Forces.CAPACITY];
    private final float[] lastMixAt = new float[Mix.VALUES.length];
    private final int[] lastMixTile = new int[Mix.VALUES.length];

    private float now;
    private float tickIn;
    private int seenImpacts;
    private int mixes;
    private Mix lastMix;
    private int lastTile;

    Spells(Simulation simulation) {
        this.simulation = simulation;
        this.world = simulation.world();
        java.util.Arrays.fill(lastMixAt, -1000f);
    }

    // --------------------------------------------------------------- consultas

    public boolean isActive(int slot) {
        return active[slot];
    }

    /** O que há no lugar: o número de um {@link Kind}, {@link #FOG} ou {@link #IMMUNE}. */
    public int kindOf(int slot) {
        return kind[slot];
    }

    public float xOf(int slot) {
        return x[slot];
    }

    public float yOf(int slot) {
        return y[slot];
    }

    public float ageOf(int slot) {
        return now - since[slot];
    }

    public float secondsLeft(int slot) {
        return until[slot] - now;
    }

    public static int reachOf(int kind) {
        return kind == FOG ? FOG_REACH : kind == IMMUNE ? Kind.PESTE.reach : Kind.VALUES[kind].reach;
    }

    /** Quantas misturas já houve; a última está em {@link #lastMix()} e {@link #lastMixTile()}. */
    public int mixes() {
        return mixes;
    }

    public Mix lastMix() {
        return lastMix;
    }

    public int lastMixTile() {
        return lastTile;
    }

    /** O tornado deste lugar de {@link Forces} está levando fogo? */
    public boolean whirls(int force) {
        return now < whirlUntil[force];
    }

    public int count(Kind what) {
        return held[what.ordinal()];
    }

    private boolean covers(int slot, float atX, float atY) {
        float reach = reachOf(kind[slot]) + 0.5f;
        float dx = atX - x[slot];
        float dy = atY - y[slot];
        return dx * dx + dy * dy <= reach * reach;
    }

    private boolean under(int what, float atX, float atY) {
        if (held[what] == 0) {
            return false;
        }
        for (int i = 0; i < CAPACITY; i++) {
            if (active[i] && kind[i] == what && covers(i, atX, atY)) {
                return true;
            }
        }
        return false;
    }

    /** O escudo cobre este tile? */
    public boolean shields(int tile) {
        return held[Kind.ESCUDO.ordinal()] > 0
                && under(Kind.ESCUDO.ordinal(), tile % world.width() + 0.5f, tile / world.width() + 0.5f);
    }

    public boolean shields(Creature c) {
        return under(Kind.ESCUDO.ordinal(), c.x, c.y);
    }

    /** Na névoa e debaixo do escudo nada pega fogo. */
    boolean keepsFireOut(int tile) {
        if (held[Kind.ESCUDO.ordinal()] + held[FOG] == 0) {
            return false;
        }
        float atX = tile % world.width() + 0.5f;
        float atY = tile / world.width() + 0.5f;
        return under(Kind.ESCUDO.ordinal(), atX, atY) || under(FOG, atX, atY);
    }

    /** O sono segura esta pessoa no lugar? */
    public boolean sleeps(Creature c) {
        return under(Kind.SONO.ordinal(), c.x, c.y);
    }

    /** O passo de quem está no vigor. */
    float paceOf(Creature c) {
        return under(Kind.VIGOR.ordinal(), c.x, c.y) ? VIGOR_PACE : 1f;
    }

    // ------------------------------------------------------------------ soltar

    /**
     * @return quantas coisas mudaram (gente, casas ou tiles); para o que fica
     *         um tempo no lugar, 1 se coube e 0 se não: onde há imunidade a
     *         peste não pega, e o mundo aguenta {@link #CAPACITY} de uma vez
     */
    int cast(Kind what, int tileX, int tileY) {
        if (!world.inBounds(tileX, tileY)) {
            return 0;
        }
        float atX = tileX + 0.5f;
        float atY = tileY + 0.5f;
        if (what == Kind.PESTE && under(IMMUNE, atX, atY)) {
            return 0;
        }
        int done;
        switch (what) {
            case FARTURA:   done = plenty(tileX, tileY, what.reach); break;
            case BERCO:     done = cradle(atX, atY, what.reach); break;
            case PRIMAVERA: done = spring(tileX, tileY, what.reach); break;
            case MUTIRAO:   done = raise(tileX, tileY, what.reach); break;
            case SECA:      done = dry(tileX, tileY, what.reach, true); break;
            default:        done = 1; break;
        }
        if (what.seconds > 0f) {
            int slot = open(what.ordinal(), atX, atY, what.seconds);
            if (slot < 0) {
                return 0;
            }
            if (what == Kind.NEVASCA) {
                snow(slot);
            }
            done = Math.max(done, 1);
        }
        return done;
    }

    private int open(int what, float atX, float atY, float seconds) {
        for (int i = 0; i < CAPACITY; i++) {
            if (!active[i]) {
                active[i] = true;
                kind[i] = what;
                x[i] = atX;
                y[i] = atY;
                goX[i] = atX;
                goY[i] = atY;
                since[i] = now;
                until[i] = now + seconds;
                held[what]++;
                return i;
            }
        }
        return -1;
    }

    private void close(int slot) {
        active[slot] = false;
        held[kind[slot]]--;
    }

    // --------------------------------------------------------------- bênçãos

    private int plenty(int centerX, int centerY, int reach) {
        int filled = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(centerX + dx, centerY + dy)) {
                    continue;
                }
                int tile = world.index(centerX + dx, centerY + dy);
                simulation.foodMap().deposit(tile, simulation.foodMap().capacityAt(tile));
                simulation.flora().ripen(tile);
                simulation.works().ripen(tile);
                filled++;
            }
        }
        return filled;
    }

    private int cradle(float atX, float atY, int reach) {
        CreaturePool people = simulation.creatures();
        int blessed = 0;
        for (int i = 0; i < people.activeCount(); i++) {
            Creature c = people.activeAt(i);
            if ((c.x - atX) * (c.x - atX) + (c.y - atY) * (c.y - atY) <= reach * reach && c.health > 0f) {
                c.health = 1f;
                c.hunger = Math.min(c.hunger, 0.05f);
                if (c.isAdult(simulation.config())) {
                    c.reproductionCooldown = 0f;
                }
                blessed++;
            }
        }
        return blessed;
    }

    private int spring(int centerX, int centerY, int reach) {
        Rng rng = simulation.rng();
        int ashes = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                if (dx * dx + dy * dy <= reach * reach && world.inBounds(centerX + dx, centerY + dy)
                        && simulation.fire().ashAt(world.index(centerX + dx, centerY + dy)) > 0) {
                    ashes++;
                }
            }
        }
        boolean grove = ashes >= 3;
        int changed = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int tx = centerX + dx;
                int ty = centerY + dy;
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(tx, ty)) {
                    continue;
                }
                int tile = world.index(tx, ty);
                TileType type = world.tileAtUnsafe(tx, ty);
                boolean ash = simulation.fire().ashAt(tile) > 0;
                boolean free = simulation.villages().villageAt(tile) == Villages.NONE;
                simulation.fire().water(tile);
                simulation.climate().soak(tile);
                if (grove && ash && free && type.walkable() && type != TileType.BEACH && type != TileType.ROCK) {
                    // A mistura: onde havia cinza, mata adulta.
                    if (type != TileType.FOREST) {
                        simulation.changeGround(tile, TileType.FOREST);
                    }
                    simulation.fire().retile(tile);
                    simulation.flora().clear(tile);
                    simulation.flora().plant(tile, FloraMap.FULL);
                    changed++;
                    continue;
                }
                if (type == TileType.SNOW || type == TileType.TUNDRA || type == TileType.SAVANNA) {
                    simulation.changeGround(tile, TileType.GRASSLAND);
                    changed++;
                } else if (type == TileType.DESERT) {
                    simulation.changeGround(tile, TileType.SAVANNA);
                    changed++;
                } else if (type == TileType.GRASSLAND && free && rng.chance(0.12f)
                        && simulation.flora().plant(tile, rng.range(20, 50))) {
                    changed++;
                }
                simulation.foodMap().deposit(tile, simulation.foodMap().capacityAt(tile));
                simulation.flora().water(tile);
            }
        }
        if (grove && changed > 0) {
            mix(Mix.BOSQUE, world.index(centerX, centerY));
        }
        return Math.max(changed, 1);
    }

    private int raise(int centerX, int centerY, int reach) {
        Villages villages = simulation.villages();
        int raised = 0;
        for (int dy = -reach; dy <= reach && raised < MOST_HOUSES; dy++) {
            for (int dx = -reach; dx <= reach && raised < MOST_HOUSES; dx++) {
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(centerX + dx, centerY + dy)) {
                    continue;
                }
                int tile = world.index(centerX + dx, centerY + dy);
                if (villages.villageAt(tile) != Villages.NONE && villages.levelOf(tile) < Villages.BIG_HOUSE) {
                    villages.raiseHouse(tile);
                    raised++;
                }
            }
        }
        return raised;
    }

    // -------------------------------------------------------------- maldições

    private int dry(int centerX, int centerY, int reach, boolean ground) {
        Rng rng = simulation.rng();
        int dried = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int tx = centerX + dx;
                int ty = centerY + dy;
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(tx, ty)) {
                    continue;
                }
                int tile = world.index(tx, ty);
                simulation.foodMap().consume(tile, Float.MAX_VALUE);
                simulation.flora().pick(tile);
                simulation.works().wither(tile);
                if (!ground || simulation.villages().villageAt(tile) != Villages.NONE) {
                    continue;
                }
                TileType type = world.tileAtUnsafe(tx, ty);
                if (type == TileType.GRASSLAND) {
                    simulation.changeGround(tile, TileType.SAVANNA);
                    dried++;
                } else if (type == TileType.SAVANNA && rng.chance(0.6f)) {
                    simulation.changeGround(tile, TileType.DESERT);
                    dried++;
                }
            }
        }
        return Math.max(dried, 1);
    }

    private void snow(int slot) {
        int centerX = (int) x[slot];
        int centerY = (int) y[slot];
        int reach = Kind.NEVASCA.reach;
        int iced = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int tx = centerX + dx;
                int ty = centerY + dy;
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(tx, ty)) {
                    continue;
                }
                iced += simulation.monsters().ice(tx, ty, until[slot] - now + 25f) ? 1 : 0;
            }
        }
        if (iced >= 3) {
            mix(Mix.PONTE_DE_GELO, world.index(centerX, centerY));
        }
    }

    // ------------------------------------------------------------------ passo

    void step(float dt) {
        now += dt;
        tickIn -= dt;
        for (int i = 0; i < CAPACITY; i++) {
            if (active[i] && kind[i] == Kind.GAFANHOTOS.ordinal()) {
                float dx = goX[i] - x[i];
                float dy = goY[i] - y[i];
                float far = (float) Math.sqrt(dx * dx + dy * dy);
                if (far > 0.05f) {
                    float stride = Math.min(far, SWARM_PACE * dt);
                    x[i] += dx / far * stride;
                    y[i] += dy / far * stride;
                }
            }
        }
        if (tickIn > 0f) {
            return;
        }
        tickIn += TICK;
        for (int i = 0; i < CAPACITY; i++) {
            if (!active[i]) {
                continue;
            }
            if (now >= until[i]) {
                close(i);
                continue;
            }
            if (kind[i] == Kind.PESTE.ordinal()) {
                harm(i, simulation.creatures(), PLAGUE_PER_SECOND * TICK, Creature.CAUSE_PLAGUE, false);
            } else if (kind[i] == Kind.GRANIZO.ordinal()) {
                hail(i);
            } else if (kind[i] == Kind.SECA.ordinal()) {
                dry((int) x[i], (int) y[i], Kind.SECA.reach, false);
            } else if (kind[i] == Kind.GAFANHOTOS.ordinal()) {
                swarm(i);
            } else if (kind[i] == Kind.NEVASCA.ordinal()) {
                blizzard(i);
            } else if (kind[i] == FOG) {
                mist(i);
            }
        }
        meetForces();
    }

    private void harm(int slot, CreaturePool pool, float damage, String cause, boolean shielded) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if (covers(slot, c.x, c.y) && !(shielded && shields(c))) {
                simulation.hurt(c, damage, cause);
            }
        }
    }

    private void hail(int slot) {
        harm(slot, simulation.creatures(), HAIL_PER_SECOND * TICK, Creature.CAUSE_HAIL, true);
        harm(slot, simulation.wildlife().animals(), HAIL_PER_SECOND * TICK, Creature.CAUSE_HAIL, true);
        Rng rng = simulation.rng();
        int reach = Kind.GRANIZO.reach;
        for (int n = 0; n < 12; n++) {
            int tx = (int) x[slot] + rng.nextInt(2 * reach + 1) - reach;
            int ty = (int) y[slot] + rng.nextInt(2 * reach + 1) - reach;
            if (!world.inBounds(tx, ty) || !covers(slot, tx + 0.5f, ty + 0.5f) || shields(world.index(tx, ty))) {
                continue;
            }
            int tile = world.index(tx, ty);
            simulation.fire().water(tile);
            simulation.flora().pick(tile);
            simulation.works().wither(tile);
            simulation.foodMap().consume(tile, 0.5f);
        }
    }

    private void swarm(int slot) {
        Rng rng = simulation.rng();
        int reach = Kind.GAFANHOTOS.reach;
        int centerX = (int) x[slot];
        int centerY = (int) y[slot];
        boolean fire = false;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                if (dx * dx + dy * dy > reach * reach || !world.inBounds(centerX + dx, centerY + dy)) {
                    continue;
                }
                int tile = world.index(centerX + dx, centerY + dy);
                fire |= simulation.fire().isBurning(tile);
                simulation.foodMap().consume(tile, 0.35f);
                simulation.flora().pick(tile);
                simulation.works().wither(tile);
            }
        }
        if (fire) {
            roast(slot);
            return;
        }
        // De vez em quando escolhe, entre uns lugares em volta, o de mais comida.
        if (rng.chance(0.3f) || Math.abs(goX[slot] - x[slot]) + Math.abs(goY[slot] - y[slot]) < 0.5f) {
            float best = -1f;
            for (int n = 0; n < 8; n++) {
                int tx = centerX + rng.nextInt(17) - 8;
                int ty = centerY + rng.nextInt(17) - 8;
                if (!world.inBounds(tx, ty)) {
                    continue;
                }
                int tile = world.index(tx, ty);
                float food = simulation.foodMap().amountAt(tile) + (simulation.works().isRipe(tile) ? 3f : 0f);
                if (food > best) {
                    best = food;
                    goX[slot] = tx + 0.5f;
                    goY[slot] = ty + 0.5f;
                }
            }
        }
    }

    /** O jogador acendeu fogo aqui: se os gafanhotos estão em cima, assam. */
    void burnAt(float atX, float atY) {
        if (held[Kind.GAFANHOTOS.ordinal()] == 0) {
            return;
        }
        for (int i = 0; i < CAPACITY; i++) {
            if (active[i] && kind[i] == Kind.GAFANHOTOS.ordinal() && covers(i, atX, atY)) {
                roast(i);
            }
        }
    }

    private void roast(int slot) {
        int reach = Kind.GAFANHOTOS.reach + 1;
        CreaturePool people = simulation.creatures();
        for (int i = 0; i < people.activeCount(); i++) {
            Creature c = people.activeAt(i);
            if (Math.abs(c.x - x[slot]) <= reach + 4 && Math.abs(c.y - y[slot]) <= reach + 4) {
                c.hunger = Math.min(c.hunger, 0.1f);
            }
        }
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int tx = (int) x[slot] + dx;
                int ty = (int) y[slot] + dy;
                if (world.inBounds(tx, ty)) {
                    int tile = world.index(tx, ty);
                    simulation.foodMap().deposit(tile, simulation.foodMap().capacityAt(tile));
                }
            }
        }
        mix(Mix.ASSADO, world.index((int) x[slot], (int) y[slot]));
        close(slot);
    }

    private void blizzard(int slot) {
        Rng rng = simulation.rng();
        int reach = Kind.NEVASCA.reach;
        for (int n = 0; n < 24; n++) {
            int tx = (int) x[slot] + rng.nextInt(2 * reach + 1) - reach;
            int ty = (int) y[slot] + rng.nextInt(2 * reach + 1) - reach;
            if (world.inBounds(tx, ty) && covers(slot, tx + 0.5f, ty + 0.5f)) {
                int tile = world.index(tx, ty);
                simulation.fire().water(tile);
                if (world.tileAtUnsafe(tx, ty).walkable()) {
                    simulation.climate().freeze(tile);
                }
            }
        }
    }

    private void mist(int slot) {
        Rng rng = simulation.rng();
        for (int n = 0; n < 30; n++) {
            int tx = (int) x[slot] + rng.nextInt(2 * FOG_REACH + 1) - FOG_REACH;
            int ty = (int) y[slot] + rng.nextInt(2 * FOG_REACH + 1) - FOG_REACH;
            if (world.inBounds(tx, ty) && covers(slot, tx + 0.5f, ty + 0.5f)) {
                int tile = world.index(tx, ty);
                simulation.fire().water(tile);
                simulation.flora().water(tile);
                simulation.works().water(tile);
                simulation.foodMap().deposit(tile, 0.4f);
            }
        }
    }

    // --------------------------------------------------------------- misturas

    /** A chuva do jogador caiu aqui: se apagou fogo ou molhou lava, sobe a névoa. */
    void rainedOn(int centerX, int centerY, int hot) {
        if (hot > 0 && mix(Mix.NEVOA, world.index(centerX, centerY))) {
            open(FOG, centerX + 0.5f, centerY + 0.5f, FOG_SECONDS);
        }
    }

    /** O raio do jogador caiu aqui. */
    void struck(int tileX, int tileY) {
        burnAt(tileX + 0.5f, tileY + 0.5f);
        TileType type = world.tileAtUnsafe(tileX, tileY);
        if ((type == TileType.BEACH || type == TileType.DESERT)
                && simulation.villages().villageAt(world.index(tileX, tileY)) == Villages.NONE) {
            Rng rng = simulation.rng();
            simulation.flora().leaveOre(world.index(tileX, tileY));
            for (int n = 0; n < 2; n++) {
                int tx = tileX + rng.nextInt(3) - 1;
                int ty = tileY + rng.nextInt(3) - 1;
                if (world.inBounds(tx, ty) && world.tileAtUnsafe(tx, ty) == type) {
                    simulation.flora().leaveOre(world.index(tx, ty));
                }
            }
            mix(Mix.MINERIO, world.index(tileX, tileY));
        }
        if (simulation.monsters().shatter(tileX + 0.5f, tileY + 0.5f)) {
            mix(Mix.PEDREIRA, world.index(tileX, tileY));
        }
    }

    private void meetForces() {
        Forces forces = simulation.forces();
        if (forces.impacts() != seenImpacts) {
            seenImpacts = forces.impacts();
            int tile = forces.lastImpact();
            if (tile >= 0 && world.tileAtUnsafe(tile % world.width(), tile / world.width()).isWater()
                    && simulation.monsters().wave(tile % world.width(), tile / world.width(), WAVE_REACH, WAVE_SECONDS) > 0) {
                mix(Mix.ONDA, tile);
            }
        }
        for (int f = 0; f < Forces.CAPACITY; f++) {
            if (!forces.isActive(f)) {
                continue;
            }
            int tx = (int) forces.xOf(f);
            int ty = (int) forces.yOf(f);
            if (!world.inBounds(tx, ty)) {
                continue;
            }
            int tile = world.index(tx, ty);
            if (forces.kindOf(f) == Forces.Kind.TORNADO) {
                whirl(f, tx, ty, tile);
            } else if (forces.kindOf(f) == Forces.Kind.HEALING_RAIN && held[Kind.PESTE.ordinal()] > 0) {
                for (int i = 0; i < CAPACITY; i++) {
                    if (active[i] && kind[i] == Kind.PESTE.ordinal()
                            && Math.abs(x[i] - forces.xOf(f)) + Math.abs(y[i] - forces.yOf(f)) <= 2 * Kind.PESTE.reach) {
                        float atX = x[i];
                        float atY = y[i];
                        close(i);
                        cradle(atX, atY, Kind.PESTE.reach + 1);
                        open(IMMUNE, atX, atY, IMMUNE_SECONDS);
                        mix(Mix.IMUNIDADE, world.index((int) atX, (int) atY));
                    }
                }
            }
        }
    }

    private void whirl(int force, int tx, int ty, int tile) {
        Rng rng = simulation.rng();
        TileType under = world.tileAtUnsafe(tx, ty);
        if (under.isWater() && under != TileType.RIVER) {
            if (mix(Mix.TROMBA, tile)) {
                fishRain(tx, ty);
            }
            return;
        }
        if (now < whirlUntil[force]) {
            simulation.fire().ignite(tile, Chronicle.Cause.PLAYER);
            int nx = tx + rng.nextInt(3) - 1;
            int ny = ty + rng.nextInt(3) - 1;
            if (world.inBounds(nx, ny)) {
                simulation.fire().ignite(world.index(nx, ny), Chronicle.Cause.PLAYER);
            }
            return;
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (world.inBounds(tx + dx, ty + dy) && simulation.fire().isBurning(world.index(tx + dx, ty + dy))) {
                    whirlUntil[force] = now + WHIRL_SECONDS;
                    mix(Mix.REDEMOINHO, tile);
                    return;
                }
            }
        }
    }

    private void fishRain(int centerX, int centerY) {
        int reach = 8;
        CreaturePool people = simulation.creatures();
        for (int i = 0; i < people.activeCount(); i++) {
            Creature c = people.activeAt(i);
            if (Math.abs(c.x - centerX) <= reach && Math.abs(c.y - centerY) <= reach) {
                c.hunger = Math.min(c.hunger, 0.05f);
            }
        }
        Rng rng = simulation.rng();
        for (int n = 0; n < 60; n++) {
            int tx = centerX + rng.nextInt(2 * reach + 1) - reach;
            int ty = centerY + rng.nextInt(2 * reach + 1) - reach;
            if (!world.inBounds(tx, ty)) {
                continue;
            }
            int tile = world.index(tx, ty);
            if (world.tileAtUnsafe(tx, ty).isLand()) {
                simulation.foodMap().deposit(tile, simulation.foodMap().capacityAt(tile));
            } else if (n < 4 && world.tileAtUnsafe(tx, ty) != TileType.RIVER) {
                simulation.wildlife().create(Species.FISH, tx, ty);
            }
        }
    }

    /** @return se contou: a mesma mistura, perto e há pouco, não conta de novo */
    private boolean mix(Mix which, int tile) {
        int m = which.ordinal();
        int was = lastMixTile[m];
        if (now - lastMixAt[m] < SAME_MIX
                && Math.abs(was % world.width() - tile % world.width()) + Math.abs(was / world.width() - tile / world.width()) < 14) {
            return false;
        }
        lastMixAt[m] = now;
        lastMixTile[m] = tile;
        lastMix = which;
        lastTile = tile;
        mixes++;
        Chronicle.Entry entry = simulation.chronicle().write(Chronicle.Kind.MIX, Chronicle.Cause.PLAYER, Chronicle.NONE, tile);
        entry.amount = m;
        entry.village = simulation.villages().nameSeedNear(tile % world.width() + 0.5f, tile / world.width() + 0.5f);
        return true;
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeFloat(now);
        out.writeFloat(tickIn);
        int count = 0;
        for (int i = 0; i < CAPACITY; i++) {
            count += active[i] ? 1 : 0;
        }
        out.writeByte(count);
        for (int i = 0; i < CAPACITY; i++) {
            if (active[i]) {
                out.writeByte(i); // a vaga também: quem reabre preenche as livres na mesma ordem
                out.writeByte(kind[i]);
                out.writeFloat(x[i]);
                out.writeFloat(y[i]);
                out.writeFloat(goX[i]);
                out.writeFloat(goY[i]);
                out.writeFloat(since[i]);
                out.writeFloat(until[i]);
            }
        }
        for (int f = 0; f < Forces.CAPACITY; f++) {
            out.writeFloat(whirlUntil[f]);
        }
        for (int m = 0; m < lastMixAt.length; m++) {
            out.writeFloat(lastMixAt[m]);
            out.writeInt(lastMixTile[m]);
        }
    }

    void readFrom(DataInput in) throws IOException {
        now = in.readFloat();
        tickIn = in.readFloat();
        // A conta dos impactos não vai no arquivo: ao abrir, as duas recomeçam juntas.
        seenImpacts = simulation.forces().impacts();
        int count = in.readUnsignedByte();
        if (count > CAPACITY) {
            throw new IOException("poderes demais no save: " + count);
        }
        int tiles = world.width() * world.height();
        for (int n = 0; n < count; n++) {
            int i = in.readUnsignedByte();
            if (i >= CAPACITY || active[i]) {
                throw new IOException("vaga de poder impossível no save: " + i);
            }
            kind[i] = in.readUnsignedByte();
            x[i] = in.readFloat();
            y[i] = in.readFloat();
            goX[i] = in.readFloat();
            goY[i] = in.readFloat();
            since[i] = in.readFloat();
            until[i] = in.readFloat();
            if (kind[i] >= KINDS || !(x[i] >= 0f && x[i] < world.width() && y[i] >= 0f && y[i] < world.height())) {
                throw new IOException("poder impossível no save");
            }
            active[i] = true;
            held[kind[i]]++;
        }
        for (int f = 0; f < Forces.CAPACITY; f++) {
            whirlUntil[f] = in.readFloat();
        }
        for (int m = 0; m < lastMixAt.length; m++) {
            lastMixAt[m] = in.readFloat();
            lastMixTile[m] = in.readInt();
            if (lastMixTile[m] < 0 || lastMixTile[m] >= tiles) {
                throw new IOException("mistura fora do mapa no save");
            }
        }
    }

    /** Um mundo de antes dos poderes: o relógio deles começa agora. */
    void startFrom(float seconds, int impacts) {
        now = seconds;
        seenImpacts = impacts;
        java.util.Arrays.fill(lastMixAt, seconds - 1000f);
    }
}
