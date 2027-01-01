package com.emannuel.mundovivo.sim;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O que está escrito precisa bater com o que aconteceu. */
class ChronicleTest {

    /** Os prazos de Villages e Chronicle, repetidos de propósito: o teste confere de fora. */
    private static final int DECLINE_SECONDS = 25;
    private static final float PEACE_SECONDS = 120f;

    private static Simulation played(long seed, float seconds) {
        Simulation sim = Calm.of(new Simulation(
                WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig()));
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
                if (entry.cause == Cause.COMBAT || entry.cause == Cause.ARROW) {
                    assertTrue(entry.second >= 0, "morte em luta sem dizer com quem");
                    assertNotEquals(entry.kingdom, entry.other);
                }
            }
        }
        assertEquals(sim.births(), births);
        assertEquals(sim.deathsByStarvation(), deaths[Cause.HUNGER.ordinal()]);
        assertEquals(sim.deathsByOldAge(), deaths[Cause.OLD_AGE.ordinal()]);
        assertEquals(sim.deathsByCombat(), deaths[Cause.COMBAT.ordinal()] + deaths[Cause.ARROW.ordinal()]);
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
        int kingdoms = sim.config().initialFactions;
        for (int f = 0; f < kingdoms; f++) {
            assertEquals(Kind.KINGDOM_FOUNDED, chronicle.history(last - f).kind);
            assertEquals(f, chronicle.history(last - f).kingdom);
            assertEquals(Kind.VILLAGE_FOUNDED, chronicle.history(last - kingdoms - f).kind);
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

    /** Quem estava vivo e quantas casas havia em cada segundo, visto de fora da crônica. */
    private static final class Observer {
        final List<Set<Long>> alive = new ArrayList<>();
        final List<Map<String, Integer>> houses = new ArrayList<>();

        void watch(Simulation sim, int seconds) {
            for (int s = 0; s < seconds; s++) {
                Set<Long> people = new HashSet<>();
                for (int i = 0; i < sim.population(); i++) {
                    people.add(sim.creatures().activeAt(i).id);
                }
                alive.add(people);
                Map<String, Integer> now = new HashMap<>();
                for (int v = 0; v < Villages.CAPACITY; v++) {
                    if (sim.villages().exists(v)) {
                        now.put(sim.villages().factionOf(v) + " " + sim.villages().nameSeedOf(v),
                                sim.villages().housesOf(v));
                    }
                }
                houses.add(now);
                run(sim, 1f);
            }
        }

        int housesAt(float time, int kingdom, int village) {
            int second = Math.max(0, Math.min(houses.size() - 1, (int) time));
            return houses.get(second).getOrDefault(kingdom + " " + village, 0);
        }
    }

    @Test
    @DisplayName("cada corrente de causas leva à origem e bate com o que se viu de fora")
    void chainsOfCausesMatchTheWorld() {
        int land = 0;
        int longest = 0;
        for (long seed : new long[] {12345L, 42L, 7L}) {
            Simulation sim = played(seed, 0f);
            Observer seen = new Observer();
            seen.watch(sim, 900);
            Chronicle chronicle = sim.chronicle();
            assertFalse(chronicle.hasForgottenLives(), "caderno cheio: o teste não prova nada");

            for (int i = 0; i < chronicle.historyCount() + chronicle.lifeCount(); i++) {
                Entry fact = i < chronicle.historyCount() ? chronicle.history(i)
                        : chronicle.life(i - chronicle.historyCount());
                int steps = 0;
                for (Entry e = fact; e.because != Chronicle.NONE; steps++) {
                    Entry reason = chronicle.find(e.because);
                    assertNotNull(reason, "corrente partida em " + e.kind);
                    assertTrue(reason.id < e.id && reason.time <= e.time, "efeito antes da causa");
                    checkLink(e, reason);
                    e = reason;
                }
                longest = Math.max(longest, steps);
                checkWithObserver(fact, seen);
                if (fact.kind == Kind.VILLAGE_DESERTED) {
                    checkLastResident(chronicle, fact);
                }
                if (fact.kind == Kind.LAND_TAKEN) {
                    land++;
                    assertNotEquals(Cause.UNKNOWN, fact.cause, "terra perdida sem causa anotada");
                }
            }
        }
        assertTrue(land > 5, "quase nenhuma terra trocou de dono: o teste não prova nada");
        assertTrue(longest >= 5, "correntes curtas demais: " + longest);
    }

    /** O que uma linha diz da sua causa tem de ser o que a causa diz de si. */
    private static void checkLink(Entry e, Entry reason) {
        switch (e.kind) {
            case BIRTH:
                assertEquals(Kind.BIRTH, reason.kind);
                assertEquals(e.second, reason.person);
                break;
            case DEATH:
                assertEquals(Kind.DISASTER, reason.kind); // a natureza age sozinha depois dos cinco minutos
                assertEquals(e.cause, reason.cause);
                break;
            case KING_CROWNED:
                assertEquals(Kind.DEATH, reason.kind);
                assertEquals(e.second, reason.person, "a coroa veio de outra pessoa");
                assertEquals(e.kingdom, reason.kingdom);
                break;
            case CAPITAL_MOVED:
                assertEquals(e.cause == Cause.SIEGE ? Kind.VILLAGE_TAKEN : Kind.VILLAGE_ENDED, reason.kind);
                assertEquals(e.amount, reason.village, "a capital perdida é outra");
                break;
            case KINGDOM_FELL:
                assertEquals(Kind.DEATH, reason.kind);
                assertEquals(e.person, reason.person);
                assertEquals(e.cause, reason.cause);
                break;
            case VILLAGE_FOUNDED:
                assertEquals(Kind.KINGDOM_FOUNDED, reason.kind);
                assertEquals(e.kingdom, reason.kingdom);
                break;
            case VILLAGE_DESERTED:
                assertEquals(Kind.DEATH, reason.kind);
                assertEquals(e.person, reason.person);
                assertEquals(e.cause, reason.cause);
                break;
            case VILLAGE_ENDED:
                if (reason.kind == Kind.DEATH) {
                    assertEquals(e.person, reason.person);
                } else {
                    assertEquals(Kind.VILLAGE_DESERTED, reason.kind);
                    assertEquals(e.village, reason.village);
                }
                break;
            case KINGDOM_FOUNDED:
                assertEquals(e.other, reason.kingdom);
                assertEquals(e.cause == Cause.HUNGER ? Kind.DEATH : Kind.MARCH_ENDED, reason.kind);
                assertEquals(e.cause, reason.cause);
                break;
            case ALLIANCE_MADE:
                // O que o inimigo comum fez ao primeiro dos dois.
                assertEquals(e.kingdom, reason.kind == Kind.VILLAGE_TAKEN ? reason.other : reason.kingdom);
                assertEquals(e.amount, reason.kind == Kind.VILLAGE_TAKEN ? reason.kingdom : reason.other);
                break;
            case ALLIANCE_ENDED:
                assertEquals(e.cause == Cause.FALL ? Kind.KINGDOM_FELL : Kind.ALLIANCE_MADE, reason.kind);
                break;
            case LAND_TAKEN:
                if (reason.kind == Kind.KINGDOM_FOUNDED) {
                    assertEquals(e.other, reason.other);
                    break;
                }
                if (reason.kind == Kind.DISASTER) {
                    assertEquals(e.cause, reason.cause); // o desastre que esvaziou a vila não tem reino
                    break;
                }
                assertEquals(e.village, reason.village);
                assertEquals(e.other, reason.kind == Kind.VILLAGE_TAKEN ? reason.other : reason.kingdom);
                break;
            case WAR_BEGAN:
                if (e.cause == Cause.REVENGE && reason.kind == Kind.TREATY_BROKEN) {
                    // Cobra quem não pagou o que o tratado mandava: a linha é de quem o rompeu.
                    assertEquals(e.kingdom, reason.other);
                    assertEquals(e.other, reason.kingdom);
                    break;
                }
                if (e.cause == Cause.REVENGE) {
                    // O que se vinga é uma morte dos seus, ou uma vila perdida.
                    assertEquals(e.kingdom, reason.kind == Kind.VILLAGE_TAKEN ? reason.other : reason.kingdom);
                    assertEquals(e.other, reason.kind == Kind.VILLAGE_TAKEN ? reason.kingdom : reason.other);
                    break;
                }
                if (e.cause == Cause.ALLY) {
                    // Quem vai ajudar entra na guerra de quem o chamou.
                    assertEquals(Kind.MARCH_BEGAN, reason.kind);
                    assertTrue(reason.involvesKingdom(e.amount) && reason.involvesKingdom(e.other));
                    break;
                }
                assertEquals(Kind.DEATH, reason.kind);
                if (e.cause == Cause.HUNGER) {
                    assertEquals(Cause.HUNGER, reason.cause);
                    assertEquals(e.kingdom, reason.kingdom);
                    break;
                }
                assertEquals(Cause.COMBAT, reason.cause);
                assertEquals(e.person, reason.person);
                assertEquals(e.second, reason.second);
                break;
            case MARCH_BEGAN:
                assertEquals(Kind.WAR_BEGAN, reason.kind);
                assertTrue(reason.involvesKingdom(e.kingdom) && reason.involvesKingdom(e.other));
                break;
            case VILLAGE_TAKEN:
            case MARCH_ENDED:
                assertEquals(Kind.MARCH_BEGAN, reason.kind);
                assertEquals(e.kingdom, reason.kingdom);
                assertEquals(e.village, reason.village);
                break;
            case WAR_ENDED:
                if (e.cause == Cause.VICTORY) {
                    assertEquals(Kind.VILLAGE_TAKEN, reason.kind);
                } else if (e.cause == Cause.TOO_LATE || e.cause == Cause.RELIEVED || e.cause == Cause.RECALLED
                        || e.cause == Cause.LOST_TARGET && reason.kind == Kind.VILLAGE_TAKEN) {
                    // A ajuda acaba com a marcha que a chamou, ganha ou perdida.
                    assertTrue(reason.kind == Kind.MARCH_ENDED || reason.kind == Kind.VILLAGE_TAKEN);
                } else if (reason.kind == Kind.MARCH_ENDED) {
                    assertEquals(e.cause, reason.cause);
                } else if (e.cause == Cause.PEACE) {
                    assertEquals(Kind.DEATH, reason.kind);
                    assertTrue(e.time - reason.time >= PEACE_SECONDS);
                } else {
                    assertEquals(Kind.KINGDOM_FELL, reason.kind);
                }
                break;
            case TREATY_SIGNED:
                assertEquals(Kind.WAR_ENDED, reason.kind);
                assertTrue(reason.involvesKingdom(e.kingdom) && reason.involvesKingdom(e.other));
                break;
            case TREATY_BROKEN:
                assertEquals(e.cause == Cause.UNPAID ? Kind.TREATY_SIGNED : Kind.MARCH_BEGAN, reason.kind);
                assertTrue(reason.involvesKingdom(e.kingdom) && reason.involvesKingdom(e.other));
                break;
            case BRIDGE_BUILT:
                // Para moer fora, com a roda daqui parada; ou para devolver o que um tratado manda.
                assertTrue(reason.kind == Kind.WHEEL_STOPPED || reason.kind == Kind.TREATY_SIGNED);
                break;
            case TREATY_ENDED:
            case GUARANTOR_CHANGED:
            case DEBT_PAID:
                assertEquals(Kind.TREATY_SIGNED, reason.kind);
                assertEquals(e.kingdom, reason.kingdom);
                assertEquals(e.other, reason.other);
                break;
            case ALLY_REFUSED:
                assertEquals(Kind.MARCH_BEGAN, reason.kind);
                assertTrue(reason.involvesKingdom(e.other) && reason.involvesKingdom(e.amount));
                assertEquals(e.village, reason.village);
                break;
            case CRAFT_LOST:
                assertEquals(Kind.DEATH, reason.kind);
                assertEquals(e.person, reason.person);
                assertEquals(e.cause, reason.cause);
                break;
            default:
                throw new AssertionError(e.kind + " não deveria ter causa anterior");
        }
    }

    /**
     * "Foi embora" só vale para quem estava vivo no segundo em que a vila
     * esvaziou, mesmo que tenha morrido longe dali pouco depois; e "morreu",
     * só para quem morreu naquele segundo.
     */
    private static void checkLastResident(Chronicle chronicle, Entry e) {
        float emptiedAt = e.time - (DECLINE_SECONDS - 1);
        Float diedAt = null;
        for (int i = 0; i < chronicle.lifeCount(); i++) {
            if (chronicle.life(i).kind == Kind.DEATH && chronicle.life(i).person == e.person) {
                diedAt = chronicle.life(i).time;
            }
        }
        if (e.cause == Cause.DEPARTURE) {
            assertTrue(diedAt == null || diedAt > emptiedAt - 0.05f, "morreu na vila, e consta que foi embora");
        } else {
            assertNotNull(diedAt, "consta que morreu, e não há a morte");
            assertEquals(emptiedAt, diedAt, 1.1f);
        }
    }

    private static void checkWithObserver(Entry e, Observer seen) {
        if (e.time < 3f || e.time > seen.alive.size() - 3f) {
            return;
        }
        int second = (int) e.time;
        switch (e.kind) {
            case DEATH:
                assertTrue(seen.alive.get(second - 1).contains(e.person) || e.amount < 2);
                assertFalse(seen.alive.get(second + 2).contains(e.person), "morreu e continua vivo");
                break;
            case VILLAGE_ENDED:
                assertTrue(seen.housesAt(e.time - 2f, e.kingdom, e.village) > 0);
                assertEquals(0, seen.housesAt(e.time + 2f, e.kingdom, e.village));
                break;
            case LAND_TAKEN:
                assertTrue(seen.housesAt(e.time + 2f, e.other, e.village)
                        < seen.housesAt(e.time - 2f, e.other, e.village),
                        "a vila apontada não perdeu casa nem dono");
                break;
            default:
                break;
        }
    }

    @Test
    @DisplayName("terra perdida por um raio aponta para o raio, e a causa sobrevive ao save")
    void lossesSurviveTheSave() throws IOException {
        int struck = 0;
        for (long seed : new long[] {12345L, 2L, 3L}) { // um mundo só pode não ter vizinho para tomar a terra
            struck += strikeEveryVillage(seed) ? 1 : 0;
        }
        assertTrue(struck > 0);
    }

    /** @return se alguma terra mudou de dono por causa dos raios */
    private static boolean strikeEveryVillage(long seed) throws IOException {
        Simulation sim = played(seed, 400f);
        PlayerPowers powers = new PlayerPowers(sim);
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (sim.villages().exists(v)) {
                int center = sim.villages().centerOf(v);
                powers.lightningAt(center % sim.world().width(), center / sim.world().width());
            }
        }
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(sim, 60f);
        run(again, 60f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        boolean struck = false;
        for (int i = 0; i < again.chronicle().historyCount(); i++) {
            Entry e = again.chronicle().history(i);
            struck |= e.cause == Cause.LIGHTNING && (e.kind == Kind.LAND_TAKEN || e.kind == Kind.VILLAGE_ENDED);
        }
        return struck;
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
