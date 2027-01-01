package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Aid;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.Treaties;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O tratado que acaba uma guerra: o que se deve, quem garante, e quem ainda cumpre. */
class TreatiesTest {

    /** Quatro reinos num campo; ninguém envelhece nem tem filhos. */
    private static Simulation fourKingdoms() {
        World world = new World(100, 60, 7L);
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 100; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        Simulation sim = new Simulation(world, config);
        people(sim, 30, 15, 10);
        people(sim, 30, 60, 10);
        people(sim, 40, 15, 45);
        people(sim, 20, 75, 45);
        run(sim, 3f);
        return sim;
    }

    private static void people(Simulation sim, int amount, int x, int y) {
        int kingdom = sim.foundKingdom();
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

    private static int count(Simulation sim, Kind kind) {
        int count = 0;
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            count += sim.chronicle().history(i).kind == kind ? 1 : 0;
        }
        return count;
    }

    private static Entry last(Simulation sim, Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        throw new AssertionError("a crônica não tem " + kind);
    }

    /** Uma guerra em que o reino 0 matou cinco do 1, e a paz que o jogador impôs. */
    private static Simulation afterAWar() {
        Simulation sim = fourKingdoms();
        new PlayerPowers(sim).declareWar(0, 1);
        for (int i = 0; i < 5; i++) {
            Entry death = sim.chronicle().write(Kind.DEATH, Cause.COMBAT, 1, 0);
            death.other = 0;
            sim.chronicle().countCombatDeath(death);
        }
        assertEquals(PlayerPowers.PeaceOutcome.WAR_ENDED, new PlayerPowers(sim).makePeace(0, 1));
        return sim;
    }

    private static void killAll(Simulation sim, int kingdom) {
        for (int i = sim.population() - 1; i >= 0; i--) {
            Creature c = sim.creatures().activeAt(i);
            if (c.factionId == kingdom) {
                c.health = 0.0001f;
                c.hunger = 1f;
            }
        }
    }

    @Test
    @DisplayName("quem matou mais deve comida; encerrar a guerra de novo não dobra a dívida nem apaga o que já se pagou")
    void endingTwiceOwesOnce() {
        Simulation sim = afterAWar();
        Treaties treaties = sim.wars().treaties();
        int t = treaties.between(0, 1);
        assertNotEquals(Treaties.NONE, t);
        assertEquals(0, treaties.debtorOf(t));
        assertEquals(10, treaties.owedIn(t));
        assertEquals(2, treaties.guarantorOf(t), "garante quem tem mais gente e está em paz com os dois");

        treaties.pay(0, 1, 4);
        assertEquals(PlayerPowers.PeaceOutcome.TRUCE, new PlayerPowers(sim).makePeace(0, 1));
        assertEquals(PlayerPowers.PeaceOutcome.TRUCE, new PlayerPowers(sim).makePeace(1, 0));
        run(sim, 3f);
        assertEquals(t, treaties.between(0, 1));
        assertEquals(10, treaties.owedIn(t));
        assertEquals(4, treaties.paidIn(t));
        assertEquals(1, count(sim, Kind.TREATY_SIGNED));

        treaties.pay(0, 1, 50);
        assertEquals(10, treaties.paidIn(t), "pagou mais do que devia");
        assertEquals(0, treaties.dueBetween(0, 1));
        assertEquals(1, count(sim, Kind.DEBT_PAID));
        treaties.pay(0, 1, 5);
        assertEquals(1, count(sim, Kind.DEBT_PAID));
    }

