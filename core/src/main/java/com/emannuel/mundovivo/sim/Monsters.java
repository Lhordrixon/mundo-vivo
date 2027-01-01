package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureGrid;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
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

/**
 * Os monstros e as lendárias: seis jeitos de agir que nenhum outro ser tem,
 * e três visitas raras que mudam o mundo em volta.
 *
 * <p>O corpo de cada um é uma {@link Creature} de espécie
 * {@link Species#MONSTER}, num pool só deles: a vida desce pela porta de
 * sempre e a morte acaba em {@code Simulation.die}. Quem é cada um, o que
 * faz agora e desde quando ficam aqui, por slot.
 */
public final class Monsters {

    /** Quem é. Novos só no fim: a posição vai no save. */
    public enum Kind {
        /** Gigante de pedra. De dia é rochedo; ao anoitecer acorda e derruba casas. */
        TROLHO(14f, 0.6f, 0.8f, 7f),
        /** Verme que anda por baixo da terra e sai do chão debaixo da presa. */
        MINHOCAO(8f, 1.5f, 0f, 6f),
        /** Carvão que anda: põe fogo onde pisa, e a chuva o apaga em pedra. */
        BRASIDO(6f, 0.62f, 0.5f, 6f),
        /** Fera do frio: gela a água para atravessar e gela quem chega perto. */
        GEADAO(9f, 0.62f, 0.1f, 0f),
        /** Árvore que anda: planta mata por onde passa e só bate em quem corta. */
        RAIZUDO(11f, 0.42f, 0.9f, 0f),
        /** Gosma que come o que acha e, morta, vira duas menores. */
        GOSMAO(3.5f, 0.5f, 0.4f, 3.5f),
        /** A dragoa da cinza: vem pelo céu e queima em linha. */
        CINZARRA(40f, 2.6f, 0f, 11f),
        /** A serpente do mar: onde sobe, a maré sobe junto. */
        MAREGAO(40f, 0.9f, 1.2f, 0f),
        /** O cervo-floresta: onde pisa, a terra sara. */
        GALHAFLOR(40f, 0.55f, 0f, 0f);

        public static final Kind[] VALUES = values();
        public static final int MONSTERS = 6;

        /** Quantas vezes a vida de uma pessoa. */
        final float toughness;
        /** Tiles por segundo. */
        final float pace;
        /** Dano por segundo em quem está ao alcance. */
        final float blow;
        /** De que distância a gente foge; zero, ninguém foge. */
        final float fear;

        Kind(float toughness, float pace, float blow, float fear) {
            this.toughness = toughness;
            this.pace = pace;
            this.blow = blow;
            this.fear = fear;
        }

        public boolean isLegend() {
            return ordinal() >= MONSTERS;
        }
    }

    /** O que faz agora. O mesmo número serve a todos; cada um usa os seus. */
    public static final int ROAMING = 0;
    /** O trolho de dia, e o minhocão por baixo da terra. */
    public static final int HIDDEN = 1;
    /** A lendária chegando. */
    public static final int ARRIVING = 2;
    /** A lendária indo embora. */
    public static final int LEAVING = 3;

    public static final int CAPACITY = 24;
    /** Tamanho da gosma inteira; a cada morte, um a menos. */
    public static final int WHOLE = 3;

    /** Quanto dura um gesto de agir, para quem desenha. */
    public static final float ACT_SECONDS = 0.6f;
    /** Quanto dura a entrada e a saída de uma lendária. */
    public static final float ENTRANCE_SECONDS = 3.5f;

    private static final float FIRST_MONSTER = 150f;
    private static final float NEXT_MONSTER = 240f;
    private static final float FIRST_LEGEND = 240f;
    private static final float NEXT_LEGEND = 540f;
    private static final int MOST_WILD = 1;
    private static final float LEGEND_STAY = 75f;
    /** Quanto um monstro fica no mundo, se ninguém o derruba antes. */
    private static final float MONSTER_STAY = 90f;
    private static final float GOING_SECONDS = 2f;
    /** Tempo acordado de um trolho que o jogador chamou de dia. */
    private static final float CALLED_AWAKE = 45f;
    private static final float AWAKE_LIGHT = 0.6f;
    private static final float OUT_SECONDS = 2.6f;
    private static final float UNDER_SECONDS = 5f;
    private static final float SWALLOW_TILES = 1.5f;
    private static final float REACH_TILES = 1.7f;
    private static final float FROST_TILES = 2.4f;
    private static final float ICE_SECONDS = 55f;
    private static final float TIDE_SECONDS = 40f;
    private static final int TIDE_TILES = 7;
    /** Até onde a maré vai: uma praia inteira, não o continente. */
    private static final int TIDE_MOST = 150;
    private static final int BLOOM_TILES = 5;
    private static final float BREATH_SECONDS = 3.2f;
    private static final float SMASH_SECONDS = 2.2f;
    /** Quanto cada pessoa adulta ao alcance fere por segundo; soldado, o dobro. */
    private static final float DEFENSE_PER_SECOND = 0.06f;
    private static final int THAWS = 512;

    private final Simulation simulation;
    private final World world;
    private final CreaturePool pool;

    private final Kind[] kind = new Kind[CAPACITY];
    private final int[] size = new int[CAPACITY];
    private final int[] mode = new int[CAPACITY];
    private final float[] modeSince = new float[CAPACITY];
    private final float[] targetX = new float[CAPACITY];
    private final float[] targetY = new float[CAPACITY];
    private final float[] thinkAt = new float[CAPACITY];
    private final float[] actedAt = new float[CAPACITY];
    private final float[] until = new float[CAPACITY];
    private final int[] lastTile = new int[CAPACITY];
    private final boolean[] called = new boolean[CAPACITY];

    /** O chão que volta a ser o que era: o gelo que derrete e a maré que desce. */
    private final int[] thawTile = new int[THAWS];
    private final byte[] thawType = new byte[THAWS];
    private final float[] thawAt = new float[THAWS];
    private int thaws;

    public static final int REMEMBERED = 64;
    private final int[] changed = new int[REMEMBERED];
    private int changes;

    private float nextMonster = FIRST_MONSTER;
    private float nextLegend = FIRST_LEGEND;
    private float now;
    private float awayX;
    private float awayY;
    private int frosts;
    private int arrivals;
    private int lastArrival = -1;

    Monsters(Simulation simulation) {
        this(simulation, new CreaturePool(CAPACITY));
    }

