package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.genetics.Phenotype;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Quem reina, quem herda, e o que isso muda. */
class CrownsTest {

    private Simulation sim;
    private int kingdom;

    @BeforeEach
    void aSmallKingdom() {
        World world = new World(80, 60, 7L);
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 80; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        sim = new Simulation(world, config);
        kingdom = sim.foundKingdom();
        for (int i = 0; i < 16; i++) {
            person(20 + i % 4, 20 + i / 4, 30f, i > 0);
        }
        run(2f);
    }

    private Creature person(int x, int y, float age, boolean joins) {
        Creature c = sim.spawnFounder(x, y, 0f);
        c.age = age;
        c.reproductionCooldown = 100_000f;
        c.factionId = kingdom;
        if (joins) {
            sim.factions().join(kingdom);
        }
        return c;
    }

    private Creature childOf(Creature parent, float age) {
        Creature c = person(22, 22, age, true);
        c.firstParent = parent.id;
        return c;
    }

    private void run(float seconds) {
        for (int i = 0, n = Math.round(seconds * 30f); i < n; i++) {
            sim.step(1f / 30f);
        }
    }

    private Creature king() {
        for (int i = 0; i < sim.population(); i++) {
            if (sim.crowns().isKing(sim.creatures().activeAt(i))) {
                return sim.creatures().activeAt(i);
            }
        }
        throw new AssertionError("ninguém reina");
    }

