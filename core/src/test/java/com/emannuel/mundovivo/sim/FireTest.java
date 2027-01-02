package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FireTest {

    private static final float STEP = 0.05f;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    private static Simulation empty(TileType type, long seed) {
        World world = new World(40, 40, seed);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 40, i / 40, type);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        return Calm.of(new Simulation(world, config));
    }

    /** Acende a primeira árvore que achar. */
    private static int ignite(Simulation sim) {
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            if (sim.flora().kindAt(tile) == FloraMap.Kind.TREE
                    && new PlayerPowers(sim).igniteAt(tile % sim.world().width(), tile / sim.world().width())) {
                return tile;
            }
        }
        throw new AssertionError("nenhuma árvore");
    }

    @Test
    @DisplayName("água, areia nua e pedra não pegam fogo")
    void bareGroundDoesNotBurn() {
        for (TileType type : new TileType[] {TileType.OCEAN, TileType.MOUNTAIN, TileType.SNOW_PEAK}) {
            Simulation sim = empty(type, 3L);
            assertFalse(new PlayerPowers(sim).igniteAt(20, 20), type.name());
            assertEquals(0, sim.fire().count());
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1L, 2L, 3L, 4L})
    @DisplayName("o incêndio leva a árvore, deixa cinza, se apaga sozinho e entra na crônica uma vez")
    void aFireEndsAndIsTold(long seed) {
        Simulation sim = empty(TileType.FOREST, seed);
        int tile = ignite(sim);
        for (int i = 0; i < 600 && sim.fire().count() > 0; i++) {
            sim.climate().clearSky(); // a chuva apagaria antes da hora
            run(sim, 1f);
        }
        assertEquals(0, sim.fire().count(), "continua queimando depois de dez minutos");
        assertEquals(FloraMap.Kind.NONE, sim.flora().kindAt(tile));
        Chronicle.Entry told = sim.chronicle().history(0);
        assertEquals(Chronicle.Kind.WILDFIRE, told.kind);
        assertTrue(told.amount >= 1);
        assertEquals(1, sim.chronicle().historyCount());
        run(sim, 200f);
        assertEquals(0, sim.fire().ashAt(tile), "a cinza não some");
    }

    @Test
    @DisplayName("a chuva de uma nuvem apaga o incêndio antes de ele levar a mata")
    void rainPutsTheFireOut() {
        int dry = 0;
        int rainy = 0;
        for (long seed = 1L; seed <= 6L; seed++) {
            for (boolean rain : new boolean[] {false, true}) {
                Simulation sim = empty(TileType.FOREST, seed);
                run(sim, 1f);
                int before = sim.flora().count(FloraMap.Kind.TREE);
                sim.climate().clearSky();
                if (rain) {
                    sim.climate().coverWithCloud(20, 20);
                }
                for (int x = 10; x < 30; x++) {
                    new PlayerPowers(sim).igniteAt(x, 20);
                }
                for (int i = 0; i < 60; i++) {
                    if (!rain) {
                        sim.climate().clearSky();
                    }
                    run(sim, 1f);
                }
                int lost = before - sim.flora().count(FloraMap.Kind.TREE);
                dry += rain ? 0 : lost;
                rainy += rain ? lost : 0;
            }
        }
        assertTrue(rainy * 2 < dry, rainy + " árvores perdidas na chuva, " + dry + " no tempo firme");
    }

    @Test
    @DisplayName("em vinte minutos, a maior parte da mata queimada voltou")
    void theForestGrowsBack() {
        int burnt = 0;
        int back = 0;
        for (long seed = 1L; seed <= 5L; seed++) { // um incêndio só pode ser de duas árvores
            Simulation sim = empty(TileType.FOREST, seed);
            boolean[] lost = trees(sim);
            ignite(sim);
            while (sim.fire().count() > 0) {
                run(sim, 1f);
            }
            boolean[] after = trees(sim);
            run(sim, 1200f);
            boolean[] later = trees(sim);
            for (int tile = 0; tile < lost.length; tile++) {
                lost[tile] &= !after[tile];
                burnt += lost[tile] ? 1 : 0;
                back += lost[tile] && later[tile] ? 1 : 0;
            }
        }
        assertTrue(burnt > 50, "queimou só " + burnt);
        assertTrue(back > burnt * 6 / 10, back + " de " + burnt);
    }

    private static boolean[] trees(Simulation sim) {
        boolean[] trees = new boolean[sim.world().tileCount()];
        for (int tile = 0; tile < trees.length; tile++) {
            trees[tile] = sim.flora().kindAt(tile) == FloraMap.Kind.TREE;
        }
        return trees;
    }

    @Test
    @DisplayName("a chuva apaga, e o que não acabou de queimar fica de pé")
    void rainPutsItOut() {
        Simulation sim = empty(TileType.FOREST, 2L);
        int tile = ignite(sim);
        new PlayerPowers(sim).rainAt(tile % 40, tile / 40);
        assertEquals(0, sim.fire().count());
        assertEquals(FloraMap.Kind.TREE, sim.flora().kindAt(tile));
        run(sim, 30f);
        assertEquals(0, sim.fire().count());
    }

    @Test
    @DisplayName("quem está no fogo se fere e corre; quem não consegue sair morre no fogo")
    void fireHurtsAndIsFled() {
        Simulation sim = empty(TileType.FOREST, 2L);
        int tile = ignite(sim);
        Creature c = new PlayerPowers(sim).createAt(tile % 40, tile / 40, Species.EARED);
        assertNotNull(c);
        run(sim, 0.2f);
        assertEquals(Creature.CAUSE_FIRE, c.lastDamageCause);
        float x = c.x;
        float y = c.y;
        run(sim, 1f);
        assertTrue(Math.hypot(c.x - x, c.y - y) > 0.5f, "não fugiu");
        assertTrue(c.health > 0.3f);

        c.applyDamage(c.health - 1e-4f, Creature.CAUSE_WOLF);
        c.x = tile % 40 + 0.5f;
        c.y = tile / 40 + 0.5f;
        assertTrue(sim.fire().isBurning(tile));
        run(sim, STEP);
        assertEquals(0, sim.population());
        assertEquals(1L, sim.deathsByFire());
        assertEquals(1L, sim.deaths());
        assertEquals(Chronicle.Cause.FIRE, sim.chronicle().life(0).cause);
    }

    @Test
    @DisplayName("com casa em chamas os vizinhos correm e jogam água em poucos segundos")
    void neighboursBringWater() {
        int fires = 0;
        int answered = 0;
        for (long seed = 1L; seed <= 4L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            run(sim, 300f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (!sim.villages().exists(v) || sim.villages().residentsOf(v) < 10
                        || !sim.fire().ignite(sim.villages().centerOf(v))) {
                    continue;
                }
                fires++;
                boolean came = false;
                for (int tenth = 0; tenth < 80 && !came; tenth++) {
                    sim.climate().clearSky();
                    run(sim, 0.1f);
                    for (int i = 0; i < sim.population(); i++) {
                        came |= sim.fire().dousedBy(sim.creatures().activeAt(i)) >= 0;
                    }
                }
                answered += came ? 1 : 0;
                run(sim, 30f);
            }
        }
        assertTrue(fires >= 4, "só " + fires + " incêndios");
        assertTrue(answered >= fires * 3 / 4, "só " + answered + " de " + fires + " casas tiveram balde em 8 segundos");
    }

    @Test
    @DisplayName("nenhum fogo se apaga antes de o balde chegar: quem ajuda joga água por um instante")
    void theBucketTakesItsTime() {
        int saved = 0;
        for (long seed = 1L; seed <= 4L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            run(sim, 300f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                int tile = sim.villages().exists(v) ? sim.villages().centerOf(v) : -1;
                if (tile < 0 || !sim.fire().ignite(tile)) {
                    continue;
                }
                float thrown = 0f;
                for (int step = 0; step < 400 && sim.fire().isBurning(tile); step++) {
                    sim.climate().clearSky();
                    boolean wet = false;
                    for (int i = 0; i < sim.population(); i++) {
                        wet |= sim.fire().dousedBy(sim.creatures().activeAt(i)) == tile;
                    }
                    thrown += wet ? STEP : 0f;
                    sim.step(STEP);
                }
                if (sim.villages().villageAt(tile) == v) { // salva pelos baldes
                    saved++;
                    assertTrue(thrown >= Fire.BUCKET_SECONDS - 2 * STEP, "apagou com " + thrown + " s de água, semente " + seed);
                }
                run(sim, 30f);
            }
        }
        assertTrue(saved >= 2, "só " + saved + " casas salvas");
    }

    @Test
    @DisplayName("o entulho que o meteoro acendeu arde até os baldes chegarem, e leva água antes de apagar")
    void theRubbleWaitsForTheBuckets() {
        int fires = 0;
        int watered = 0;
        for (long seed = 1L; seed <= 6L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            run(sim, 300f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                int tile = sim.villages().exists(v) && sim.villages().residentsOf(v) >= 10 ? sim.villages().centerOf(v) : -1;
                if (tile < 0 || !sim.villages().destroyHouse(tile, Chronicle.Cause.METEOR) || sim.villages().ruins().levelAt(tile) == 0
                        || !sim.fire().kindle(tile, Chronicle.Cause.METEOR)) {
                    continue;
                }
                fires++;
                float thrown = 0f;
                float burned = 0f;
                for (; burned < 90f && sim.fire().isBurning(tile); burned += STEP) {
                    sim.climate().clearSky();
                    boolean wet = false;
                    for (int i = 0; i < sim.population(); i++) {
                        wet |= sim.fire().dousedBy(sim.creatures().activeAt(i)) == tile;
                    }
                    thrown += wet ? STEP : 0f;
                    sim.step(STEP);
                }
                assertFalse(sim.fire().isBurning(tile), "o entulho nunca se apagou, semente " + seed);
                watered += thrown >= Fire.BUCKET_SECONDS - 2 * STEP ? 1 : 0;
                run(sim, 30f);
            }
        }
        assertTrue(fires >= 4, "só " + fires + " entulhos");
        assertTrue(watered >= fires * 3 / 4, "só " + watered + " de " + fires + " levaram água");
    }

    @Test
    @DisplayName("quem leva o balde contorna o fogo: não fica num vaivém entre ir e fugir")
    void helpersGoAroundTheFire() {
        int turns = 0;
        for (long seed = 1L; seed <= 6L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            run(sim, 300f);
            int village = 0;
            for (int v = 0; v < Villages.CAPACITY; v++) {
                village = sim.villages().housesOf(v) > sim.villages().housesOf(village) ? v : village;
            }
            int center = sim.villages().centerOf(village);
            int width = sim.world().width();
            assertTrue(new PlayerPowers(sim).unleash(Forces.Kind.METEOR, center % width + 4, center / width));
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            run(sim, Forces.SCATTER_SECONDS + 0.5f);
            boolean[] fled = new boolean[sim.creatures().capacity()];
            for (float t = 0f; t < 20f; t += STEP) {
                sim.climate().clearSky();
                sim.step(STEP);
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    boolean flees = sim.canHelp(c) && sim.fire().callFor(c) >= 0 && sim.isFleeing(c);
                    turns += flees && !fled[c.slot()] ? 1 : 0;
                    fled[c.slot()] = flees;
                }
            }
        }
        assertTrue(turns <= 90, turns + " vezes alguém com o balde deu meia-volta");
    }

    @Test
    @DisplayName("um balde apaga uma chama só: as encostadas abaixam e ficam para o balde seguinte")
    void oneBucketOneFlame() {
        int seen = 0;
        for (long seed = 1L; seed <= 4L; seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
            run(sim, 300f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (!sim.villages().exists(v)) {
                    continue;
                }
                int tile = sim.villages().centerOf(v) + 3 * sim.world().width();
                if (tile + 2 >= sim.world().tileCount() || !sim.fire().kindle(tile, Chronicle.Cause.METEOR)
                        || !sim.fire().kindle(tile + 1, Chronicle.Cause.METEOR) || !sim.fire().kindle(tile + 2, Chronicle.Cause.METEOR)) {
                    run(sim, 30f);
                    continue;
                }
                for (float t = 0f; t < 11f; t += STEP) { // antes de arder até o fim
                    sim.climate().clearSky();
                    int before = burning(sim, tile);
                    sim.step(STEP);
                    int after = burning(sim, tile);
                    if (after < before) {
                        assertTrue(before - after < 3, "as três chamas sumiram de uma vez, semente " + seed);
                        seen++;
                        break;
                    }
                }
                run(sim, 40f);
            }
        }
        assertTrue(seen >= 3, "só " + seen + " fogos apagados");
    }

    private static int burning(Simulation sim, int tile) {
        return (sim.fire().isBurning(tile) ? 1 : 0) + (sim.fire().isBurning(tile + 1) ? 1 : 0) + (sim.fire().isBurning(tile + 2) ? 1 : 0);
    }

    @Test
    @DisplayName("casa de madeira queima e a vila anota; casa de pedra, não")
    void stoneHousesStand() {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(2L)), new CreatureConfig()));
        run(sim, 500f);
        PlayerPowers powers = new PlayerPowers(sim);
        int stone = 0;
        int wood = 0;
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            if (sim.villages().villageAt(tile) == Villages.NONE) {
                continue;
            }
            if (sim.villages().isStone(tile)) {
                assertFalse(sim.fire().ignite(tile));
                stone++;
            } else if (wood == 0) {
                assertTrue(powers.igniteAt(tile % sim.world().width(), tile / sim.world().width()));
                for (int second = 0; second < 20; second++) {
                    sim.climate().clearSky(); // a chuva apagaria
                    // E os vizinhos também, com balde: aqui ninguém chega perto.
                    for (int i = sim.population() - 1; i >= 0; i--) {
                        Creature c = sim.creatures().activeAt(i);
                        if (Math.hypot(c.x - tile % sim.world().width(), c.y - tile / sim.world().width()) < 20) {
                            powers.remove(c);
                        }
                    }
                    run(sim, 1f);
                }
                assertEquals(Villages.NONE, sim.villages().villageAt(tile));
                wood++;
            }
        }
        assertTrue(stone > 0 && wood > 0, stone + " de pedra, " + wood + " de madeira");
    }

    @Test
    @DisplayName("salvar no meio do incêndio não muda o fim dele")
    void savingInTheMiddleChangesNothing() throws Exception {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(2L)), new CreatureConfig()));
        run(sim, 100f);
        ignite(sim);
        run(sim, 5f);
        assertTrue(sim.fire().count() > 0);
        Simulation other = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(sim, 60f);
        run(other, 60f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(other));
    }
}