    @Test
    @DisplayName("o fiador acaba: outro garante no lugar dele, ou ninguém, e o reino que acabou não volta")
    void aFallenGuarantorStaysFallen() throws IOException {
        Simulation sim = afterAWar();
        Treaties treaties = sim.wars().treaties();
        int t = treaties.between(0, 1);
        killAll(sim, 2);
        run(sim, 3f);
        assertTrue(sim.factions().isExtinct(2));
        assertEquals(3, treaties.guarantorOf(t));
        Entry change = last(sim, Kind.GUARANTOR_CHANGED);
        assertEquals(Cause.FALL, change.cause);
        assertEquals(2, change.amount);
        assertEquals(3, change.otherAmount);

        killAll(sim, 3);
        run(sim, 3f);
        assertEquals(Treaties.NONE, treaties.guarantorOf(t));
        assertEquals(Treaties.NONE, last(sim, Kind.GUARANTOR_CHANGED).otherAmount);
        int told = count(sim, Kind.GUARANTOR_CHANGED);

        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        run(sim, 30f);
        run(again, 30f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        assertEquals(told, count(sim, Kind.GUARANTOR_CHANGED), "repetiu que ninguém garante");
        for (int gone = 2; gone <= 3; gone++) {
            assertTrue(sim.factions().isExtinct(gone), "o reino voltou");
            assertEquals(0, sim.factions().memberCountOf(gone));
            assertEquals(0, sim.villages().countOf(gone));
        }
        assertNotEquals(Treaties.NONE, treaties.between(0, 1), "o tratado caiu com o fiador");
    }

    @Test
    @DisplayName("atacar quem tem tratado o rompe, e o fiador é chamado a defender")
    void breakingItCallsTheGuarantor() {
        Simulation sim = afterAWar();
        assertEquals(PlayerPowers.WarOutcome.MARCHES, new PlayerPowers(sim).declareWar(1, 0));
        assertEquals(Treaties.NONE, sim.wars().treaties().between(0, 1));
        Entry broken = last(sim, Kind.TREATY_BROKEN);
        assertEquals(1, broken.kingdom);
        assertEquals(2, broken.amount);
        int march = sim.wars().marchOf(1);
        assertEquals(2, sim.wars().guarantorOf(march));
        run(sim, 6f);
        assertNotEquals(Aid.Answer.NONE, sim.wars().guarantorsAnswer(march), "ninguém chamou o fiador");
    }

    @Test
    @DisplayName("quem não paga a tempo perde o tratado, e quem não recebeu guarda mágoa")
    void unpaidDebtsEndIt() {
        Simulation sim = afterAWar();
        sim.wars().treaties().pay(0, 1, 3);
        for (int s = 0; s < Treaties.PAY_SECONDS + 2f; s++) {
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (sim.villages().exists(v) && sim.villages().factionOf(v) == 0) {
                    sim.works().takeOut(v, Works.Good.MEAL, sim.works().stockOf(v, Works.Good.MEAL));
                    sim.works().takeOut(v, Works.Good.GRAIN, sim.works().stockOf(v, Works.Good.GRAIN));
                }
            }
            run(sim, 1f);
        }
        assertEquals(Treaties.NONE, sim.wars().treaties().between(0, 1));
        Entry end = last(sim, Kind.TREATY_BROKEN);
        assertEquals(Cause.UNPAID, end.cause);
        assertEquals(10, end.amount);
        assertEquals(3, end.otherAmount);
        assertTrue(sim.relations().atTruce(0, 1), "a paz que o jogador impôs vale o prazo que prometeu");
    }

    @Test
    @DisplayName("em mundos de verdade a comida chega a pé, o tratado sobrevive a quem assinou, e o save segue igual")
    void grandchildrenInheritThePeace() throws IOException {
        int paid = 0;
        int inherited = 0;
        boolean compared = false;
        for (long seed = 201; seed <= 206 && !(compared && paid > 0 && inherited > 0); seed++) {
            Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
            for (int s = 0; s < 1500; s++) {
                run(sim, 1f);
                Treaties treaties = sim.wars().treaties();
                boolean carrying = false;
                for (int j = 0; j < Journeys.CAPACITY; j++) {
                    carrying |= sim.journeys().errandOf(j) == Journeys.Errand.PAY
                            && sim.journeys().legOf(j) == Journeys.Leg.GOING;
                }
                if (carrying && !compared) {
                    compared = true;
                    Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
                    run(sim, 40f);
                    run(again, 40f);
                    assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
                }
                for (int t = 0; t < Treaties.CAPACITY; t++) {
                    if (!treaties.exists(t)) {
                        continue;
                    }
                    int a = treaties.debtorOf(t);
                    int b = treaties.creditorOf(t);
                    assertEquals(t, treaties.between(a, b), "dois tratados entre os mesmos reinos");
                    assertTrue(treaties.paidIn(t) <= treaties.owedIn(t));
                    assertFalse(sim.factions().isExtinct(a) || sim.factions().isExtinct(b));
                    if (sim.elapsedSeconds() - treaties.signedAt(t) > sim.config().maxAgeSeconds
                            && treaties.signerOf(t, a) != sim.crowns().kingOf(a)) {
                        inherited++;
                    }
                }
            }
            paid += count(sim, Kind.DEBT_PAID);
        }
        assertTrue(compared, "ninguém levou restituição");
        assertTrue(paid > 0, "nenhuma dívida foi paga");
        assertTrue(inherited > 0, "nenhum tratado passou de um rei a outro");
    }
}
