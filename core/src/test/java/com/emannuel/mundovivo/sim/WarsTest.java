package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Um campo de 80 por 40, com um reino forte a oeste e um fraco a leste. */
class WarsTest {

    private static final int STRONG = 0;
    private static final int WEAK = 1;

    /** Gente que vive muito e não tem filhos: só a guerra muda a conta. */
    private static Simulation field(TileType wall, int gapAt, int strong, int weak) {
        return field(wall, gapAt, strong, weak, 7L);
    }

    private static Simulation field(TileType wall, int gapAt, int strong, int weak, long seed) {
        World world = new World(80, 40, seed);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < 80; x++) {
                world.setTile(x, y, x == 40 && y != gapAt ? wall : TileType.GRASSLAND);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        Simulation sim = Calm.of(new Simulation(world, config));
        people(sim, sim.foundKingdom(), strong, 20, 18);
        people(sim, sim.foundKingdom(), weak, 60, 18);
        return sim;
    }

    private static void people(Simulation sim, int kingdom, int amount, int x, int y) {
        for (int i = 0; i < amount; i++) {
            Creature c = sim.spawnFounder(x + i % 5, y + i / 5 % 5, 0f);
            c.age = 30f;
            c.reproductionCooldown = 100_000f;
            c.factionId = kingdom;
            if (i > 0 || sim.factions().memberCountOf(kingdom) > 1) {
                sim.factions().join(kingdom); // o primeiro já foi contado
            }
        }
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0, n = Math.round(seconds * 30f); i < n; i++) {
            sim.step(1f / 30f);
        }
    }

    /** Anda até haver uma marcha do reino, ou até o prazo. */
    private static int waitForMarch(Simulation sim, int kingdom, int seconds) {
        for (int s = 0; s < seconds && sim.wars().marchOf(kingdom) == Wars.NONE; s++) {
            run(sim, 1f);
        }
        return sim.wars().marchOf(kingdom);
    }

    private static Entry last(Simulation sim, Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    @Test
    @DisplayName("o reino forte marcha e toma a vila, e a crônica liga a paz à tomada, e a tomada à marcha")
    void theStrongMarchAndTakeTheVillage() {
        int victories = 0;
        int repelled = 0;
        for (long seed = 1; seed <= 8; seed++) {
            Simulation sim = field(TileType.GRASSLAND, 0, 60, 4, seed);
            // Longe da vila há mais gente: o reino pode perdê-la e seguir de pé.
            people(sim, WEAK, 6, 74, 2);
            assertNotEquals(Wars.NONE, waitForMarch(sim, STRONG, 260), "ninguém marchou");
            assertTrue(sim.chronicle().atWar(STRONG, WEAK));
            for (int s = 0; s < 400 && last(sim, Kind.VILLAGE_TAKEN) == null; s++) {
                run(sim, 1f);
            }

            Entry taken = last(sim, Kind.VILLAGE_TAKEN);
            if (taken == null) {
                // Raro: a marcha apanha e volta. A crônica tem de dizer isso.
                repelled++;
                assertEquals(Cause.LOSSES, last(sim, Kind.MARCH_ENDED).cause, "semente " + seed);
                continue;
            }
            assertEquals(STRONG, taken.kingdom);
            Entry departed = sim.chronicle().find(taken.because);
            assertEquals(Kind.MARCH_BEGAN, departed.kind);
            Entry war = sim.chronicle().find(departed.because);
            assertEquals(Kind.WAR_BEGAN, war.kind);
            if (war.cause == Cause.STRENGTH) {
                assertTrue(war.amount >= 2.5f * war.otherAmount, "a força anotada não explica");
            }

            assertFalse(sim.chronicle().atWar(STRONG, WEAK));
            Entry peace = last(sim, Kind.WAR_ENDED);
            if (sim.factions().isExtinct(WEAK)) {
                assertEquals(Cause.FALL, peace.cause);
            } else {
                assertEquals(Cause.VICTORY, peace.cause);
                assertEquals(taken.id, peace.because);
                victories++;
            }
        }
        assertTrue(victories > 0, "nenhuma vila tomada de um reino que seguiu de pé");
        assertTrue(repelled <= 2, "marchas repelidas demais: " + repelled + " de 8");
    }

    @Test
    @DisplayName("na trégua os dois reinos se misturam e ninguém se fere")
    void truceStopsTheFighting() {
        Simulation sim = field(TileType.GRASSLAND, 0, 60, 16);
        waitForMarch(sim, STRONG, 260);
        for (int s = 0; s < 200 && !sim.relations().atTruce(STRONG, WEAK); s++) {
            run(sim, 1f);
        }
        assertTrue(sim.relations().atTruce(WEAK, STRONG));
        long dead = sim.deathsByCombat();
        for (int i = 0; i < sim.population(); i++) {
            sim.creatures().activeAt(i).x = 55f;
            sim.creatures().activeAt(i).y = 20f;
        }
        run(sim, 10f);
        assertEquals(dead, sim.deathsByCombat());
    }

    @Test
    @DisplayName("quem vê a própria vila cair foge, e o reino chega vivo à paz, ainda que o outro povo seja mais forte")
    void theBeatenRunAndLive() {
        for (long seed = 1; seed <= 12; seed++) {
            Simulation sim = field(TileType.GRASSLAND, 0, 60, 16, seed);
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                c.species = c.factionId == STRONG ? Species.HORNED : Species.EARED;
            }
            assertNotEquals(Wars.NONE, waitForMarch(sim, STRONG, 260), "semente " + seed);
            for (int s = 0; s < 200 && !sim.relations().atTruce(STRONG, WEAK); s++) {
                run(sim, 1f);
            }
            assertTrue(sim.relations().atTruce(STRONG, WEAK), "sem paz na semente " + seed);
            assertFalse(sim.factions().isExtinct(WEAK), "reino extinto na semente " + seed);
        }
    }

    @Test
    @DisplayName("sem caminho a pé ninguém marcha; com uma passagem na montanha, o exército passa por ela")
    void armiesNeedAPath() {
        Simulation closed = field(TileType.OCEAN, -1, 60, 6);
        assertEquals(Wars.NONE, waitForMarch(closed, STRONG, 300));

        Simulation open = field(TileType.MOUNTAIN, 2, 60, 6);
        int march = waitForMarch(open, STRONG, 260);
        assertNotEquals(Wars.NONE, march);
        boolean through = false;
        for (int s = 0; s < 3000 && !through; s++) {
            run(open, 1f / 15f);
            for (int i = 0; i < open.population(); i++) {
                Creature c = open.creatures().activeAt(i);
                through |= c.soldier && c.state == CreatureState.MARCHING && c.tileX() == 40 && c.tileY() == 2;
            }
        }
        assertTrue(through, "nenhum soldado passou pela montanha");
    }

    @Test
    @DisplayName("com gente demais morta a marcha recua, e a paz diz por quê")
    void heavyLossesTurnTheMarchBack() {
        Simulation sim = field(TileType.GRASSLAND, 0, 60, 6);
        int march = waitForMarch(sim, STRONG, 260);
        int enlisted = sim.wars().aliveIn(march);
        int kill = enlisted * 3 / 4;
        for (int i = sim.population() - 1; i >= 0 && kill > 0; i--) {
            if (sim.creatures().activeAt(i).soldier) {
                sim.hurt(sim.creatures().activeAt(i), 1f, Creature.CAUSE_LIGHTNING);
                kill--;
            }
        }
        run(sim, 2f);
        Entry back = last(sim, Kind.MARCH_ENDED);
        assertEquals(Cause.LOSSES, back.cause);
        assertEquals(enlisted, back.otherAmount);
        assertTrue(back.amount < enlisted / 2);
        assertEquals(Cause.LOSSES, last(sim, Kind.WAR_ENDED).cause);
        assertEquals(Wars.Phase.RETURNING, sim.wars().phaseOf(march));
        run(sim, 60f);
        assertEquals(Wars.NONE, sim.wars().marchOf(STRONG));
        for (int i = 0; i < sim.population(); i++) {
            assertFalse(sim.creatures().activeAt(i).soldier, "a guerra acabou e ainda há soldado");
        }
    }

    @Test
    @DisplayName("reinos parecidos, com terra e comida, ficam em paz")
    void equalsWithEnoughStayAtPeace() {
        Simulation sim = field(TileType.GRASSLAND, 0, 24, 24);
        run(sim, 400f);
        assertEquals(null, last(sim, Kind.MARCH_BEGAN));
    }

    @Test
    @DisplayName("terreno pintado no meio da marcha muda o caminho, e o save no meio dela segue igual")
    void savedMidMarchTellsTheSameStory() throws IOException {
        Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.medium(99L)), new CreatureConfig()));
        int march = Wars.NONE;
        for (int s = 0; s < 1500 && march == Wars.NONE; s++) {
            run(sim, 1f);
            for (int m = 0; m < Wars.CAPACITY; m++) {
                if (sim.wars().attackerOf(m) != Wars.NONE && sim.wars().phaseOf(m) == Wars.Phase.MARCHING) {
                    march = m;
                }
            }
        }
        assertNotEquals(Wars.NONE, march, "nenhuma marcha em 25 minutos");
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (c.soldier) {
                new PlayerPowers(sim).paintAt(c.tileX() + 3, c.tileY(), PlayerPowers.Brush.SEA, PlayerPowers.Size.MEDIUM);
                break;
            }
        }
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(sim, 90f);
        run(again, 90f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("a guerra não engole o mundo depressa, e toda marcha tem fim")
    void warsComeToAnEnd() {
        for (long seed : new long[] {12345L, 7L}) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig()));
            run(sim, 900f);
            assertTrue(sim.factions().livingFactionCount() >= 2, "um reino só em 15 minutos, semente " + seed);
            int began = 0;
            int ended = 0;
            for (int i = 0; i < sim.chronicle().historyCount(); i++) {
                Entry e = sim.chronicle().history(i);
                if (e.kind == Kind.MARCH_BEGAN && e.time < sim.elapsedSeconds() - 200f) {
                    began++;
                }
                if (e.kind == Kind.MARCH_ENDED || e.kind == Kind.VILLAGE_TAKEN && e.because != Chronicle.NONE) {
                    ended++;
                }
            }
            assertTrue(began > 0, "nenhuma marcha, semente " + seed);
            // Um reino que cai no meio da marcha não escreve o fim dela.
            assertTrue(ended >= began - 1, began + " marchas e só " + ended + " fins, semente " + seed);
        }
    }

    @Test
    @DisplayName("o jogador manda atacar: reinos em paz marcham, a causa é ele, e o save no meio segue igual")
    void thePlayerSendsAnArmy() throws IOException {
        Simulation sim = field(TileType.GRASSLAND, 0, 30, 30);
        run(sim, 40f);
        assertFalse(sim.chronicle().atWar(STRONG, WEAK), "já estavam em guerra: o teste não prova nada");
        PlayerPowers powers = new PlayerPowers(sim);
        assertNotEquals(PlayerPowers.WarOutcome.NO_PATH, powers.declareWar(STRONG, WEAK));
        assertTrue(sim.chronicle().atWar(STRONG, WEAK));
        assertNotEquals(Wars.NONE, waitForMarch(sim, STRONG, 120));
        assertEquals(Cause.PLAYER, last(sim, Kind.WAR_BEGAN).cause);
        assertEquals(Cause.PLAYER, last(sim, Kind.MARCH_BEGAN).cause);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        run(sim, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    @Test
    @DisplayName("a paz imposta acaba a guerra na hora, manda o exército voltar e dura o que promete")
    void thePlayerImposesPeace() {
        Simulation sim = field(TileType.GRASSLAND, 0, 60, 8);
        assertNotEquals(Wars.NONE, waitForMarch(sim, STRONG, 260), "ninguém marchou");
        PlayerPowers powers = new PlayerPowers(sim);
        assertEquals(PlayerPowers.PeaceOutcome.WAR_ENDED, powers.makePeace(WEAK, STRONG));
        assertFalse(sim.chronicle().atWar(STRONG, WEAK));
        assertEquals(Cause.PLAYER, last(sim, Kind.WAR_ENDED).cause);
        long fallen = sim.deathsByCombat();
        run(sim, Wars.IMPOSED_TRUCE_SECONDS - 5f);
        assertTrue(sim.relations().atTruce(STRONG, WEAK));
        assertEquals(fallen, sim.deathsByCombat());
        assertEquals(PlayerPowers.PeaceOutcome.TRUCE, powers.makePeace(WEAK, STRONG));
        assertEquals(Kind.TRUCE_IMPOSED, last(sim, Kind.TRUCE_IMPOSED).kind);
    }

    @Test
    @DisplayName("mandar atacar quem não se alcança a pé diz que não há caminho, e não prende ninguém")
    void anOrderWithoutAPath() {
        Simulation sim = field(TileType.DEEP_OCEAN, -1, 30, 30);
        run(sim, 40f);
        assertEquals(PlayerPowers.WarOutcome.NO_PATH, new PlayerPowers(sim).declareWar(STRONG, WEAK));
        run(sim, 60f);
        assertEquals(Wars.NONE, sim.wars().marchOf(STRONG));
    }
}
