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
}
