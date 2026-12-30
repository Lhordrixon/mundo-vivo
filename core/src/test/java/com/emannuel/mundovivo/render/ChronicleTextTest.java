package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChronicleTextTest {

    private static Simulation sim;
    private static ChronicleText text;

    @BeforeAll
    static void live() {
        sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(12345L)), new CreatureConfig());
        for (int i = 0; i < 60 * 300; i++) {
            sim.step(1f / 60f);
        }
        text = new ChronicleText(sim);
    }

    private static String all(ChronicleText.Page page) {
        StringBuilder out = new StringBuilder(page.title).append('\n');
        for (ChronicleText.Line line : page.lines) {
            assertFalse(line.text.isEmpty());
            out.append(line.text).append('\n');
        }
        return out.toString();
    }

    @Test
    @DisplayName("todo fato possível vira frase, com quem, onde e por quê")
    void everyKindAndCauseHasASentence() {
        for (Kind kind : Kind.values()) {
            for (Cause cause : Cause.values()) {
                Entry entry = new Chronicle().write(kind, cause, 0, sim.villages().centerOf(0));
                entry.other = 1;
                entry.person = 5;
                entry.second = 6;
                entry.third = 7;
                entry.amount = 9;
                String sentence = text.sentence(entry);
                assertTrue(sentence.endsWith("."), sentence);
                assertFalse(sentence.contains("null") || sentence.contains("-1"), sentence);
            }
        }
    }

    @Test
    @DisplayName("a frase da morte em luta diz quem, de onde e com quem")
    void deathInCombatReadsWell() {
        Entry entry = new Chronicle().write(Kind.DEATH, Cause.COMBAT, 0, sim.villages().centerOf(0));
        entry.other = 1;
        entry.person = 5;
        entry.second = 6;
        entry.amount = 75;
        String sentence = text.sentence(entry);

        assertTrue(sentence.startsWith("Morre " + text.nameOf(5) + " em luta com " + text.nameOf(6)
                + ", de " + sim.factions().nameOf(1)), sentence);
        assertTrue(sentence.endsWith("com 1 min 15 s."), sentence);
    }

    @Test
    @DisplayName("a página de cada pessoa viva abre e conta de onde ela veio")
    void everyLivingPersonHasAPage() {
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            String page = all(text.personPage(c.id));
            assertTrue(page.contains("Nasce " + text.nameOf(c.id))
                    || page.contains("Já estava aqui"), page);
            assertTrue(page.contains(sim.factions().nameOf(c.factionId)));
        }
    }

    @Test
    @DisplayName("quem morreu continua com página")
    void theDeadHaveAPage() {
        int back = 0;
        while (sim.chronicle().life(back).kind != Kind.DEATH) {
            back++;
        }
        String page = all(text.personPage(sim.chronicle().life(back).person));
        assertTrue(page.contains("Morre "), page);
        assertFalse(page.contains("Agora:"), page);
    }

    @Test
    @DisplayName("a página do reino bate com o reino, e a do mundo tem todos")
    void kingdomAndWorldPages() {
        String world = all(text.worldPage(null));
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            String name = sim.factions().nameOf(f);
            String page = all(text.kingdomPage(f));
            assertTrue(page.startsWith(name));
            assertTrue(page.contains("Nasceram " + sim.chronicle().birthsOf(f)));
            assertTrue(world.contains(name));
        }
    }

    @Test
    @DisplayName("o relógio e as durações")
    void clocks() {
        assertEquals("00:05", ChronicleText.clock(5.9f));
        assertEquals("12:05", ChronicleText.clock(725f));
        assertEquals("1:02:05", ChronicleText.clock(3725f));
        assertEquals("59 s", ChronicleText.duration(59));
        assertEquals("2 min 0 s", ChronicleText.duration(120));
    }

    @Test
    @DisplayName("o nome é sempre o mesmo, e muda de um mundo para outro")
    void namesAreStable() {
        assertEquals(text.nameOf(77), new ChronicleText(sim).nameOf(77));
        int same = 0;
        for (long id = 0; id < 200; id++) {
            same += text.nameOf(id).equals(
                    com.emannuel.mundovivo.sim.faction.FactionRegistry.personName(9L, id)) ? 1 : 0;
        }
        assertTrue(same < 10, same + " nomes iguais em mundos diferentes");
    }
}
