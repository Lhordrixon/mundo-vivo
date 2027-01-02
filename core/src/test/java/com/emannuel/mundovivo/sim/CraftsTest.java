package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A oficina: a peça, a ferramenta, quem sabe e quem aprende. */
class CraftsTest {

    private static final float STEP = 1f / 30f;
    private static final int V = 0;

    /** Uma vila com oficina, sem fome, sem filho e sem velhice. Ninguém tem ferramenta nem sabe o ofício. */
    private static Simulation village() {
        World world = new World(40, 40, 5L);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < 40; x++) {
                world.setTile(x, y, y >= 37 ? TileType.SHALLOW_WATER : TileType.GRASSLAND);
                world.setElevation(x, y, 0.6f);
            }
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        Simulation sim = Calm.of(new Simulation(world, config));
        int kingdom = sim.foundKingdom();
        for (int i = 0; i < 12; i++) {
            Creature c = sim.spawnFounder(18 + i % 4, 18 + i / 4, 0f);
            c.age = 30f;
            c.reproductionCooldown = 100_000f;
            c.factionId = kingdom;
            if (i > 0) {
                sim.factions().join(kingdom);
            }
        }
        for (int second = 0; second < 600 && !hasForge(sim); second++) {
            stock(sim, 30, 0, 0);
            stock(sim, Works.Good.STONE, 30);
            run(sim, 1f);
        }
        assertTrue(hasForge(sim), "a vila não ergueu a oficina");
        stock(sim, 0, 0, 0);
        run(sim, 10f);
        everyone(sim, c -> {
            c.hold(Tool.NONE, 0f);
            c.craft = 0f;
            c.taughtBy = Crafts.NONE;
        });
        run(sim, 1f);
        return sim;
    }

    private static boolean hasForge(Simulation sim) {
        return sim.villages().exists(V) && sim.works().forgeOf(V) != Villages.NONE;
    }

    private static void everyone(Simulation sim, java.util.function.Consumer<Creature> what) {
        for (int i = 0; i < sim.population(); i++) {
            what.accept(sim.creatures().activeAt(i));
        }
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < Math.round(seconds / STEP); i++) {
            everyone(sim, c -> c.hunger = 0.1f);
            sim.step(STEP);
        }
    }

    private static void stock(Simulation sim, Works.Good good, int amount) {
        sim.works().takeOut(V, good, sim.works().stockOf(V, good));
        if (amount > 0) {
            sim.works().store(V, good, amount);
        }
    }

    /** Lenha, pedra e minério; nenhuma ferramenta guardada. */
    private static void stock(Simulation sim, int wood, int stone, int ore) {
        stock(sim, Works.Good.WOOD, wood);
        stock(sim, Works.Good.STONE, stone);
        stock(sim, Works.Good.ORE, ore);
        stock(sim, Works.Good.FLINT, 0);
        stock(sim, Works.Good.IRON, 0);
    }

    private static Creature master(Simulation sim, Tool tool) {
        Creature c = sim.creatures().activeAt(3);
        c.craft = 1f;
        c.hold(tool, tool.edge);
        run(sim, 1f); // a vila olha quem sabe uma vez por segundo
        return c;
    }

    /** Anda até haver mestre e aprendiz com a mão na peça. */
    private static Creature lesson(Simulation sim) {
        for (int i = 0; i < 30 * 200; i++) {
            Creature pupil = sim.crafts().apprenticeAt(V);
            Creature smith = sim.crafts().masterAt(V);
            if (pupil != null && smith != null && pupil.work > 0f && smith.work > 0f) {
                return pupil;
            }
            if (i % 300 == 0) {
                StringBuilder b = new StringBuilder("DIZ " + i / 30 + " pupil " + (pupil == null ? "-" : pupil.id + ":" + pupil.work) + " smith " + (smith == null ? "-" : smith.id + ":" + smith.work) + " forja " + sim.works().forgeOf(V) % 40 + "," + sim.works().forgeOf(V) / 40 + " |");
                everyone(sim, c -> b.append(c.id + (c.craft > 0 ? "*" : "") + " " + c.state + "/" + sim.labour().jobOf(c) + "@" + (int) c.x + "," + (int) c.y + ">" + c.targetTile % 40 + "," + c.targetTile / 40 + (isHeir(sim, c) ? "H" : "") + "; "));
                System.out.println(b);
            }
            // Se o mestre estava na obra, quem ia aprender começa sozinho: isso aqui não conta.
            everyone(sim, c -> c.craft = c.craft < 1f ? 0f : c.craft);
            if (smith != null && smith.craft < 1f) { // com material sem fim, não saía mais da bancada: larga, e o mestre tem a vez
                everyone(sim, c -> {
                    if (c == smith || c.craft >= 1f && c.state == CreatureState.WORKING) {
                        c.state = CreatureState.WANDERING;
                        c.targetTile = -1;
                        c.work = 0f;
                    }
                });
            }
            stock(sim, 30, 30, 30);
            run(sim, STEP);
        }
        throw new AssertionError("ninguém foi aprender");
    }

    private static boolean isHeir(Simulation sim, Creature c) { return sim.crafts().isOnCall(c) && c.craft <= 0f; }
    private static int tools(Simulation sim) {
        int[] found = {sim.works().stockOf(V, Works.Good.FLINT) + sim.works().stockOf(V, Works.Good.IRON)};
        everyone(sim, c -> found[0] += c.tool != Tool.NONE ? 1 : 0);
        return found[0];
    }

    private static Chronicle.Entry last(Simulation sim, Chronicle.Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    @Test
    @DisplayName("quem acompanha só um pedaço da obra guarda o que viu, de quem viu, e isso vai no save")
    void halfAPieceIsHalfALesson() throws IOException {
        Simulation sim = village();
        Creature smith = master(sim, Tool.STONE);
        Creature pupil = lesson(sim);
        float before = pupil.craft;
        run(sim, 1f);
        float seen = pupil.craft;
        assertEquals(1f / Crafts.FOLLOWING_SECONDS, seen - before, 0.02f);
        smith.soldier = true; // chamado à guerra no meio da peça
        stock(sim, 0, 0, 0);
        run(sim, 5f);
        assertTrue(pupil.craft >= seen && pupil.craft < 1f, "sabia " + seen + " e agora " + pupil.craft);
        assertEquals(smith.id, pupil.taughtBy);

        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        Creature same = again.creatures().bySlot(pupil.slot());
        assertEquals(pupil.craft, same.craft);
        assertEquals(smith.id, same.taughtBy);
    }

    @Test
    @DisplayName("uma lâmina só não serve a dois: um a leva, os outros seguem de mão vazia")
    void oneBladeServesOneTask() {
        Simulation sim = village();
        stock(sim, 0, 0, 0);
        stock(sim, Works.Good.FLINT, 1);
        // Dois a querem ao mesmo tempo: ambos já a caminho do depósito.
        int depot = sim.works().depotOf(V);
        for (int k = 5; k < 7; k++) {
            Creature c = sim.creatures().activeAt(k);
            c.x = depot % 40 + 3f;
            c.y = depot / 40 + 0.5f;
            c.cargo = Works.Good.NONE;
            c.state = CreatureState.WORKING;
            c.targetTile = depot;
            c.work = 0f;
        }
        int most = 0;
        boolean taken = false;
        for (int i = 0; i < 30 * 40; i++) {
            run(sim, STEP);
            stock(sim, Works.Good.STONE, 0);
            stock(sim, Works.Good.ORE, 0);
            int waiting = 0;
            for (int k = 0; k < sim.population(); k++) {
                Creature c = sim.creatures().activeAt(k);
                waiting += sim.labour().jobOf(c) == Labour.Job.ARM ? 1 : 0;
                taken |= c.tool == Tool.STONE;
            }
            most = Math.max(most, waiting);
            assertTrue(tools(sim) <= 1, "a mesma lâmina apareceu duas vezes");
        }
        assertTrue(taken, "ninguém pegou a lâmina");
        assertTrue(most >= 2, "só um a quis: o teste não prova nada");
    }

    @Test
    @DisplayName("ensinar toma tempo do mestre: com aprendiz ao lado, a peça anda mais devagar")
    void teachingSlowsTheMaster() {
        Simulation sim = village();
        master(sim, Tool.IRON);
        Creature pupil = lesson(sim);
        while (sim.crafts().progressOf(V) > 0.4f || sim.crafts().progressOf(V) == 0f) {
            pupil.craft = 0f;
            stock(sim, 30, 30, 30);
            run(sim, STEP);
            pupil = lesson(sim);
        }
        Works.Good piece = sim.crafts().pieceOf(V);
        float start = sim.crafts().progressOf(V);
        run(sim, 0.5f);
        float teaching = sim.crafts().progressOf(V) - start;
        assertNotNull(sim.crafts().apprenticeAt(V));
        pupil.soldier = true;
        run(sim, STEP);
        assertNull(sim.crafts().apprenticeAt(V));
        assertSame(piece, sim.crafts().pieceOf(V));
        start = sim.crafts().progressOf(V);
        run(sim, 0.5f);
        float alone = sim.crafts().progressOf(V) - start;
        assertTrue(teaching > 0f && teaching < alone * 0.8f, teaching + " ensinando, " + alone + " sozinho");
    }

    @Test
    @DisplayName("ferro não se bate de mão vazia, e gasta um minério e uma lenha por peça")
    void ironNeedsAToolInHand() {
        Simulation sim = village();
        for (int i = 0; i < 30 * 30; i++) {
            stock(sim, 5, 0, 1);
            run(sim, STEP);
            assertEquals(Works.Good.NONE, sim.crafts().pieceOf(V), "de mão vazia");
        }
        Creature smith = master(sim, Tool.STONE);
        for (int i = 0; i < 30 * 200 && sim.crafts().pieceOf(V) != Works.Good.IRON; i++) {
            stock(sim, 5, 0, 1);
            run(sim, STEP);
        }
        assertEquals(Works.Good.IRON, sim.crafts().pieceOf(V));
        assertEquals(0, sim.works().stockOf(V, Works.Good.ORE));

        // A ferramenta quebra no meio: a peça espera, sem pedir outro minério.
        run(sim, 1f);
        float done = sim.crafts().progressOf(V);
        smith.hold(Tool.NONE, 0f);
        run(sim, 5f);
        assertEquals(Works.Good.IRON, sim.crafts().pieceOf(V));
        assertEquals(done, sim.crafts().progressOf(V), 0.02f);
        smith.hold(Tool.STONE, Tool.STONE.edge);
        for (int i = 0; i < 30 * 200 && sim.crafts().pieceOf(V) == Works.Good.IRON; i++) {
            stock(sim, Works.Good.ORE, 0);
            run(sim, STEP);
        }
        assertNotNull(last(sim, Chronicle.Kind.FIRST_IRON), "a peça não ficou pronta");
    }

    @Test
    @DisplayName("morto o último que sabia, o ofício se perde, e a crônica aponta a morte")
    void theCraftDiesWithTheLastMaster() {
        Simulation sim = village();
        Creature smith = master(sim, Tool.STONE);
        smith.craft = 0.99f;
        for (int i = 0; i < 30 * 200 && smith.craft < 1f; i++) {
            everyone(sim, c -> c.craft = c == smith ? c.craft : 0f); // aqui só ele sabe alguma coisa
            stock(sim, 5, 5, 0);
            run(sim, STEP);
        }
        Chronicle.Entry learned = last(sim, Chronicle.Kind.CRAFT_LEARNED);
        assertNotNull(learned, "ninguém contou que ele aprendeu");
        assertEquals(smith.id, learned.person);
        assertEquals(Chronicle.Cause.ALONE, learned.cause);
        run(sim, 2f);
        long who = smith.id;
        everyone(sim, c -> c.craft = c.id == who ? 1f : 0f);
        new PlayerPowers(sim).lightningAt(smith.tileX(), smith.tileY());
        everyone(sim, c -> c.craft = 0f);
        run(sim, 3f);
        Chronicle.Entry lost = last(sim, Chronicle.Kind.CRAFT_LOST);
        assertNotNull(lost, "ninguém contou que se perdeu");
        assertEquals(who, lost.person);
        assertEquals(Chronicle.Kind.DEATH, sim.chronicle().find(lost.because).kind);
        assertEquals(who, sim.chronicle().find(lost.because).person);
    }

    @Test
    @DisplayName("salvar no meio da lição não muda nada dali em diante")
    void reopeningTheLessonChangesNothing() throws IOException {
        Simulation sim = village();
        master(sim, Tool.STONE);
        lesson(sim);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        run(sim, 30f);
        run(again, 30f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }
}
