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
 * Os bichos: cervos, que pastam em bando e fogem, e lobos, que os caçam.
 *
 * <p>Um bicho é uma {@link Creature} como a gente, com genoma, fome e
 * velhice, mas mora em um pool à parte: quem conta gente, vila ou guerra não
 * precisa saber que eles existem. A vida deles só cai por
 * {@link Creature#applyDamage}, e a morte termina em {@code Simulation.die},
 * como a de todo mundo.
 *
 * <p>O cervo come o mesmo capim que a gente come. O lobo evita vila; com
 * muita fome e sem cervo por perto, ataca quem anda longe dela, e apanha de
 * quem estiver em volta. Os números e por quê: docs/decisoes/0018-natureza-viva.md.
 */
public final class Wildlife {

    /** Fome por segundo, sobre a da gente. O lobo aguenta muito mais. */
    private static final float DEER_HUNGER = 0.5f;
    private static final float WOLF_HUNGER = 0.16f;

    /** Velocidade sobre a da gente: passeio, fuga e caça. */
    private static final float WALK = 0.45f;
    private static final float FLEE = 1.35f;
    private static final float CHASE = 1.6f;

    private static final float DEER_LIFE = 1.3f;
    private static final float WOLF_LIFE = 2f;

    /** De que distância o cervo foge do lobo, e de gente. */
    private static final float FEAR_OF_WOLF = 4.5f;
    private static final float FEAR_OF_PEOPLE = 2.2f;

    private static final float WOLF_SIGHT = 11f;
    private static final float CLOSE_TILES = 2.5f;
    private static final float BITE_TILES = 1f;
    static final float BITE_PER_SECOND = 0.7f;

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
    private static final int HERD = 8;
    private static final float PACK_TILES = 28f;
    private static final int PACK = 4;
    private static final float DEER_COOLDOWN = 38f;
    private static final float WOLF_COOLDOWN = 90f;

    /** Quanto um bicho parado espera, em média, até andar de novo. */
    private static final float REST_SECONDS = 2.5f;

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

    /** Quantos lobos estão com fome bastante para atacar gente, no passo atual. */
    private int desperate;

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
        grid.rebuild(pool);
    }

    private void placeGroup(Species species, int size, Rng rng) {
        for (int attempt = 0; attempt < 200; attempt++) {
            int x = rng.nextInt(world.width());
            int y = rng.nextInt(world.height());
            if (species == Species.WOLF && pool.activeCount() > 0) {
                // Perto de um bando: alcateia que começa sem caça morre logo.
                Creature near = pool.activeAt(rng.nextInt(pool.activeCount()));
                x = near.tileX() + rng.range(-PACK_START_TILES, PACK_START_TILES);
                y = near.tileY() + rng.range(-PACK_START_TILES, PACK_START_TILES);
            }
            if (!world.inBounds(x, y) || !isPasture(x, y) || nearVillage(x, y)) {
                continue;
            }
            for (int i = 0; i < 4 * size && size > 0; i++) {
                int atX = x + rng.range(-2, 2);
                int atY = y + rng.range(-2, 2);
                if (world.inBounds(atX, atY) && world.tileAtUnsafe(atX, atY).isFirm()) {
                    Inheritance.random(draft, rng);
                    Creature c = add(species, atX + 0.5f, atY + 0.5f);
                    if (c == null) {
                        return;
                    }
                    c.age = rng.range(0f, config.adultAgeSeconds * 2f);
                    c.reproductionCooldown = rng.range(0f, DEER_COOLDOWN);
                    size--;
                }
            }
            return;
        }
    }

    private boolean isPasture(int x, int y) {
        TileType type = world.tileAtUnsafe(x, y);
        return type.walkable() && type.fertility() >= 0.3f;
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
        if (living[Species.DEER.ordinal()] + living[Species.WOLF.ordinal()] >= config.maxAnimals) {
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
        boolean wolf = c.species == Species.WOLF;
        c.metabolicRate *= wolf ? WOLF_HUNGER : DEER_HUNGER;
        c.maxAgeSeconds *= wolf ? WOLF_LIFE : DEER_LIFE;
    }

    /** Tira do mundo um bicho morto. Só {@code Simulation.die} chama. */
    void bury(Creature c, Chronicle.Cause cause) {
        if (cause == Chronicle.Cause.WOLF) {
            feedPack(c);
        }
        grid.remove(c);
        pool.despawn(c);
        if (--living[c.species.ordinal()] == 0) {
            Chronicle.Entry entry = simulation.tell(Chronicle.Kind.ANIMALS_GONE, cause, c);
            entry.person = Chronicle.NONE;
            entry.amount = c.species.ordinal();
        }
    }

    /** Quem estava na caçada come. */
    private void feedPack(Creature prey) {
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            Creature c = pool.activeAt(i);
            if (c.species == Species.WOLF && c.distanceTo(prey) <= 3f) {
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
        for (int i = pool.activeCount() - 1; i >= 0; i--) {
            stepAnimal(pool.activeAt(i), dt);
        }
    }

    private void stepAnimal(Creature c, float dt) {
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
        if (ground.hazardous()) {
            simulation.hurtByGround(c, ground, dt);
        }
        simulation.fire().scorch(c, dt);
        boolean wolf = c.species == Species.WOLF;
        if (wolf) {
            if (c.hunger >= DESPERATE_HUNGER) {
                c.applyDamage(simulation.adultsNear(c, DEFENSE_TILES) * DEFENSE_PER_SECOND * dt,
                        Creature.CAUSE_COMBAT);
            }
        } else if (c.state == CreatureState.FLEEING) {
            c.applyDamage(bitersAround(c, HUNTING_HUNGER) * BITE_PER_SECOND * dt, Creature.CAUSE_WOLF);
        }
        if (simulation.resolveDeath(c)) {
            return;
        }
        if (!ground.walkable()) {
            simulation.escape(c, dt, grid);
        } else if (simulation.isInDanger(c)) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            run(c, simulation.awayX(), simulation.awayY(), dt);
        } else if (wolf) {
            stepWolf(c, dt);
        } else {
            stepDeer(c, dt);
        }
    }

    private boolean isTurnOf(Creature c) {
        return (c.id + tick) % LOOK_EVERY == 0;
    }

    // ----------------------------------------------------------------- cervos

    private void stepDeer(Creature c, float dt) {
        boolean looks = c.state == CreatureState.FLEEING || isTurnOf(c);
        Creature threat = looks ? nearest(c, Species.WOLF, FEAR_OF_WOLF) : null;
        if (threat == null && looks) {
            threat = simulation.nearestPerson(c, FEAR_OF_PEOPLE);
        }
        if (threat != null) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            runFrom(c, threat, dt);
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
            if (c.targetTile < 0 || walkTo(c, c.targetTile, WALK, dt)) {
                c.targetTile = -1;
                if (foodMap.isEdible(world.index(c.tileX(), c.tileY()))) {
                    c.state = CreatureState.EATING;
                }
            }
            return;
        }
        c.state = CreatureState.WANDERING;
        breed(c, HERD_TILES, HERD, DEER_COOLDOWN);
        roam(c, HERD_TILES, dt);
    }

    /** O melhor capim entre alguns lugares em volta. */
    private int pastureNear(Creature c) {
        Rng rng = simulation.rng();
        int best = -1;
        float most = ENOUGH_GRASS;
        for (int i = 0; i < 6; i++) {
            int x = c.tileX() + rng.range(-GRAZING_TILES, GRAZING_TILES);
            int y = c.tileY() + rng.range(-GRAZING_TILES, GRAZING_TILES);
            if (world.inBounds(x, y) && world.tileAtUnsafe(x, y).walkable()
                    && foodMap.amountAt(x, y) > most) {
                best = world.index(x, y);
                most = foodMap.amountAt(best);
            }
        }
        return best;
    }

    private void runFrom(Creature c, Creature threat, float dt) {
        float dx = c.x - threat.x;
        float dy = c.y - threat.y;
        float distance = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
        run(c, dx / distance, dy / distance, dt);
    }

    private void run(Creature c, float dx, float dy, float dt) {
        float stride = c.speedTilesPerSecond * FLEE * dt;
        float x = dx * stride;
        float y = dy * stride;
        // Barrado pela água, foge pela margem.
        if (!moveTo(c, c.x + x, c.y + y) && !moveTo(c, c.x - y, c.y + x)) {
            moveTo(c, c.x + y, c.y - x);
        }
    }

    // ------------------------------------------------------------------ lobos

    private void stepWolf(Creature c, float dt) {
        // Gente assusta o lobo, até a fome falar mais alto.
        boolean looks = c.state == CreatureState.FLEEING || isTurnOf(c);
        Creature person = looks && c.hunger < DESPERATE_HUNGER ? simulation.nearestPerson(c, FEAR_OF_PEOPLE) : null;
        if (person != null) {
            c.state = CreatureState.FLEEING;
            c.targetTile = -1;
            runFrom(c, person, dt);
            return;
        }
        if (c.hunger >= HUNTING_HUNGER) {
            boolean starving = c.hunger >= DESPERATE_HUNGER;
            desperate += starving ? 1 : 0;
            // Procurar longe custa caro: só na vez dele. Entre uma e outra,
            // corre para onde viu a caça.
            boolean turn = isTurnOf(c);
            Creature prey = nearest(c, Species.DEER, turn ? WOLF_SIGHT : CLOSE_TILES);
            if (prey == null && !turn && c.state == CreatureState.HUNTING && c.targetTile >= 0) {
                walkTo(c, c.targetTile, CHASE, dt);
                return;
            }
            if (prey == null && turn && starving) {
                prey = simulation.nearestPerson(c, PERSON_SIGHT);
                if (prey != null && nearVillage(prey.x, prey.y)) {
                    prey = null;
                }
            }
            if (prey != null) {
                c.state = CreatureState.HUNTING;
                c.targetTile = world.index(prey.tileX(), prey.tileY());
                if (c.distanceTo(prey) > BITE_TILES * 0.6f) {
                    walkTo(c, prey.x, prey.y, CHASE, dt);
                }
                return;
            }
        } else if (c.state != CreatureState.EATING || simulation.rng().chance(dt / 4f)) {
            c.state = CreatureState.WANDERING;
            breed(c, PACK_TILES, PACK, WOLF_COOLDOWN);
        } else {
            return; // parado, comendo a caça
        }
        if (c.state == CreatureState.HUNTING || c.state == CreatureState.FLEEING) {
            c.state = CreatureState.WANDERING;
            c.targetTile = -1;
        }
        roam(c, 12f, dt);
    }

    /** Quantos lobos com fome estão ao alcance de morder {@code prey}. */
    private int bitersAround(Creature prey, float hunger) {
        if (living[Species.WOLF.ordinal()] == 0) {
            return 0;
        }
        int biters = 0;
        int lastColumn = grid.columnOf(prey.x + BITE_TILES);
        int lastRow = grid.rowOf(prey.y + BITE_TILES);
        for (int row = grid.rowOf(prey.y - BITE_TILES); row <= lastRow; row++) {
            for (int column = grid.columnOf(prey.x - BITE_TILES); column <= lastColumn; column++) {
                for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
                    Creature c = pool.bySlot(s);
                    if (c.species == Species.WOLF && c.hunger >= hunger && c.distanceTo(prey) <= BITE_TILES) {
                        biters++;
                    }
                }
            }
        }
        return biters;
    }

    /** Lobos mordendo esta pessoa agora. Quase sempre nenhum lobo está tão faminto. */
    int bitersOf(Creature person) {
        return desperate == 0 ? 0 : bitersAround(person, DESPERATE_HUNGER);
    }

    // ------------------------------------------------------------------ comum

    /** Um filhote, se há par por perto e o lugar não está cheio. */
    private void breed(Creature c, float reach, int most, float cooldown) {
        if (c.reproductionCooldown > 0f || c.age < config.adultAgeSeconds || c.health < 0.6f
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
        if (mate == null || around >= most) {
            return;
        }
        Inheritance.cross(c.genome, mate.genome, draft, simulation.rng());
        Inheritance.mutate(draft, config.mutationRatePerBlock, simulation.rng());
        if (add(c.species, c.x, c.y) != null) {
            c.reproductionCooldown = cooldown;
            c.hunger = Math.min(1f, c.hunger + 0.2f);
        }
    }

    /** Anda, para, olha em volta e às vezes volta para perto dos seus. */
    private void roam(Creature c, float reach, float dt) {
        Rng rng = simulation.rng();
        if (c.targetTile >= 0) {
            if (walkTo(c, c.targetTile, WALK, dt)) {
                c.targetTile = -1;
            }
            return;
        }
        if (!rng.chance(dt / REST_SECONDS)) {
            return;
        }
        boolean wolf = c.species == Species.WOLF;
        Creature friend = rng.chance(0.5f) ? nearest(c, c.species, 2f * reach) : null;
        float x = friend == null ? c.x : friend.x;
        float y = friend == null ? c.y : friend.y;
        int radius = wolf ? 7 : 4;
        int tileX = (int) x + rng.range(-radius, radius);
        int tileY = (int) y + rng.range(-radius, radius);
        if (world.inBounds(tileX, tileY) && world.tileAtUnsafe(tileX, tileY).isFirm()
                && !(wolf && nearVillage(tileX, tileY))) {
            c.targetTile = world.index(tileX, tileY);
        }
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
                || !world.tileAtUnsafe((int) x, (int) y).walkable()) {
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
        pool.writeTo(out);
    }

    static Wildlife readFrom(DataInput in, int version, Simulation simulation) throws IOException {
        int desperate = in.readInt();
        int tick = in.readByte();
        Wildlife wildlife = new Wildlife(simulation,
                CreaturePool.readFrom(in, version, simulation.world().tileCount(), 0));
        wildlife.desperate = desperate;
        wildlife.tick = tick;
        return wildlife;
    }
}
