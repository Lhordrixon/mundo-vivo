package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.Species;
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
                entry.amount = 2; // na aliança, é o reino inimigo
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
    @DisplayName("revolta, divisão e aliança dizem quem, onde e por quê, e viram aviso na tela")
    void politicsReadWell() {
        Chronicle.Entry entry = new Chronicle.Entry();
        entry.kind = Chronicle.Kind.KINGDOM_FOUNDED;
        entry.cause = Chronicle.Cause.HUNGER;
        entry.because = Chronicle.NONE;
        entry.kingdom = 1;
        entry.other = 0;
        entry.village = 77;
        entry.amount = 60;
        entry.otherAmount = 1;
        String old = sim.factions().nameOf(0);
        String born = sim.factions().nameOf(1);
        assertTrue(text.sentence(entry).endsWith("a fome matou gente demais ali. 60 pessoas de 1 vila deixam "
                + old + " e formam " + born + "."), text.sentence(entry));
        entry.cause = Chronicle.Cause.DISTANCE;
        entry.otherAmount = 120;
        assertTrue(text.sentence(entry).contains("ficava a 120 passos da capital"), text.sentence(entry));
        entry.otherAmount = 0;
        assertTrue(text.sentence(entry).contains("sem caminho a pé"), text.sentence(entry));

        int before = text.newestLine();
        assertEquals(null, text.newsAfter(before));
        Chronicle.Entry alliance = sim.chronicle().write(Chronicle.Kind.ALLIANCE_MADE,
                Chronicle.Cause.COMMON_ENEMY, 0, 0);
        alliance.other = 1;
        alliance.amount = 2;
        assertEquals("Aliança: " + old + " e " + born + " contra " + sim.factions().nameOf(2),
                text.newsAfter(before));
        assertEquals(null, text.newsAfter(text.newestLine()));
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

    @Test
    @DisplayName("a natureza tem frase: lobo que mata, espécie que acaba e a conta de bichos")
    void natureReadsWell() {
        Entry death = new Chronicle().write(Kind.DEATH, Cause.WOLF, 0, sim.villages().centerOf(0));
        death.person = 5;
        assertTrue(text.sentence(death).startsWith("Morre " + text.nameOf(5) + " em ataque de lobos"),
                text.sentence(death));

        Entry gone = new Chronicle().write(Kind.ANIMALS_GONE, Cause.HUNGER, Chronicle.NONE, 0);
        gone.amount = Species.WOLF.ordinal();
        assertTrue(text.sentence(gone).startsWith("Morre de fome o último lobo do mundo, "), text.sentence(gone));

        String page = all(text.worldPage(null));
        assertTrue(page.contains(sim.wildlife().count(Species.DEER) + " cervo"), page);
    }
}
