package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WildlifeTest {

    private static final float STEP = 1f / 60f;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    /** Um campo sem gente, com bichos onde o mundo os pôs. */
    private static Simulation field(int size) {
        World world = new World(size, size, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % size, i / size, TileType.GRASSLAND);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        return new Simulation(world, config);
    }

    private static Creature first(Simulation sim, Species species) {
        CreaturePool pool = sim.wildlife().animals();
        for (int i = 0; i < pool.activeCount(); i++) {
            if (pool.activeAt(i).species == species) {
                return pool.activeAt(i);
            }
        }
        throw new AssertionError("não há " + species);
    }

    @ParameterizedTest
    @DisplayName("em vinte minutos, nem os lobos acabam com os cervos nem os cervos enchem o mundo")
    @ValueSource(longs = {12345L, 7L, 42L})
    void huntersAndPreyLiveTogether(long seed) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        run(sim, 1200f);
        int deer = sim.wildlife().count(Species.DEER);
        int wolves = sim.wildlife().count(Species.WOLF);
        assertTrue(wolves > 0 && deer > wolves, deer + " cervos e " + wolves + " lobos");
        assertTrue(deer + wolves < sim.config().maxAnimals, "encheu o teto de bichos");
    }

    @Test
    @DisplayName("lobo com fome persegue o cervo, o cervo foge, e quem cai alimenta o lobo")
    void aHungryWolfHunts() {
        Simulation sim = field(80);
        Creature wolf = first(sim, Species.WOLF);
        Creature deer = first(sim, Species.DEER);
        long id = deer.id;
        wolf.x = deer.x + 3f;
        wolf.y = deer.y;
        wolf.hunger = 0.7f;
        run(sim, 0.5f);
        assertEquals(CreatureState.HUNTING, wolf.state);
        int before = sim.wildlife().count(Species.DEER);
        float hungry = wolf.hunger;
        for (int i = 0; i < 3600 && wolf.hunger >= hungry - 0.3f; i++) {
            sim.step(STEP);
        }
        assertTrue(wolf.hunger < 0.4f, "não comeu em um minuto: fome " + wolf.hunger + ", " + before + " cervos, " + id);
    }

    @Test
    @DisplayName("lobo saciado não ataca, e cervo sem lobo por perto pasta e gasta o capim")
    void aFullWolfIsHarmless() {
        Simulation sim = field(80);
        CreaturePool pool = sim.wildlife().animals();
        for (int second = 0; second < 40; second++) {
            for (int i = 0; i < pool.activeCount(); i++) {
                if (pool.activeAt(i).species == Species.WOLF) {
                    pool.activeAt(i).hunger = 0f;
                }
            }
            run(sim, 1f);
        }
        assertEquals(0, sim.chronicle().historyCount());
        assertTrue(sim.foodMap().totalFood() < 80 * 80 * TileType.GRASSLAND.fertility() - 0.5f);
    }

    @Test
    @DisplayName("lobo desesperado mata quem anda sozinho, e a crônica diz que foi lobo")
    void aStarvingWolfAttacksPeople() {
        Simulation sim = field(80);
        CreaturePool pool = sim.wildlife().animals();
        for (int i = 0; i < pool.activeCount(); i++) {
            if (pool.activeAt(i).species == Species.DEER) {
                pool.activeAt(i).age = 10_000f;
            }
        }
        run(sim, 0.1f);
        Creature person = new PlayerPowers(sim).createAt(30, 30, Species.EARED);
        long id = person.id;
        Creature wolf = first(sim, Species.WOLF);
        wolf.x = 31f;
        wolf.y = 30.5f;
        wolf.hunger = 0.95f;
        person.age = 5f; // criança não se defende
        run(sim, 12f);
        assertEquals(1, sim.deathsByWolf());
        Chronicle.Entry death = sim.chronicle().life(0);
        assertEquals(Chronicle.Kind.DEATH, death.kind);
        assertEquals(Chronicle.Cause.WOLF, death.cause);
        assertEquals(id, death.person);
    }

    @Test
    @DisplayName("quando morre o último de uma espécie, a história conta, uma vez")
    void extinctionIsTold() {
        Simulation sim = field(80);
        CreaturePool pool = sim.wildlife().animals();
        for (int i = 0; i < pool.activeCount(); i++) {
            pool.activeAt(i).age = 10_000f;
        }
        run(sim, 1f);
        assertEquals(0, pool.activeCount());
        assertEquals(2, sim.chronicle().historyCount());
        assertEquals(Chronicle.Kind.ANIMALS_GONE, sim.chronicle().history(0).kind);
        assertEquals(Chronicle.Cause.OLD_AGE, sim.chronicle().history(0).cause);
        run(sim, 5f);
        assertEquals(2, sim.chronicle().historyCount());
    }

    /** Um mundo sem ninguém: metade campo, metade água rasa. */
    private static Simulation shore() {
        World world = new World(60, 60, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 60, i / 60, i % 60 < 30 ? TileType.GRASSLAND : TileType.SHALLOW_WATER);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        Simulation sim = new Simulation(world, config);
        CreaturePool pool = sim.wildlife().animals();
        while (pool.activeCount() > 0) {
            new PlayerPowers(sim).remove(pool.activeAt(0));
        }
        return sim;
    }

    private static Creature put(Simulation sim, Species species, int x, int y) {
        Creature c = new PlayerPowers(sim).createAnimalAt(x, y, species);
        c.age = 60f;
        c.reproductionCooldown = 9_999f;
        return c;
    }

    @ParameterizedTest
    @DisplayName("um mundo novo tem as doze espécies de bicho, e aos cinco minutos ainda tem")
    @ValueSource(longs = {12345L, 7L, 99L})
    void everyAnimalLivesHere(long seed) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        for (int minutes = 0; minutes <= 5; minutes += 5) {
            int kinds = 0;
            for (Species species : Species.VALUES) {
                if (!species.isPerson()) {
                    assertTrue(sim.wildlife().count(species) > 0, "sem " + species + " aos " + minutes + " minutos");
                    kinds++;
                }
            }
            assertEquals(12, kinds);
            run(sim, minutes == 0 ? 300f : 0f);
        }
    }

    @Test
    @DisplayName("cada bicho fica onde vive: o do mar não sobe à praia, o da terra não entra na água")
    void everyAnimalKeepsToItsPlace() {
        Simulation sim = shore();
        Species[] land = {Species.SHEEP, Species.BISON, Species.BEAR, Species.RABBIT, Species.BOAR};
        for (Species species : land) {
            put(sim, species, 27, 10 + 5 * species.ordinal() % 40);
        }
        put(sim, Species.SHARK, 40, 20);
        put(sim, Species.FISH, 40, 40);
        CreaturePool pool = sim.wildlife().animals();
        for (int second = 0; second < 120; second++) {
            run(sim, 1f);
            for (int i = 0; i < pool.activeCount(); i++) {
                Creature c = pool.activeAt(i);
                TileType under = sim.world().tileAt(c.tileX(), c.tileY());
                assertTrue(sim.wildlife().lives(c.species, under), c.species + " em " + under);
            }
        }
    }

    @Test
    @DisplayName("lanudo foge do lobo; bisonho e javardo adultos viram-se e investem")
    void someChargeInsteadOfFleeing() {
        for (Species species : new Species[] {Species.SHEEP, Species.BISON, Species.BOAR}) {
            Simulation sim = shore();
            Creature prey = put(sim, species, 10, 30);
            Creature wolf = put(sim, Species.WOLF, 13, 30);
            run(sim, 0.5f);
            assertEquals(species == Species.SHEEP ? CreatureState.FLEEING : CreatureState.HUNTING, prey.state, species + "");
            if (species != Species.SHEEP) {
                run(sim, 4f);
                assertTrue(wolf.health < 1f, species + " não feriu o lobo");
            }
        }
    }

    @Test
    @DisplayName("com o barbatão perto, o cascudo se fecha no casco e não sai do lugar")
    void theTurtleHidesInItsShell() {
        Simulation sim = shore();
        Creature turtle = put(sim, Species.TURTLE, 40, 30);
        put(sim, Species.SHARK, 43, 30);
        run(sim, 0.5f);
        float x = turtle.x;
        assertEquals(CreatureState.FLEEING, turtle.state);
        run(sim, 1f);
        assertEquals(x, turtle.x, 0.01f);
    }

    @Test
    @DisplayName("espécie nova que some volta num grupo; com os nascimentos proibidos, não volta")
    void lostAnimalsComeBack() {
        for (boolean allowed : new boolean[] {true, false}) {
            Simulation sim = shore();
            sim.laws().set(Laws.Law.ANIMAL_BIRTHS, allowed ? 1 : 0);
            run(sim, 200f);
            assertEquals(allowed, sim.wildlife().count(Species.SHEEP) > 0);
        }
    }
}
