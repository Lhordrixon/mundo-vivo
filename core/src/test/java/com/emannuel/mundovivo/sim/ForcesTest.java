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
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

class ForcesTest {

    private static final float STEP = 0.05f;
    private static final int SIZE = 48;
    private static final int MIDDLE = 24;

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    private static Simulation land(TileType type) {
        World world = new World(SIZE, SIZE, 5L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % SIZE, i / SIZE, type);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        return Calm.of(new Simulation(world, config));
    }

    private static Simulation played(long seed, float seconds) {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig()));
        run(sim, seconds);
        return sim;
    }

    private static int biggestVillage(Simulation sim) {
        int best = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            best = sim.villages().housesOf(v) > sim.villages().housesOf(best) ? v : best;
        }
        return sim.villages().centerOf(best);
    }

    private static void unleash(Simulation sim, Forces.Kind force, int tile) {
        assertTrue(new PlayerPowers(sim).unleash(force, tile % sim.world().width(), tile / sim.world().width()));
    }

    @Test
    @DisplayName("quem está onde o meteoro vai cair primeiro olha; quem está debaixo corre logo, e quem está em volta, quando falta pouco")
    void peopleLookBeforeTheyRun() {
        Simulation sim = land(TileType.GRASSLAND);
        new PlayerPowers(sim).createAt(MIDDLE + 1, MIDDLE, Species.EARED);
        Creature under = sim.creatures().activeAt(0);
        new PlayerPowers(sim).createAt(MIDDLE - 7, MIDDLE, Species.EARED);
        Creature beside = sim.creatures().activeAt(1);
        unleash(sim, Forces.Kind.METEOR, MIDDLE * SIZE + MIDDLE);
        run(sim, Forces.FALL_SECONDS - Forces.RUN_SECONDS - Forces.UNDER_SECONDS - 0.3f);
        assertFalse(sim.isFleeing(under), "correu sem olhar");
        run(sim, 0.6f);
        assertTrue(sim.isFleeing(under), "debaixo do meteoro, não correu");
        assertFalse(sim.isFleeing(beside), "correu antes da hora");
        run(sim, Forces.UNDER_SECONDS - 0.2f);
        beside.x = MIDDLE - 7f; // enquanto espera, passeia: volta para onde se mede
        beside.y = MIDDLE;
        assertTrue(sim.isFleeing(beside), "não correu");
    }

    private static Chronicle.Entry disaster(Simulation sim, Chronicle.Cause cause) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            Chronicle.Entry entry = sim.chronicle().history(i);
            if (entry.kind == Chronicle.Kind.DISASTER && entry.cause == cause) {
                return entry;
            }
        }
        return null;
    }

    @Test
    @DisplayName("o meteoro leva um tempo para cair, e depois abre uma cratera de pedra")
    void aMeteorLeavesACrater() {
        Simulation sim = land(TileType.GRASSLAND);
        unleash(sim, Forces.Kind.METEOR, MIDDLE * SIZE + MIDDLE);
        run(sim, Forces.FALL_SECONDS - 1f);
        assertEquals(0, sim.forces().impacts());
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(MIDDLE, MIDDLE));
        run(sim, 1.5f);
        assertEquals(1, sim.forces().impacts());
        assertEquals(TileType.LAVA, sim.world().tileAt(MIDDLE, MIDDLE));
        assertEquals(TileType.ROCK, sim.world().tileAt(MIDDLE + 1, MIDDLE));
        run(sim, 20f);
        assertEquals(TileType.ROCK, sim.world().tileAt(MIDDLE, MIDDLE));
        assertEquals(0, sim.forces().lavaCount());
        run(sim, 200f);
        assertEquals(TileType.GRASSLAND, sim.world().tileAt(MIDDLE + 1, MIDDLE), "a cratera não virou terra");
    }

    @Test
    @DisplayName("quem vê o meteoro chegar corre, e quem fica embaixo morre dele")
    void peopleRunFromAMeteor() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature under = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        Creature edge = powers.createAt(MIDDLE + 4, MIDDLE, Species.EARED);
        under.speedTilesPerSecond = 0.01f;
        long victim = under.id;
        float pace = edge.speedTilesPerSecond;
        edge.speedTilesPerSecond = 0.01f; // não passeia enquanto só olha
        float before = edge.x;
        unleash(sim, Forces.Kind.METEOR, MIDDLE * SIZE + MIDDLE);
        run(sim, Forces.FALL_SECONDS - Forces.RUN_SECONDS);
        edge.speedTilesPerSecond = pace;
        run(sim, Forces.RUN_SECONDS - 0.5f);
        assertTrue(edge.x > before + 0.3f, "não correu: " + before + " para " + edge.x);
        run(sim, 1.5f);
        Chronicle.Entry line = disaster(sim, Chronicle.Cause.METEOR);
        assertNotNull(line);
        assertTrue(line.amount >= 1);
        boolean told = false;
        for (int i = 0; i < sim.chronicle().lifeCount(); i++) {
            Chronicle.Entry entry = sim.chronicle().life(i);
            if (entry.kind == Chronicle.Kind.DEATH && entry.person == victim) {
                assertEquals(Chronicle.Cause.METEOR, entry.cause);
                assertEquals(line.id, entry.because, "a morte não aponta para o meteoro");
                told = true;
            }
        }
        assertTrue(told);
    }

    @Test
    @DisplayName("o tornado anda, arranca árvores e acaba sozinho")
    void aTornadoWandersAndEnds() {
        Simulation sim = land(TileType.FOREST);
        run(sim, 1f);
        int trees = sim.flora().count(FloraMap.Kind.TREE);
        unleash(sim, Forces.Kind.TORNADO, MIDDLE * SIZE + MIDDLE);
        run(sim, 5f);
        float away = (float) Math.hypot(sim.forces().xOf(0) - MIDDLE, sim.forces().yOf(0) - MIDDLE);
        assertTrue(away > 1.5f, "andou só " + away);
        run(sim, Forces.TORNADO_SECONDS);
        assertFalse(sim.forces().isActive(0));
        assertTrue(sim.flora().count(FloraMap.Kind.TREE) < trees - 20,
                trees + " árvores antes, " + sim.flora().count(FloraMap.Kind.TREE) + " depois");
    }

    @Test
    @DisplayName("o terremoto derruba casa, deixa ruína, e a vila as reergue")
    void aQuakeLeavesRuinsThatAreRaisedAgain() {
        int fallen = 0;
        int raised = 0;
        for (long seed : new long[] {7L, 13L, 24L, 37L, 38L, 41L}) { // vilas com gente: sem ninguém, nada se reergue
            Simulation sim = played(seed, 500f);
            int center = biggestVillage(sim);
            unleash(sim, Forces.Kind.QUAKE, center);
            run(sim, Forces.QUAKE_SECONDS + 1f);
            fallen += disaster(sim, Chronicle.Cause.QUAKE).otherAmount;
            boolean[] ruined = new boolean[sim.world().tileCount()];
            for (int tile = 0; tile < ruined.length; tile++) {
                ruined[tile] = sim.villages().ruins().levelAt(tile) > 0
                        && sim.villages().villageAt(tile) == Villages.NONE;
            }
            for (int i = 0; i < 200; i++) {
                run(sim, 1f);
                for (int tile = 0; tile < ruined.length; tile++) {
                    if (ruined[tile] && sim.villages().villageAt(tile) != Villages.NONE) {
                        ruined[tile] = false;
                        raised++;
                    }
                }
            }
        }
        assertTrue(fallen >= 5, "só " + fallen + " casas caíram em seis terremotos");
        assertTrue(raised >= 3, "só " + raised + " ruínas reerguidas de " + fallen);
    }

    @Test
    @DisplayName("com fogo encostado, a obra espera: primeiro o balde, depois o martelo")
    void nobodyBuildsInsideTheFire() {
        int waited = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            Villages villages = sim.villages();
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (villages.exists(v)) {
                    sim.forces().start(Forces.Kind.METEOR, villages.centerOf(v) % sim.world().width() + 2.5f,
                            villages.centerOf(v) / sim.world().width() + 0.5f, true);
                }
            }
            int[] worked = new int[sim.world().tileCount()];
            boolean[] burned = new boolean[sim.world().tileCount()];
            for (int second = 0; second < 50; second++) {
                for (int v = 0; v < Villages.CAPACITY; v++) {
                    for (int k = 0; k < Villages.SITES; k++) {
                        int site = villages.exists(v) ? villages.siteOf(v, k) : Villages.NONE;
                        if (site != Villages.NONE) {
                            worked[site] = villages.ruins().raisedAt(site);
                            sim.fire().ignite(site - 1); // o balde é ligeiro: sem isto, mal se vê obra com fogo ao lado
                            burned[site] = burnsBeside(sim, site);
                        }
                    }
                }
                for (int step = 0; step < 30; step++) {
                    sim.step(1f / 30f);
                }
                for (int tile = 0; tile < worked.length; tile++) {
                    if (burned[tile] && burnsBeside(sim, tile) && villages.ruins().levelAt(tile) != 0) {
                        waited++;
                        assertTrue(villages.ruins().raisedAt(tile) <= worked[tile], "obra que andou com fogo encostado");
                    }
                    burned[tile] = false;
                }
            }
        }
        assertTrue(waited > 0, "nenhuma obra teve fogo ao lado: nada foi medido");
    }

    @Test
    @DisplayName("com a cratera em brasa não há festa, obra nem cais nela, e a casa caída guarda o seu lugar")
    void theCraterIsRespected() {
        int embers = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            Villages villages = sim.villages();
            int width = sim.world().width();
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (villages.exists(v)) {
                    sim.forces().start(Forces.Kind.METEOR, villages.centerOf(v) % width + 2.5f, villages.centerOf(v) / width + 0.5f, true);
                }
            }
            for (int second = 0; second < 40; second++) {
                int[] ruin = new int[sim.world().tileCount()];
                for (int tile = 0; tile < ruin.length; tile++) {
                    ruin[tile] = villages.ruins().levelAt(tile) != 0 ? sim.works().placeAt(tile).ordinal() : -1;
                }
                for (int step = 0; step < 30; step++) {
                    sim.step(1f / 30f);
                }
                for (int tile = 0; tile < ruin.length; tile++) {
                    if (ruin[tile] == 0) {
                        assertEquals(Works.Place.NONE, sim.works().placeAt(tile), "obra no lugar da casa caída");
                    }
                }
                for (int v = 0; v < Villages.CAPACITY; v++) {
                    if (!villages.exists(v)) {
                        continue;
                    }
                    int center = villages.centerOf(v);
                    if (sim.forces().isMournful(center % width, center / width)) {
                        embers++;
                        assertFalse(sim.customs().isFeasting(v), "festa ao lado da cratera");
                    }
                    int site = villages.siteOf(v, 0);
                    assertFalse(site != Villages.NONE && sim.forces().isEmber(site % width + 0.5f, site / width + 0.5f), "obra em cima da brasa, semente " + seed + " segundo " + second + " vila " + v + " ladrilho " + site + (site < 0 ? "" : " ruina " + villages.ruins().levelAt(site) + " erguida " + villages.ruins().raisedAt(site)));
                }
            }
        }
        assertTrue(embers > 0, "nenhuma cratera perto de vila: nada foi medido");
    }

    private static boolean burnsBeside(Simulation sim, int tile) {
        return sim.fire().isBeside(tile);
    }

    @Test
    @DisplayName("casa em chamas: os vizinhos vêm jogar água, de fora do fogo, e às vezes a salvam")
    void neighboursThrowWater() {
        int lit = 0;
        int saved = 0;
        int helped = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                int house = sim.villages().exists(v) ? sim.villages().centerOf(v) : Villages.NONE;
                if (house == Villages.NONE || sim.villages().villageAt(house) == Villages.NONE || !sim.fire().ignite(house)) {
                    continue;
                }
                lit++;
                boolean seen = false;
                for (int step = 0; step < (Fire.HOUSE_SECONDS + 1) * 30; step++) {
                    sim.step(1f / 30f);
                    for (int i = 0; i < sim.population(); i++) {
                        Creature c = sim.creatures().activeAt(i);
                        if (sim.fire().dousedBy(c) == house) {
                            seen = true;
                            assertFalse(sim.fire().threatens(c), "jogando água de dentro do fogo");
                        }
                    }
                }
                helped += seen ? 1 : 0;
                saved += sim.villages().villageAt(house) != Villages.NONE ? 1 : 0;
            }
        }
        assertTrue(helped * 2 > lit, "só em " + helped + " de " + lit + " fogos veio alguém");
        assertTrue(saved > 0 && saved < lit, saved + " casas salvas de " + lit);
    }

    @Test
    @DisplayName("depois do meteoro, a vila se junta em volta da cratera e só depois ergue de novo")
    void griefComesBeforeTheScaffold() {
        int gathered = 0;
        int together = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            int village = sim.villages().villageAt(center);
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            int most = 0;
            for (float t = 0f; t < 60f; t += STEP) {
                sim.step(STEP);
                int sites = 0;
                for (int k = 0; k < Villages.SITES && sim.villages().exists(village); k++) {
                    int site = sim.villages().siteOf(village, k);
                    sites += site != Villages.NONE && sim.villages().isScaffolded(village, site) ? 1 : 0;
                }
                if (t > 1f && t < Forces.GRIEF_SECONDS - 1f) {
                    assertEquals(0, sites, "andaime " + t + " s depois da batida");
                }
                together = Math.max(together, sites);
                int still = 0;
                for (int i = 0; i < sim.population(); i++) {
                    still += sim.forces().rimFor(sim.creatures().activeAt(i)) == -2 ? 1 : 0;
                }
                most = Math.max(most, still);
            }
            gathered += most;
        }
        assertTrue(gathered >= 12, "só " + gathered + " pessoas pararam diante de três crateras");
        assertTrue(together > 1, "no máximo " + together + " obra de cada vez");
    }

    @Test
    @DisplayName("o entulho pega fogo na hora da batida, e a vila o apaga com baldes em menos de um minuto")
    void theRuinsBurnAndTheVillagePutsThemOut() {
        int doused = 0;
        int lit = 0;
        for (long seed : new long[] {1L, 2L, 3L, 4L}) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            int burning = 0;
            for (int i = 0; i < sim.fire().count(); i++) {
                burning += sim.villages().ruins().levelAt(sim.fire().burningAt(i)) != 0 ? 1 : 0;
            }
            boolean dry = false; // a casa de palafita cai na água, e ali nada queima
            for (int i = 0; i < sim.world().tileCount(); i++) {
                dry |= sim.villages().ruins().levelAt(i) != 0
                        && !sim.world().tileAtUnsafe(i % sim.world().width(), i / sim.world().width()).isWater();
            }
            assertTrue(burning > 0 || !dry, "nenhuma ruína em chamas, semente " + seed);
            lit += burning;
            boolean water = false;
            for (float t = 0f; t < 50f; t += STEP) {
                sim.step(STEP);
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    if (sim.fire().dousedBy(c) < 0) {
                        continue;
                    }
                    water = true;
                    for (int x = Math.max(0, c.tileX() - 2); x <= Math.min(sim.world().width() - 1, c.tileX() + 2); x++) {
                        assertTrue(sim.works().placeAt(sim.world().index(x, c.tileY())) != Works.Place.FIRE,
                                "joga água por cima da fogueira da praça, semente " + seed);
                    }
                }
            }
            doused += water ? 1 : 0;
            int left = 0;
            for (int i = 0; i < sim.fire().count(); i++) {
                int tile = sim.fire().burningAt(i);
                left += Math.hypot(tile % sim.world().width() - center % sim.world().width(),
                        tile / sim.world().width() - center / sim.world().width()) < 14d ? 1 : 0;
            }
            assertEquals(0, left, "ainda arde, semente " + seed);
        }
        assertTrue(lit >= 4, "só " + lit + " ruínas em chamas");
        assertTrue(doused >= 2, "só em " + doused + " de quatro vilas alguém jogou água");
    }

    @Test
    @DisplayName("depois do golpe os velhos não morrem todos no mesmo instante")
    void theOldDoNotFallTogether() {
        Simulation sim = played(2L, 300f);
        int center = biggestVillage(sim);
        float atX = center % sim.world().width() + 0.5f;
        float atY = center / sim.world().width() + 0.5f;
        unleash(sim, Forces.Kind.METEOR, center);
        run(sim, Forces.FALL_SECONDS + 1f);
        java.util.Set<Long> marked = new java.util.HashSet<>(); // só os daqui: no resto do mundo também se morre de velho
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (Math.hypot(c.x - atX, c.y - atY) < 12d && c.isAdult(new CreatureConfig())) {
                c.age = c.maxAgeSeconds + 1f;
                marked.add(c.id);
            }
        }
        int old = marked.size();
        assertTrue(old >= 8, "gente demais de menos: " + old);
        int most = 0;
        for (int second = 0; second < 40; second++) {
            run(sim, 1f);
            java.util.Set<Long> alive = new java.util.HashSet<>();
            for (int i = 0; i < sim.population(); i++) {
                alive.add(sim.creatures().activeAt(i).id);
            }
            int before = marked.size();
            marked.retainAll(alive);
            most = Math.max(most, before - marked.size());
        }
        assertTrue(most <= Math.max(3, old / 4), most + " de " + old + " caíram no mesmo segundo");
    }

    @Test
    @DisplayName("ninguém fica preso na beira da cratera, indo e vindo no mesmo ponto")
    void nobodyGetsStuckAtTheRim() {
        for (long seed : new long[] {3L, 7L}) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            float atX = center % sim.world().width() + 0.5f;
            float atY = center / sim.world().width() + 0.5f;
            unleash(sim, Forces.Kind.METEOR, center);
            run(sim, Forces.FALL_SECONDS + 16f);
            java.util.Map<Long, float[]> was = new java.util.HashMap<>();
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (c.targetTile >= 0 && Math.hypot(c.x - atX, c.y - atY) < 4.5d) {
                    was.put(c.id, new float[] {c.x, c.y, c.targetTile});
                }
            }
            run(sim, 8f);
            int stuck = 0;
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                float[] from = was.get(c.id);
                if (from != null && from[2] == c.targetTile && Math.hypot(c.x - from[0], c.y - from[1]) < 0.7d
                        && !sim.labour().isAtWork(c) && !sim.staresAtCrater(c) && !sim.isTalking(c) && sim.raises(c) < 0) {
                    stuck++;
                }
            }
            assertTrue(stuck <= 2, stuck + " presos na beira, semente " + seed);
        }
    }

    @Test
    @DisplayName("quem reergue a casa bate nela, encostado, e não a dois passos")
    void buildersStandAtTheHouse() {
        int hands = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            unleash(sim, Forces.Kind.METEOR, biggestVillage(sim));
            for (float t = 0f; t < 45f; t += STEP) {
                sim.step(STEP);
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    int site = sim.raises(c);
                    if (site >= 0) {
                        hands++;
                        assertTrue(Math.hypot(c.x - site % sim.world().width() - 0.5f, c.y - site / sim.world().width() - 0.5f) < 3d,
                                "martelo longe da obra, semente " + seed);
                    }
                }
            }
        }
        assertTrue(hands > 100, "quase ninguém ergueu nada: " + hands);
    }

    @Test
    @DisplayName("com o céu caindo a guerra para: ninguém morre em luta ao lado da cratera nova")
    void theWarStopsByAFreshCrater() {
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            float x = center % sim.world().width() + 0.5f;
            float y = center / sim.world().width() + 0.5f;
            assertTrue(sim.forces().stillsTheWar(at(sim, x, y)), "na hora da batida");
            run(sim, Forces.WATCH_SECONDS + 1f);
            assertFalse(sim.forces().stillsTheWar(at(sim, x, y)), "passada a hora, a guerra segue");
        }
    }

    /** Alguém do mundo, posto neste lugar. */
    private static Creature at(Simulation sim, float x, float y) {
        Creature c = sim.creatures().activeAt(0);
        c.x = x;
        c.y = y;
        return c;
    }

    @Test
    @DisplayName("quem olha a cratera larga o balde: ninguém fica de balde virado sem chama")
    void nobodyStaresWithABucketInHand() {
        int stared = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            unleash(sim, Forces.Kind.METEOR, biggestVillage(sim));
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            java.util.Set<Long> before = new java.util.HashSet<>();
            for (float t = 0f; t < 30f; t += STEP) {
                sim.step(STEP);
                java.util.Set<Long> held = new java.util.HashSet<>();
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    if (sim.staresAtCrater(c)) {
                        stared++;
                        if (sim.fire().catchesBreath(c)) {
                            held.add(c.id); // o passo em que o fogo cede ainda vale
                        }
                    }
                }
                before.retainAll(held);
                assertTrue(before.isEmpty(), "balde parado na mão " + t + " s depois da batida");
                before = held;
            }
        }
        assertTrue(stared > 0, "ninguém olhou cratera nenhuma");
    }

    @Test
    @DisplayName("com o meteoro caindo ninguém morre de velho por perto; passada a hora, morre")
    void oldAgeWaitsForTheMeteor() {
        Simulation sim = played(2L, 300f);
        int center = biggestVillage(sim);
        Creature old = null;
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            float away = Math.abs(c.x - center % sim.world().width()) + Math.abs(c.y - center / sim.world().width());
            if (c.factionId >= 0 && away > 7f && away < 11f) {
                old = c;
            }
        }
        long id = old.id;
        unleash(sim, Forces.Kind.METEOR, center);
        old.age = 10_000f;
        sim.step(STEP);
        assertTrue(old.id == id && sim.creatures().isAlive(old.slot()), "morreu de velho com o meteoro no ar");
        for (float t = 0f; t < 60f && old.id == id && sim.creatures().isAlive(old.slot()); t += STEP) {
            sim.step(STEP);
        }
        assertTrue(old.id != id || !sim.creatures().isAlive(old.slot()), "a velhice esqueceu desta pessoa");
    }

    @Test
    @DisplayName("com casa no chão ninguém da vila fica de prosa")
    void nobodyChatsBesideARuin() {
        int ruined = 0;
        for (long seed = 1L; seed <= 4L; seed++) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            int village = sim.villages().villageAt(center);
            unleash(sim, Forces.Kind.METEOR, center);
            java.util.BitSet chatted = new java.util.BitSet();
            for (float t = 0f; t < 25f; t += STEP) {
                boolean before = sim.villages().exists(village) && sim.villages().hasFallenHouse(village);
                sim.step(STEP);
                if (!before || !sim.villages().hasFallenHouse(village)) {
                    continue;
                }
                ruined++;
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    boolean chats = sim.isTalking(c) && sim.villages().nearestOf(c.factionId, c.x, c.y) == village;
                    assertFalse(chats && chatted.get(c.slot()), "de prosa ao lado da ruína");
                    chatted.set(c.slot(), chats); // quem acaba de passar da vila vizinha para esta tem um passo para parar
                }
            }
        }
        assertTrue(ruined > 100, "nenhuma casa caiu");
    }

    @Test
    @DisplayName("no meio da vila o meteoro derruba mais de uma casa, e a fome depois dele é quase a de um mundo sem meteoro")
    void theWaveFellsHousesAndNobodyStarvesByTheRim() {
        int hungry = 0;
        int alive = 0;
        int hungryWithout = 0;
        for (long seed = 1L; seed <= 6L; seed++) {
            Simulation sim = played(seed, 300f);
            Simulation calm = played(seed, 300f); // o mesmo mundo, sem o golpe
            int center = biggestVillage(sim);
            int village = sim.villages().villageAt(center);
            int houses = sim.villages().housesOf(village);
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
                calm.step(STEP);
            }
            for (int at : new int[] {-1, 0, 1}) {
                assertEquals(0, sim.villages().ruins().levelAt(center + at), "ruína dentro do buraco");
            }
            assertTrue(houses - sim.villages().housesOf(village) >= 3, houses + " casas, e sobraram " + sim.villages().housesOf(village));
            List<Creature> near = around(sim, village);
            int before = near.size();
            hungry += starvedIn45Seconds(sim, near);
            alive += before;
            hungryWithout += starvedIn45Seconds(calm, around(calm, village));
        }
        assertTrue(hungry <= hungryWithout + alive / 8,
                hungry + " de fome em " + alive + ", e sem meteoro " + hungryWithout);
    }

    @Test
    @DisplayName("com o meteoro caindo, a vila não se esvazia: quem está a salvo para e olha")
    void theVillageWatchesInsteadOfEmptying() {
        int before = 0;
        int after = 0;
        int still = 0;
        for (long seed = 1L; seed <= 6L; seed++) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            int village = sim.villages().villageAt(center);
            before += around(sim, village).size();
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            run(sim, 2f);
            float[] x = new float[sim.creatures().capacity()];
            for (int i = 0; i < sim.population(); i++) {
                x[sim.creatures().activeAt(i).slot()] = sim.creatures().activeAt(i).x;
            }
            List<Creature> watching = new ArrayList<>();
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (sim.staresAtCrater(c) && !sim.isFleeing(c)) {
                    watching.add(c);
                }
            }
            sim.step(STEP);
            for (Creature c : watching) {
                still += c.x == x[c.slot()] ? 1 : 0;
            }
            after += around(sim, village).size();
        }
        assertTrue(still >= 12, "só " + still + " parados a olhar");
        assertTrue(after * 3 >= before, "de " + before + " perto, sobraram " + after);
    }

    private static List<Creature> around(Simulation sim, int village) {
        List<Creature> near = new ArrayList<>();
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (sim.villages().squaredDistance(village, c.x, c.y) < 100f) {
                near.add(c);
            }
        }
        return near;
    }

    private static int starvedIn45Seconds(Simulation sim, List<Creature> near) {
        List<Long> ids = new ArrayList<>();
        for (Creature c : near) {
            ids.add(c.id);
        }
        int starved = 0;
        for (float t = 0f; t < 45f; t += STEP) {
            sim.step(STEP);
            for (int i = near.size() - 1; i >= 0; i--) {
                Creature c = near.get(i);
                if (c.id != ids.get(i) || c.health <= 0f) {
                    starved += Creature.CAUSE_STARVATION.equals(c.lastDamageCause) ? 1 : 0;
                    near.remove(i);
                    ids.remove(i);
                }
            }
        }
        return starved;
    }

    @Test
    @DisplayName("roça em chamas também chama os vizinhos com balde")
    void neighboursSaveTheCrop() {
        int lit = 0;
        int helped = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                if (sim.works().placeAt(tile) == Works.Place.FIELD && sim.fire().ignite(tile)) {
                    lit++;
                }
            }
            for (int step = 0; step < 240; step++) {
                sim.step(STEP);
                for (int i = 0; i < sim.population(); i++) {
                    int saved = sim.fire().dousedBy(sim.creatures().activeAt(i));
                    helped += saved >= 0 && sim.works().placeAt(saved) == Works.Place.FIELD ? 1 : 0;
                }
            }
        }
        assertTrue(lit > 0 && helped > 0, lit + " canteiros acesos, e ninguém jogou água em nenhum");
    }

    @Test
    @DisplayName("enquanto a cratera arde, a vila segue a vida em volta e ninguém pisa na brasa")
    void nobodyStandsOnEmbers() {
        int near = 0;
        for (long seed : new long[] {1L, 2L, 3L}) {
            Simulation sim = played(seed, 300f);
            int width = sim.world().width();
            int center = biggestVillage(sim);
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(1f / 30f);
            }
            run(sim, Forces.SCATTER_SECONDS + 2f);
            for (float t = Forces.SCATTER_SECONDS + 2f; t < Forces.EMBER_SECONDS - 1f; t += STEP) {
                sim.step(STEP);
                for (int i = 0; i < sim.population(); i++) {
                    Creature c = sim.creatures().activeAt(i);
                    float away = (float) Math.hypot(c.x - center % width - 0.5f, (c.y - center / width - 0.5f) * 1.3f);
                    assertTrue(away > 2f, "gente a " + away + " tiles do meio da brasa");
                    near += away < 6f ? 1 : 0;
                }
            }
        }
        assertTrue(near > 1000, "ninguém voltou para perto: " + near);
    }

    @Test
    @DisplayName("a lava desce do vulcão, esfria em pedra, e a pedra vira terra boa")
    void lavaFlowsAndCools() {
        Simulation sim = land(TileType.SAVANNA);
        unleash(sim, Forces.Kind.VOLCANO, MIDDLE * SIZE + MIDDLE);
        run(sim, 15f);
        int lava = sim.forces().lavaCount();
        assertTrue(lava > 15, "só " + lava + " de lava");
        int counted = 0;
        for (byte tile : sim.world().rawTiles()) {
            counted += tile == TileType.LAVA.ordinal() ? 1 : 0;
        }
        assertEquals(counted, lava);
        run(sim, 70f);
        assertEquals(0, sim.forces().lavaCount());
        int rock = 0;
        for (byte tile : sim.world().rawTiles()) {
            rock += tile == TileType.ROCK.ordinal() ? 1 : 0;
        }
        assertTrue(rock > 10, "só " + rock + " de pedra nova");
        run(sim, 130f);
        for (byte tile : sim.world().rawTiles()) {
            assertTrue(tile != TileType.ROCK.ordinal(), "a pedra nova não virou terra");
        }
        assertEquals(TileType.MOUNTAIN, sim.world().tileAt(MIDDLE, MIDDLE));
    }

    @Test
    @DisplayName("lava queima depressa, a chuva a esfria, e na água ela vira terra")
    void lavaBurnsAndWaterStopsIt() {
        Simulation sim = land(TileType.GRASSLAND);
        for (int y = 0; y < SIZE; y++) {
            for (int x = MIDDLE + 4; x < SIZE; x++) {
                sim.world().setTile(x, y, TileType.SHALLOW_WATER);
                sim.world().rawElevation()[y * SIZE + x] = 0f;
            }
        }
        for (int i = 0; i < sim.world().tileCount(); i++) {
            sim.world().rawElevation()[i] = i % SIZE >= MIDDLE + 4 ? 0f : 0.6f - 0.02f * (i % SIZE - MIDDLE);
        }
        unleash(sim, Forces.Kind.VOLCANO, MIDDLE * SIZE + MIDDLE);
        run(sim, 24f);
        int gained = 0;
        for (int i = 0; i < sim.world().tileCount(); i++) {
            gained += i % SIZE >= MIDDLE + 4 && sim.world().tileAt(i % SIZE, i / SIZE).isLand() ? 1 : 0;
        }
        assertTrue(gained > 0, "a lava não avançou no mar");
        int before = sim.forces().lavaCount();
        assertTrue(before > 0);
        new PlayerPowers(sim).rainAt(MIDDLE, MIDDLE);
        assertTrue(sim.forces().lavaCount() < before);

        Creature c = new PlayerPowers(sim).createAt(5, 5, Species.HORNED);
        long id = c.id;
        sim.changeGround(5 * SIZE + 5, TileType.LAVA);
        for (int y = 4; y <= 6; y++) {
            for (int x = 4; x <= 6; x++) {
                sim.changeGround(y * SIZE + x, TileType.LAVA);
            }
        }
        run(sim, 1f);
        Chronicle.Entry death = sim.chronicle().life(0);
        assertEquals(id, death.person);
        assertEquals(Chronicle.Cause.LAVA, death.cause);
        assertEquals(disaster(sim, Chronicle.Cause.LAVA).id, death.because);
    }

    @Test
    @DisplayName("o vulcão dorme e volta a acordar, e tocar nele o acorda na hora")
    void volcanoesSleepAndWake() {
        Simulation sim = land(TileType.GRASSLAND);
        unleash(sim, Forces.Kind.VOLCANO, MIDDLE * SIZE + MIDDLE);
        run(sim, Forces.ERUPTION_SECONDS + 5f);
        assertFalse(sim.forces().isActive(0));
        unleash(sim, Forces.Kind.VOLCANO, MIDDLE * SIZE + MIDDLE + 1);
        assertTrue(sim.forces().isActive(0));
        assertEquals(Forces.Kind.NONE, sim.forces().kindOf(1), "nasceu outro ao lado");
        run(sim, Forces.ERUPTION_SECONDS + 5f);
        boolean woke = false;
        for (int i = 0; i < 1000 && !woke; i++) {
            run(sim, 1f);
            woke = sim.forces().isActive(0);
        }
        assertTrue(woke, "o vulcão nunca acordou sozinho");
        new PlayerPowers(sim).paintAt(MIDDLE, MIDDLE, PlayerPowers.Brush.FIELD, PlayerPowers.Size.MEDIUM);
        run(sim, 2f);
        assertEquals(Forces.Kind.NONE, sim.forces().kindOf(0), "a montanha se foi, e o vulcão ficou");
    }

    @Test
    @DisplayName("a chuva de cura sara quem está embaixo dela, aos poucos")
    void healingRainHeals() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        Creature hurt = powers.createAt(MIDDLE, MIDDLE, Species.EARED);
        Creature far = powers.createAt(4, 4, Species.EARED);
        hurt.applyDamage(0.8f, Creature.CAUSE_COMBAT);
        far.applyDamage(0.8f, Creature.CAUSE_COMBAT);
        hurt.hunger = 0.7f;
        far.hunger = 0.7f;
        unleash(sim, Forces.Kind.HEALING_RAIN, MIDDLE * SIZE + MIDDLE);
        run(sim, 2f);
        assertTrue(hurt.health > 0.35f && hurt.health < 0.9f, "vida " + hurt.health);
        assertEquals(0.2f, far.health, 0.06f);
    }

    @ParameterizedTest
    @ValueSource(strings = {"4 7 16", "2 5 11"})
    @DisplayName("quem se junta entre as ruínas de uma vila a reergue, com o mesmo nome")
    void aDeadVillageIsFoundedAgain(String seeds) {
        int again = 0;
        for (String written : seeds.split(" ")) {
            long seed = Long.parseLong(written);
            Simulation sim = played(seed, 500f);
            int center = biggestVillage(sim);
            int width = sim.world().width();
            int name = sim.villages().nameSeedOf(sim.villages().villageAt(center));
            int village = sim.villages().villageAt(center);
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                if (sim.villages().villageAt(tile) == village) {
                    sim.villages().destroyHouse(tile, Chronicle.Cause.LIGHTNING);
                }
            }
            for (int i = 0; i < 8; i++) { // às vezes a vila toda está longe, na guerra: aqui alguém se junta
                new PlayerPowers(sim).createAt(center % width, center / width, Species.EARED);
            }
            run(sim, 30f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                again += sim.villages().exists(v) && sim.villages().nameSeedOf(v) == name ? 1 : 0;
            }
            for (int v = 0; v < Villages.CAPACITY; v++) {
                for (int w = 0; w < v; w++) {
                    assertFalse(sim.villages().exists(v) && sim.villages().exists(w)
                            && sim.villages().nameSeedOf(v) == sim.villages().nameSeedOf(w), "duas com o mesmo nome");
                }
            }
        }
        assertEquals(3, again, "vilas que voltaram em três mundos");
    }

    /**
     * Em 90 mundos voltaram 65 das 66 vilas com oito pessoas ou mais por perto.
     * Antes, quem estava entre as ruínas mas perto demais de outra vila não
     * podia recomeçar, e a vila que nascia ao lado delas perdia o nome.
     */
    @Test
    @DisplayName("com oito ou mais entre as ruínas, a vila volta quase sempre")
    void enoughPeopleRaiseTheRuins() {
        int gathered = 0;
        int again = 0;
        for (long seed = 1; seed <= 16; seed++) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            int width = sim.world().width();
            int village = sim.villages().villageAt(center);
            int name = sim.villages().nameSeedOf(village);
            int near = 0;
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                near += Math.hypot(c.x - center % width, c.y - center / width) < 12 ? 1 : 0;
            }
            if (near < 8) {
                continue;
            }
            gathered++;
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                if (sim.villages().villageAt(tile) == village) {
                    sim.villages().destroyHouse(tile, Chronicle.Cause.LIGHTNING);
                }
            }
            run(sim, 30f);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                again += sim.villages().exists(v) && sim.villages().nameSeedOf(v) == name ? 1 : 0;
            }
        }
        assertTrue(gathered >= 8 && again >= gathered - 1, again + " de " + gathered);
    }

    @ParameterizedTest
    @EnumSource(value = Forces.Kind.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    @DisplayName("salvar no meio de qualquer força e abrir dá o mesmo mundo")
    void savedInTheMiddle(Forces.Kind force) throws IOException {
        Simulation sim = played(77L, 200f);
        unleash(sim, force, biggestVillage(sim));
        run(sim, 1.2f);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(sim, 40f);
        run(again, 40f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("o mundo tem lugar contado para forças, e fora do mapa não acontece nada")
    void thereIsALimit() {
        Simulation sim = land(TileType.GRASSLAND);
        PlayerPowers powers = new PlayerPowers(sim);
        assertFalse(powers.unleash(Forces.Kind.METEOR, -1, 5));
        for (int i = 0; i < Forces.CAPACITY; i++) {
            assertTrue(powers.unleash(Forces.Kind.METEOR, i, i));
        }
        assertFalse(powers.unleash(Forces.Kind.METEOR, 5, 5));
        run(sim, Forces.FALL_SECONDS + 0.5f);
        assertTrue(powers.unleash(Forces.Kind.METEOR, 5, 5));
        assertEquals(Forces.CAPACITY, sim.forces().impacts());
    }

    @Test
    @DisplayName("a casa caída só sobe com alguém a bater nela")
    void aHouseOnlyRisesWithSomeoneHammeringAtIt() {
        int risen = 0;
        int alone = 0;
        for (long seed : new long[] {1L, 2L, 3L, 4L}) {
            Simulation sim = played(seed, 300f);
            int center = biggestVillage(sim);
            int v = sim.villages().villageAt(center) >= 0 ? sim.villages().villageAt(center)
                    : sim.villages().nearestOf(sim.territory().ownerAt(center), center % sim.world().width(), center / sim.world().width());
            unleash(sim, Forces.Kind.METEOR, center);
            while (sim.forces().impacts() == 0) {
                sim.step(STEP);
            }
            int[] before = new int[sim.world().tileCount()];
            boolean[] manned = new boolean[sim.world().tileCount()];
            for (float t = 0f; t < 45f; t += STEP) {
                sim.step(STEP);
                for (int k = 0; k < Villages.SITES && sim.villages().exists(v); k++) {
                    int site = sim.villages().siteOf(v, k);
                    if (site == Villages.NONE) {
                        continue;
                    }
                    int now = sim.villages().ruins().raisedAt(site);
                    if (now > before[site] && before[site] >= 4) {
                        risen++;
                        alone += manned[site] ? 0 : 1;
                    }
                    if (now != before[site]) {
                        manned[site] = false;
                        before[site] = now;
                    }
                    for (int i = 0; i < sim.population(); i++) {
                        manned[site] |= sim.raises(sim.creatures().activeAt(i)) == site;
                    }
                }
            }
        }
        assertTrue(risen > 20, "só subiram " + risen);
        assertTrue(alone * 10 <= risen, alone + " de " + risen + " subiram sozinhas");
    }

    @Test
    @DisplayName("a chuva não apaga o fogo do meteoro que acabou de bater")
    void rainDoesNotPutOutAFreshMeteor() {
        Simulation sim = played(2L, 300f);
        int center = biggestVillage(sim);
        unleash(sim, Forces.Kind.METEOR, center);
        while (sim.forces().impacts() == 0) {
            sim.step(STEP);
        }
        assertTrue(sim.forces().isFreshStrike(center));
        for (float t = 0f; t < 21f; t += STEP) {
            sim.step(STEP);
        }
        assertTrue(!sim.forces().isFreshStrike(center), "passado o susto, a chuva apaga como sempre");
    }
}
