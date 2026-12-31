package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.Villages;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reinos que nascem de outros, e reinos que se aliam. */
class PoliticsTest {

    /** Um campo vazio, onde ninguém envelhece nem tem filhos. */
    private static Simulation field(int width, int height) {
        return field(width, height, 7L);
    }

    private static Simulation field(int width, int height, long seed) {
        World world = new World(width, height, seed);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0; // aqui só a gente importa
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        return Calm.of(new Simulation(world, config));
    }

    private static void people(Simulation sim, int kingdom, int amount, int x, int y) {
        for (int i = 0; i < amount; i++) {
            Creature c = sim.spawnFounder(x + i % 6, y + i / 6 % 6, 0f);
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

    private static Entry last(Simulation sim, Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    private static Entry lastBreakAway(Simulation sim) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            Entry entry = sim.chronicle().history(i);
            if (entry.kind == Kind.KINGDOM_FOUNDED && entry.other >= 0) {
                return entry;
            }
        }
        return null;
    }

    /** Mata de fome alguns dos que estão a leste, uma das duas pontas do reino. */
    private static void starveInTheEast(Simulation sim, int amount) {
        for (int i = sim.population() - 1; i >= 0 && amount > 0; i--) {
            Creature c = sim.creatures().activeAt(i);
            if (c.x > 60f) {
                c.hunger = 1f;
                c.health = 0.0001f;
                amount--;
            }
        }
    }

    /** Um reino com a capital a oeste e uma vila a leste, já velho o bastante para se partir. */
    private static Simulation twoVillages() {
        Simulation sim = field(100, 40);
        int kingdom = sim.foundKingdom();
        people(sim, kingdom, 60, 15, 17);
        people(sim, kingdom, 12, 80, 17); // poucas casas: a capital, que não se revolta, é a outra
        run(sim, 910f);
        assertNull(lastBreakAway(sim), "partiu-se sem motivo");
        // A multidão só chega agora: quinze minutos dela passariam fome sozinhos.
        people(sim, kingdom, 140, 15, 17);
        people(sim, kingdom, 110, 80, 17);
        run(sim, 1f);
        return sim;
    }

    @Test
    @DisplayName("a fome revolta a vila, e a crônica liga o reino novo a uma das mortes")
    void hungerMakesAVillageRevolt() {
        Simulation sim = twoVillages();
        int before = sim.factions().memberCountOf(0);
        starveInTheEast(sim, 45);
        run(sim, 8f);

        Entry birth = lastBreakAway(sim);
        assertNotNull(birth, "ninguém se revoltou");
        assertEquals(Cause.HUNGER, birth.cause);
        assertEquals(0, birth.other);
        Entry death = sim.chronicle().find(birth.because);
        assertEquals(Kind.DEATH, death.kind);
        assertEquals(Cause.HUNGER, death.cause);

        int born = birth.kingdom;
        assertTrue(sim.villages().countOf(born) >= 1);
        assertTrue(sim.villages().countOf(0) >= 1, "a capital foi junto");
        assertTrue(sim.factions().memberCountOf(0) > sim.factions().memberCountOf(born));
        assertTrue(before > sim.factions().memberCountOf(0));
        assertMembersAreRight(sim);
        assertTrue(sim.relations().atTruce(0, born));
        assertNull(last(sim, Kind.LAND_TAKEN), "a terra das vilas que saíram foi contada como tomada");
        for (int tile = 0; tile < sim.world().tileCount(); tile++) {
            int village = sim.villages().villageAt(tile);
            if (village != Villages.NONE && sim.villages().factionOf(village) == born) {
                assertEquals(born, sim.territory().ownerAt(tile % 100, tile / 100));
            }
        }
    }

    /** A conta de gente de cada reino bate com quem está vivo. */
    private static void assertMembersAreRight(Simulation sim) {
        int[] members = new int[sim.factions().factionCount()];
        for (int i = 0; i < sim.population(); i++) {
            members[sim.creatures().activeAt(i).factionId]++;
        }
        for (int f = 0; f < members.length; f++) {
            assertEquals(members[f], sim.factions().memberCountOf(f), "gente do reino " + f);
        }
    }

    @Test
    @DisplayName("poucos mortos não bastam, e a raiva passa com o tempo")
    void angerFades() {
        Simulation sim = twoVillages();
        for (int round = 0; round < 4; round++) {
            starveInTheEast(sim, 6);
            long starved = sim.deathsByStarvation();
            run(sim, 1f);
            assertEquals(starved + 6, sim.deathsByStarvation());
            for (int second = 1; second < 280; second++) {
                // Tanta gente junta passaria fome sozinha: aqui só contam os seis de cada vez.
                for (int i = 0; i < sim.population(); i++) {
                    sim.creatures().activeAt(i).hunger = 0f;
                }
                run(sim, 1f);
            }
        }
        assertNull(lastBreakAway(sim));
    }

    @Test
    @DisplayName("reino grande com vila longe se divide, sem guerra")
    void largeKingdomsDivide() {
        Simulation sim = field(240, 80);
        int kingdom = sim.foundKingdom();
        for (int i = 0; i < 18; i++) {
            people(sim, kingdom, i % 9 >= 6 ? 22 : 16, 8 + i % 9 * 26, 15 + i / 9 * 40);
        }
        run(sim, 1000f);
        Entry birth = lastBreakAway(sim);
        assertNotNull(birth, "não se dividiu, com " + sim.villages().countOf(0) + " vilas");
        assertEquals(Cause.DISTANCE, birth.cause);
        // 90 passos num reino de 14 vilas; neste, de 18, um pouco menos já basta.
        assertTrue(birth.otherAmount >= 70, "a distância anotada não explica: " + birth.otherAmount);
        assertTrue(sim.relations().atTruce(0, birth.kingdom));
        assertMembersAreRight(sim);
    }

    private static Simulation commonEnemy() {
        return strongAndTwoWeak(true, 7L);
    }

    /** Um reino de 60 a oeste e dois de 20 a leste, que ele já feriu ou não. */
    private static Simulation strongAndTwoWeak(boolean hurt, long seed) {
        Simulation sim = field(100, 60, seed);
        people(sim, sim.foundKingdom(), 60, 10, 27);
        people(sim, sim.foundKingdom(), 20, 80, 8);
        people(sim, sim.foundKingdom(), 20, 80, 46);
        run(sim, 2f);
        for (int weak = 1; hurt && weak <= 2; weak++) {
            for (int i = 0; i < 4; i++) {
                sim.wars().mournCombat(weak, 0, Chronicle.NONE);
            }
        }
        run(sim, 6f);
        return sim;
    }

    @Test
    @DisplayName("feridos pelo mesmo vizinho forte, dois reinos se aliam e param de se ferir")
    void aCommonEnemyMakesAllies() {
        Simulation sim = commonEnemy();
        Entry alliance = last(sim, Kind.ALLIANCE_MADE);
        assertNotNull(alliance, "não se aliaram");
        assertEquals(Cause.COMMON_ENEMY, alliance.cause);
        assertEquals(0, alliance.amount);
        assertEquals(2, sim.relations().allyOf(1));
        assertEquals(1, sim.relations().allyOf(2));
        assertEquals(-1, sim.relations().allyOf(0));
        assertFalse(sim.relations().hostile(1, 2));
        assertTrue(sim.relations().hostile(0, 1));

        long dead = sim.deathsByCombat();
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (c.factionId != 0) {
                c.x = 80f;
                c.y = 30f;
            }
        }
        run(sim, 10f);
        assertEquals(dead, sim.deathsByCombat());
    }

