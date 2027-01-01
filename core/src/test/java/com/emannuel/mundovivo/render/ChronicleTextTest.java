package com.emannuel.mundovivo.render;

import com.emannuel.mundovivo.sim.Journeys;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Chronicle.Cause;
import com.emannuel.mundovivo.sim.faction.Chronicle.Entry;
import com.emannuel.mundovivo.sim.faction.Chronicle.Kind;
import com.emannuel.mundovivo.sim.faction.FactionRegistry;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Wars;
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
        // Entre a morte de um rei e a coroação do seguinte passa até um segundo: a conferência é fora dele.
        for (int i = 0; i < 300 && lacksAKing(); i++) {
            sim.step(1f / 60f);
        }
        assertFalse(lacksAKing(), "um reino ficou sem rei");
        text = new ChronicleText(sim);
    }

    private static boolean lacksAKing() {
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            if (!sim.factions().isExtinct(f) && sim.crowns().kingOf(f) < 0) {
                return true;
            }
        }
        return false;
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
        assertTrue(sentence.endsWith("com 37 anos."), sentence);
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
    @DisplayName("a família leva de filho a pai e de pai a filho, e o rei e o herdeiro se reconhecem")
    void familyAndCrown() {
        int linked = 0;
        for (int i = 0; i < sim.population(); i++) {
            Creature c = sim.creatures().activeAt(i);
            if (c.firstParent < 0) {
                continue;
            }
            assertTrue(leadsTo(text.personPage(c.id), c.firstParent), "sem caminho até quem gerou");
            if (sim.chronicle().find(sim.chronicle().birthOf(c.id)) != null) {
                assertTrue(all(text.personPage(c.firstParent)).contains("Teve "));
                linked++;
            }
        }
        assertTrue(linked > 20, "o teste não provou nada: " + linked);
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            if (sim.factions().isExtinct(f)) {
                continue;
            }
            long king = sim.crowns().kingOf(f);
            assertTrue(all(text.personPage(king)).contains("Reina em " + sim.factions().nameOf(f)));
            assertTrue(leadsTo(text.kingdomPage(f), king));
            Creature heir = sim.crowns().heirOf(f, sim.creatures(), sim.config());
            if (heir != null) {
                assertTrue(all(text.personPage(heir.id)).contains("herda a coroa"));
                assertTrue(leadsTo(text.kingdomPage(f), heir.id));
            }
        }
    }

    private static boolean leadsTo(ChronicleText.Page page, long person) {
        for (ChronicleText.Line line : page.lines) {
            if (line.person == person) {
                return true;
            }
        }
        return false;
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
        String world = all(text.numbersPage(null));
        for (int f = 0; f < sim.factions().factionCount(); f++) {
            String name = sim.factions().nameOf(f);
            String page = all(text.kingdomPage(f));
            assertTrue(page.startsWith(name));
            assertTrue(page.contains("Nasceram " + sim.chronicle().birthsOf(f)));
            assertTrue(world.contains(name));
        }
    }

    @Test
    @DisplayName("o ano e as idades")
    void clocks() {
        assertEquals("Ano 0", ChronicleText.date(1.9f));
        assertEquals("Ano 362", ChronicleText.date(725f));
        assertEquals("menos de 1 ano", ChronicleText.duration(1));
        assertEquals("1 ano", ChronicleText.duration(3));
        assertEquals("60 anos", ChronicleText.duration(120));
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

        assertEquals(Integer.toString(sim.wildlife().count(Species.DEER)), number(text.numbersPage(null), "Cervos"));
    }

    @Test
    @DisplayName("cada força da natureza tem frase, com o que levou, e a vila que volta das ruínas também")
    void disastersReadWell() {
        Entry quake = new Chronicle().write(Kind.DISASTER, Cause.QUAKE, Chronicle.NONE, sim.villages().centerOf(0));
        assertTrue(text.sentence(quake).startsWith("A terra treme "), text.sentence(quake));
        assertTrue(text.sentence(quake).endsWith(": ninguém morre, e nenhuma casa cai."), text.sentence(quake));
        quake.amount = 1;
        quake.otherAmount = 3;
        assertTrue(text.sentence(quake).endsWith(": 1 pessoa morre, e 3 casas caem."), text.sentence(quake));

        Entry death = new Chronicle().write(Kind.DEATH, Cause.LAVA, 0, sim.villages().centerOf(0));
        assertTrue(text.sentence(death).contains(" na lava"), text.sentence(death));
        Entry fire = new Chronicle().write(Kind.WILDFIRE, Cause.LAVA, Chronicle.NONE, 0);
        fire.amount = 2;
        assertTrue(text.sentence(fire).startsWith("Um incêndio que a lava acendeu queima 2 "), text.sentence(fire));

        Entry again = new Chronicle().write(Kind.VILLAGE_FOUNDED, Cause.RUINS, 0, sim.villages().centerOf(0));
        again.village = 12;
        assertTrue(text.sentence(again).contains(" reergue "), text.sentence(again));
        assertTrue(text.sentence(again).contains(" das ruínas: "), text.sentence(again));
    }

    @Test
    @DisplayName("quem aprendeu, com quem, e como a vila perdeu o ofício: cada um tem a sua frase")
    void craftsReadWell() {
        Entry learned = new Chronicle().write(Kind.CRAFT_LEARNED, Cause.TAUGHT, 0, sim.villages().centerOf(0));
        learned.person = 5;
        learned.second = 6;
        assertTrue(text.sentence(learned).startsWith(text.nameOf(5) + " aprende a fazer ferramentas com "
                + text.nameOf(6) + ". "), text.sentence(learned));
        learned.cause = Cause.ALONE;
        assertTrue(text.sentence(learned).contains(" por conta própria. "), text.sentence(learned));

        Entry lost = new Chronicle().write(Kind.CRAFT_LOST, Cause.DEPARTURE, 0, sim.villages().centerOf(0));
        lost.person = 5;
        lost.because = Chronicle.NONE;
        assertTrue(text.sentence(lost).contains(text.nameOf(5) + " foi morar em outra vila"), text.sentence(lost));
        lost.cause = Cause.OLD_AGE;
        assertTrue(text.sentence(lost).contains(text.nameOf(5) + " morreu"), text.sentence(lost));
    }

    @Test
    @DisplayName("quem ajuda quem, contra quem, por que não vai: cada um tem a sua frase")
    void helpReadsWell() {
        String a = sim.factions().nameOf(0);
        String b = sim.factions().nameOf(1);
        String c = sim.factions().nameOf(2);
        Entry left = new Chronicle().write(Kind.MARCH_BEGAN, Cause.ALLY, 0, sim.villages().centerOf(0));
        left.amount = 6;
        left.otherAmount = 1;
        left.other = 2;
        left.second = Wars.DEFENDS;
        left.village = 7;
        String village = FactionRegistry.villageName(7);
        assertEquals("6 pessoas de " + a + " marcham para ajudar " + b + " a defender " + village + " contra " + c + ".",
                text.sentence(left));
        left.second = Wars.ATTACKS;
        assertTrue(text.sentence(left).endsWith(" a tomar " + village + ", de " + c + "."), text.sentence(left));

        Entry refused = new Chronicle().write(Kind.ALLY_REFUSED, Cause.DISTANCE, 0, sim.villages().centerOf(0));
        refused.other = 1;
        refused.amount = 2;
        refused.second = Wars.DEFENDS;
        refused.village = 7;
        assertEquals(a + " não vai ajudar " + b + " a defender " + village + " contra " + c
                + ": a pé, chegaria depois do fim.", text.sentence(refused));
    }

    @Test
    @DisplayName("o tratado diz quem deve o quê, quem garante, e por que caiu")
    void treatiesReadWell() {
        String a = sim.factions().nameOf(0);
        String b = sim.factions().nameOf(1);
        String c = sim.factions().nameOf(2);
        Entry signed = new Chronicle().write(Kind.TREATY_SIGNED, Cause.PEACE, 0, sim.villages().centerOf(0));
        signed.other = 1;
        signed.amount = 10;
        signed.otherAmount = 2;
        assertEquals(a + " e " + b + " assinam um tratado de 150 anos. " + a + " matou mais, e devolve 10 de comida. "
                + c + " garante.", text.sentence(signed));
        signed.amount = 0;
        signed.otherAmount = Chronicle.NONE;
        assertEquals(a + " e " + b + " assinam um tratado de 150 anos. Ninguém garante.", text.sentence(signed));

        Entry broken = new Chronicle().write(Kind.TREATY_BROKEN, Cause.UNPAID, 0, sim.villages().centerOf(0));
        broken.other = 1;
        broken.amount = 10;
        broken.otherAmount = 3;
        assertEquals("Cai o tratado entre " + a + " e " + b + ": " + a + " devia 10 de comida e entregou 3 no prazo.",
                text.sentence(broken));
        broken.cause = Cause.LAND;
        broken.amount = 2;
        assertTrue(text.sentence(broken).endsWith(": falta terra. " + c + ", que o garantia, é chamado."),
                text.sentence(broken));

        Entry changed = new Chronicle().write(Kind.GUARANTOR_CHANGED, Cause.FALL, 0, sim.villages().centerOf(0));
        changed.other = 1;
        changed.amount = 2;
        changed.otherAmount = Chronicle.NONE;
        assertEquals(c + " deixou de existir e já não garante o tratado entre " + a + " e " + b
                + ". Agora ninguém garante.", text.sentence(changed));
        changed.amount = Chronicle.NONE;
        changed.otherAmount = 2;
        assertEquals("Agora " + c + " garante o tratado entre " + a + " e " + b + ".", text.sentence(changed));
    }

    private static String number(ChronicleText.Page page, String name) {
        for (ChronicleText.Line line : page.lines) {
            if (line.value != null && line.text.equals(name)) {
                return line.value;
            }
        }
        throw new AssertionError("a página não fala de " + name);
    }

    @Test
    @DisplayName("as causas de morte somam as mortes, e os povos somam as pessoas")
    void numbersAddUp() {
        ChronicleText.Page page = text.numbersPage(null);
        long causes = 0;
        for (String cause : new String[] {"de velhice", "de fome", "em luta", "por lobos e outros bichos", "no fogo",
                "por desastre, água ou sua mão"}) {
            causes += Long.parseLong(number(page, cause));
        }
        assertTrue(causes > 0);
        assertEquals(Long.parseLong(number(page, "Morreram")), causes);
        int people = 0;
        for (String name : new String[] {"Orelhudos", "Chifrudos", "Guelrudos", "Toupeiros", "Plumados", "Chapeludos"}) {
            people += Integer.parseInt(number(page, name));
        }
        assertEquals(sim.population(), people);
        for (ChronicleText.Line line : page.lines) {
            assertTrue(line.share >= 0f && line.share <= 1f, line.text);
        }
    }

    @Test
    @DisplayName("a era sai do que está de pé")
    void eraFollowsTheHouses() {
        WorldNumbers numbers = new WorldNumbers(sim);
        numbers.tents = 3;
        numbers.woodHouses = 2;
        numbers.stoneHouses = 0;
        numbers.tallHouses = 0;
        numbers.ironBearers = 0;
        numbers.adults = 9;
        assertEquals("Era das Tendas", numbers.era());
        numbers.woodHouses = 3;
        assertEquals("Era da Madeira", numbers.era());
        numbers.stoneHouses = 6;
        assertEquals("Era da Pedra", numbers.era());
        numbers.tallHouses = 13;
        assertEquals("Era das Casas Altas", numbers.era());
        numbers.ironBearers = 3;
        assertEquals("Era do Ferro", numbers.era());
        numbers.tallHouses = 0;
        numbers.tents = 0;
        numbers.woodHouses = 0;
        numbers.stoneHouses = 0;
        assertEquals("Era dos Andarilhos", numbers.era());
    }

    @Test
    @DisplayName("o incêndio conta o que levou, na história e no aviso")
    void wildfireReadsWell() {
        Entry fire = new Chronicle().write(Kind.WILDFIRE, Cause.PLAYER, Chronicle.NONE, 0);
        fire.amount = 33;
        fire.otherAmount = 1;
        assertTrue(text.sentence(fire).startsWith("Um incêndio que você acendeu queima 33 árvores e 1 casa, "),
                text.sentence(fire));
        fire.otherAmount = 0;
        assertTrue(text.sentence(fire).contains("queima 33 árvores, "), text.sentence(fire));
    }

    @Test
    @DisplayName("moinho, barragem e rio têm página, e a do moinho separa a força da farinha")
    void waterPagesReadWell() {
        Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.medium(205L)), new CreatureConfig());
        for (int i = 0; i < 30 * 600; i++) {
            world.step(1f / 30f);
        }
        ChronicleText words = new ChronicleText(world);
        int mill = Waters.NONE;
        for (int v = 0; v < 64 && mill == Waters.NONE; v++) {
            mill = world.villages().exists(v) ? world.works().waterMillOf(v) : Waters.NONE;
        }
        assertTrue(mill >= 0, "nenhuma vila fez moinho de roda");
        String page = all(words.waterPage(mill));
        assertTrue(page.contains("Força") && page.contains("Farinha") && page.contains("a roda gira."), page);

        int width = world.world().width();
        int river = Waters.NONE;
        for (int tile = 0; tile < world.world().tileCount() && river == Waters.NONE; tile++) {
            if (world.waters().flowAt(tile) >= 40 && world.waters().plan(tile).routeCount > 0) {
                river = world.waters().plan(tile).tile;
            }
        }
        assertTrue(all(words.waterPage(river)).contains("Água que passa"));
        String plan = ChronicleText.planSentence(world.waters().plan(river));
        assertTrue(plan.startsWith("A água abre um leito novo"), plan);
        assertTrue(new PlayerPowers(world).raiseDamAt(river % width, river / width));
        ChronicleText.Page dam = words.waterPage(river);
        assertEquals("Barragem", dam.title);
        for (String state : new String[] {"Fechada", "Um fio", "Metade", "Aberta", "Fechada"}) {
            ChronicleText.Line gate = null;
            for (ChronicleText.Line line : words.waterPage(river).lines) {
                gate = line.text.equals("Comporta") ? line : gate;
            }
            assertEquals(state, gate.value);
            gate.tap.run();
        }
        assertEquals("Aqui já há uma barragem ou a represa dela",
                ChronicleText.planSentence(world.waters().plan(river)));
        assertEquals("Só num rio com água", ChronicleText.planSentence(world.waters().plan(0)));
    }

    @Test
    @DisplayName("a página de cada vila abre, e quem está na estrada diz o que leva e para onde")
    void villagesAndTravellersReadWell() {
        Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.medium(206L)), new CreatureConfig());
        ChronicleText words = new ChronicleText(world);
        int seen = 0;
        int trades = 0;
        for (int i = 0; i < 30 * 900; i++) {
            world.step(1f / 30f);
            for (int k = 0; i % 30 == 0 && k < world.population(); k++) {
                Creature c = world.creatures().activeAt(k);
                if (world.journeys().of(c) != Journeys.NONE) {
                    String doing = all(words.personPage(c.id));
                    assertTrue(doing.contains("Agora: "), doing);
                    doing = doing.substring(doing.indexOf("Agora: "));
                    doing = doing.substring(0, doing.indexOf('\n'));
                    assertFalse(doing.contains("null") || doing.contains(" 0 de "), doing);
                    seen++;
                }
            }
            for (int v = 0; i % (30 * 60) == 30 * 60 - 1 && v < Villages.CAPACITY; v++) {
                if (world.villages().exists(v)) {
                    String page = all(words.villagePage(v));
                    assertTrue(page.startsWith(world.villages().nameOf(v)) && page.contains("Refeições")
                            && page.contains("O que se conta aqui sobre o rio"), page);
                    assertFalse(page.contains("null") || page.contains("-1"), page);
                    trades += page.contains("Viagens com outras vilas") ? 1 : 0;
                }
            }
        }
        assertTrue(seen > 20, "ninguém viajou: " + seen);
        assertTrue(trades > 0, "nenhuma página fala das viagens");
    }

    @Test
    @DisplayName("a roda parada só culpa a barragem quando a crônica aponta para ela")
    void theWaterIsBlamedOnlyWithProof() {
        Entry dam = sim.chronicle().write(Kind.DAM_RAISED, Cause.PLAYER, Chronicle.NONE, 0);
        int raised = dam.id;
        Entry stop = new Chronicle().write(Kind.WHEEL_STOPPED, Cause.WATER, 0, 0);
        stop.village = 12;
        stop.because = raised;
        assertTrue(text.sentence(stop).contains("a barragem que você ergueu"), text.sentence(stop));
        stop.because = Chronicle.NONE;
        stop.cause = Cause.UNKNOWN;
        assertTrue(text.sentence(stop).endsWith("não se sabe por quê."), text.sentence(stop));

        Entry spares = new Chronicle().write(Kind.VILLAGE_SPARES, Cause.NO_PATH, 0, 0);
        spares.village = 12;
        spares.because = Chronicle.NONE;
        assertFalse(text.sentence(spares).contains("roda"), text.sentence(spares));
        assertTrue(text.sentence(spares).contains("nenhum caminho a pé"), text.sentence(spares));
    }

    @Test
    @DisplayName("cada bênção, maldição, invocado e mistura tem nome e frase só seus")
    void everyPowerHasItsWords() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (com.emannuel.mundovivo.sim.Spells.Kind kind : com.emannuel.mundovivo.sim.Spells.Kind.VALUES) {
            assertTrue(seen.add(ChronicleText.spellName(kind)), "nome repetido: " + kind);
            assertTrue(seen.add(ChronicleText.spellHint(kind)), "dica repetida: " + kind);
            assertTrue(ChronicleText.spellHint(kind).startsWith("Toque"), kind + " não diz onde tocar");
            assertTrue(seen.add(ChronicleText.spellDone(kind, 3)), "resultado repetido: " + kind);
        }
        for (com.emannuel.mundovivo.sim.Summons.Kind kind : com.emannuel.mundovivo.sim.Summons.Kind.VALUES) {
            assertTrue(seen.add(ChronicleText.summonName(kind)), "nome repetido: " + kind);
            assertTrue(seen.add(ChronicleText.summonWay(kind)), "jeito repetido: " + kind);
        }
        for (com.emannuel.mundovivo.sim.Spells.Mix mix : com.emannuel.mundovivo.sim.Spells.Mix.VALUES) {
            assertTrue(seen.add(ChronicleText.mixName(mix)), "nome repetido: " + mix);
            assertTrue(seen.add(ChronicleText.mixRecipe(mix)), "receita repetida: " + mix);
            assertTrue(ChronicleText.mixRecipe(mix).contains(" + "), mix + " não diz os dois que se juntam");
            assertTrue(seen.add(ChronicleText.mixTold(mix)), "relato repetido: " + mix);
        }
        assertEquals("1 casa melhorou", ChronicleText.spellDone(com.emannuel.mundovivo.sim.Spells.Kind.MUTIRAO, 1));
        assertEquals("4 casas melhoraram", ChronicleText.spellDone(com.emannuel.mundovivo.sim.Spells.Kind.MUTIRAO, 4));
    }
}
