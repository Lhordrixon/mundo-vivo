package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Aid;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Um reino forte a oeste, e dois a leste que se aliaram contra ele. */
class AlliesTest {

    private static final int STRONG = 0;
    private static final int CALLER = 1;
    private static final int ALLY = 2;

    /** Ninguém envelhece nem tem filhos: só a guerra muda a conta. */
    private static Simulation threeKingdoms(int meals) {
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
        Simulation sim = Calm.of(new Simulation(world, config));
        people(sim, 70, 32, 27);
        people(sim, 30, 80, 8);
        people(sim, 30, 80, 46);
        run(sim, 2f);
        for (int weak = CALLER; weak <= ALLY; weak++) {
            for (int i = 0; i < 4; i++) {
                sim.wars().mournCombat(weak, STRONG, Chronicle.NONE);
            }
        }
        run(sim, 6f);
        assertEquals(ALLY, sim.relations().allyOf(CALLER));
        setMeals(sim, meals);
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

    private static int villageOf(Simulation sim, int kingdom) {
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (sim.villages().exists(v) && sim.villages().factionOf(v) == kingdom) {
                return v;
            }
        }
        return Villages.NONE;
    }

    private static void setMeals(Simulation sim, int meals) {
        int v = villageOf(sim, ALLY);
        sim.works().takeOut(v, Works.Good.MEAL, sim.works().stockOf(v, Works.Good.MEAL));
        if (meals > 0) {
            sim.works().store(v, Works.Good.MEAL, meals);
        }
    }