    private Entry killTheKing() {
        king().applyDamage(10f, Creature.CAUSE_LIGHTNING);
        run(1.5f);
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == Kind.KING_CROWNED) {
                return sim.chronicle().history(i);
            }
        }
        throw new AssertionError("ninguém foi coroado");
    }

    @Test
    @DisplayName("sem família, reina quem melhor lidera; com o rei morto, começa outra casa")
    void theAblestIsChosen() {
        Creature first = king();
        int score = score(first);
        for (int i = 0; i < sim.population(); i++) {
            assertTrue(score(sim.creatures().activeAt(i)) <= score, "havia alguém melhor");
        }
        long before = first.id;
        Entry crowned = killTheKing();
        assertEquals(Cause.CHOSEN, crowned.cause);
        assertEquals(before, crowned.second);
        assertEquals(crowned.person, sim.crowns().houseOf(kingdom));
        assertEquals(Cause.LIGHTNING, sim.chronicle().find(crowned.because).cause);
    }

    private static int score(Creature c) {
        return 2 * Phenotype.skill(c.genome, Phenotype.LEADERSHIP) + Phenotype.skill(c.genome, Phenotype.DIPLOMACY)
                + Phenotype.skill(c.genome, Phenotype.WAR);
    }

    @Test
    @DisplayName("herda o filho adulto mais novo; depois o irmão; a criança, só sem os dois")
    void theOrderOfSuccession() {
        long house = sim.crowns().houseOf(kingdom);
        Creature king = king();
        Creature older = childOf(king, 60f);
        Creature younger = childOf(king, 40f);
        Creature baby = childOf(older, 1f);
        assertEquals(younger, sim.crowns().heirOf(kingdom, sim.creatures(), sim.config()));
        Entry crowned = killTheKing();
        assertEquals(younger.id, crowned.person);
        assertEquals(Cause.CHILD, crowned.cause);

        crowned = killTheKing();
        assertEquals(older.id, crowned.person, "o irmão vem antes de um estranho");
        assertEquals(Cause.SIBLING, crowned.cause);

        crowned = killTheKing();
        assertEquals(baby.id, crowned.person, "a criança vem antes de um estranho");
        assertEquals(house, sim.crowns().houseOf(kingdom), "a casa é a mesma");
    }

    @Test
    @DisplayName("a coroa que muda de casa abala a lealdade, e o tempo a devolve")
    void theCrownShakesLoyalty() {
        run(12f);
        int capital = sim.villages().capitalOf(kingdom);
        assertNotEquals(Villages.NONE, capital);
        float calm = sim.politics().loyaltyOf(capital) - 3f * sim.crowns().skillOf(kingdom, Phenotype.LEADERSHIP);
        killTheKing();
        assertTrue(sim.crowns().unrestOf(kingdom) > 18f);
        run(6f);
        float shaken = sim.politics().loyaltyOf(capital) - 3f * sim.crowns().skillOf(kingdom, Phenotype.LEADERSHIP);
        assertTrue(shaken < calm - 5f, "de " + calm + " para " + shaken);
        run(95f);
        assertEquals(0f, sim.crowns().unrestOf(kingdom));
    }

    @Test
    @DisplayName("a capital não muda porque outra vila cresceu, só quando se perde, e a crônica conta")
    void theCapitalStays() {
        run(10f);
        int capital = sim.villages().capitalOf(kingdom);
        int oldName = sim.villages().nameSeedOf(capital);
        for (int i = 0; i < 60; i++) {
            person(58 + i % 8, 38 + i / 8, 30f, true);
        }
        run(60f);
        int larger = sim.villages().nearestOf(kingdom, 60f, 41f);
        assertNotEquals(capital, larger);
        assertTrue(sim.villages().residentsOf(larger) > sim.villages().residentsOf(capital));
        assertEquals(capital, sim.villages().capitalOf(kingdom));

        for (int y = 0; y < 34; y++) {
            for (int x = 0; x < 40; x++) {
                sim.world().setTile(x, y, TileType.DEEP_OCEAN);
            }
        }
        run(3f);
        int next = sim.villages().capitalOf(kingdom);
        assertNotEquals(Villages.NONE, next);
        assertNotEquals(oldName, sim.villages().nameSeedOf(next));
        Entry moved = null;
        for (int i = sim.chronicle().historyCount() - 1; i >= 0; i--) {
            if (sim.chronicle().history(i).kind == Kind.CAPITAL_MOVED) {
                moved = sim.chronicle().history(i);
            }
        }
        assertEquals(oldName, moved.amount);
        assertEquals(Kind.VILLAGE_ENDED, sim.chronicle().find(moved.because).kind);
    }

    @Test
    @DisplayName("filho puxa aos pais na liderança, e as notas vão de 1 a 10")
    void skillsRunInTheFamily() {
        float with = 0f;
        float without = 0f;
        int pairs = 0;
        int[] seen = new int[11];
        for (long seed = 9L; seed <= 11L; seed++) {
            Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig());
            for (int i = 0; i < 60 * 300; i++) {
                world.step(1f / 60f);
            }
            int n = world.population();
            for (int i = 0; i < n; i++) {
                Creature c = world.creatures().activeAt(i);
                int skill = Phenotype.skill(c.genome, Phenotype.LEADERSHIP);
                seen[skill]++;
                for (int j = 0; j < n; j++) {
                    Creature other = world.creatures().activeAt(j);
                    if (other.id == c.firstParent) {
                        with += Math.abs(skill - Phenotype.skill(other.genome, Phenotype.LEADERSHIP));
                        without += Math.abs(skill - Phenotype.skill(
                                world.creatures().activeAt((j + n / 2) % n).genome, Phenotype.LEADERSHIP));
                        pairs++;
                    }
                }
            }
        }
        assertTrue(pairs > 20, "pares: " + pairs);
        assertTrue(with < without * 0.85f, "com quem gerou " + with + ", com um estranho " + without);
        assertEquals(0, seen[0]);
    }

    @Test
    @DisplayName("salvar logo depois da morte do rei não muda quem herda")
    void theVacantThroneIsSaved() throws IOException {
        Creature king = king();
        childOf(king, 40f);
        king.applyDamage(10f, Creature.CAUSE_LIGHTNING);
        sim.step(1f / 30f);
        byte[] saved = WorldSave.toBytes(sim);
        Simulation copy = WorldSave.fromBytes(saved, sim.config());
        for (int i = 0; i < 300; i++) {
            sim.step(1f / 30f);
            copy.step(1f / 30f);
        }
        assertEquals(sim.crowns().kingOf(kingdom), copy.crowns().kingOf(kingdom));
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(copy));
    }
}
