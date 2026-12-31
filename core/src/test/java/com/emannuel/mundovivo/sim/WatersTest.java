package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WatersTest {

    private static final float STEP = 1f / 30f;
    private static final int WIDTH = 60;
    private static final int RIVER_ROW = 20;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < Math.round(seconds / STEP); i++) {
            sim.step(STEP);
        }
    }

    /**
     * Um rio reto no fundo de um vale que desce para o mar, à direita. No
     * vale raso a água represada acha outro caminho; no fundo, só por cima
     * da barragem.
     */
    private static Simulation valley(float wall, int people) {
        World world = new World(WIDTH, 40, 5L);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < WIDTH; x++) {
                boolean river = y == RIVER_ROW && x >= 8;
                world.setTile(x, y, x >= 56 ? TileType.SHALLOW_WATER : river ? TileType.RIVER : TileType.GRASSLAND);
                world.setElevation(x, y, 0.6f - 0.002f * x + wall * Math.min(4, Math.abs(y - RIVER_ROW)));
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        Simulation sim = Calm.of(new Simulation(world, config));
        PlayerPowers powers = new PlayerPowers(sim);
        for (int i = 0; i < people; i++) {
            powers.createAt(35 + i % 4, 24 + i / 4 % 4, Species.EARED);
        }
        return sim;
    }

    private static int river(int x) {
        return RIVER_ROW * WIDTH + x;
    }

    private static void assertNothingLost(Simulation sim) {
        Waters w = sim.waters();
        assertEquals(w.entered(), w.toSea() + w.drunk() + w.soaked() + w.held(), "aos " + sim.elapsedSeconds() + " s");
    }

    @ParameterizedTest
    @DisplayName("os números do cenário: chegam 40, há 10 guardados, a vila bebe 8, o canal leva 2")
    @CsvSource({
        // retém, solta, estoque no fim, chega à roda, gira
        "24, 0, 26, 14, false",
        "24, 6, 20, 20, true",
        "24, 5, 21, 19, false",
    })
    void theScenarioAddsUp(int hold, int release, int stored, int atTheWheel, boolean turns) {
        int[] out = new int[5];
        Waters.settle(40, 10, Waters.RESERVOIR, hold, release, 8, 2, out);
        assertEquals(stored, out[0]);
        assertEquals(atTheWheel, out[1]);
        assertEquals(turns, out[1] >= Waters.WHEEL);
        assertEquals(10 + 40, out[0] + out[1] + out[2] + out[3] + out[4], "água criada ou perdida");
    }

    @Test
    @DisplayName("a represa nunca solta, bebe nem guarda mais do que há, com qualquer pedido")
    void theBalanceHoldsForAnyRequest() {
        Rng rng = new Rng(7L);
        int[] out = new int[5];
        for (int i = 0; i < 20_000; i++) {
            int in = rng.nextInt(90);
            int stored = rng.nextInt(Waters.RESERVOIR + 1);
            Waters.settle(in, stored, Waters.RESERVOIR, rng.nextInt(90), rng.nextInt(90), rng.nextInt(20),
                    rng.nextInt(9), out);
            assertEquals(in + stored, out[0] + out[1] + out[2] + out[3] + out[4]);
            assertTrue(out[0] >= 0 && out[0] <= Waters.RESERVOIR && out[1] >= 0 && out[2] >= 0);
        }
    }

    @Test
    @DisplayName("o rio de nascença corre inteiro até o mar")
    void aNewRiverRuns() {
        Simulation sim = valley(0.01f, 0);
        for (int x = 8; x < 56; x++) {
            assertEquals(Waters.SPRING, sim.waters().flowAt(river(x)), "coluna " + x);
        }
        run(sim, 60f);
        assertNothingLost(sim);
        assertEquals(sim.waters().entered(), sim.waters().toSea());
    }

    @Test
    @DisplayName("o que a prévia mostra é o que acontece, e fora dali nenhum tile muda")
    void thePreviewTellsTheTruth() {
        Simulation sim = valley(0.01f, 0);
        byte[] before = sim.world().rawTiles().clone();
        Waters.Plan plan = sim.waters().plan(river(30));
        assertEquals(Waters.Refusal.NONE, plan.refusal);
        assertTrue(plan.routeCount > 0, "sem leito novo");
        assertArrayEquals(before, sim.world().rawTiles(), "olhar mudou o mundo");
        boolean[] touched = new boolean[before.length];
        touched[plan.tile] = true;
        for (int i = 0; i < plan.pondCount; i++) {
            touched[plan.pond[i]] = true;
        }
        int[] route = java.util.Arrays.copyOf(plan.route, plan.routeCount);
        for (int tile : route) {
            touched[tile] = true;
        }
        int end = plan.end;
        int dry = plan.dry[0];

        assertTrue(new PlayerPowers(sim).raiseDamAt(30, RIVER_ROW));
        run(sim, 120f);
        for (int tile = 0; tile < before.length; tile++) {
            assertTrue(touched[tile] || before[tile] == sim.world().rawTiles()[tile], "mudou fora do previsto: " + tile);
        }
        for (int tile : route) {
            assertTrue(sim.waters().isWet(tile), "o leito novo não abriu em " + tile);
        }
        assertEquals(end, sim.waters().newMouthOf(sim.waters().damAt(river(30))));
        assertTrue(sim.waters().isDry(dry), "o rio abaixo não secou");
        assertEquals(TileType.RIVER, sim.world().tileAt(dry % WIDTH, dry / WIDTH), "o leito antigo sumiu");
        assertNothingLost(sim);
    }

    @Test
    @DisplayName("em vale fundo a represa enche e a água passa por cima, sem leito novo")
    void aDeepValleyOverflows() {
        Simulation sim = valley(0.03f, 0);
        assertEquals(0, sim.waters().plan(river(30)).routeCount);
        new PlayerPowers(sim).raiseDamAt(30, RIVER_ROW);
        run(sim, 6f);
        assertTrue(sim.waters().isDry(river(40)));
        run(sim, 60f);
        assertEquals(Waters.RESERVOIR, sim.waters().storedIn(sim.waters().damAt(river(30))));
        assertEquals(Waters.SPRING, sim.waters().flowAt(river(40)));
        assertNothingLost(sim);
    }

    @Test
    @DisplayName("a mesma água em dois braços soma o que chegou, com a comporta em qualquer posição")
    void twoArmsShareTheSameWater() {
        Simulation sim = valley(0.01f, 0);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.raiseDamAt(30, RIVER_ROW);
        run(sim, 120f);
        Waters w = sim.waters();
        int dam = w.damAt(river(30));
        for (int gate = 0; gate < 2 * Waters.GATES; gate++) {
            for (int i = 0; i < 6; i++) {
                int stored = w.storedIn(dam);
                run(sim, Waters.INTERVAL_SECONDS);
                assertEquals(Waters.SPRING, w.enteringAt(dam));
                assertEquals(w.enteringAt(dam) + stored, w.leavingAt(dam) + w.spillingAt(dam) + w.storedIn(dam));
                assertNothingLost(sim);
            }
            if (w.gateOf(dam) == 2) {
                assertEquals(22, w.leavingAt(dam));
                assertEquals(18, w.spillingAt(dam));
            }
            powers.turnGate(dam);
        }
    }

    @Test
    @DisplayName("fechar a comporta de cima não enche a de baixo duas vezes")
    void closingOneGateDoesNotFillTheOtherTwice() {
        Simulation sim = valley(0.03f, 0);
        PlayerPowers powers = new PlayerPowers(sim);
        powers.raiseDamAt(20, RIVER_ROW);
        int upper = sim.waters().damAt(river(20));
        for (int i = 0; i < 3; i++) {
            powers.turnGate(upper); // aberta: passa tudo
        }
        run(sim, 10f);
        powers.raiseDamAt(40, RIVER_ROW);
        int lower = sim.waters().damAt(river(40));
        powers.turnGate(upper); // fechada
        for (int i = 0; i < 12; i++) {
            int below = sim.waters().storedIn(lower);
            int above = sim.waters().storedIn(upper);
            run(sim, Waters.INTERVAL_SECONDS);
            assertEquals(sim.waters().leavingAt(upper), sim.waters().enteringAt(lower));
            assertEquals(below + sim.waters().enteringAt(lower), sim.waters().storedIn(lower) + sim.waters().leavingAt(lower));
            assertEquals(above + Waters.SPRING, sim.waters().storedIn(upper) + sim.waters().leavingAt(upper));
            assertNothingLost(sim);
        }
    }

    @Test
    @DisplayName("derrubada a barragem, o rio volta, o leito novo seca e o chão é o de antes")
    void theRiverComesBack() {
        Simulation sim = valley(0.01f, 0);
        byte[] before = sim.world().rawTiles().clone();
        PlayerPowers powers = new PlayerPowers(sim);
        powers.raiseDamAt(30, RIVER_ROW);
        run(sim, 120f);
        assertNotEquals(TileType.RIVER, sim.world().tileAt(30, RIVER_ROW));
        powers.breakDam(sim.waters().damAt(river(30)));
        run(sim, 8f);
        assertTrue(sim.waters().flowAt(river(40)) > 0);
        run(sim, 180f);
        assertArrayEquals(before, sim.world().rawTiles());
        assertEquals(Waters.SPRING, sim.waters().flowAt(river(50)));
        assertNothingLost(sim);
    }

    @Test
    @DisplayName("salva com a represa no limite e a água avançando, e reabre no mesmo lugar da história")
    void savingAtTheLimit() throws IOException {
        Simulation sim = valley(0.01f, 8);
        new PlayerPowers(sim).raiseDamAt(30, RIVER_ROW);
        int dam = sim.waters().damAt(river(30));
        while (sim.waters().storedIn(dam) < Waters.RESERVOIR || sim.waters().spillingAt(dam) == 0) {
            sim.step(STEP);
        }
        run(sim, 2f);
        byte[] saved = WorldSave.toBytes(sim);
        Simulation again = WorldSave.fromBytes(saved, sim.config());
        assertArrayEquals(saved, WorldSave.toBytes(again));
        run(sim, 90f);
        run(again, 90f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("não se ergue barragem em terra, no mar, em leito seco nem dentro de outra represa")
    void someTilesAreRefused() {
        Simulation sim = valley(0.01f, 0);
        PlayerPowers powers = new PlayerPowers(sim);
        assertFalse(powers.raiseDamAt(30, 10));
        assertFalse(powers.raiseDamAt(58, 10));
        assertFalse(powers.raiseDamAt(-1, 200));
        assertTrue(powers.raiseDamAt(30, RIVER_ROW));
        assertFalse(powers.raiseDamAt(30, RIVER_ROW));
        run(sim, 20f);
        assertEquals(Waters.Refusal.ALREADY, sim.waters().plan(river(29)).refusal);
    }

    @Test
    @DisplayName("terra jogada no rio cede à água, e a conta fecha")
    void looseEarthIsWashedAway() {
        Simulation sim = valley(0.03f, 0);
        run(sim, 1f);
        new PlayerPowers(sim).paintAt(30, RIVER_ROW, PlayerPowers.Brush.FIELD, PlayerPowers.Size.ONE);
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(30, RIVER_ROW));
        run(sim, Waters.INTERVAL_SECONDS);
        // A terra segura 20 dos 40, os outros passam por cima e a levam.
        assertEquals(Waters.SPRING / 2, sim.waters().flowAt(river(40)));
        assertEquals(TileType.RIVER, sim.world().tileAt(30, RIVER_ROW));
        assertNothingLost(sim);
        run(sim, Waters.INTERVAL_SECONDS);
        assertEquals(Waters.SPRING + Waters.SPRING / 2, sim.waters().flowAt(river(40)), "o que ela segurava não desceu");
        run(sim, Waters.INTERVAL_SECONDS);
        assertEquals(Waters.SPRING, sim.waters().flowAt(river(40)));
        assertNothingLost(sim);
    }

    @ParameterizedTest
    @DisplayName("mundos de verdade, barragens, desastres e pincel ao acaso: nenhuma gota some e reabrir não muda nada")
    @ValueSource(longs = {3L, 4L})
    void nothingIsLostInARealWorld(long seed) throws IOException {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig()));
        PlayerPowers powers = new PlayerPowers(sim);
        Rng rng = new Rng(seed);
        int raised = 0;
        for (int i = 0; i < 40; i++) {
            int tile = rng.nextInt(sim.world().tileCount());
            while (!sim.waters().isBed(tile)) {
                tile = rng.nextInt(sim.world().tileCount());
            }
            int x = tile % sim.world().width();
            int y = tile / sim.world().width();
            switch (rng.nextInt(6)) {
                case 0:
                    powers.breakDam(sim.waters().damNear(tile));
                    break;
                case 1:
                    powers.paintAt(x, y, PlayerPowers.Brush.values()[rng.nextInt(6)], PlayerPowers.Size.MEDIUM);
                    break;
                case 2:
                    powers.unleash(Forces.Kind.METEOR, x, y);
                    break;
                default:
                    raised += powers.raiseDamAt(x, y) ? 1 : 0;
                    break;
            }
            run(sim, 1 + rng.nextInt(9));
            assertNothingLost(sim);
        }
        assertTrue(raised > 8, "só " + raised + " barragens");
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(sim, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    // ------------------------------------------------------------------ moinho

    /** Uma vila com moinho de roda pronto, e o tempo de mundo que isso leva. */
    private static Simulation milling() {
        Simulation sim = valley(0.03f, 12);
        while (sim.works().waterMillOf(0) == Villages.NONE && sim.elapsedSeconds() < 900f) {
            sim.step(STEP);
        }
        assertNotEquals(Villages.NONE, sim.works().waterMillOf(0), "a vila à beira do rio não fez moinho de roda");
        return sim;
    }

    @Test
    @DisplayName("sem vazão a roda para, a farinha pronta fica e o grão se come inteiro; com vazão, volta")
    void theWheelNeedsWater() {
        Simulation sim = milling();
        Works works = sim.works();
        PlayerPowers powers = new PlayerPowers(sim);
        assertTrue(works.isMillTurning(0));
        powers.raiseDamAt(20, RIVER_ROW);
        works.store(0, Works.Good.MEAL, 60);
        works.store(0, Works.Good.GRAIN, 30);
        int meals = works.stockOf(0, Works.Good.MEAL);
        while (works.isMillTurning(0)) {
            meals = works.stockOf(0, Works.Good.MEAL);
            sim.step(STEP);
        }
        assertEquals(Works.MillState.NO_WATER, works.millStateOf(0));
        assertFalse(works.isMilling(0));
        assertTrue(meals - works.stockOf(0, Works.Good.MEAL) <= 1, "a farinha pronta sumiu com a água");
        while (works.stockOf(0, Works.Good.MEAL) > 0) {
            works.eatMeal(works.depotOf(0));
        }
        assertEquals(1, mealsFromOneGrain(sim), "sem roda, um grão é uma refeição");
        powers.breakDam(sim.waters().damAt(river(20)));
        run(sim, 12f);
        assertTrue(works.isMillTurning(0));
        assertEquals(2, mealsFromOneGrain(sim), "com roda, um grão são duas");
    }

    /** Só o depósito anda, e ninguém come nem colhe enquanto isso. */
    private static int mealsFromOneGrain(Simulation sim) {
        Works works = sim.works();
        int grain = works.stockOf(0, Works.Good.GRAIN);
        int meals = works.stockOf(0, Works.Good.MEAL);
        assertTrue(grain > 0);
        while (works.stockOf(0, Works.Good.GRAIN) == grain) {
            works.update(sim.climate(), new Rng(1L));
        }
        return works.stockOf(0, Works.Good.MEAL) - meals;
    }

    @Test
    @DisplayName("a roda girando em vazio não produz, e sem lugar no depósito o grão não se perde")
    void turningIsNotMilling() {
        Simulation sim = milling();
        Works works = sim.works();
        works.store(0, Works.Good.MEAL, 200);
        works.store(0, Works.Good.GRAIN, 10);
        assertTrue(works.isMillTurning(0));
        assertEquals(Works.MillState.NO_ROOM, works.millStateOf(0));
        int grain = works.stockOf(0, Works.Good.GRAIN);
        for (int i = 0; i < 6; i++) {
            works.update(sim.climate(), new Rng(1L));
            works.store(0, Works.Good.MEAL, 200);
        }
        assertEquals(grain, works.stockOf(0, Works.Good.GRAIN));

        Simulation other = milling();
        while (other.works().stockOf(0, Works.Good.GRAIN) > 0) {
            other.step(STEP);
        }
        assertTrue(other.works().isMillTurning(0));
        assertEquals(Works.MillState.NO_GRAIN, other.works().millStateOf(0));
        int meals = other.works().stockOf(0, Works.Good.MEAL);
        other.works().update(other.climate(), new Rng(1L));
        assertTrue(other.works().stockOf(0, Works.Good.MEAL) <= meals);
    }

    @Test
    @DisplayName("quem bebe em cima tira de quem está embaixo")
    void drinkingUpstreamLeavesLess() {
        Simulation sim = valley(0.03f, 12);
        run(sim, 10f);
        Waters w = sim.waters();
        int intake = w.intakeOf(0);
        assertTrue(intake != Waters.NONE && w.drunkBy(0) > 0);
        assertEquals(Waters.SPRING, w.flowAt(intake - 1));
        assertEquals(Waters.SPRING - w.drunkBy(0), w.flowAt(river(55)));
    }

    @Test
    @DisplayName("a barragem serve de passagem, mas ninguém mora em cima dela")
    void theDamIsABridge() {
        Simulation sim = valley(0.03f, 0);
        new PlayerPowers(sim).raiseDamAt(30, RIVER_ROW);
        TileType dam = sim.world().tileAt(30, RIVER_ROW);
        assertEquals(TileType.DAM, dam);
        assertTrue(dam.walkable());
        assertFalse(dam.isFirm());
    }
}
