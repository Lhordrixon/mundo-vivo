package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClimateTest {

    private static Simulation of(World world, int people) {
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = people;
        config.initialFactions = Math.max(1, Math.min(config.initialFactions, people));
        config.maxAnimals = 0;
        return Calm.of(new Simulation(world, config));
    }

    private static World plain(TileType type) {
        World world = new World(48, 48, 4L);
        for (int tile = 0; tile < world.tileCount(); tile++) {
            world.setTile(tile % 48, tile / 48, type);
        }
        return world;
    }

    private static void runTo(Simulation sim, float seconds) {
        while (sim.elapsedSeconds() < seconds) {
            sim.step(0.05f);
        }
    }

    private static float meanGrowth(Simulation sim) {
        float sum = 0f;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            sum += sim.climate().growthAt(tile);
        }
        return sum / sim.world().tileCount();
    }

    @Test
    @DisplayName("no inverno neva no campo e a comida cresce menos; no verão a neve já se foi")
    void winterSnowsAndSlowsFood() {
        Simulation sim = of(plain(TileType.GRASSLAND), 0);
        runTo(sim, Climate.SEASON_SECONDS * 1.5f);
        assertEquals(Climate.Season.SUMMER, sim.climate().season());
        float summer = meanGrowth(sim);
        assertEquals(0, sim.climate().snowAt(700));
        runTo(sim, Climate.SEASON_SECONDS * 3.7f);
        assertEquals(Climate.Season.WINTER, sim.climate().season());
        assertTrue(sim.climate().snowAt(700) > 0, "sem neve no inverno");
        assertTrue(meanGrowth(sim) < 0.7f * summer, meanGrowth(sim) + " contra " + summer);
        runTo(sim, Climate.SEASON_SECONDS * 5.5f);
        assertEquals(0, sim.climate().snowAt(700));
    }

    @Test
    @DisplayName("no deserto nunca neva")
    void desertNeverSnows() {
        Simulation sim = of(plain(TileType.DESERT), 0);
        for (int quarter = 1; quarter <= 16; quarter++) {
            runTo(sim, Climate.SEASON_SECONDS * quarter / 4f);
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                assertEquals(0, sim.climate().snowAt(tile));
            }
        }
    }

    @Test
    @DisplayName("debaixo da nuvem a terra molha, e junto do rio ela nunca seca")
    void cloudsAndRiversWetTheLand() {
        World world = plain(TileType.SAVANNA);
        for (int y = 0; y < 48; y++) {
            world.setTile(24, y, TileType.RIVER);
        }
        Simulation sim = of(world, 0);
        int soaked = 0;
        int dried = 0;
        for (int second = 1; second <= 600; second++) {
            runTo(sim, second);
            assertTrue(sim.climate().wetAt(world.index(25, 20)) >= 75, "margem seca");
            int wet = sim.climate().wetAt(world.index(5, 20));
            soaked += wet > 90 ? 1 : 0;
            dried += wet < 10 ? 1 : 0;
        }
        assertTrue(soaked > 0 && dried > 0, soaked + " segundos molhado e " + dried + " seco");
    }

    @Test
    @DisplayName("de noite a gente dorme em casa, e de dia está toda acordada")
    void peopleSleepAtNight() {
        int asleep = 0;
        int people = 0;
        for (long seed = 5L; seed <= 8L; seed++) { // um mundo só, num instante só, passava ou caía por três pessoas
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            runTo(sim, 10f * Climate.DAY_SECONDS + 0.85f * Climate.DAY_SECONDS);
            people += sim.population();
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (c.state == CreatureState.SLEEPING) {
                    asleep++;
                    int home = sim.villages().nearestOf(c.factionId, c.x, c.y);
                    assertTrue(home != Villages.NONE && sim.villages().squaredDistance(home, c.x, c.y) <= 12 * 12);
                }
            }
            runTo(sim, 11f * Climate.DAY_SECONDS + 0.4f * Climate.DAY_SECONDS);
            for (int i = 0; i < sim.population(); i++) {
                assertFalse(sim.creatures().activeAt(i).state == CreatureState.SLEEPING, "dormindo de dia");
            }
        }
        // O resto vai a caminho da cama ou levantou para comer.
        assertTrue(asleep * 4 > people, "só " + asleep + " de " + people + " dormem");
    }

    @Test
    @DisplayName("a vau se anda devagar, e o caminho batido vira ponte")
    void riversSlowPeopleUntilThereIsABridge() {
        World world = plain(TileType.GRASSLAND);
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (tile / 48 > 20) {
                world.setTile(tile % 48, tile / 48, TileType.RIVER);
            }
        }
        Simulation sim = of(world, 0);
        Creature c = new PlayerPowers(sim).createAt(10, 10, Species.EARED);
        c.y = 10.5f;
        float dry = stepRight(sim, c);
        c.y = 30.5f;
        float ford = stepRight(sim, c);
        assertTrue(ford < 0.6f * dry, ford + " a vau, " + dry + " em terra");
        for (int x = 0; x < 48; x++) {
            for (int i = 0; i < 40; i++) {
                sim.trails().tread(world.index(x, 30));
            }
        }
        assertEquals(dry, stepRight(sim, c), dry * 0.02f);
    }

    private static float stepRight(Simulation sim, Creature c) {
        c.x = 10.5f;
        sim.moveToTile(c, c.tileY() * 48 + 30, 0.05f);
        return c.x - 10.5f;
    }

    @Test
    @DisplayName("ninguém constrói dentro do rio")
    void nobodyBuildsInTheRiver() {
        for (long seed = 1; seed <= 4; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            runTo(sim, 420f);
            World world = sim.world();
            for (int tile = 0; tile < world.tileCount(); tile++) {
                if (world.tileAtUnsafe(tile % world.width(), tile / world.width()) == TileType.RIVER) {
                    assertEquals(Villages.NONE, sim.villages().villageAt(tile));
                    assertEquals(com.emannuel.mundovivo.sim.faction.Works.Place.NONE, sim.works().placeAt(tile));
                }
            }
        }
    }

    @Test
    @DisplayName("quem dorme, dorme dentro de casa; quem conversa fica de frente para o outro, na mesma linha")
    void bedsAreIndoorsAndTalkIsFaceToFace() {
        int asleep = 0;
        int atHome = 0;
        int talking = 0;
        int facing = 0;
        for (long seed = 1L; seed <= 3L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            for (int second = 0; second < 420; second++) {
                for (int step = 0; step < 20; step++) {
                    sim.step(0.05f);
                }
                for (int i = 0; second > 240 && i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    if (c.state == CreatureState.SLEEPING) {
                        asleep++;
                        atHome += sim.villages().villageAt(sim.world().index(c.tileX(), c.tileY())) >= 0 ? 1 : 0;
                    } else if (sim.isTalking(c) && c.targetTile < 0 && c.work < -1f) {
                        talking++;
                        for (int j = 0; j < sim.population(); j++) {
                            Creature other = sim.creatures().activeAt(j);
                            if (other != c && sim.isTalking(other) && Math.abs(other.y - c.y) < 0.8f
                                    && Math.abs(other.x - c.x) > 0.8f && Math.abs(other.x - c.x) < 3.2f) {
                                facing++;
                                break;
                            }
                        }
                    }
                }
            }
        }
        assertTrue(asleep > 100 && atHome > asleep * 3 / 4, atHome + " em casa, de " + asleep + " que dormem");
        assertTrue(talking > 100 && facing > talking * 3 / 5, facing + " de frente, de " + talking + " que conversam");
    }
}
