package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.creature.Tool;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.WarAtOnce;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;

/** O que muda de um povo para o outro: quem briga com quem, o arco, o ferro e a casa. */
class PeoplesTest {

    private static final float STEP = 1f / 60f;

    private static Simulation meadow() {
        World world = new World(40, 40, 3L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 40, i / 40, TileType.GRASSLAND);
        }
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        return new Simulation(world, config);
    }

    private static Simulation world(long seed, float seconds) {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
        run(sim, seconds);
        return sim;
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            sim.step(STEP);
        }
    }

    /** Adulto parado num lugar, num reino só dele. */
    private static Creature stranger(Simulation sim, Species species, float x, float y) {
        Creature c = sim.spawnFounder((int) x, (int) y, 0f);
        c.factionId = sim.foundKingdom();
        c.species = species;
        c.age = 30f;
        c.reproductionCooldown = 9_999f;
        sim.relations().peoples().update(sim.creatures(), sim.factions().factionCount());
        return c;
    }

    /** Os dois parados onde estão, por um tempo. */
    private static void hold(Simulation sim, Creature a, Creature b, float ax, float bx, float seconds) {
        for (int i = 0; i < seconds / STEP; i++) {
            a.x = ax;
            b.x = bx;
            a.y = 20.5f;
            b.y = 20.5f;
            sim.step(STEP);
        }
    }

    private static void war(Simulation sim, Creature a, Creature b) {
        WarAtOnce.between(sim.chronicle(), a.factionId, b.factionId);
        assertTrue(sim.chronicle().atWar(a.factionId, b.factionId));
    }

    @Test
    @DisplayName("sem guerra, só quem é de outro povo briga ao se encontrar; sem a lei, nem ele")
    void onlyStrangersQuarrelInPeace() {
        for (int k = 0; k < 3; k++) {
            Simulation sim = meadow();
            if (k == 2) {
                new PlayerPowers(sim).changeLaw(Laws.Law.WARINESS);
            }
            Creature a = stranger(sim, Species.HORNED, 20.5f, 20.5f);
            Creature b = stranger(sim, k == 0 ? Species.HORNED : Species.EARED, 21.2f, 20.5f);
            hold(sim, a, b, 20.5f, 21.2f, 1f);
            assertEquals(k == 1, a.health < 1f, "caso " + k);
            assertEquals(k == 1, b.health < 1f, "caso " + k);
            assertEquals(0, sim.arrows().count(), "flecha sem guerra");
        }
    }

    @Test
    @DisplayName("de perto o chifrudo leva a melhor, e o ferro vira o jogo")
    void hornedWinUpCloseAndIronTurnsIt() {
        Simulation sim = meadow();
        Creature eared = stranger(sim, Species.EARED, 20.5f, 20.5f);
        Creature horned = stranger(sim, Species.HORNED, 21.2f, 20.5f);
        hold(sim, eared, horned, 20.5f, 21.2f, 1f);
        assertTrue(eared.health < horned.health, eared.health + " e " + horned.health);
        eared.health = 1f;
        horned.health = 1f;
        eared.hold(Tool.IRON, Tool.IRON.edge);
        hold(sim, eared, horned, 20.5f, 21.2f, 1f);
        assertTrue(eared.health > horned.health, eared.health + " e " + horned.health);
    }

    @Test
    @DisplayName("na guerra o orelhudo fere de longe; o chifrudo, não")
    void onlyTheEaredReachFar() {
        Simulation sim = meadow();
        Creature eared = stranger(sim, Species.EARED, 20.5f, 20.5f);
        Creature horned = stranger(sim, Species.HORNED, 24.5f, 20.5f);
        war(sim, eared, horned);
        hold(sim, eared, horned, 20.5f, 24.5f, 4f);
        assertEquals(1f, eared.health);
        assertTrue(horned.health < 0.9f, "vida " + horned.health);
        assertEquals(Creature.CAUSE_ARROW, horned.lastDamageCause);

        horned.health = 0.01f;
        hold(sim, eared, horned, 20.5f, 24.5f, 4f);
        assertEquals(1, sim.population());
        assertEquals(1L, sim.deathsByCombat());
        Chronicle.Entry death = sim.chronicle().life(0);
        assertEquals(Chronicle.Cause.ARROW, death.cause);
        assertEquals(eared.id, death.second);
    }

    @Test
    @DisplayName("a flecha cai onde o alvo estava: quem saiu de lá escapa")
    void whoMovesDodges() {
        Simulation sim = meadow();
        Creature eared = stranger(sim, Species.EARED, 20.5f, 20.5f);
        Creature horned = stranger(sim, Species.HORNED, 24.5f, 20.5f);
        war(sim, eared, horned);
        while (sim.arrows().count() == 0) {
            hold(sim, eared, horned, 20.5f, 24.5f, STEP);
        }
        assertEquals(24.5f, sim.arrows().toX(0), 0.2f);
        assertTrue(sim.arrows().progress(0) < 0.2f);
        for (int i = 0; i < 40; i++) {
            eared.x = 20.5f;
            horned.x = 26.5f;
            sim.step(STEP);
        }
        assertEquals(0, sim.arrows().count(), "ainda no ar");
        assertEquals(1f, horned.health);
    }

    @Test
    @DisplayName("ferido de longe, o chifrudo vai até quem atirou")
    void theHornedGoAfterTheArcher() {
        Simulation sim = meadow();
        Creature eared = stranger(sim, Species.EARED, 20.5f, 20.5f);
        Creature horned = stranger(sim, Species.HORNED, 24.5f, 20.5f);
        war(sim, eared, horned);
        while (horned.health == 1f) {
            hold(sim, eared, horned, 20.5f, 24.5f, STEP);
        }
        assertEquals(CreatureState.WANDERING, horned.state);
        assertEquals(sim.world().index(20, 20), horned.targetTile);
    }

    @Test
    @DisplayName("quem mata toma o ferro de quem morreu")
    void ironIsTakenFromTheFallen() {
        Simulation sim = meadow();
        Creature a = stranger(sim, Species.HORNED, 20.5f, 20.5f);
        Creature b = stranger(sim, Species.EARED, 21.2f, 20.5f);
        b.hold(Tool.IRON, Tool.IRON.edge);
        b.health = 0.001f;
        hold(sim, a, b, 20.5f, 21.2f, 0.2f);
        assertEquals(1, sim.population());
        assertTrue(a.hasIron());
    }

    @Test
    @DisplayName("cada reino nasce de um povo só, e os seis povos estão no mundo")
    void kingdomsStartWithOnePeople() {
        for (long seed = 1; seed <= 6; seed++) {
            Simulation sim = world(seed, 0f);
            Species[] of = new Species[sim.factions().factionCount()];
            boolean[] seen = new boolean[Species.PEOPLE.length];
            for (int i = 0; i < sim.population(); i++) {
                Creature c = sim.creatures().activeAt(i);
                assertTrue(of[c.factionId] == null || of[c.factionId] == c.species, "reino misturado");
                of[c.factionId] = c.species;
                seen[c.species.people] = true;
                assertEquals(c.species, sim.relations().peoples().of(c.factionId));
            }
            for (boolean here : seen) {
                assertTrue(here, "semente " + seed);
            }
        }
    }

    @Test
    @DisplayName("casa grande de orelhudo é de madeira e queima; de chifrudo e de toupeiro, é de pedra e não queima")
    void bigHousesFollowTheBuilders() {
        int tall = 0;
        int stone = 0;
        for (long seed : new long[] {103L, 104L}) {
            Simulation sim = world(seed, 700f);
            Villages villages = sim.villages();
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                if (villages.villageAt(tile) == Villages.NONE || villages.levelOf(tile) != Villages.BIG_HOUSE) {
                    continue;
                }
                boolean horned = villages.builtBy(tile) == Species.HORNED || villages.builtBy(tile) == Species.DELVER;
                assertEquals(horned, villages.isStone(tile));
                tall += horned ? 0 : 1;
                stone += horned ? 1 : 0;
                if (horned) {
                    assertFalse(sim.fire().ignite(tile));
                }
            }
        }
        assertTrue(tall > 5 && stone > 5, tall + " altas, " + stone + " de pedra");
    }

    @Test
    @DisplayName("do minério ao elmo: a vila ergue a forja, a crônica conta o primeiro ferro, e alguém o leva")
    void ironGoesFromTheRockToSomeone() throws IOException {
        Simulation sim = world(104L, 0f);
        while (sim.elapsedSeconds() < 1500f && first(sim) == null) {
            run(sim, 5f);
        }
        Chronicle.Entry told = first(sim);
        assertNotNull(told, "ninguém fez ferro");
        assertTrue(sim.relations().peoples().knowsIron(told.kingdom));
        int forges = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            forges += sim.villages().exists(v) && sim.works().forgeOf(v) != Villages.NONE ? 1 : 0;
        }
        assertTrue(forges > 0);
        run(sim, 60f);
        int bearers = 0;
        for (int i = 0; i < sim.population(); i++) {
            bearers += sim.creatures().activeAt(i).hasIron() ? 1 : 0;
        }
        assertTrue(bearers > 0, "o ferro ficou no depósito");

        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        run(sim, 30f);
        run(again, 30f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
    }

    private static Chronicle.Entry first(Simulation sim) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == Chronicle.Kind.FIRST_IRON) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    @Test
    @DisplayName("salvar com flecha no ar não muda onde ela cai")
    void arrowsInTheAirSurviveSaving() throws IOException {
        Simulation sim = meadow();
        Creature eared = stranger(sim, Species.EARED, 20.5f, 20.5f);
        Creature horned = stranger(sim, Species.HORNED, 24.5f, 20.5f);
        war(sim, eared, horned);
        while (sim.arrows().count() == 0) {
            hold(sim, eared, horned, 20.5f, 24.5f, STEP);
        }
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), sim.config());
        assertEquals(1, again.arrows().count());
        run(sim, 5f);
        run(again, 5f);
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        assertNull(sim.creatures().bySlot(eared.slot()).lastDamageCause);
        assertNotEquals(0, sim.population());
    }

    /** Um campo cortado de cima a baixo por uma faixa de quatro tiles, e um adulto de cada lado a que não se vai a pé. */
    private static Simulation cutBy(TileType barrier) {
        Simulation sim = meadow();
        for (int y = 0; y < 40; y++) {
            for (int x = 18; x < 22; x++) {
                sim.world().setTile(x, y, barrier);
                sim.foodMap().retile(x, y, barrier);
            }
        }
        return sim;
    }

    private static boolean crosses(TileType barrier, Species species) {
        Simulation sim = cutBy(barrier);
        Creature c = stranger(sim, species, 15.5f, 20.5f);
        for (int i = 0; i < 40 / STEP; i++) {
            c.hunger = 0f;
            c.health = 1f;
            c.state = CreatureState.WANDERING;
            c.targetTile = sim.world().index(25, 20);
            sim.step(STEP);
            if (c.x > 22f) {
                return true;
            }
        }
        return false;
    }

    @Test
    @DisplayName("o guelrudo atravessa o raso, o toupeiro a serra e o plumado os dois; os outros ficam na margem")
    void eachPeopleHasItsOwnWay() {
        for (Species species : Species.PEOPLE) {
            assertEquals(species == Species.GILLED || species == Species.FEATHERED,
                    crosses(TileType.SHALLOW_WATER, species), species + " no raso");
            assertEquals(species == Species.DELVER || species == Species.FEATHERED,
                    crosses(TileType.MOUNTAIN, species), species + " na serra");
            assertEquals(species == Species.FEATHERED, crosses(TileType.OCEAN, species), species + " no mar");
        }
    }

    @Test
    @DisplayName("guelrudo e chapeludo não estranham ninguém; toupeiro e plumado estranham os outros")
    void someWelcomeEveryone() {
        Simulation sim = meadow();
        Creature[] one = new Creature[Species.PEOPLE.length];
        for (Species species : Species.PEOPLE) {
            one[species.people] = stranger(sim, species, 5f + 5f * species.people, 10.5f);
        }
        for (Species a : Species.PEOPLE) {
            for (Species b : Species.PEOPLE) {
                boolean welcome = a == b || a == Species.GILLED || a == Species.CAPPED || b == Species.GILLED
                        || b == Species.CAPPED;
                assertEquals(!welcome, sim.relations().wary(one[a.people].factionId, one[b.people].factionId), a + " e " + b);
            }
        }
    }

    @Test
    @DisplayName("onde morre um chapeludo nasce uma árvore")
    void aTreeGrowsWhereACappedDies() {
        Simulation sim = meadow();
        int tile = sim.world().index(20, 20);
        sim.flora().clear(tile);
        Creature c = stranger(sim, Species.CAPPED, 20.5f, 20.5f);
        c.applyDamage(5f, Creature.CAUSE_COMBAT);
        sim.step(STEP);
        assertEquals(0, sim.population());
        assertEquals(com.emannuel.mundovivo.sim.ecology.FloraMap.Kind.TREE, sim.flora().kindAt(tile));
    }

    @Test
    @DisplayName("em cinco minutos há palafita dentro da água, e só guelrudo mora nela")
    void stiltHousesStandInTheWater() {
        int stilts = 0;
        for (long seed : new long[] {12345L, 7L, 99L}) {
            Simulation sim = world(seed, 300f);
            Villages villages = sim.villages();
            for (int tile = 0; tile < sim.world().tileCount(); tile++) {
                if (villages.villageAt(tile) != Villages.NONE && villages.isOnWater(tile)) {
                    assertEquals(Species.GILLED, villages.builtBy(tile));
                    stilts++;
                }
            }
        }
        assertTrue(stilts > 0, "nenhuma palafita em três mundos");
    }
}
