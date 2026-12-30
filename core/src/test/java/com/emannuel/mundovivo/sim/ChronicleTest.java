package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O que está escrito precisa bater com o que aconteceu. */
class ChronicleTest {

    private static Simulation played(long seed, float seconds) {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        run(sim, seconds);
        return sim;
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0, n = Math.round(seconds * 60f); i < n; i++) {
            sim.step(1f / 60f);
        }
    }

    @Test
    @DisplayName("cada nascimento e cada morte viram uma linha, com a causa certa")
    void writtenLivesMatchTheCounters() {
        Simulation sim = played(12345L, 400f);
        Chronicle chronicle = sim.chronicle();
        assertFalse(chronicle.hasForgottenLives(), "caderno cheio: o teste não prova nada");
        long births = 0;
        int[] deaths = new int[Cause.values().length];
        for (int i = 0; i < chronicle.lifeCount(); i++) {
            Entry entry = chronicle.life(i);
            if (entry.kind == Kind.BIRTH) {
                births++;
                assertEquals(Cause.PARENTS, entry.cause);
                assertTrue(entry.second >= 0 && entry.third >= 0 && entry.second != entry.third);
            } else {
                deaths[entry.cause.ordinal()]++;
                if (entry.cause == Cause.COMBAT) {
                    assertTrue(entry.second >= 0, "morte em luta sem dizer com quem");
                    assertNotEquals(entry.kingdom, entry.other);
                }
            }
        }
        assertEquals(sim.births(), births);
        assertEquals(sim.deathsByStarvation(), deaths[Cause.HUNGER.ordinal()]);
        assertEquals(sim.deathsByOldAge(), deaths[Cause.OLD_AGE.ordinal()]);
        assertEquals(sim.deathsByCombat(), deaths[Cause.COMBAT.ordinal()]);
        assertTrue(sim.deathsByCombat() > 0 && births > 100, "mundo parado demais");

        int inKingdoms = 0;
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            inKingdoms += chronicle.birthsOf(f) - chronicle.deathsOf(f);
        }
        assertEquals(sim.population() - sim.config().initialPopulation, inKingdoms);
    }

    @Test
    @DisplayName("todo mundo que está vivo e nasceu aqui tem o nascimento escrito")
    void everyLivingPersonHasABirth() {
        Simulation sim = played(12345L, 300f);
        Set<Long> born = new HashSet<>();
        for (int i = 0; i < sim.chronicle().lifeCount(); i++) {
            Entry entry = sim.chronicle().life(i);
            if (entry.kind == Kind.BIRTH) {
                assertTrue(born.add(entry.person), "nasceu duas vezes");
            }
        }
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            assertTrue(born.contains(c.id) || c.id < sim.config().initialPopulation);
        }
    }

    @Test
    @DisplayName("a história começa pelos reinos e suas vilas, na ordem do tempo")
    void historyStartsWithTheKingdoms() {
        Simulation sim = played(2026L, 300f);
        Chronicle chronicle = sim.chronicle();
        int last = chronicle.historyCount() - 1;
        for (int f = 0; f < 4; f++) {
            assertEquals(Kind.KINGDOM_FOUNDED, chronicle.history(last - f).kind);
            assertEquals(f, chronicle.history(last - f).kingdom);
            assertEquals(Kind.VILLAGE_FOUNDED, chronicle.history(last - 4 - f).kind);
        }
        for (int i = 1; i <= last; i++) {
            assertTrue(chronicle.history(i).time <= chronicle.history(i - 1).time);
        }
    }

    @Test
    @DisplayName("três mortes em luta são guerra, e dois minutos de sossego, paz")
    void warBeginsAndEnds() {
        Simulation sim = played(12345L, 1f);
        Chronicle chronicle = new Chronicle();
        for (int i = 0; i < 3; i++) {
            chronicle.setTime(10f + i);
            assertFalse(chronicle.atWar(0, 1));
            Entry death = chronicle.write(Kind.DEATH, Cause.COMBAT, i == 1 ? 1 : 0, 50);
            death.other = i == 1 ? 0 : 1;
            death.person = 100 + i;
            death.second = 200 + i;
            chronicle.countCombatDeath(death);
        }
        assertTrue(chronicle.atWar(1, 0));
        Entry began = chronicle.history(0);
        assertEquals(Kind.WAR_BEGAN, began.kind);
        assertEquals(100, began.person, "a guerra começa pela primeira morte");
        assertEquals(200, began.second);

        chronicle.setTime(131f);
        chronicle.closeWars(sim.factions());
        assertTrue(chronicle.atWar(0, 1));
        chronicle.setTime(133f);
        chronicle.closeWars(sim.factions());
        assertFalse(chronicle.atWar(0, 1));
        Entry ended = chronicle.history(0);
        assertEquals(Kind.WAR_ENDED, ended.kind);
        assertEquals(Cause.PEACE, ended.cause);
        assertEquals(2, ended.amount);
        assertEquals(1, ended.otherAmount);
    }

    @Test
    @DisplayName("quem o jogador cria e quem o raio mata ficam na crônica")
    void playerDeedsAreWritten() {
        Simulation sim = played(12345L, 1f);
        PlayerPowers powers = new PlayerPowers(sim);
        int center = sim.villages().centerOf(0);
        int x = center % sim.world().width();
        int y = center / sim.world().width();
        Creature c = powers.createAt(x, y, Species.HORNED);
        long id = c.id;
        Entry birth = sim.chronicle().life(0);
        assertEquals(Kind.BIRTH, birth.kind);
        assertEquals(Cause.PLAYER, birth.cause);
        assertEquals(id, birth.person);

        powers.lightningAt(x, y);
        boolean written = false;
        for (int i = 0; i < sim.chronicle().lifeCount(); i++) {
            Entry entry = sim.chronicle().life(i);
            written |= entry.kind == Kind.DEATH && entry.person == id && entry.cause == Cause.LIGHTNING;
        }
        assertTrue(written);
    }

    @Test
    @DisplayName("quando o último morre, o fim do reino é escrito com a causa")
    void fallOfAKingdomIsWritten() {
        Simulation sim = played(12345L, 1f);
        for (int i = sim.population() - 1; i >= 0; i--) {
            if (sim.creatures().activeAt(i).factionId == 2) {
                sim.hurt(sim.creatures().activeAt(i), 1f, Creature.CAUSE_LIGHTNING);
            }
        }
        Entry entry = sim.chronicle().history(0);
        assertEquals(Kind.KINGDOM_FELL, entry.kind);
        assertEquals(Cause.LIGHTNING, entry.cause);
        assertEquals(2, entry.kingdom);
    }

    @Test
    @DisplayName("caderno cheio esquece a linha mais velha, mas não as somas nem a história")
    void fullBookForgetsTheOldest() {
        Chronicle chronicle = new Chronicle();
        chronicle.write(Kind.VILLAGE_FOUNDED, Cause.GATHERING, 0, 0);
        int lines = 20_000;
        for (int i = 0; i < lines; i++) {
            chronicle.write(Kind.BIRTH, Cause.PARENTS, 0, 0).person = i;
        }
        assertTrue(chronicle.hasForgottenLives());
        assertEquals(lines - 1, chronicle.life(0).person);
        int count = chronicle.lifeCount();
        assertEquals(lines - count, chronicle.life(count - 1).person);
        assertEquals(lines, chronicle.birthsOf(0));
        assertEquals(1, chronicle.historyCount());
    }
}