    @Test
    @DisplayName("com a vila do aliado cercada, quem está perto corre para lá; sem aliança, não")
    void alliesRunToHelp() {
        int[] helpers = new int[2];
        // Seis mundos: num só, quem calha de estar perto decide o resultado.
        for (int round = 0; round < 12; round++) {
            int allied = round % 2;
            Simulation sim = strongAndTwoWeak(allied == 1, 3L + round / 2);
            assertEquals(allied == 1 ? 2 : -1, sim.relations().allyOf(1));
            int village = sim.villages().nearestOf(1, 80f, 8f);
            for (int i = 0, foe = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (c.factionId == 2) {
                    c.x = 64.5f;
                    c.y = 10.5f;
                    c.targetTile = -1;
                } else if (c.factionId == 0) {
                    c.x = 84.5f + foe % 3;
                    c.y = 9.5f + foe++ / 3 % 3;
                }
            }
            run(sim, 9f);
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                if (c.factionId == 2 && sim.villages().squaredDistance(village, c.x, c.y) < 100f) {
                    helpers[allied]++;
                }
            }
        }
        assertTrue(helpers[1] >= 3 * Math.max(1, helpers[0]),
                "foram ajudar: " + helpers[1] + "; sem aliança: " + helpers[0]);
    }

    @Test
    @DisplayName("sem o inimigo a aliança acaba, com causa, e vem uma trégua")
    void theAllianceEndsWithTheThreat() {
        Simulation sim = commonEnemy();
        for (int i = sim.population() - 1; i >= 0; i--) {
            Creature c = sim.creatures().activeAt(i);
            if (c.factionId == 0) {
                c.applyDamage(10f, Creature.CAUSE_LIGHTNING);
            }
        }
        run(sim, 3f);
        assertTrue(sim.factions().isExtinct(0));
        Entry end = last(sim, Kind.ALLIANCE_ENDED);
        assertEquals(Cause.FALL, end.cause);
        assertEquals(Kind.KINGDOM_FELL, sim.chronicle().find(end.because).kind);
        assertEquals(-1, sim.relations().allyOf(1));
        assertTrue(sim.relations().atTruce(1, 2));
    }

    @Test
    @DisplayName("salvar no meio de uma aliança e depois de uma revolta não muda a história")
    void politicsSurviveSaving() throws IOException {
        Simulation allied = commonEnemy();
        Simulation revolted = twoVillages();
        starveInTheEast(revolted, 45);
        run(revolted, 8f);
        starveInTheEast(revolted, 4); // raiva pela metade também vai no save
        run(revolted, 2f);
        for (Simulation sim : new Simulation[] {allied, revolted}) {
            Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
            run(sim, 120f);
            run(again, 120f);
            assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        }
    }

    @Test
    @DisplayName("em mundos de verdade, reinos nascem com causa e a conta de gente não erra")
    void kingdomsAreBornInRealWorlds() {
        int born = 0;
        for (long seed : new long[] {12345, 777}) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig()));
            run(sim, 2400f);
            assertMembersAreRight(sim);
            for (int i = 0; i < sim.chronicle().historyCount(); i++) {
                Entry entry = sim.chronicle().history(i);
                if (entry.kind == Kind.KINGDOM_FOUNDED && entry.other >= 0) {
                    born++;
                    assertTrue(entry.cause == Cause.DISTANCE || sim.chronicle().find(entry.because) != null
                            || sim.chronicle().hasForgottenLives(), "nasceu sem origem: " + entry.cause);
                }
            }
        }
        assertTrue(born > 0, "nenhum reino nasceu");
    }
}
