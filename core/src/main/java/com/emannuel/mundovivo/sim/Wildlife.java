package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureGrid;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.genetics.Genome;
import com.emannuel.mundovivo.sim.genetics.Inheritance;
import com.emannuel.mundovivo.sim.genetics.Phenotype;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Os bichos: quem pasta em bando e foge, quem investe, quem caça, quem nada
 * e quem voa. O jeito de cada um, em números, está em {@link Habits}.
 *
 * <p>Um bicho é uma {@link Creature} como a gente, com genoma, fome e
 * velhice, mas mora em um pool à parte: quem conta gente, vila ou guerra não
 * precisa saber que eles existem. A vida deles só cai por
 * {@link Creature#applyDamage}, e a morte termina em {@code Simulation.die},
 * como a de todo mundo.
 *
 * <p>Quem caça evita vila; com muita fome e sem caça por perto, ataca quem
 * anda longe dela, e apanha de quem estiver em volta. Os números do cervo e
 * do lobo, e por quê: docs/decisoes/0018-natureza-viva.md.
 */
public final class Wildlife {

    /** De que distância o cervo foge do lobo, e de gente. */
    private static final float FEAR_OF_WOLF = 4.5f;
    private static final float FEAR_OF_PEOPLE = 2.2f;

    private static final float CLOSE_TILES = 2.5f;
    private static final float BITE_TILES = 1f;

    /** Fome a partir da qual o lobo caça, e a partir da qual ataca gente. */
    private static final float HUNTING_HUNGER = 0.4f;
    private static final float DESPERATE_HUNGER = 0.85f;
    private static final float PERSON_SIGHT = 6f;

    /** O lobo não chega mais perto que isto de uma vila. */
    private static final int VILLAGE_TILES = 11;

    /** Dano por segundo que cada adulto em volta faz a um lobo. */
    private static final float DEFENSE_PER_SECOND = 0.3f;
    private static final float DEFENSE_TILES = 1.6f;

    private static final float GRAZING_HUNGER = 0.35f;
    private static final int GRAZING_TILES = 5;
    private static final float ENOUGH_GRASS = 0.12f;

    /** Bando: quantos cabem em volta antes de parar de nascer. */
    private static final float HERD_TILES = 14f;
    private static final float DEER_COOLDOWN = 38f;

    /** De quanto em quanto tempo se vê se falta algum bicho, e a partir de quantos ele falta. */
    private static final int ARRIVAL_STEPS = 600;
    private static final int TOO_FEW = 2;

    /** Lugares que o rebanho não ocupa, para quem caça poder nascer e voltar. */
    private static final int KEPT_FOR_HUNTERS = 60;

    /** Quanto fere, por segundo, estar fora da água para quem é dela; e quanto passa pelo casco. */
    private static final float STRANDED_DAMAGE = 0.25f;
    private static final float SHELL = 0.12f;

    /** Um bando para tantos tiles de terra boa, e uma alcateia para tantos bandos. */
    private static final int TILES_PER_HERD = 900;
    private static final int HERDS_PER_PACK = 4;
    private static final int PACK_START_TILES = 9;

    private final Simulation simulation;
    private final World world;
    private final CreatureConfig config;
    private final FoodMap foodMap;
    private final CreaturePool pool;
    private final CreatureGrid grid;
    private final int[] living = new int[Species.VALUES.length];
    private final int[] draft = new int[Genome.BLOCKS];

    /** Quantos bichos podem ferir gente no passo atual: os famintos e os que investem. */
    private int desperate;

    /** De quem foi a última mordida contada por {@link #bitesOn}. */
    private String biterCause = Creature.CAUSE_WOLF;

    /** Passos dados. Olhar em volta custa caro, então cada um olha na sua vez. */
    private int tick;
    private static final int LOOK_EVERY = 8;

    Wildlife(Simulation simulation, CreaturePool pool) {
        this.simulation = simulation;
        this.world = simulation.world();
        this.config = simulation.config();
        this.foodMap = simulation.foodMap();
        this.pool = pool;
        this.grid = new CreatureGrid(world.width(), world.height(), pool.capacity());
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            living[c.species.ordinal()]++;
            giveTraits(c);
        }
        grid.rebuild(pool);
    }

    /** Os bichos vivos. Só para ler. */
    public CreaturePool animals() {
        return pool;
    }

    public int count(Species species) {
        return living[species.ordinal()];
    }

    // ------------------------------------------------------------- povoamento

    /** Espalha bandos e alcateias pela terra boa. Uma vez por mundo. */
    void populate(Rng rng) {
        int pasture = 0;
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                pasture += isPasture(x, y) ? 1 : 0;
            }
        }
        int herds = pasture / TILES_PER_HERD;
        for (int i = 0; i < herds; i++) {
            placeGroup(Species.DEER, rng.range(5, 8), rng);
        }
        for (int i = 0; i < herds / HERDS_PER_PACK; i++) {
            placeGroup(Species.WOLF, rng.range(2, 3), rng);
        }
        for (Species species : Species.VALUES) {
            Habits habits = species.isAnimal() ? Habits.of(species) : null;
            if (habits == null || habits.groups == 0f) {
                continue;
            }
            int ground = 0;
            for (int tile = 0; tile < world.tileCount(); tile++) {
                ground += isStart(species, tile % world.width(), tile / world.width()) ? 1 : 0;
            }
            int groups = Math.round(ground * habits.groups / 1000f);
            for (int i = 0; i < (ground > 60 ? Math.max(2, groups) : 0); i++) {
                placeGroup(species, rng.range(habits.groupMin, habits.groupMax), rng);
            }
        }
        grid.rebuild(pool);
    }

    /** Lugar em que um grupo desta espécie começa. */
    private boolean isStart(Species species, int x, int y) {
        TileType type = world.tileAtUnsafe(x, y);
        switch (species) {
            case BISON:  return type == TileType.SAVANNA || type == TileType.GRASSLAND || type == TileType.TUNDRA;
            case BEAR:   return type == TileType.TAIGA || type == TileType.FOREST;
            case BOAR:   return type == TileType.FOREST || type == TileType.JUNGLE || type == TileType.SWAMP;
            case SHEEP:
            case RABBIT: return type == TileType.GRASSLAND || type == TileType.SAVANNA;
            case GULL:
            case TURTLE: return type == TileType.BEACH;
            case FISH:
            case SHARK:  return type == TileType.SHALLOW_WATER;
            default:     return isPasture(x, y);
        }
    }

    /** Este bicho vive neste chão? */
    public boolean lives(Species species, TileType type) {
        return Habits.of(species).lives(type);
    }

    /** Está no ar agora: a sombra fica no chão e ele, acima. */
    public static boolean isAloft(Creature c) {
        return c.species.isAnimal() && Habits.of(c.species).home == Habits.Home.AIR
                && c.state != CreatureState.EATING;
    }

    private boolean placeGroup(Species species, int size, Rng rng) {
        for (int attempt = 0; attempt < 200; attempt++) {
            int x = rng.nextInt(world.width());
            int y = rng.nextInt(world.height());
            if (species == Species.WOLF && pool.activeCount() > 0) {
                // Perto de um bando: alcateia que começa sem caça morre logo.
                Creature near = pool.activeAt(rng.nextInt(pool.activeCount()));
                x = near.tileX() + rng.range(-PACK_START_TILES, PACK_START_TILES);
                y = near.tileY() + rng.range(-PACK_START_TILES, PACK_START_TILES);
            }
            if (!world.inBounds(x, y) || !isStart(species, x, y)
                    || !Habits.of(species).tame && species != Species.GULL && nearVillage(x, y)) {
                continue;
            }
            for (int i = 0; i < 4 * size && size > 0; i++) {
                int atX = x + rng.range(-2, 2);
                int atY = y + rng.range(-2, 2);
                if (world.inBounds(atX, atY) && isGoodFor(species, world.tileAtUnsafe(atX, atY))) {
                    Inheritance.random(draft, rng);
                    Creature c = add(species, atX + 0.5f, atY + 0.5f);
                    if (c == null) {
                        return true;
                    }
                    c.age = rng.range(0f, config.adultAgeSeconds * 2f);
                    c.reproductionCooldown = rng.range(0f, Math.min(DEER_COOLDOWN, Habits.of(species).cooldown));
                    size--;
                }
            }
            return true;
        }
        return false;
    }

    private boolean isPasture(int x, int y) {
        TileType type = world.tileAtUnsafe(x, y);
        return type.walkable() && type.fertility() >= 0.3f;
    }

    /** Onde ele escolhe parar: terra firme, para quem é da terra. */
    private boolean isGoodFor(Species species, TileType type) {
        return Habits.of(species).home == Habits.Home.LAND ? type.isFirm() : Habits.of(species).lives(type);
    }

    /** Entre as casas, as obras e na roça nenhum bicho escolhe andar: a rua é da gente. */
    private boolean entersTown(int x, int y) {
        for (int dy = -TOWN_REACH; dy <= TOWN_REACH; dy++) {
            for (int dx = -TOWN_REACH; dx <= TOWN_REACH; dx++) {
                if (world.inBounds(x + dx, y + dy)
                        && isTown(x + dx, y + dy)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final int TOWN_REACH = 2;
    private static final float SHOOED_PACE = 0.6f;
    private float townAwayX;
    private float townAwayY;

    /** Há casa, obra ou roça a dois passos? Então o lado de fora é o oposto delas. */
    private boolean isInTown(Creature c) {
        float sumX = 0f;
        float sumY = 0f;
        boolean found = false;
        for (int y = Math.max(0, c.tileY() - TOWN_REACH); y <= Math.min(world.height() - 1, c.tileY() + TOWN_REACH); y++) {
            for (int x = Math.max(0, c.tileX() - TOWN_REACH); x <= Math.min(world.width() - 1, c.tileX() + TOWN_REACH); x++) {
                if (isTown(x, y)) {
                    sumX += c.x - x - 0.5f;
                    sumY += c.y - y - 0.5f;
                    found = true;
                }
            }
        }
        if (!found) {
            return false;
        }
        int v = nearestVillage(c);
        if (v != Villages.NONE) { // no meio de muitas casas quem manda é o centro: senão ele fica preso entre duas
            sumX += c.x - simulation.villages().centerOf(v) % world.width() - 0.5f;
            sumY += c.y - simulation.villages().centerOf(v) / world.width() - 0.5f;
        }
        float length = (float) Math.sqrt(sumX * sumX + sumY * sumY);
        townAwayX = length > 0.01f ? sumX / length : (c.id & 1L) == 0L ? 1f : -1f;
        townAwayY = length > 0.01f ? sumY / length : 0f;
        return true;
    }

    private int nearestVillage(Creature c) {
        Villages villages = simulation.villages();
        float best = VILLAGE_TILES * VILLAGE_TILES;
        int found = Villages.NONE;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.squaredDistance(v, c.x, c.y) < best) {
                best = villages.squaredDistance(v, c.x, c.y);
                found = v;
            }
        }
        return found;
    }

    private boolean isTown(int x, int y) {
        int tile = world.index(x, y);
        return simulation.villages().villageAt(tile) != Villages.NONE || simulation.works().placeAt(tile) != Works.Place.NONE;
    }

    private boolean nearVillage(float x, float y) {
        Villages villages = simulation.villages();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (villages.exists(v) && villages.squaredDistance(v, x, y) < VILLAGE_TILES * VILLAGE_TILES) {
                return true;
            }
        }
        return false;
    }

    /** Põe no mundo um bicho com o genoma do rascunho, ou {@code null} se não cabe. */
    private Creature add(Species species, float x, float y) {
        Creature c = pool.spawn(x, y, 0.2f, 0f, draft);
        if (c != null) {
            c.species = species;
            living[species.ordinal()]++;
            giveTraits(c);
            grid.place(c);
        }
        return c;
    }

    /** Um bicho adulto que o jogador põe no mundo, ou {@code null} se ali não cabe. */
    Creature create(Species species, int x, int y) {
        if (pool.activeCount() >= config.maxAnimals) {
            return null;
        }
        Inheritance.random(draft, simulation.rng());
        Creature c = add(species, x + 0.5f, y + 0.5f);
        if (c != null) {
            c.age = config.adultAgeSeconds;
        }
        return c;
    }

    /** O genoma dá as diferenças entre bichos; a espécie, a medida. */
    private void giveTraits(Creature c) {
        Phenotype.apply(c, config);
        c.metabolicRate *= Habits.of(c.species).hunger;
        c.maxAgeSeconds *= Habits.of(c.species).life;
    }

    /** Tira do mundo um bicho morto. Só {@code Simulation.die} chama. */
    void bury(Creature c, Chronicle.Cause cause) {
        if (cause == Chronicle.Cause.WOLF || cause == Chronicle.Cause.BEAST) {
            feedPack(c);
        }
        grid.remove(c);
        pool.despawn(c);
        // Os dois que toda vila conhece fazem falta; depois chega outro grupo, de fora.
        if (--living[c.species.ordinal()] == 0 && (c.species == Species.DEER || c.species == Species.WOLF)) {
            Chronicle.Entry entry = simulation.tell(Chronicle.Kind.ANIMALS_GONE, cause, c);
            entry.person = Chronicle.NONE;
            entry.amount = c.species.ordinal();
        }
    }

    /** Quem estava na caçada come. */
    private void feedPack(Creature prey) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if (Habits.of(c.species).eats(prey.species) && c.state == CreatureState.HUNTING
                    && c.distanceTo(prey) <= 3f) {
                c.hunger = Math.max(0f, c.hunger - 0.7f);
                c.state = CreatureState.EATING;
                c.targetTile = -1;
            }
        }
    }

    CreatureGrid grid() {
        return grid;
    }

    // ------------------------------------------------------------------ passo

    void step(float dt) {
        desperate = 0;
        tick = (tick + 1) % LOOK_EVERY;
        if (++sinceArrival >= ARRIVAL_STEPS) {
            sinceArrival = 0;
            bringBack();
        }
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            stepAnimal(pool.activeAt(i), dt);
        }
    }

    private int sinceArrival;

    /** Uma espécie que quase sumiu ganha um grupo novo, vindo de fora. É assim também que ela chega a um mundo antigo. */
    private void bringBack() {
        if (!simulation.laws().isOn(Laws.Law.ANIMAL_BIRTHS)) {
            return;
        }
        for (Species species : Species.VALUES) {
            if (species.isAnimal() && Habits.of(species).returns && living[species.ordinal()] < TOO_FEW
                    && pool.activeCount() + Habits.of(species).groupMax < pool.capacity()
                    && placeGroup(species, simulation.rng().range(Habits.of(species).groupMin,
                    Habits.of(species).groupMax), simulation.rng())) {
                return; // um de cada vez
            }
        }
    }

    private void stepAnimal(Creature c, float dt) {
        Habits habits = Habits.of(c.species);
        boolean aloft = habits.home == Habits.Home.AIR;
        if (simulation.grows(c)) {
            c.age += dt;
        }
        c.reproductionCooldown -= dt;
        if (simulation.hungerOn()) {
            c.hunger = Math.min(1f, c.hunger + c.metabolicRate * dt);
        } else {
            c.hunger = simulation.sated(c.hunger, dt);
        }
        if (c.hunger >= 1f && simulation.hungerOn()) {
            c.applyDamage(config.starvationDamagePerSecond * 0.4f * dt, Creature.CAUSE_STARVATION);
        } else if (c.health < 1f) {
            c.health = Math.min(1f, c.health + config.healthRegenPerSecond * dt);
        }
        TileType ground = world.tileAtUnsafe(c.tileX(), c.tileY());
        if (ground.hazardous() && !aloft) {
            simulation.hurtByGround(c, ground, dt);
        }
        if (habits.home == Habits.Home.WATER && !ground.isWater()) {
            c.applyDamage(STRANDED_DAMAGE * dt, Creature.CAUSE_HAZARDOUS_TERRAIN);
        }
        if (!aloft) {
            simulation.fire().scorch(c, dt);
        }
        if (habits.manEater && c.hunger >= DESPERATE_HUNGER || habits.charges && c.state == CreatureState.HUNTING) {
            c.applyDamage(simulation.adultsNear(c, DEFENSE_TILES) * DEFENSE_PER_SECOND * dt,
                    Creature.CAUSE_COMBAT);
        }
        float bites = bitesAround(c);
        if (bites > 0f) {
            c.applyDamage(bites * (habits.hides && c.state == CreatureState.FLEEING ? SHELL : 1f) * dt, biterCause);
        }
        if (simulation.resolveDeath(c)) {
            return;
        }
        if (!habits.lives(ground)) {
            if (habits.home != Habits.Home.WATER) {
                simulation.escape(c, dt, grid);
            }
        } else if (habits.home != Habits.Home.WATER && simulation.isInDanger(c)) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            run(c, simulation.awayX(), simulation.awayY(), dt);
        } else if (habits.hunts) {
            stepHunter(c, habits, dt);
        } else {
            stepGrazer(c, habits, dt);
        }
    }

    private boolean isTurnOf(Creature c) {
        return (c.id + tick) % LOOK_EVERY == 0;
    }

    // -------------------------------------------- quem pasta ou cata na água

    private void stepGrazer(Creature c, Habits habits, float dt) {
        boolean looks = c.state == CreatureState.FLEEING || isTurnOf(c);
        Creature threat = looks ? nearestHunterOf(c, FEAR_OF_WOLF) : null;
        if (threat == null && looks && !habits.tame && habits.home != Habits.Home.WATER) {
            threat = simulation.nearestPerson(c, FEAR_OF_PEOPLE);
        }
        if (threat != null && habits.charges && c.isAdult(config) && c.health > 0.45f) {
            charge(c, threat, habits, dt);
            return;
        }
        if (c.state == CreatureState.HUNTING) {
            // Entre uma olhada e outra segue na investida.
            if (!isTurnOf(c) && c.targetTile >= 0 && !walkTo(c, c.targetTile, habits.run, dt)) {
                desperate++;
                return;
            }
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
        }
        if (threat != null && habits.hides) {
            c.state = CreatureState.FLEEING; // dentro do casco, parado
            c.targetTile = -1;
            return;
        }
        if (threat != null) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            runFrom(c, threat, dt);
            return;
        }
        if (habits.home == Habits.Home.LAND && isInTown(c)) {
            c.state = CreatureState.FLEEING; // enxotado: rua e roça não são pasto
            c.targetTile = -1;
            run(c, townAwayX, townAwayY, dt * SHOOED_PACE);
            return;
        }
        if (c.state == CreatureState.FLEEING) {
            c.state = CreatureState.WANDERING;
        }
        int tile = world.index(c.tileX(), c.tileY());
        if (c.state == CreatureState.EATING) {
            c.hunger -= foodMap.consume(tile, config.eatingRate * 0.35f * dt) * config.hungerReliefPerFood;
            if (c.hunger <= 0f || foodMap.amountAt(tile) < FoodMap.EDIBLE_THRESHOLD) {
                c.hunger = Math.max(0f, c.hunger);
                c.state = CreatureState.WANDERING;
            }
            return;
        }
        if (c.hunger >= GRAZING_HUNGER) {
            if (c.targetTile < 0) {
                c.state = CreatureState.SEEKING_FOOD;
                c.targetTile = pastureNear(c);
            }
            if (c.targetTile < 0 || walkTo(c, c.targetTile, habits.walk, dt)) {
                c.targetTile = -1;
                if (foodMap.isEdible(world.index(c.tileX(), c.tileY()))) {
                    c.state = CreatureState.EATING;
                }
            }
            return;
        }
        c.state = CreatureState.WANDERING;
        breed(c, habits);
        roam(c, HERD_TILES, dt);
    }

    /** Vira-se e vai para cima de quem o ameaça. */
    private void charge(Creature c, Creature threat, Habits habits, float dt) {
        c.state = CreatureState.HUNTING;
        c.targetTile = world.index(threat.tileX(), threat.tileY());
        desperate++;
        if (c.distanceTo(threat) > BITE_TILES * 0.6f) {
            walkTo(c, threat.x, threat.y, habits.run, dt);
        }
    }

    /** Quem come {@code c}, o mais perto até {@code best} tiles, ou {@code null}. */
    private Creature nearestHunterOf(Creature c, float best) {
        Creature found = null;
        int lastColumn = grid.columnOf(c.x + best);
        int lastRow = grid.rowOf(c.y + best);
        for (int row = grid.rowOf(c.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    if (!Habits.of(other.species).eats(c.species)) {
                        continue;
                    }
                    float distance = c.distanceTo(other);
                    if (distance < best || distance == best && found != null && other.id < found.id) {
                        best = distance;
                        found = other;
                    }
                }
            }
        }
        return found;
    }

    /** O melhor capim entre alguns lugares em volta. */
    private int pastureNear(Creature c) {
        Rng rng = simulation.rng();
        int best = -1;
        float most = ENOUGH_GRASS;
        for (int i = 0; i < 6; i++) {
            int x = c.tileX() + rng.range(-GRAZING_TILES, GRAZING_TILES);
            int y = c.tileY() + rng.range(-GRAZING_TILES, GRAZING_TILES);
            if (world.inBounds(x, y) && feedsOn(c.species, world.tileAtUnsafe(x, y))
                    && foodMap.amountAt(x, y) > most && !entersTown(x, y)
                    && (c.species != Species.TURTLE || isByWater(x, y))) {
                best = world.index(x, y);
                most = foodMap.amountAt(best);
            }
        }
        return best;
    }

    /** O gaivão e o cardume comem no raso; o cascudo, dos dois lados; os outros, na terra. */
    private static boolean feedsOn(Species species, TileType type) {
        switch (species) {
            case GULL:
            case FISH:   return type == TileType.SHALLOW_WATER;
            case TURTLE: return type == TileType.SHALLOW_WATER || type.walkable();
            default:     return type.walkable();
        }
    }

    private void runFrom(Creature c, Creature threat, float dt) {
        float dx = c.x - threat.x;
        float dy = c.y - threat.y;
        float distance = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
        run(c, dx / distance, dy / distance, dt);
    }

    private void run(Creature c, float dx, float dy, float dt) {
        float stride = c.speedTilesPerSecond * Habits.of(c.species).run * dt;
        float x = dx * stride;
        float y = dy * stride;
        // Barrado pela água, foge pela margem.
        if (!moveTo(c, c.x + x, c.y + y) && !moveTo(c, c.x - y, c.y + x)) {
            moveTo(c, c.x + y, c.y - x);
        }
    }

    // -------------------------------------------------------------- quem caça

    private void stepHunter(Creature c, Habits habits, float dt) {
        // Gente assusta quem caça, até a fome falar mais alto.
        boolean looks = c.state == CreatureState.FLEEING || isTurnOf(c);
        Creature person = looks && c.hunger < DESPERATE_HUNGER && habits.home == Habits.Home.LAND ? simulation.nearestPerson(c, FEAR_OF_PEOPLE) : null;
        if (person != null) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            runFrom(c, person, dt);
            return;
        }
        if (c.hunger >= HUNTING_HUNGER) {
            boolean starving = habits.manEater && c.hunger >= DESPERATE_HUNGER;
            desperate += starving ? 1 : 0;
            // Procurar longe custa caro: só na vez dele. Entre uma e outra,
            // corre para onde viu a caça.
            boolean turn = isTurnOf(c);
            Creature prey = nearestPrey(c, habits, turn ? habits.sight : CLOSE_TILES);
            if (prey == null && !turn && c.state == CreatureState.HUNTING && c.targetTile >= 0) {
                walkTo(c, c.targetTile, habits.run, dt);
                return;
            }
            if (prey == null && turn && starving) {
                prey = simulation.nearestPerson(c, PERSON_SIGHT);
                if (prey != null && (habits.home == Habits.Home.WATER
                        ? !hasWaterAround(c.species, prey.tileX(), prey.tileY())
                        : nearVillage(prey.x, prey.y))) {
                    prey = null;
                }
            }
            if (prey != null) {
                c.state = CreatureState.HUNTING;
                c.targetTile = world.index(prey.tileX(), prey.tileY());
                if (c.distanceTo(prey) > BITE_TILES * 0.6f) {
                    walkTo(c, prey.x, prey.y, habits.run, dt);
                }
                return;
            }
        } else if (c.state != CreatureState.EATING || simulation.rng().chance(dt / 4f)) {
            c.state = CreatureState.WANDERING;
            breed(c, habits);
        } else {
            return; // parado, comendo a caça
        }
        if (c.state == CreatureState.HUNTING || c.state == CreatureState.FLEEING) {
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
        }
        roam(c, 12f, dt);
    }

    /**
     * Quanto dano por segundo este bicho leva dos outros: de quem o caça,
     * se ele já foge ou reage; e, se ele caça, de quem investe contra ele.
     */
    private float bitesAround(Creature c) {
        boolean noticed = c.state == CreatureState.FLEEING || c.state == CreatureState.HUNTING;
        boolean hunter = Habits.of(c.species).hunts;
        if (!noticed && !hunter && Habits.of(c.species).home == Habits.Home.LAND) {
            return 0f;
        }
        return bites(c, false);
    }

    private float bites(Creature victim, boolean person) {
        float sum = 0f;
        int lastColumn = grid.columnOf(victim.x + BITE_TILES);
        int lastRow = grid.rowOf(victim.y + BITE_TILES);
        for (int row = grid.rowOf(victim.y - BITE_TILES); row <= lastRow; row++) {
            for (int column = grid.columnOf(victim.x - BITE_TILES); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature c = pool.bySlot(s);
                    Habits habits = Habits.of(c.species);
                    if (habits.bite == 0f) {
                        continue;
                    }
                    boolean strikes = habits.charges
                            ? c.state == CreatureState.HUNTING && (person || Habits.of(victim.species).eats(c.species))
                            : person ? habits.manEater && c.hunger >= DESPERATE_HUNGER
                            : habits.eats(victim.species) && c.hunger >= HUNTING_HUNGER;
                    if (strikes && c.distanceTo(victim) <= BITE_TILES) {
                        sum += habits.bite;
                        biterCause = c.species == Species.WOLF ? Creature.CAUSE_WOLF : Creature.CAUSE_BEAST;
                    }
                }
            }
        }
        return sum;
    }

    /** O dano por segundo que os bichos fazem a esta pessoa agora. Quase sempre nenhum está tão faminto. */
    float bitesOn(Creature person) {
        return desperate == 0 ? 0f : bites(person, true);
    }

    /** De quem foi a última mordida que {@link #bitesOn} achou. */
    String biterCause() {
        return biterCause;
    }

    /** A caça mais perto, até {@code best} tiles, ou {@code null}. */
    private Creature nearestPrey(Creature c, Habits habits, float best) {
        Creature found = null;
        int lastColumn = grid.columnOf(c.x + best);
        int lastRow = grid.rowOf(c.y + best);
        for (int row = grid.rowOf(c.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    if (!habits.eats(other.species) || !canReach(c, habits, other)) {
                        continue;
                    }
                    float distance = c.distanceTo(other);
                    // No empate vale o mais velho, e não a ordem da grade.
                    if (distance < best || distance == best && found != null && other.id < found.id) {
                        best = distance;
                        found = other;
                    }
                }
            }
        }
        return found;
    }

    /** O tubarão não sai da água, e o urso só pesca da beira. */
    private boolean canReach(Creature c, Habits habits, Creature prey) {
        return habits.lives(world.tileAtUnsafe(prey.tileX(), prey.tileY()))
                || c.species == Species.BEAR && c.distanceTo(prey) <= BITE_TILES;
    }

    // ------------------------------------------------------------------ comum

    /** Um filhote, se há par por perto e o lugar não está cheio. */
    private void breed(Creature c, Habits habits) {
        float reach = habits.herdTiles;
        if (living[c.species.ordinal()] >= habits.most
                || !habits.hunts && pool.activeCount() + KEPT_FOR_HUNTERS >= pool.capacity() && pool.capacity() > 2 * KEPT_FOR_HUNTERS
                || c.reproductionCooldown > 0f || c.age < config.adultAgeSeconds || c.health < 0.6f
                || !simulation.laws().isOn(Laws.Law.ANIMAL_BIRTHS)) {
            return;
        }
        int around = 0;
        Creature mate = null;
        int lastColumn = grid.columnOf(c.x + reach);
        int lastRow = grid.rowOf(c.y + reach);
        for (int row = grid.rowOf(c.y - reach); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - reach); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    if (other == c || other.species != c.species || c.distanceTo(other) > reach) {
                        continue;
                    }
                    around++;
                    // Entre os que podem, o mais velho de casa: a ordem da grade não vale.
                    if (other.age >= config.adultAgeSeconds && (mate == null || other.id < mate.id)) {
                        mate = other;
                    }
                }
            }
        }
        c.reproductionCooldown = 4f; // sem par ou sem espaço, tenta de novo daqui a pouco
        if (mate == null || around >= habits.herd) {
            return;
        }
        Inheritance.cross(c.genome, mate.genome, draft, simulation.rng());
        Inheritance.mutate(draft, config.mutationRatePerBlock, simulation.rng());
        if (add(c.species, c.x, c.y) != null) {
            c.reproductionCooldown = habits.cooldown;
            c.hunger = Math.min(1f, c.hunger + 0.2f);
        }
    }

    /** Anda, para, olha em volta e às vezes volta para perto dos seus. */
    private void roam(Creature c, float reach, float dt) {
        Rng rng = simulation.rng();
        Habits habits = Habits.of(c.species);
        if (c.targetTile >= 0) {
            if (walkTo(c, c.targetTile, habits.walk, dt)) {
                c.targetTile = -1;
            }
            return;
        }
        if (!rng.chance(dt / habits.rest)) {
            return;
        }
        boolean hunter = habits.hunts;
        Creature friend = rng.chance(0.5f) ? nearest(c, c.species, 2f * reach) : null;
        float x = friend == null ? c.x : friend.x;
        float y = friend == null ? c.y : friend.y;
        int radius = habits.home == Habits.Home.AIR ? 9 : hunter ? 7 : 4;
        int tileX = (int) x + rng.range(-radius, radius);
        int tileY = (int) y + rng.range(-radius, radius);
        if (world.inBounds(tileX, tileY) && isGoodFor(c.species, world.tileAtUnsafe(tileX, tileY))
                && !(hunter && nearVillage(tileX, tileY)) && !entersTown(tileX, tileY) && isInRange(c.species, tileX, tileY)
                && !entersTown((tileX + c.tileX()) / 2, (tileY + c.tileY()) / 2) // nem corta caminho por ela
                && (c.species != Species.TURTLE || isByWater(tileX, tileY) || !isByWater(c.tileX(), c.tileY()))) {
            c.targetTile = world.index(tileX, tileY);
        }
    }

    /** Até onde o cascudo se afasta da água. */
    private static final int SHORE_TILES = 2;

    private boolean isByWater(int x, int y) {
        for (int dy = -SHORE_TILES; dy <= SHORE_TILES; dy++) {
            for (int dx = -SHORE_TILES; dx <= SHORE_TILES; dx++) {
                if (world.inBounds(x + dx, y + dy) && world.tileAtUnsafe(x + dx, y + dy).isWater()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** O corpo comprido precisa de água dos dois lados; o cardume cabe mais perto da praia, e ali está a salvo. */
    private boolean hasWaterAround(Species species, int x, int y) {
        int reach = species == Species.SHARK ? 2 : 1;
        for (int dx = -reach; dx <= reach; dx++) {
            if (!world.inBounds(x + dx, y) || !Habits.of(species).lives(world.tileAtUnsafe(x + dx, y))) {
                return false;
            }
        }
        return true;
    }

    /** O gaivão não larga a costa, e quem é da água não vai para o mar aberto. */
    private boolean isInRange(Species species, int x, int y) {
        if (species != Species.GULL && species != Species.FISH && species != Species.SHARK) {
            return true;
        }
        if (species != Species.GULL && !hasWaterAround(species, x, y)) {
            return false;
        }
        for (int dy = -3; dy <= 3; dy += 3) {
            for (int dx = -3; dx <= 3; dx += 3) {
                if (world.inBounds(x + dx, y + dy)
                        && world.tileAtUnsafe(x + dx, y + dy) == (species == Species.GULL ? TileType.BEACH
                        : TileType.SHALLOW_WATER)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** O bicho da espécie mais perto, até {@code best} tiles, ou {@code null}. */
    private Creature nearest(Creature c, Species species, float best) {
        if (living[species.ordinal()] == 0) {
            return null;
        }
        Creature found = null;
        int lastColumn = grid.columnOf(c.x + best);
        int lastRow = grid.rowOf(c.y + best);
        for (int row = grid.rowOf(c.y - best); row <= lastRow; row++) {
            for (int column = grid.columnOf(c.x - best); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature other = pool.bySlot(s);
                    if (other == c || other.species != species) {
                        continue;
                    }
                    float distance = c.distanceTo(other);
                    // No empate vale o mais velho, e não a ordem da grade.
                    if (distance < best || distance == best && found != null && other.id < found.id) {
                        best = distance;
                        found = other;
                    }
                }
            }
        }
        return found;
    }

    private boolean walkTo(Creature c, int tile, float pace, float dt) {
        return walkTo(c, tile % world.width() + 0.5f, tile / world.width() + 0.5f, pace, dt);
    }

    /** @return {@code true} quando chegou, ou quando não dá para seguir */
    private boolean walkTo(Creature c, float x, float y, float pace, float dt) {
        float dx = x - c.x;
        float dy = y - c.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance <= config.arrivalDistanceTiles) {
            return true;
        }
        float step = Math.min(1f, c.speedTilesPerSecond * pace * dt / distance);
        return !moveTo(c, c.x + dx * step, c.y + dy * step);
    }

    private boolean moveTo(Creature c, float x, float y) {
        if (x < 0f || y < 0f || !world.inBounds((int) x, (int) y)
                || !Habits.of(c.species).lives(world.tileAtUnsafe((int) x, (int) y))
                || simulation.customs().keepsOut(c, (int) x, (int) y)) {
            return false;
        }
        c.x = x;
        c.y = y;
        grid.place(c);
        return true;
    }

    // ------------------------------------------------------ salvar e carregar

    void writeTo(DataOutput out) throws IOException {
        out.writeInt(desperate);
        out.writeByte(tick);
        out.writeShort(sinceArrival);
        pool.writeTo(out);
    }

    static Wildlife readFrom(DataInput in, int version, Simulation simulation) throws IOException {
        int desperate = in.readInt();
        int tick = in.readByte();
        int sinceArrival = version >= 21 ? in.readShort() : 0;
        Wildlife wildlife = new Wildlife(simulation,
                CreaturePool.readFrom(in, version, simulation.world().tileCount(), 0));
        wildlife.desperate = desperate;
        wildlife.tick = tick;
        wildlife.sinceArrival = sinceArrival;
        return wildlife;
    }
}
