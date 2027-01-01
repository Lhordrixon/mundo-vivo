package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LabourTest {

    private static final float STEP = 1f / 60f;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    /** Um lugar só de um tipo de chão, com uma vila que o jogador povoou. */
    private static Simulation village(TileType type, int people, CreatureConfig config) {
        return village(type, people, config, Species.EARED);
    }

    private static Simulation village(TileType type, int people, CreatureConfig config, Species species) {
        World world = new World(60, 60, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 60, i / 60, type);
        }
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        Simulation sim = new Simulation(world, config);
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < people; i++) {
            powers.createAt(29 + i % 4, 29 + i / 4 % 4, species);
        }
        run(sim, 2f);
        assertEquals(1, sim.villages().countOf(0));
        return sim;
    }

    @Test
    @DisplayName("a vila que perde a lavoura inteira para o mar planta outra em outro lugar")
    void aDrownedFieldIsPlantedElsewhere() {
        Simulation sim = village(TileType.FOREST, 8, longLived());
        while (sim.works().plotOf(0, 0) == Villages.NONE) {
            sim.step(STEP);
        }
        int old = sim.works().plotOf(0, 0);
        for (int t = 0; t < Works.PLOT_TILES; t++) {
            int tile = sim.works().plotTile(old, t);
            sim.world().setTile(tile % 60, tile / 60, TileType.SHALLOW_WATER);
            sim.works().retile(tile);
        }
        run(sim, 60f);
        int next = sim.works().plotOf(0, 0);
        assertTrue(next != Villages.NONE && next != old, "sem lavoura nova");
        assertTrue(sim.works().isFieldOf(0, sim.works().plotTile(next, 0)));
    }

    private static CreatureConfig longLived() {
        CreatureConfig config = new CreatureConfig();
        config.maxAgeSeconds = 100_000f;
        return config;
    }

    @ParameterizedTest
    @DisplayName("a árvore cai antes de a madeira chegar ao depósito, no ombro de alguém; orelhudo planta outra no lugar")
    @ValueSource(ints = {0, 1})
    void woodComesFromATree(int people) {
        Species species = Species.PEOPLE[people];
        Simulation sim = village(TileType.FOREST, 8, longLived(), species);
        Works works = sim.works();
        boolean carried = false;
        // O quintal da vila também dá lenha: aqui só interessa a que alguém leva.
        while (sim.elapsedSeconds() < 200f && !carried) {
            Creature chopper = null;
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (sim.labour().jobOf(c) == Labour.Job.CHOP && sim.labour().isAtWork(c)) {
                    chopper = c;
                }
            }
            if (chopper == null) {
                sim.step(STEP);
                continue;
            }
            int tile = chopper.targetTile;
            while (chopper.state == CreatureState.WORKING) {
                assertEquals(FloraMap.Kind.TREE, sim.flora().kindAt(tile));
                sim.step(STEP);
            }
            if (chopper.cargo != Works.Good.WOOD) {
                continue; // a fome o tirou dali
            }
            assertEquals(species == Species.EARED ? FloraMap.Kind.TREE : FloraMap.Kind.NONE,
                    sim.flora().kindAt(tile));
            assertTrue(sim.flora().growthAt(tile) <= Labour.SAPLING, "a árvore continua grande");
            assertEquals(Labour.Job.CARRY, sim.labour().jobOf(chopper));
            int depot = works.depotOf(0);
            while (chopper.cargo == Works.Good.WOOD) {
                sim.step(STEP);
            }
            carried = sim.world().index(chopper.tileX(), chopper.tileY()) == depot;
        }
        assertTrue(carried, "ninguém levou madeira até o depósito");
    }

    @ParameterizedTest
    @DisplayName("em dez minutos as vilas têm casa, lavoura, moinho, fogo e chão batido, e a mata em volta diminui")
    @ValueSource(longs = {2026L, 7L, 42L})
    void villagesBuildThemselves(long seed) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        int trees = sim.flora().count(FloraMap.Kind.TREE);
        run(sim, 600f);
        Works works = sim.works();
        int houses = 0;
        int mills = 0;
        int fires = 0;
        int trodden = 0;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            houses += sim.villages().villageAt(tile) != Villages.NONE
                    && sim.villages().levelOf(tile) > Villages.TENT ? 1 : 0;
            trodden += sim.trails().levelAt(tile) == 2 ? 1 : 0;
        }
        for (int v = 0; v < Villages.CAPACITY; v++) {
            mills += works.millOf(v) != Villages.NONE ? 1 : 0;
            fires += works.isLit(v) ? 1 : 0;
        }
        assertTrue(houses > 60, "casas de verdade: " + houses);
        assertTrue(mills > 5, "moinhos: " + mills);
        assertTrue(fires > 5, "fogueiras acesas: " + fires);
        assertTrue(trodden > 50, "chão batido: " + trodden);
        assertTrue(sim.flora().count(FloraMap.Kind.TREE) < trees, "ninguém cortou nada");
        assertTrue(sim.population() > 60, "a vila trabalha e acaba: " + sim.population());
    }

    @Test
    @DisplayName("sem adulto para trabalhar, a tenda continua tenda e nada é plantado")
    void nothingBuildsItself() {
        CreatureConfig config = longLived();
        config.adultAgeSeconds = 50_000f;
        Simulation sim = village(TileType.GRASSLAND, 20, config);
        for (int i = 0; i < sim.population(); i++) {
            sim.creatures().activeAt(i).age = 0f;
        }
        new PlayerPowers(sim).changeLaw(Laws.Law.DISASTERS); // monstro de passagem derruba casa, e a conta aqui é outra
        run(sim, 300f);
        assertTrue(sim.villages().housesOf(0) > 3);
        Works works = sim.works();
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            assertEquals(Villages.TENT, sim.villages().levelOf(tile));
            assertEquals(0, works.growthAt(tile));
        }
        assertTrue(works.plotOf(0, 0) != Villages.NONE, "a lavoura foi marcada, e ficou nua");
        assertEquals(0, works.stockOf(0, Works.Good.MEAL));
    }

    @Test
    @DisplayName("quem está com fome come do depósito do seu reino, e só do seu")
    void theHungryEatFromTheStore() {
        Simulation sim = village(TileType.GRASSLAND, 6, longLived());
        run(sim, 60f);
        Works works = sim.works();
        assertTrue(works.depotOf(0) != Villages.NONE, "vila sem depósito");
        works.store(0, Works.Good.MEAL, 50);
        int before = works.stockOf(0, Works.Good.MEAL);
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            sim.foodMap().consume(tile, 10f);
        }
        for (int i = 0; i < sim.population(); i++) {
            sim.creatures().activeAt(i).hunger = 0.8f;
        }
        assertTrue(works.hasMeal(works.depotOf(0), 0));
        assertFalse(works.hasMeal(works.depotOf(0), 1));
        run(sim, 6f);
        assertTrue(works.stockOf(0, Works.Good.MEAL) < before, "ninguém comeu do depósito");
        assertEquals(0, sim.deathsByStarvation());
    }

    @Test
    @DisplayName("sem nada guardado e sem mato, quem tem fome ceifa o trigo maduro da sua vila")
    void theHungryReapTheirOwnField() {
        Simulation sim = village(TileType.GRASSLAND, 6, longLived());
        run(sim, 60f);
        Works works = sim.works();
        int corner = works.plotOf(0, 0);
        assertTrue(corner != Villages.NONE, "vila sem lavoura");
        for (int t = 0; t < Works.PLOT_TILES; t++) {
            works.sow(works.plotTile(corner, t));
            works.ripen(works.plotTile(corner, t));
        }
        works.takeOut(0, Works.Good.MEAL, works.stockOf(0, Works.Good.MEAL));
        works.takeOut(0, Works.Good.GRAIN, works.stockOf(0, Works.Good.GRAIN));
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            sim.foodMap().consume(tile, 10f);
        }
        for (int i = 0; i < sim.population(); i++) {
            sim.creatures().activeAt(i).hunger = 0.7f;
        }
        int ripe = ripeTiles(works, corner);
        assertTrue(ripe >= 4, "trigo maduro: " + ripe);
        run(sim, 15f);
        assertTrue(ripeTiles(works, corner) <= ripe - 3, "ceifaram de " + ripe + " para " + ripeTiles(works, corner));
        int fed = 0;
        for (int i = 0; i < sim.population(); i++) {
            fed += sim.creatures().activeAt(i).hunger < 0.5f ? 1 : 0;
        }
        assertTrue(fed >= 3, "só " + fed + " comeram do que ceifaram");
        assertEquals(0, sim.deathsByStarvation());
    }

    private static int ripeTiles(Works works, int corner) {
        int ripe = 0;
        for (int t = 0; t < Works.PLOT_TILES; t++) {
            ripe += works.isRipe(works.plotTile(corner, t)) ? 1 : 0;
        }
        return ripe;
    }

    @Test
    @DisplayName("um raio no depósito leva o que havia nele, e o mar leva a lavoura")
    void powersReachTheWorks() {
        Simulation sim = village(TileType.GRASSLAND, 12, longLived());
        run(sim, 120f);
        Works works = sim.works();
        works.store(0, Works.Good.WOOD, 20);
        int depot = works.depotOf(0);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.lightningAt(depot % 60, depot / 60);
        assertEquals(0, works.stockOf(0, Works.Good.WOOD));
        assertEquals(Villages.NONE, works.depotOf(0));
        assertEquals(Works.Place.NONE, works.placeAt(depot));

        int field = works.plotOf(0, 0);
        assertEquals(Works.Place.FIELD, works.placeAt(field));
        powers.paintAt(field % 60, field / 60, PlayerPowers.Brush.SEA, PlayerPowers.Size.MEDIUM);
        assertEquals(Works.Place.NONE, works.placeAt(field));
        run(sim, 30f);
        assertEquals(Works.Place.NONE, works.placeAt(field), "lavoura dentro da água");
    }

    @Test
    @DisplayName("a vila que acaba não deixa obra para trás")
    void aDeadVillageLeavesNothing() {
        Simulation sim = village(TileType.GRASSLAND, 12, longLived());
        run(sim, 90f);
        for (int i = sim.population() - 1; i >= 0; i--) {
            sim.hurt(sim.creatures().activeAt(i), 1f, Creature.CAUSE_LIGHTNING);
        }
        run(sim, 26f * Villages.MAX_HOUSES);
        assertFalse(sim.villages().exists(0));
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            assertEquals(Works.Place.NONE, sim.works().placeAt(tile));
        }
    }
}
