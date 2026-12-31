package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;

class LawsTest {

    private static Simulation world(long seed) {
        return new Simulation(WorldGenerator.generate(WorldConfig.small(seed)), new CreatureConfig());
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds * 20f; i++) {
            sim.step(0.05f);
        }
    }

    private static int told(Simulation sim, Chronicle.Kind kind) {
        int count = 0;
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            count += sim.chronicle().history(i).kind == kind ? 1 : 0;
        }
        return count;
    }

    private static int villages(Simulation sim) {
        int count = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            count += sim.villages().exists(v) ? 1 : 0;
        }
        return count;
    }

    @Test
    @DisplayName("sem a lei da fome ela passa, e ninguém morre dela; ligada de novo, volta a ter")
    void withoutHungerNobodyStarves() {
        Simulation sim = world(3L);
        run(sim, 60f);
        long before = sim.deathsByStarvation();
        new PlayerPowers(sim).changeLaw(Laws.Law.HUNGER);
        Creature someone = sim.creatures().activeAt(0);
        float hunger = someone.hunger;
        run(sim, 1f);
        assertTrue(someone.hunger <= hunger);
        run(sim, 120f);
        assertEquals(before, sim.deathsByStarvation());

        new PlayerPowers(sim).changeLaw(Laws.Law.HUNGER);
        float total = 0f;
        for (int i = 0; i < sim.population(); i++) {
            sim.creatures().activeAt(i).hunger = 0f;
        }
        run(sim, 0.5f);
        for (int i = 0; i < sim.population(); i++) {
            total += sim.creatures().activeAt(i).hunger;
        }
        assertTrue(total > 0f);
    }

    @Test
    @DisplayName("sem fome o povo cresce, em vez de se acabar por ninguém ter filhos")
    void withoutHungerPeopleStillHaveChildren() {
        Simulation sim = world(3L);
        new PlayerPowers(sim).changeLaw(Laws.Law.HUNGER);
        int before = sim.population();
        run(sim, 400f);
        assertTrue(sim.population() > 1.5f * before, "de " + before + " para " + sim.population());
    }

    @Test
    @DisplayName("sem velhice o adulto para na idade que tem, e a criança ainda cresce")
    void withoutAgeingChildrenStillGrow() {
        Simulation sim = world(3L);
        run(sim, 100f);
        new PlayerPowers(sim).changeLaw(Laws.Law.AGEING);
        long old = sim.deathsByOldAge();
        Creature child = null;
        Creature adult = null;
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (c.isAdult(sim.config())) {
                adult = c;
            } else {
                child = c;
            }
        }
        float childAge = child.age;
        float adultAge = adult.age;
        run(sim, 1f);
        assertTrue(child.age > childAge);
        assertEquals(adultAge, adult.age);
        run(sim, 100f);
        assertEquals(old, sim.deathsByOldAge());
    }

    @Test
    @DisplayName("sem a lei da guerra os exércitos voltam, e ninguém mais marcha nem luta")
    void withoutWarNobodyFights() {
        Simulation sim = world(11L);
        for (int s = 0; s < 900 && told(sim, Chronicle.Kind.MARCH_BEGAN) == 0; s++) {
            run(sim, 1f);
        }
        assertTrue(told(sim, Chronicle.Kind.MARCH_BEGAN) > 0, "ninguém marchou: o teste não prova nada");
        new PlayerPowers(sim).changeLaw(Laws.Law.WAR);
        int began = told(sim, Chronicle.Kind.WAR_BEGAN);
        long fallen = sim.deathsByCombat();
        run(sim, 200f);
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            assertEquals(Wars.NONE, sim.wars().marchOf(f));
            for (int other = 0; other < sim.factions().factionCount(); other++) {
                assertFalse(sim.chronicle().atWar(f, other));
            }
        }
        assertEquals(began, told(sim, Chronicle.Kind.WAR_BEGAN));
        assertEquals(fallen, sim.deathsByCombat());
        assertEquals(PlayerPowers.WarOutcome.FORBIDDEN, new PlayerPowers(sim).declareWar(0, 1));
    }

    @Test
    @DisplayName("sem vilas novas, o reino que já tem uma não funda outra")
    void withoutExpansionKingdomsStayPut() {
        Simulation sim = world(5L);
        run(sim, 5f);
        new PlayerPowers(sim).changeLaw(Laws.Law.EXPANSION);
        new PlayerPowers(sim).changeLaw(Laws.Law.REVOLT);
        new PlayerPowers(sim).changeLaw(Laws.Law.WAR);
        int before = villages(sim);
        run(sim, 300f);
        assertTrue(villages(sim) <= Math.max(before, sim.factions().factionCount()));
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            assertTrue(sim.villages().countOf(f) <= Math.max(1, before));
        }
    }

    @Test
    @DisplayName("sem filhote nenhum bicho nasce")
    void withoutAnimalBirths() {
        Simulation sim = world(5L);
        new PlayerPowers(sim).changeLaw(Laws.Law.ANIMAL_BIRTHS);
        int deer = sim.wildlife().count(Species.DEER);
        for (int i = 0; i < 200; i++) {
            run(sim, 1f);
            int now = sim.wildlife().count(Species.DEER);
            assertTrue(now <= deer);
            deer = now;
        }
    }

    @Test
    @DisplayName("com a natureza parada a comida comida não volta, e o ritmo dá a volta nos quatro pontos")
    void growthHasFourPaces() {
        Simulation sim = world(5L);
        PlayerPowers powers = new PlayerPowers(sim);
        int[] seen = new int[4];
        float[] grown = new float[4];
        for (int i = 0; i < 4; i++) {
            int level = sim.laws().levelOf(Laws.Law.GROWTH);
            seen[level]++;
            for (int t = 0; t < sim.world().tileCount(); t++) {
                sim.foodMap().consume(t, Float.MAX_VALUE);
            }
            run(sim, 10f);
            grown[level] = sim.foodMap().totalFood();
            powers.changeLaw(Laws.Law.GROWTH);
        }
        assertArrayEquals(new int[] {1, 1, 1, 1}, seen);
        assertTrue(grown[1] < grown[2] && grown[2] < grown[3], grown[1] + " " + grown[2] + " " + grown[3]);
        assertTrue(grown[0] < 0.2f * grown[1], "parada, cresceu " + grown[0]);
    }

    @Test
    @DisplayName("a natureza solta uma força de vez em quando; com a lei desligada, nunca")
    void disastersComeOnTheirOwn() {
        int withLaw = 0;
        for (long seed = 1; seed <= 16; seed++) {
            Simulation on = world(seed);
            run(on, 1200f);
            for (int i = 0; i < on.chronicle().historyCount(); i++) {
                Chronicle.Entry entry = on.chronicle().history(i);
                if (entry.kind == Chronicle.Kind.DISASTER) {
                    withLaw++;
                    assertFalse(entry.second == Chronicle.BY_PLAYER, "culpou o jogador");
                }
            }
            if (seed <= 4) {
                Simulation off = world(seed);
                new PlayerPowers(off).changeLaw(Laws.Law.DISASTERS);
                run(off, 1200f);
                assertEquals(0, told(off, Chronicle.Kind.DISASTER));
            }
        }
        assertTrue(withLaw >= 8, "só " + withLaw + " em dezesseis mundos de vinte minutos");
    }

    @ParameterizedTest
    @EnumSource(Laws.Law.class)
    @DisplayName("mudar uma lei entra na crônica, vai no save e a história segue igual depois de abrir")
    void lawsAreSaved(Laws.Law law) throws IOException {
        Simulation sim = world(7L);
        run(sim, 150f);
        new PlayerPowers(sim).changeLaw(law);
        assertEquals(1, told(sim, Chronicle.Kind.LAW_CHANGED));
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        assertEquals(sim.laws().levelOf(law), again.laws().levelOf(law));
        run(sim, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }
}