    private static Entry last(Simulation sim, Kind kind, int kingdom) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            Entry entry = sim.chronicle().history(i);
            if (entry.kind == kind && entry.kingdom == kingdom) {
                return entry;
            }
        }
        return null;
    }

    private static Set<Long> soldiersOf(Simulation sim, int kingdom) {
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (c.soldier && c.factionId == kingdom) {
                ids.add(c.id);
            }
        }
        return ids;
    }

    /** Quem chama ataca por ordem do jogador, e o aliado parte junto. */
    private static Simulation onTheWay() {
        Simulation sim = threeKingdoms(40);
        new PlayerPowers(sim).declareWar(CALLER, STRONG);
        for (int s = 0; s < 12 && sim.wars().marchOf(ALLY) == Wars.NONE; s++) {
            run(sim, 1f);
        }
        assertNotEquals(Wars.NONE, sim.wars().marchOf(ALLY), "o aliado não partiu");
        return sim;
    }

    /** Acompanha cada marcha: um reino só tem uma, e nela ninguém entra depois da partida. */
    private static final class Musters {
        private final Map<Integer, Integer> line = new HashMap<>();
        private final Map<Integer, Set<Long>> soldiers = new HashMap<>();

        void check(Simulation sim) {
            Set<Integer> marching = new HashSet<>();
            for (int m = 0; m < Wars.CAPACITY; m++) {
                int kingdom = sim.wars().attackerOf(m);
                if (kingdom == Wars.NONE) {
                    continue;
                }
                assertTrue(marching.add(kingdom), "duas marchas do reino " + kingdom);
                int left = last(sim, Kind.MARCH_BEGAN, kingdom).id;
                Set<Long> now = soldiersOf(sim, kingdom);
                if (Integer.valueOf(left).equals(line.put(kingdom, left))) {
                    assertTrue(soldiers.get(kingdom).containsAll(now), "entrou gente numa marcha que já tinha partido");
                }
                soldiers.put(kingdom, now);
            }
        }
    }

    @Test
    @DisplayName("o aliado chamado parte com a comida da vila dele, e a crônica liga a marcha dele à de quem chamou")
    void theAllyComes() {
        Simulation sim = onTheWay();
        int march = sim.wars().marchOf(ALLY);
        assertEquals(CALLER, sim.wars().callerOf(march));
        assertEquals(STRONG, sim.wars().defenderOf(march));
        assertFalse(sim.wars().isRelief(march));
        assertEquals(Aid.Answer.COMES, sim.wars().answerOf(sim.wars().marchOf(CALLER), true));

        Entry left = last(sim, Kind.MARCH_BEGAN, ALLY);
        assertEquals(Cause.ALLY, left.cause);
        assertEquals(CALLER, left.otherAmount);
        Entry war = sim.chronicle().find(left.because);
        assertEquals(last(sim, Kind.MARCH_BEGAN, CALLER).id, war.because);
        assertEquals(soldiersOf(sim, ALLY).size(), left.amount);
        assertTrue(sim.works().stockOf(villageOf(sim, ALLY), Works.Good.MEAL) <= 40 - left.amount + 3,
                "saíram sem levar comida");
    }

    @Test
    @DisplayName("quem já marcha em ajuda não entra em outra marcha, nem mandado pelo jogador")
    void oneSoldierOneMarch() {
        Simulation sim = onTheWay();
        Set<Long> gone = soldiersOf(sim, ALLY);
        assertEquals(PlayerPowers.WarOutcome.WAITS, new PlayerPowers(sim).declareWar(ALLY, CALLER));
        assertEquals(gone, soldiersOf(sim, ALLY), "a ordem nova mexeu em quem já marchava");
        Musters musters = new Musters();
        for (int s = 0; s < 60; s++) {
            run(sim, 1f);
            musters.check(sim);
        }
    }

    @Test
    @DisplayName("a paz do jogador entre os dois que brigam desfaz também a ajuda, na mesma hora e em pausa")
    void peaceUndoesTheHelp() {
        Simulation sim = onTheWay();
        int march = sim.wars().marchOf(ALLY);
        new PlayerPowers(sim).makePeace(CALLER, STRONG);

        assertEquals(Wars.Phase.RETURNING, sim.wars().phaseOf(march), "a ajuda seguiu marchando");
        assertEquals(Cause.PLAYER, last(sim, Kind.MARCH_ENDED, ALLY).cause);
        assertFalse(sim.chronicle().atWar(ALLY, STRONG));
        assertTrue(sim.relations().atTruce(ALLY, STRONG));

        long dead = sim.deathsByCombat();
        int line = last(sim, Kind.MARCH_BEGAN, ALLY).id;
        run(sim, 60f);
        assertEquals(dead, sim.deathsByCombat(), "houve ataque depois da paz");
        assertEquals(line, last(sim, Kind.MARCH_BEGAN, ALLY).id, "o aliado voltou a partir");
    }

    @Test
    @DisplayName("sem comida guardada ele recusa e diz por quê, uma vez; com comida, muda de ideia e parte")
    void noFoodNoHelp() {
        Simulation sim = threeKingdoms(0);
        new PlayerPowers(sim).declareWar(CALLER, STRONG);
        run(sim, 6f);
        Entry refused = last(sim, Kind.ALLY_REFUSED, ALLY);
        assertNotNull(refused, "não respondeu");
        assertEquals(Cause.HUNGER, refused.cause);
        assertEquals(CALLER, refused.other);
        assertEquals(STRONG, refused.amount);
        assertEquals(Wars.NONE, sim.wars().marchOf(ALLY));

        setMeals(sim, 40);
        run(sim, 6f);
        assertEquals(refused.id, last(sim, Kind.ALLY_REFUSED, ALLY).id, "repetiu a recusa");
        assertNotEquals(Wars.NONE, sim.wars().marchOf(ALLY), "não mudou de ideia");
    }

    @Test
    @DisplayName("o que se toma com a ajuda do aliado fica com quem o chamou")
    void theVillageGoesToTheCaller() {
        Simulation sim = onTheWay();
        int target = sim.wars().targetOf(sim.wars().marchOf(ALLY));
        for (int i = sim.population() - 1, left = 3; i >= 0; i--) {
            Creature c = sim.creatures().activeAt(i);
            if (c.factionId == STRONG && --left < 0) {
                c.health = 0.0001f;
                c.hunger = 1f;
            }
        }
        for (int s = 0; s < 150 && sim.villages().factionOf(target) == STRONG; s++) {
            run(sim, 1f);
        }
        assertEquals(CALLER, sim.villages().factionOf(target));
        run(sim, 2f);
        int march = sim.wars().marchOf(ALLY);
        assertTrue(march == Wars.NONE || sim.wars().phaseOf(march) == Wars.Phase.RETURNING);
    }

    /** A ajuda vem, em média, em pouco mais de metade dos mundos: em tantos, ela tem de aparecer. */
    private static final long MOST_WORLDS = 12L;

    @Test
    @DisplayName("em mundos de verdade há ajuda e recusa, toda ajuda tem fim, e o save no meio dela segue igual")
    void helpInRealWorlds() throws IOException {
        int helped = 0;
        int refused = 0;
        int ended = 0;
        // Da semente 1 em diante, na ordem, até a história acontecer: nenhuma é escolhida a dedo.
        for (long seed = 1L; seed <= MOST_WORLDS && (helped < 2 || refused < 2); seed++) {
            Simulation sim = Calm.of(new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig()));
            boolean compared = false;
            Musters musters = new Musters();
            for (int s = 0; s < 1800; s++) {
                run(sim, 1f);
                musters.check(sim);
                for (int m = 0; m < Wars.CAPACITY && !compared; m++) {
                    if (sim.wars().attackerOf(m) != Wars.NONE && sim.wars().callerOf(m) != Wars.NONE
                            && sim.wars().phaseOf(m) == Wars.Phase.MARCHING) {
                        compared = true;
                        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
                        run(sim, 40f);
                        run(again, 40f);
                        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
                    }
                }
            }
            Set<Integer> open = new HashSet<>();
            for (int i = sim.chronicle().historyCount() - 1; i >= 0; i--) {
                Entry entry = sim.chronicle().history(i);
                refused += entry.kind == Kind.ALLY_REFUSED ? 1 : 0;
                if (entry.kind == Kind.MARCH_BEGAN && entry.cause == Cause.ALLY) {
                    helped++;
                    open.add(entry.id);
                } else if (entry.kind == Kind.MARCH_ENDED && open.remove(entry.because)) {
                    ended++;
                }
            }
        }
        assertTrue(helped >= 2 && refused >= 2, helped + " ajudas e " + refused + " recusas");
        assertTrue(ended >= helped - 2, helped + " ajudas, e só " + ended + " acabaram");
    }
}