    private Monsters(Simulation simulation, CreaturePool pool) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.pool = pool;
        java.util.Arrays.fill(kind, Kind.TROLHO);
    }

    // ------------------------------------------------------------ quem olha

    public CreaturePool pool() {
        return pool;
    }

    public Kind kindOf(Creature c) {
        return kind[c.slot()];
    }

    /** A gosma: de {@link #WHOLE} a 1. Os outros, sempre {@link #WHOLE}. */
    public int sizeOf(Creature c) {
        return size[c.slot()];
    }

    public int modeOf(Creature c) {
        return mode[c.slot()];
    }

    /** Há quantos segundos está neste modo. */
    public float inMode(Creature c) {
        return simulation.elapsedSeconds() - modeSince[c.slot()];
    }

    /** Há quantos segundos bateu, soprou, quebrou ou saiu do chão. */
    public float sinceAct(Creature c) {
        return simulation.elapsedSeconds() - actedAt[c.slot()];
    }

    public int count(Kind wanted) {
        int count = 0;
        for (int i = 0; i < pool.activeCount(); i++) {
            count += kind[pool.activeAt(i).slot()] == wanted ? 1 : 0;
        }
        return count;
    }

    /** Quantas chegadas já houve, e o slot da última: quem desenha faz a entrada. */
    public int arrivals() {
        return arrivals;
    }

    public int lastArrival() {
        return lastArrival;
    }

    /** O monstro mais perto do ponto, ou {@code null}. */
    public Creature nearest(float x, float y, float tiles) {
        Creature best = null;
        float nearest = tiles * tiles;
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            float d = (c.x - x) * (c.x - x) + (c.y - y) * (c.y - y);
            if (d < nearest) {
                nearest = d;
                best = c;
            }
        }
        return best;
    }

    // ------------------------------------------------------------- chegadas

    /** Põe um no mundo, ali ou no lugar mais perto em que ele vive. @return quem veio, ou {@code null} */
    Creature summon(Kind what, int x, int y, boolean player) {
        if (!world.inBounds(x, y) || pool.isFull()) {
            return null;
        }
        if (what.isLegend() && legend() != null) {
            return null;
        }
        float atX = x + 0.5f;
        float atY = y + 0.5f;
        if (what == Kind.CINZARRA) {
            // Vem de fora: da beira mais perto, à mesma altura.
            atX = x < world.width() / 2 ? 0.5f : world.width() - 0.5f;
        } else {
            int tile = placeFor(what, x, y);
            if (tile < 0) {
                return null;
            }
            atX = tile % world.width() + 0.5f;
            atY = tile / world.width() + 0.5f;
        }
        Creature c = add(what, atX, atY, WHOLE);
        int slot = c.slot();
        called[slot] = player;
        targetX[slot] = x + 0.5f;
        targetY[slot] = y + 0.5f;
        if (what.isLegend()) {
            mode[slot] = ARRIVING;
            until[slot] = now + LEGEND_STAY;
        } else if (what == Kind.MINHOCAO) {
            mode[slot] = HIDDEN;
            thinkAt[slot] = now + 1.5f;
        } else if (what == Kind.TROLHO) {
            until[slot] = player ? now + CALLED_AWAKE : 0f;
        }
        Chronicle.Entry entry = simulation.chronicle().write(Chronicle.Kind.MONSTER_CAME,
                player ? Chronicle.Cause.PLAYER : Chronicle.Cause.UNKNOWN, Chronicle.NONE, tileOf(c));
        entry.amount = what.ordinal();
        entry.village = simulation.villages().nameSeedNear(c.x, c.y);
        arrivals++;
        lastArrival = slot;
        return c;
    }

    private Creature add(Kind what, float x, float y, int howBig) {
        Creature c = pool.spawn(x, y, 0f, 0f);
        c.species = Species.MONSTER;
        c.age = simulation.config().adultAgeSeconds;
        int slot = c.slot();
        kind[slot] = what;
        size[slot] = howBig;
        mode[slot] = ROAMING;
        modeSince[slot] = now;
        targetX[slot] = x;
        targetY[slot] = y;
        thinkAt[slot] = 0f;
        actedAt[slot] = -100f;
        until[slot] = 0f;
        lastTile[slot] = -1;
        called[slot] = false;
        frosts += what == Kind.GEADAO ? 1 : 0;
        return c;
    }

    /** O tile mais perto de (x, y) em que ele pode estar, ou -1. */
    private int placeFor(Kind what, int x, int y) {
        for (int reach = 0; reach <= 40; reach++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) == reach && world.inBounds(x + dx, y + dy)
                            && passes(what, world.tileAtUnsafe(x + dx, y + dy))
                            && (what != Kind.MAREGAO || isOpenSea(x + dx, y + dy))) {
                        return world.index(x + dx, y + dy);
                    }
                }
            }
        }
        return -1;
    }

    private boolean isOpenSea(int x, int y) {
        return world.inBounds(x - 1, y) && world.inBounds(x + 1, y) && world.isWater(x - 1, y) && world.isWater(x + 1, y);
    }

    /** O chão em que cada um anda. */
    static boolean passes(Kind what, TileType type) {
        switch (what) {
            case CINZARRA: return true;
            case MAREGAO:  return type == TileType.OCEAN || type == TileType.DEEP_OCEAN || type == TileType.SHALLOW_WATER;
            case MINHOCAO: return !type.isWater() && type != TileType.LAVA;
            case GEADAO:   return type != TileType.LAVA && type != TileType.MOUNTAIN && type != TileType.SNOW_PEAK
                    && type != TileType.RIVER && type != TileType.DAM;
            default:       return type.walkable() && type != TileType.RIVER && type != TileType.DAM;
        }
    }

    /** A natureza manda os dela: um monstro de tempo em tempo, uma lendária de raro em raro. */
    private void arrive() {
        if (!simulation.laws().isOn(Laws.Law.DISASTERS)) {
            return;
        }
        Rng rng = simulation.rng();
        if (now >= nextMonster) {
            nextMonster = now + NEXT_MONSTER;
            if (wild() < MOST_WILD) {
                // Primeiro os que ainda não vieram: em poucos minutos, o mundo viu todos.
                Kind what = Kind.VALUES[rng.nextInt(Kind.MONSTERS)];
                for (int i = 0; i < Kind.MONSTERS && count(what) > 0; i++) {
                    what = Kind.VALUES[(what.ordinal() + 1) % Kind.MONSTERS];
                }
                int tile = homeOf(what, rng);
                if (tile >= 0) {
                    summon(what, tile % world.width(), tile / world.width(), false);
                }
            }
        }
        if (now >= nextLegend) {
            nextLegend = now + NEXT_LEGEND;
            Kind what = Kind.VALUES[Kind.MONSTERS + rng.nextInt(Kind.VALUES.length - Kind.MONSTERS)];
            int tile = homeOf(what, rng);
            if (tile >= 0) {
                summon(what, tile % world.width(), tile / world.width(), false);
            }
        }
    }

    private int wild() {
        int count = 0;
        for (int i = 0; i < pool.activeCount(); i++) {
            int slot = pool.activeAt(i).slot();
            count += !kind[slot].isLegend() && !called[slot] && size[slot] == WHOLE ? 1 : 0;
        }
        return count;
    }

    /** Um lugar do mundo com a cara dele: a serra para o trolho, a mata para o raizudo, perto de gente para quase todos. */
    private int homeOf(Kind what, Rng rng) {
        int best = -1;
        int bestScore = -1;
        for (int attempt = 0; attempt < 60; attempt++) {
            int x = rng.nextInt(world.width());
            int y = rng.nextInt(world.height());
            TileType type = world.tileAtUnsafe(x, y);
            if (!passes(what, type) || what == Kind.MAREGAO && !isOpenSea(x, y)) {
                continue;
            }
            int score = 1;
            switch (what) {
                case TROLHO:   score += type == TileType.ROCK ? 6 : type == TileType.TUNDRA ? 2 : 0; break;
                case BRASIDO:  score += type == TileType.DESERT || type == TileType.ROCK ? 5 : type == TileType.SAVANNA ? 3 : 0; break;
                case GEADAO:   score += type == TileType.SNOW ? 6 : type == TileType.TUNDRA || type == TileType.TAIGA ? 4 : 0; break;
                case RAIZUDO:  score += type == TileType.FOREST || type == TileType.JUNGLE ? 5 : type == TileType.TAIGA ? 3 : 0; break;
                case GOSMAO:   score += type == TileType.SWAMP ? 6 : type == TileType.JUNGLE ? 3 : 0; break;
                case MAREGAO:  score += type == TileType.OCEAN ? 3 : 0; break;
                case GALHAFLOR: score += type == TileType.GRASSLAND || type == TileType.FOREST ? 4 : 0; break;
                default:       break;
            }
            // Longe de tudo ninguém vê: conta mais o lugar a um passeio de uma vila.
            int village = nearestVillage(x + 0.5f, y + 0.5f);
            if (village != Villages.NONE) {
                float distance = (float) Math.sqrt(simulation.villages().squaredDistance(village, x + 0.5f, y + 0.5f));
                score += distance > 8f && distance < 26f ? 5 : distance <= 8f ? 1 : 0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = world.index(x, y);
            }
        }
        return best;
    }

    // ----------------------------------------------------------------- passo

    void step(float dt) {
        now = simulation.elapsedSeconds();
        thaw();
        arrive();
        // De trás para frente: quem morre dá o lugar ao último, e a gosma partida entra no fim.
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            stepOne(pool.activeAt(i), dt);
        }
    }

    private void stepOne(Creature c, float dt) {
        int slot = c.slot();
        Kind what = kind[slot];
        int tile = tileOf(c);
        TileType ground = world.tileAtUnsafe(c.tileX(), c.tileY());

        sufferTheWorld(c, what, tile, ground, dt);
        if (!pool.isAlive(slot) || pool.bySlot(slot) != c || c.health <= 0f) {
            return;
        }
        if (!what.isLegend()) {
            // Monstro não fica para sempre: cansa, afunda no chão e some.
            c.age += dt;
            if (mode[slot] == LEAVING) {
                if (now - modeSince[slot] >= GOING_SECONDS) {
                    depart(c);
                }
                return;
            }
            if (c.age - simulation.config().adultAgeSeconds >= MONSTER_STAY) {
                enter(slot, LEAVING);
                return;
            }
        }
        switch (what) {
            case TROLHO:    stepTrolho(c, slot, dt); break;
            case MINHOCAO:  stepWorm(c, slot, dt); break;
            case BRASIDO:   stepEmber(c, slot, dt); break;
            case GEADAO:    stepFrost(c, slot, dt); break;
            case RAIZUDO:   stepRoot(c, slot, dt); break;
            case GOSMAO:    stepSlime(c, slot, dt); break;
            case CINZARRA:  stepDragon(c, slot, dt); break;
            case MAREGAO:   stepSerpent(c, slot, dt); break;
            default:        stepStag(c, slot, dt); break;
        }
    }

    /** O que o mundo faz a ele: o fogo, a chuva, a lava, e a gente que se defende. */
    private void sufferTheWorld(Creature c, Kind what, int tile, TileType ground, float dt) {
        int slot = c.slot();
        if (what == Kind.CINZARRA || what == Kind.MINHOCAO && mode[slot] == HIDDEN) {
            return;
        }
        boolean burning = simulation.fire().isBurning(tile);
        if (burning && what != Kind.BRASIDO) {
            wound(c, (what == Kind.RAIZUDO || what == Kind.GEADAO ? 2.5f : 0.5f) * dt, Creature.CAUSE_FIRE);
        }
        if (ground == TileType.LAVA && what != Kind.BRASIDO) {
            wound(c, Forces.LAVA_DAMAGE * dt, Creature.CAUSE_LAVA);
        }
        if (what == Kind.BRASIDO && (simulation.climate().isUnderCloud(c.tileX(), c.tileY()) || ground.isWater())) {
            wound(c, 1.6f * dt, Creature.CAUSE_HAZARDOUS_TERRAIN);
        }
        if (c.health <= 0f || what.isLegend() || what == Kind.TROLHO && mode[slot] == HIDDEN) {
            return;
        }
        // Gente adulta ao alcance bate de volta; o soldado, em dobro.
        float blows = 0f;
        CreatureGrid grid = simulation.grid();
        CreaturePool people = simulation.creatures();
        int column = grid.columnOf(c.x);
        int row = grid.rowOf(c.y);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (!grid.holds(column + dx, row + dy)) {
                    continue;
                }
                for (int other = grid.firstIn(column + dx, row + dy); other != CreatureGrid.NONE; other = grid.after(other)) {
                    Creature person = people.bySlot(other);
                    if (person.isAdult(simulation.config()) && person.distanceTo(c) <= REACH_TILES
                            && (person.soldier || what.fear == 0f)) {
                        blows += (person.soldier ? 2f : 1f) * person.species.striking * (person.hasIron() ? 1.5f : 1f);
                    }
                }
            }
        }
        if (blows > 0f && what != Kind.RAIZUDO && what != Kind.GEADAO) {
            wound(c, blows * DEFENSE_PER_SECOND * dt, Creature.CAUSE_COMBAT);
        }
    }

    /** Toda ferida num monstro passa por aqui: a casca dele divide o golpe. */
    void wound(Creature c, float amount, String cause) {
        Kind what = kind[c.slot()];
        float shell = what == Kind.TROLHO && mode[c.slot()] == HIDDEN ? 6f : 1f;
        simulation.hurt(c, amount / (what.toughness * shell) * (WHOLE / (float) size[c.slot()]), cause);
    }

    /** O raio, o meteoro, a mão do jogador: fere os que estão em volta do ponto. @return quantos sentiram */
    int strike(float x, float y, float tiles, float amount, String cause) {
        int hits = 0;
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if (kind[c.slot()] == Kind.MINHOCAO && mode[c.slot()] == HIDDEN) {
                continue;
            }
            float dx = c.x - x;
            float dy = c.y - y;
            if (dx * dx + dy * dy <= tiles * tiles) {
                wound(c, amount, cause);
                hits++;
            }
        }
        return hits;
    }

    /** A chuva do jogador: apaga o brasido que estiver debaixo dela. */
    void douse(float x, float y, float tiles) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if (kind[c.slot()] == Kind.BRASIDO && (c.x - x) * (c.x - x) + (c.y - y) * (c.y - y) <= tiles * tiles) {
                wound(c, kind[c.slot()].toughness, Creature.CAUSE_HAZARDOUS_TERRAIN);
            }
        }
    }

    /** A borracha do jogador: some sem deixar nada. @return quantos tirou */
    int removeAround(float x, float y, float tiles) {
        int removed = 0;
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if ((c.x - x) * (c.x - x) + (c.y - y) * (c.y - y) <= tiles * tiles) {
                size[c.slot()] = 1; // a gosma apagada não se parte
                simulation.hurt(c, 2f, Creature.CAUSE_PLAYER);
                removed++;
            }
        }
        return removed;
    }

    /** Tira do mundo um monstro morto. Só {@code Simulation.die} chama. */
    void bury(Creature c, Chronicle.Cause cause) {
        int slot = c.slot();
        Kind what = kind[slot];
        int howBig = size[slot];
        float x = c.x;
        float y = c.y;
        int tile = tileOf(c);
        frosts -= what == Kind.GEADAO ? 1 : 0;
        if (what == Kind.MAREGAO) {
            ebb();
        }
        pool.despawn(c);
        if (what == Kind.GOSMAO && howBig > 1) {
            for (int side = -1; side <= 1 && !pool.isFull(); side += 2) {
                float nx = x + side * 0.7f;
                boolean fits = world.inBounds((int) nx, (int) y) && passes(what, world.tileAtUnsafe((int) nx, (int) y));
                Creature half = add(what, fits ? nx : x, y, howBig - 1);
                thinkAt[half.slot()] = now + 0.6f;
                targetX[half.slot()] = half.x + side * 3f;
                targetY[half.slot()] = half.y;
            }
            return;
        }
        if (what == Kind.BRASIDO && world.tileAtUnsafe(tile % world.width(), tile / world.width()).walkable()
                && simulation.villages().villageAt(tile) == Villages.NONE) {
            change(tile, TileType.ROCK);
        }
        if (what == Kind.RAIZUDO) {
            plantAround(tile, 2, 1f);
        }
        if (what != Kind.GOSMAO || cause != Chronicle.Cause.PLAYER || howBig == WHOLE) {
            Chronicle.Entry entry = simulation.chronicle().write(Chronicle.Kind.MONSTER_FELL, cause, Chronicle.NONE, tile);
            entry.amount = what.ordinal();
            entry.village = simulation.villages().nameSeedNear(x, y);
        }
    }

    /** A lendária vai embora viva. */
    private void depart(Creature c) {
        int slot = c.slot();
        Chronicle.Entry entry = simulation.chronicle().write(Chronicle.Kind.MONSTER_LEFT, Chronicle.Cause.UNKNOWN,
                Chronicle.NONE, tileOf(c));
        entry.amount = kind[slot].ordinal();
        entry.village = simulation.villages().nameSeedNear(c.x, c.y);
        if (kind[slot] == Kind.MAREGAO) {
            ebb();
        }
        frosts -= kind[slot] == Kind.GEADAO ? 1 : 0;
        pool.despawn(c);
    }

    // ---------------------------------------------------------- cada monstro

    private void stepTrolho(Creature c, int slot, float dt) {
        boolean awake = simulation.climate().daylight() < AWAKE_LIGHT || now < until[slot];
        if (!awake) {
            enter(slot, HIDDEN);
            return;
        }
        enter(slot, ROAMING);
        if (now >= thinkAt[slot]) {
            thinkAt[slot] = now + 2f;
            int village = nearestVillage(c.x, c.y);
            if (village != Villages.NONE) {
                int house = houseNear(village, c);
                targetX[slot] = house % world.width() + 0.5f;
                targetY[slot] = house / world.width() + 0.5f;
            } else {
                wanderTarget(c, slot, 14);
            }
        }
        walk(c, slot, kind[slot].pace, dt);
        if (now - actedAt[slot] >= SMASH_SECONDS && smash(c)) {
            actedAt[slot] = now;
        }
        blow(c, kind[slot], REACH_TILES, dt);
    }

    /** Derruba uma casa das que estão em volta. */
    private boolean smash(Creature c) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = c.tileX() + dx;
                int y = c.tileY() + dy;
                if (world.inBounds(x, y) && simulation.villages().villageAt(world.index(x, y)) != Villages.NONE
                        && !simulation.spells().shields(world.index(x, y))
                        && simulation.villages().destroyHouse(world.index(x, y), Chronicle.Cause.MONSTER)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void stepWorm(Creature c, int slot, float dt) {
        if (mode[slot] != HIDDEN) {
            if (now - modeSince[slot] >= OUT_SECONDS) {
                enter(slot, HIDDEN);
                thinkAt[slot] = now + UNDER_SECONDS;
                wanderTarget(c, slot, 10);
            }
            return;
        }
        if (isHushed(c)) {
            return;
        }
        Creature prey = now >= thinkAt[slot] ? nearestPrey(c, 16f) : null;
        if (prey != null) {
            targetX[slot] = prey.x;
            targetY[slot] = prey.y;
            if (prey.distanceTo(c) <= 0.9f) {
                enter(slot, ROAMING);
                actedAt[slot] = now;
                swallow(c);
                return;
            }
        } else if (reached(c, slot)) {
            wanderTarget(c, slot, 12);
        }
        walk(c, slot, kind[slot].pace, dt);
        int tile = tileOf(c);
        if (tile != lastTile[slot]) {
            lastTile[slot] = tile;
            simulation.trails().clear(tile);
        }
    }

    /**
     * O verme que já estava ali quando a terra tremeu fica quieto no fundo até a brasa apagar: um
     * susto de cada vez. O que o jogador chama depois do golpe vem como sempre.
     */
    public boolean isHushed(Creature c) {
        return kind[c.slot()] == Kind.MINHOCAO && mode[c.slot()] == HIDDEN
                && simulation.forces().sinceStrike(c.x, c.y) > 0f
                && c.age - simulation.config().adultAgeSeconds > simulation.forces().sinceStrike(c.x, c.y);
    }

    /** Sai do chão: quem estava em cima vai junto, e o lugar fica revirado. */
    private void swallow(Creature c) {
        int tile = tileOf(c);
        simulation.flora().clear(tile);
        simulation.foodMap().consume(tile, Float.MAX_VALUE);
        CreaturePool people = simulation.creatures();
        for (int i = people.activeCount() - 1; i >= 0; i--) {
            Creature person = people.activeAt(i);
            float distance = person.distanceTo(c);
            if (distance <= SWALLOW_TILES) {
                // Quem estava bem em cima vai inteiro; quem estava ao lado sai ferido.
                simulation.hurt(person, distance <= 0.9f ? 2f : 0.5f / person.species.toughness, Creature.CAUSE_MONSTER);
            }
        }
        CreaturePool animals = simulation.wildlife().animals();
        for (int i = animals.activeCount() - 1; i >= 0; i--) {
            Creature animal = animals.activeAt(i);
            if (animal.distanceTo(c) <= SWALLOW_TILES && !Wildlife.isAloft(animal)) {
                simulation.hurt(animal, 2f, Creature.CAUSE_MONSTER);
            }
        }
    }

    private void stepEmber(Creature c, int slot, float dt) {
        if (now >= thinkAt[slot] || reached(c, slot)) {
            thinkAt[slot] = now + 6f;
            int village = nearestVillage(c.x, c.y);
            if (village != Villages.NONE && simulation.villages().squaredDistance(village, c.x, c.y) < 30f * 30f
                    && simulation.rng().chance(0.6f)) {
                int center = simulation.villages().centerOf(village);
                targetX[slot] = center % world.width() + 0.5f;
                targetY[slot] = center / world.width() + 0.5f;
            } else {
                wanderTarget(c, slot, 12);
            }
        }
        walk(c, slot, kind[slot].pace, dt);
        int tile = tileOf(c);
        if (tile != lastTile[slot]) {
            lastTile[slot] = tile;
            if (!simulation.fire().ignite(tile, Chronicle.Cause.MONSTER)) {
                simulation.fire().scorchGround(tile);
            }
            actedAt[slot] = simulation.fire().isBurning(tile) ? now : actedAt[slot];
        }
        blow(c, kind[slot], 1.2f, dt);
    }

    private void stepFrost(Creature c, int slot, float dt) {
        if (now >= thinkAt[slot] || reached(c, slot)) {
            thinkAt[slot] = now + 14f;
            // Gosta de atravessar: mira longe, e a água no caminho vira ponte.
            Rng rng = simulation.rng();
            for (int attempt = 0; attempt < 8; attempt++) {
                int x = c.tileX() + rng.nextInt(41) - 20;
                int y = c.tileY() + rng.nextInt(41) - 20;
                if (world.inBounds(x, y) && passes(Kind.GEADAO, world.tileAtUnsafe(x, y))) {
                    targetX[slot] = x + 0.5f;
                    targetY[slot] = y + 0.5f;
                    if (world.tileAtUnsafe(x, y).isWater() == !world.tileAtUnsafe(c.tileX(), c.tileY()).isWater()) {
                        break;
                    }
                }
            }
        }
        // Gela o passo à frente antes de pôr o pé.
        float dx = targetX[slot] - c.x;
        float dy = targetY[slot] - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance > 0.3f) {
            freeze((int) (c.x + dx / distance * 0.9f), (int) (c.y + dy / distance * 0.9f));
        }
        freeze(c.tileX(), c.tileY());
        walk(c, slot, kind[slot].pace, dt);
        blow(c, kind[slot], FROST_TILES, dt);
        if (now - actedAt[slot] > 2.4f && anyoneWithin(c, FROST_TILES)) {
            actedAt[slot] = now;
        }
    }

    /** A água vira gelo por um tempo; a terra ganha neve, e o fogo ali se apaga. */
    private void freeze(int x, int y) {
        if (!world.inBounds(x, y)) {
            return;
        }
        int tile = world.index(x, y);
        TileType type = world.tileAtUnsafe(x, y);
        if (type == TileType.SHALLOW_WATER || type == TileType.OCEAN || type == TileType.DEEP_OCEAN) {
            if (remember(tile, type, now + ICE_SECONDS)) {
                change(tile, TileType.SNOW);
            }
        } else if (type.walkable()) {
            simulation.fire().water(tile);
            simulation.climate().freeze(tile);
        }
    }

    /** O mar gela aqui por um tempo e dá passagem. @return se gelou */
    boolean ice(int x, int y, float seconds) {
        TileType type = world.tileAtUnsafe(x, y);
        if ((type == TileType.SHALLOW_WATER || type == TileType.OCEAN || type == TileType.DEEP_OCEAN)
                && remember(world.index(x, y), type, now + seconds)) {
            change(world.index(x, y), TileType.SNOW);
            return true;
        }
        return false;
    }

    /** Uma onda: a terra baixa da beira, em volta do ponto, vira raso e volta depois. @return quantos tiles cobriu */
    int wave(int centerX, int centerY, int reach, float seconds) {
        Rng rng = simulation.rng();
        int covered = 0;
        // Três voltas: a água entra um tile de cada vez, a partir da beira.
        for (int round = 0; round < 3; round++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    int x = centerX + dx;
                    int y = centerY + dy;
                    if (dx * dx + dy * dy > reach * reach || !world.inBounds(x, y) || !floods(x, y)
                            || simulation.spells().shields(world.index(x, y))
                            || !remember(world.index(x, y), world.tileAtUnsafe(x, y), now + seconds + rng.range(0f, 8f))) {
                        continue;
                    }
                    simulation.villages().destroyHouse(world.index(x, y), Chronicle.Cause.METEOR);
                    simulation.changeGround(world.index(x, y), TileType.SHALLOW_WATER);
                    covered++;
                }
            }
        }
        return covered;
    }

    /** O raio num trolho que virou pedra: ele se parte e deixa pedra e minério em volta. @return se havia um */
    boolean shatter(float x, float y) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            int slot = c.slot();
            if (kind[slot] != Kind.TROLHO || mode[slot] != HIDDEN || (c.x - x) * (c.x - x) + (c.y - y) * (c.y - y) > 4f) {
                continue;
            }
            Rng rng = simulation.rng();
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int tx = c.tileX() + dx;
                    int ty = c.tileY() + dy;
                    if (dx * dx + dy * dy > 5 || !world.inBounds(tx, ty) || !world.tileAtUnsafe(tx, ty).walkable()
                            || simulation.villages().villageAt(world.index(tx, ty)) != Villages.NONE) {
                        continue;
                    }
                    if (rng.chance(0.3f)) {
                        simulation.flora().clear(world.index(tx, ty));
                        simulation.flora().leaveOre(world.index(tx, ty));
                    } else if (rng.chance(0.7f)) {
                        simulation.flora().clear(world.index(tx, ty));
                        simulation.flora().leaveRock(world.index(tx, ty));
                    }
                }
            }
            mode[slot] = ROAMING; // sem a casca: o golpe agora é inteiro
            simulation.hurt(c, 2f, Creature.CAUSE_LIGHTNING);
            return true;
        }
        return false;
    }

    /** Quem está perto do geadão fica parado de frio. Barato quando não há geadão. */
    boolean freezes(Creature person) {
        if (frosts == 0) {
            return false;
        }
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            if (kind[c.slot()] == Kind.GEADAO && person.distanceTo(c) <= FROST_TILES) {
                return true;
            }
        }
        return false;
    }

    private void stepRoot(Creature c, int slot, float dt) {
        Creature cutter = now >= thinkAt[slot] ? nearestCutter(c, 7f) : null;
        if (cutter != null) {
            targetX[slot] = cutter.x;
            targetY[slot] = cutter.y;
            if (cutter.distanceTo(c) <= REACH_TILES) {
                simulation.hurt(cutter, kind[slot].blow / cutter.species.toughness * dt, Creature.CAUSE_MONSTER);
                if (now - actedAt[slot] > 1.2f) {
                    actedAt[slot] = now;
                }
            }
        } else if (reached(c, slot)) {
            // Fica um tempo plantado, como árvore, antes de seguir.
            if (thinkAt[slot] < now - 0.5f) {
                thinkAt[slot] = now + 4f;
            } else if (now >= thinkAt[slot]) {
                wanderTarget(c, slot, 12);
            }
            return;
        }
        walk(c, slot, kind[slot].pace * (cutter != null ? 2.2f : 1f), dt);
        int tile = tileOf(c);
        if (tile != lastTile[slot]) {
            lastTile[slot] = tile;
            plantAround(tile, 1, 0.6f);
        }
    }

    /** Muda em volta, e campo que vira mata. */
    private void plantAround(int tile, int reach, float chance) {
        Rng rng = simulation.rng();
        int cx = tile % world.width();
        int cy = tile / world.width();
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (!world.inBounds(x, y) || !rng.chance(chance)) {
                    continue;
                }
                int at = world.index(x, y);
                if (simulation.villages().villageAt(at) != Villages.NONE || simulation.works().placeAt(at) != Works.Place.NONE) {
                    continue;
                }
                TileType type = world.tileAtUnsafe(x, y);
                if (type == TileType.GRASSLAND || type == TileType.SAVANNA) {
                    change(at, TileType.FOREST);
                } else if (type == TileType.TUNDRA) {
                    change(at, TileType.TAIGA);
                }
                simulation.flora().plant(at, Labour.SAPLING);
            }
        }
    }

    private void stepSlime(Creature c, int slot, float dt) {
        if (now >= thinkAt[slot] || reached(c, slot)) {
            thinkAt[slot] = now + 5f;
            int village = nearestVillage(c.x, c.y);
            if (village != Villages.NONE && simulation.villages().squaredDistance(village, c.x, c.y) < 26f * 26f
                    && simulation.rng().chance(0.7f)) {
                int center = simulation.villages().centerOf(village);
                targetX[slot] = center % world.width() + simulation.rng().range(-3f, 3f);
                targetY[slot] = center / world.width() + simulation.rng().range(-3f, 3f);
            } else {
                wanderTarget(c, slot, 9);
            }
        }
        walk(c, slot, kind[slot].pace * (1f + 0.25f * (WHOLE - size[slot])), dt);
        // Come o que há no chão, e com isso sara.
        float eaten = simulation.foodMap().consume(tileOf(c), 0.6f * dt);
        if (eaten > 0f) {
            c.health = Math.min(1f, c.health + eaten * 0.05f);
        }
        float reach = 0.5f + 0.3f * size[slot];
        blow(c, kind[slot], reach, dt);
        if (now - actedAt[slot] > 1.6f && anyoneWithin(c, reach)) {
            actedAt[slot] = now;
        }
    }

    // --------------------------------------------------------- cada lendária

    private void stepDragon(Creature c, int slot, float dt) {
        if (mode[slot] == ARRIVING) {
            fly(c, slot, kind[slot].pace * 1.4f, dt);
            if (reached(c, slot, 2.5f)) {
                enter(slot, ROAMING);
                // O centro da volta fica no lugar da chegada.
                until[slot] = now + LEGEND_STAY;
                lastTile[slot] = world.index((int) targetX[slot], (int) targetY[slot]);
            }
            return;
        }
        if (mode[slot] == LEAVING) {
            fly(c, slot, kind[slot].pace * 1.5f, dt);
            if (c.x <= 1f || c.x >= world.width() - 1f || reached(c, slot, 1f)) {
                depart(c);
            }
            return;
        }
        if (now >= until[slot]) {
            enter(slot, LEAVING);
            targetX[slot] = c.x < world.width() / 2f ? 0.5f : world.width() - 0.5f;
            targetY[slot] = c.y;
            return;
        }
        // Voa em roda, e a cada tanto sopra fogo no que está à frente.
        float turn = (now - modeSince[slot]) * 0.33f;
        int center = lastTile[slot];
        float radiusX = 9f;
        float radiusY = 5.5f;
        targetX[slot] = clamp(center % world.width() + 0.5f + (float) Math.cos(turn) * radiusX, 1f, world.width() - 1f);
        targetY[slot] = clamp(center / world.width() + 0.5f + (float) Math.sin(turn) * radiusY, 1f, world.height() - 1f);
        float beforeX = c.x;
        float beforeY = c.y;
        fly(c, slot, kind[slot].pace, dt);
        if (now - actedAt[slot] >= BREATH_SECONDS) {
            actedAt[slot] = now;
            float dx = c.x - beforeX;
            float dy = c.y - beforeY;
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length > 0.0001f) {
                breathe(c, dx / length, dy / length);
            }
        }
    }

    /** Uma linha de fogo à frente; o que não queima fica preto de cinza. */
    private void breathe(Creature c, float dx, float dy) {
        for (int step = 2; step <= 7; step++) {
            int x = (int) (c.x + dx * step);
            int y = (int) (c.y + dy * step + 1.5f);
            if (!world.inBounds(x, y)) {
                return;
            }
            int tile = world.index(x, y);
            if (!simulation.fire().ignite(tile, Chronicle.Cause.MONSTER) && world.tileAtUnsafe(x, y).walkable()) {
                simulation.fire().scorchGround(tile);
            }
            if (step == 4) {
                simulation.villages().destroyHouse(tile, Chronicle.Cause.MONSTER);
            }
        }
    }

    private void stepSerpent(Creature c, int slot, float dt) {
        if (mode[slot] == ARRIVING) {
            if (now - modeSince[slot] >= ENTRANCE_SECONDS) {
                enter(slot, ROAMING);
                until[slot] = now + LEGEND_STAY;
            }
            return;
        }
        if (mode[slot] == LEAVING) {
            if (now - modeSince[slot] >= ENTRANCE_SECONDS) {
                depart(c);
            }
            return;
        }
        if (now >= until[slot]) {
            enter(slot, LEAVING);
            return;
        }
        if (now >= thinkAt[slot] || reached(c, slot)) {
            thinkAt[slot] = now + 9f;
            // Fica na beira: é a terra que ela quer cobrir.
            for (int attempt = 0; attempt < 6; attempt++) {
                wanderTarget(c, slot, 8);
                if (landNear((int) targetX[slot], (int) targetY[slot])) {
                    break;
                }
            }
        }
        walk(c, slot, kind[slot].pace, dt);
        // A maré: a terra baixa em volta vira raso, tile a tile, a partir da beira.
        Rng rng = simulation.rng();
        for (int attempt = 0; attempt < 3 && rng.chance(dt * 20f); attempt++) {
            int x = c.tileX() + rng.nextInt(2 * TIDE_TILES + 1) - TIDE_TILES;
            int y = c.tileY() + rng.nextInt(2 * TIDE_TILES + 1) - TIDE_TILES;
            if (world.inBounds(x, y) && floods(x, y) && tide() < TIDE_MOST
                    && remember(world.index(x, y), world.tileAtUnsafe(x, y), Float.MAX_VALUE)) {
                simulation.villages().destroyHouse(world.index(x, y), Chronicle.Cause.MONSTER);
                change(world.index(x, y), TileType.SHALLOW_WATER);
            }
        }
        if (now - actedAt[slot] >= 4f) {
            // O cardume vem atrás dela; e ela dá o bote em quem nada perto.
            if (anyoneWithin(c, 3f)) {
                actedAt[slot] = now;
            }
        }
        // Um peixe a cada quatro segundos, mais ou menos: o cardume que fica quando ela vai.
        if (rng.chance(dt / 4f)) {
            int x = c.tileX() + rng.nextInt(7) - 3;
            int y = c.tileY() + rng.nextInt(7) - 3;
            if (isSea(x, y)) {
                simulation.wildlife().create(Species.FISH, x, y);
            }
        }
        blow(c, kind[slot], 2.6f, dt);
    }

    private boolean landNear(int x, int y) {
        for (int d = 2; d <= 6; d += 2) {
            if (isLand(x - d, y) || isLand(x + d, y) || isLand(x, y - d) || isLand(x, y + d)) {
                return true;
            }
        }
        return false;
    }

    private boolean isLand(int x, int y) {
        return world.inBounds(x, y) && world.tileAtUnsafe(x, y).walkable() && world.tileAtUnsafe(x, y) != TileType.SHALLOW_WATER;
    }

    private boolean floods(int x, int y) {
        TileType type = world.tileAtUnsafe(x, y);
        if (!type.walkable() || type == TileType.RIVER || type == TileType.DAM || type == TileType.ROCK) {
            return false;
        }
        return isSea(x - 1, y) || isSea(x + 1, y) || isSea(x, y - 1) || isSea(x, y + 1);
    }

    private boolean isSea(int x, int y) {
        return world.inBounds(x, y) && world.isWater(x, y) && world.tileAtUnsafe(x, y) != TileType.RIVER;
    }

    /** A maré desce: o que ela cobriu volta em poucos segundos, do mais novo ao mais velho. */
    /** Quantos tiles a maré cobre agora. */
    private int tide() {
        int covered = 0;
        for (int i = 0; i < thaws; i++) {
            covered += thawAt[i] == Float.MAX_VALUE ? 1 : 0;
        }
        return covered;
    }

    private void ebb() {
        Rng rng = simulation.rng();
        for (int i = 0; i < thaws; i++) {
            if (thawAt[i] == Float.MAX_VALUE) {
                thawAt[i] = now + rng.range(4f, TIDE_SECONDS);
            }
        }
    }

    private void stepStag(Creature c, int slot, float dt) {
        if (mode[slot] == ARRIVING) {
            if (now - modeSince[slot] >= ENTRANCE_SECONDS) {
                enter(slot, ROAMING);
                until[slot] = now + LEGEND_STAY;
            }
            return;
        }
        if (mode[slot] == LEAVING) {
            if (now - modeSince[slot] >= ENTRANCE_SECONDS) {
                depart(c);
            }
            return;
        }
        if (now >= until[slot]) {
            enter(slot, LEAVING);
            return;
        }
        if (reached(c, slot)) {
            // Pasta um pouco, e segue.
            if (thinkAt[slot] < now - 0.5f) {
                thinkAt[slot] = now + 3f;
                actedAt[slot] = now;
            } else if (now >= thinkAt[slot]) {
                wanderTarget(c, slot, 11);
            }
        } else {
            walk(c, slot, kind[slot].pace, dt);
        }
        bloom(c, dt);
    }

    /** Em volta do cervo-floresta: o fogo se apaga, a comida volta, a terra seca enverdece, e quem está ferido sara. */
    private void bloom(Creature c, float dt) {
        Rng rng = simulation.rng();
        for (int attempt = 0; attempt < 4 && rng.chance(dt * 15f); attempt++) {
            int x = c.tileX() + rng.nextInt(2 * BLOOM_TILES + 1) - BLOOM_TILES;
            int y = c.tileY() + rng.nextInt(2 * BLOOM_TILES + 1) - BLOOM_TILES;
            if (!world.inBounds(x, y)) {
                continue;
            }
            int tile = world.index(x, y);
            TileType type = world.tileAtUnsafe(x, y);
            simulation.fire().water(tile);
            if (!type.walkable() || simulation.villages().villageAt(tile) != Villages.NONE || simulation.works().placeAt(tile) != Works.Place.NONE) {
                continue;
            }
            simulation.foodMap().deposit(tile, 0.5f);
            if (type == TileType.DESERT || type == TileType.BEACH && rng.chance(0.2f)) {
                change(tile, TileType.SAVANNA);
            } else if (type == TileType.SAVANNA || type == TileType.TUNDRA) {
                change(tile, TileType.GRASSLAND);
            } else if (rng.chance(0.25f)) {
                simulation.flora().plant(tile, Labour.SAPLING);
            }
        }
        heal(simulation.creatures(), c, dt);
        heal(simulation.wildlife().animals(), c, dt);
    }

    private static void heal(CreaturePool pool, Creature c, float dt) {
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature other = pool.activeAt(i);
            if (other.health < 1f && other.distanceTo(c) <= BLOOM_TILES) {
                other.health = Math.min(1f, other.health + 0.25f * dt);
            }
        }
    }

    // ------------------------------------------------------------- de todos

    private void enter(int slot, int what) {
        if (mode[slot] != what) {
            mode[slot] = what;
            modeSince[slot] = now;
        }
    }

    private boolean reached(Creature c, int slot) {
        return reached(c, slot, 0.6f);
    }

    private boolean reached(Creature c, int slot, float tiles) {
        float dx = targetX[slot] - c.x;
        float dy = targetY[slot] - c.y;
        return dx * dx + dy * dy <= tiles * tiles;
    }

    /** Um alvo ao acaso, em chão dele, a até {@code reach} tiles. */
    private void wanderTarget(Creature c, int slot, int reach) {
        Rng rng = simulation.rng();
        for (int attempt = 0; attempt < 8; attempt++) {
            int x = c.tileX() + rng.nextInt(2 * reach + 1) - reach;
            int y = c.tileY() + rng.nextInt(2 * reach + 1) - reach;
            if (world.inBounds(x, y) && passes(kind[slot], world.tileAtUnsafe(x, y))) {
                targetX[slot] = x + 0.5f;
                targetY[slot] = y + 0.5f;
                return;
            }
        }
    }

    /** Anda para o alvo; barrado, tenta pelos lados, e por fim escolhe outro alvo. */
    private void walk(Creature c, int slot, float pace, float dt) {
        float dx = targetX[slot] - c.x;
        float dy = targetY[slot] - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance < 0.05f) {
            return;
        }
        float step = Math.min(distance, pace * dt);
        float x = dx / distance * step;
        float y = dy / distance * step;
        if (!moveTo(c, slot, c.x + x, c.y + y) && !moveTo(c, slot, c.x - y, c.y + x) && !moveTo(c, slot, c.x + y, c.y - x)) {
            wanderTarget(c, slot, 8);
        }
    }

    private boolean moveTo(Creature c, int slot, float x, float y) {
        int tx = (int) Math.floor(x);
        int ty = (int) Math.floor(y);
        if (!world.inBounds(tx, ty) || !passes(kind[slot], world.tileAtUnsafe(tx, ty))) {
            return false;
        }
        c.x = x;
        c.y = y;
        return true;
    }

    private void fly(Creature c, int slot, float pace, float dt) {
        float dx = targetX[slot] - c.x;
        float dy = targetY[slot] - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance < 0.05f) {
            return;
        }
        float step = Math.min(distance, pace * dt);
        c.x = clamp(c.x + dx / distance * step, 0.5f, world.width() - 0.5f);
        c.y = clamp(c.y + dy / distance * step, 0.5f, world.height() - 0.5f);
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    /** Fere quem está ao alcance: gente e bicho. O raizudo não usa: só bate em quem corta. */
    private void blow(Creature c, Kind what, float reach, float dt) {
        if (what.blow <= 0f) {
            return;
        }
        CreatureGrid grid = simulation.grid();
        CreaturePool people = simulation.creatures();
        int column = grid.columnOf(c.x);
        int row = grid.rowOf(c.y);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (!grid.holds(column + dx, row + dy)) {
                    continue;
                }
                for (int other = grid.firstIn(column + dx, row + dy); other != CreatureGrid.NONE;) {
                    Creature person = people.bySlot(other);
                    other = grid.after(other); // antes de ferir: quem morre sai da lista
                    if (person.distanceTo(c) <= reach && !simulation.spells().shields(person)) {
                        simulation.hurt(person, what.blow / person.species.toughness * dt, Creature.CAUSE_MONSTER);
                    }
                }
            }
        }
    }

    private boolean anyoneWithin(Creature c, float reach) {
        CreatureGrid grid = simulation.grid();
        CreaturePool people = simulation.creatures();
        int column = grid.columnOf(c.x);
        int row = grid.rowOf(c.y);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (!grid.holds(column + dx, row + dy)) {
                    continue;
                }
                for (int other = grid.firstIn(column + dx, row + dy); other != CreatureGrid.NONE; other = grid.after(other)) {
                    if (people.bySlot(other).distanceTo(c) <= reach) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Gente ou bicho de chão, o mais perto. */
    private Creature nearestPrey(Creature c, float tiles) {
        Creature best = null;
        float nearest = tiles;
        CreaturePool animals = simulation.wildlife().animals();
        for (int i = 0; i < animals.activeCount(); i++) {
            Creature animal = animals.activeAt(i);
            float distance = animal.distanceTo(c);
            if (distance < nearest && !Wildlife.isAloft(animal)
                    && passes(Kind.MINHOCAO, world.tileAtUnsafe(animal.tileX(), animal.tileY()))) {
                nearest = distance;
                best = animal;
            }
        }
        CreaturePool people = simulation.creatures();
        for (int i = 0; i < people.activeCount(); i++) {
            Creature person = people.activeAt(i);
            float distance = person.distanceTo(c);
            if (distance < nearest && passes(Kind.MINHOCAO, world.tileAtUnsafe(person.tileX(), person.tileY()))
                    && simulation.villages().villageAt(tileOf(person)) == Villages.NONE) {
                nearest = distance;
                best = person;
            }
        }
        return best;
    }

    /** Quem carrega madeira ou está cortando árvore. */
    private Creature nearestCutter(Creature c, float tiles) {
        Creature best = null;
        float nearest = tiles;
        CreaturePool people = simulation.creatures();
        for (int i = 0; i < people.activeCount(); i++) {
            Creature person = people.activeAt(i);
            float distance = person.distanceTo(c);
            if (distance < nearest && (person.cargo == Works.Good.WOOD
                    || person.state == CreatureState.WORKING && person.targetTile >= 0
                    && simulation.flora().kindAt(person.targetTile) == FloraMap.Kind.TREE)) {
                nearest = distance;
                best = person;
            }
        }
        return best;
    }

    private int nearestVillage(float x, float y) {
        Villages villages = simulation.villages();
        int best = Villages.NONE;
        float nearest = Float.MAX_VALUE;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.squaredDistance(v, x, y) < nearest) {
                nearest = villages.squaredDistance(v, x, y);
                best = v;
            }
        }
        return best;
    }

    /** A casa da vila mais perto dele, ou o centro, se não achar nenhuma em volta. */
    private int houseNear(int village, Creature c) {
        Villages villages = simulation.villages();
        int center = villages.centerOf(village);
        int cx = center % world.width();
        int cy = center / world.width();
        int best = center;
        float nearest = Float.MAX_VALUE;
        for (int dy = -6; dy <= 6; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (world.inBounds(x, y) && villages.villageAt(world.index(x, y)) != Villages.NONE) {
                    float d = (x + 0.5f - c.x) * (x + 0.5f - c.x) + (y + 0.5f - c.y) * (y + 0.5f - c.y);
                    if (d < nearest) {
                        nearest = d;
                        best = world.index(x, y);
                    }
                }
            }
        }
        return best;
    }

    private Creature legend() {
        for (int i = 0; i < pool.activeCount(); i++) {
            if (kind[pool.activeAt(i).slot()].isLegend()) {
                return pool.activeAt(i);
            }
        }
        return null;
    }

    private int tileOf(Creature c) {
        return world.index(Math.max(0, Math.min(world.width() - 1, c.tileX())),
                Math.max(0, Math.min(world.height() - 1, c.tileY())));
    }

    /** Muda o chão e anota onde, para quem desenha repintar logo. */
    private void change(int tile, TileType type) {
        simulation.changeGround(tile, type);
        changed[changes++ % changed.length] = tile;
    }

    /** Quantas vezes já mudou o chão; as últimas ficam em {@link #changedTile}. */
    public int changes() {
        return changes;
    }

    /** O tile da mudança de número {@code index}, enquanto ela ainda está entre as {@value #REMEMBERED} últimas. */
    public int changedTile(int index) {
        return changed[index % changed.length];
    }

    // ------------------------------------------------------------ gente foge

    /** Há monstro de meter medo por perto? Para onde fugir fica em {@link #awayX()} e {@link #awayY()}. */
    boolean threatens(Creature person) {
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            int slot = c.slot();
            float fear = kind[slot].fear;
            if (fear <= 0f || mode[slot] == HIDDEN || person.soldier && !kind[slot].isLegend()) {
                continue;
            }
            float dx = person.x - c.x;
            float dy = person.y - c.y;
            float distance = dx * dx + dy * dy;
            if (distance < fear * fear) {
                float length = (float) Math.sqrt(distance);
                awayX = length < 0.01f ? 1f : dx / length;
                awayY = length < 0.01f ? 0f : dy / length;
                return true;
            }
        }
        return false;
    }

    float awayX() {
        return awayX;
    }

    float awayY() {
        return awayY;
    }

    // -------------------------------------------------- o chão que volta

    /** Guarda o que o tile era, para devolver depois. @return se guardou (não guarda duas vezes, nem sem lugar) */
    private boolean remember(int tile, TileType type, float when) {
        if (thaws == THAWS) {
            return false;
        }
        for (int i = 0; i < thaws; i++) {
            if (thawTile[i] == tile) {
                return false;
            }
        }
        thawTile[thaws] = tile;
        thawType[thaws] = (byte) type.ordinal();
        thawAt[thaws] = when;
        thaws++;
        return true;
    }

    /** Um por passo, no máximo: o gelo derrete e a maré desce aos poucos. */
    private void thaw() {
        for (int i = 0; i < thaws; i++) {
            if (now >= thawAt[i]) {
                int tile = thawTile[i];
                TileType was = TileType.VALUES[thawType[i]];
                TileType is = world.tileAtUnsafe(tile % world.width(), tile / world.width());
                thaws--;
                thawTile[i] = thawTile[thaws];
                thawType[i] = thawType[thaws];
                thawAt[i] = thawAt[thaws];
                // Só desfaz o que ele mesmo fez: se o jogador pintou por cima, fica como está.
                if (is == TileType.SNOW && was.isWater() || is == TileType.SHALLOW_WATER && !was.isWater()) {
                    change(tile, was);
                }
                return;
            }
        }
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        pool.writeTo(out);
        for (int i = 0; i < pool.activeCount(); i++) {
            int slot = pool.activeAt(i).slot();
            out.writeByte(kind[slot].ordinal());
            out.writeByte(size[slot]);
            out.writeByte(mode[slot]);
            out.writeFloat(modeSince[slot]);
            out.writeFloat(targetX[slot]);
            out.writeFloat(targetY[slot]);
            out.writeFloat(thinkAt[slot]);
            out.writeFloat(actedAt[slot]);
            out.writeFloat(until[slot]);
            out.writeInt(lastTile[slot]);
            out.writeBoolean(called[slot]);
        }
        out.writeInt(thaws);
        for (int i = 0; i < thaws; i++) {
            out.writeInt(thawTile[i]);
            out.writeByte(thawType[i]);
            out.writeFloat(thawAt[i]);
        }
        out.writeFloat(nextMonster);
        out.writeFloat(nextLegend);
    }

    static Monsters readFrom(DataInput in, int version, Simulation simulation) throws IOException {
        int tiles = simulation.world().tileCount();
        Monsters monsters = new Monsters(simulation, CreaturePool.readFrom(in, version, tiles, 0));
        monsters.now = simulation.elapsedSeconds();
        for (int i = 0; i < monsters.pool.activeCount(); i++) {
            int slot = monsters.pool.activeAt(i).slot();
            int what = in.readByte();
            monsters.size[slot] = in.readByte();
            monsters.mode[slot] = in.readByte();
            if (what < 0 || what >= Kind.VALUES.length || monsters.size[slot] < 1 || monsters.size[slot] > WHOLE
                    || monsters.mode[slot] < ROAMING || monsters.mode[slot] > LEAVING) {
                throw new IOException("monstro impossível no save: " + what + ", " + monsters.size[slot] + ", " + monsters.mode[slot]);
            }
            monsters.kind[slot] = Kind.VALUES[what];
            monsters.modeSince[slot] = in.readFloat();
            monsters.targetX[slot] = in.readFloat();
            monsters.targetY[slot] = in.readFloat();
            monsters.thinkAt[slot] = in.readFloat();
            monsters.actedAt[slot] = in.readFloat();
            monsters.until[slot] = in.readFloat();
            monsters.lastTile[slot] = in.readInt();
            monsters.called[slot] = in.readBoolean();
            monsters.frosts += monsters.kind[slot] == Kind.GEADAO ? 1 : 0;
        }
        monsters.thaws = in.readInt();
        if (monsters.thaws < 0 || monsters.thaws > THAWS) {
            throw new IOException("chão guardado demais: " + monsters.thaws);
        }
        for (int i = 0; i < monsters.thaws; i++) {
            monsters.thawTile[i] = in.readInt();
            monsters.thawType[i] = in.readByte();
            monsters.thawAt[i] = in.readFloat();
            if (monsters.thawTile[i] < 0 || monsters.thawTile[i] >= tiles
                    || monsters.thawType[i] < 0 || monsters.thawType[i] >= TileType.VALUES.length) {
                throw new IOException("tile guardado fora do mundo: " + monsters.thawTile[i]);
            }
        }
        monsters.nextMonster = in.readFloat();
        monsters.nextLegend = in.readFloat();
        return monsters;
    }

    /**
     * Daqui em diante nenhum vem sozinho; os que o jogador chama, vêm. É para o
     * teste de outra coisa, que precisa do mundo sem monstro no meio.
     */
    void stayAway() {
        nextMonster = Float.MAX_VALUE;
        nextLegend = Float.MAX_VALUE;
    }

    /** Um mundo antigo, que não os conhecia: começam a chegar um pouco depois de aberto. */
    void startFrom(float seconds) {
        now = seconds;
        nextMonster = seconds + FIRST_MONSTER;
        nextLegend = seconds + FIRST_LEGEND;
    }
}
