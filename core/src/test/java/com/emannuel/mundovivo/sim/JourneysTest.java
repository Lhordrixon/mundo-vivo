package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.world.WorldGenerator;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.faction.Works;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Quem viaja de uma vila a outra: o caminho, a ponte, a família e o que fica. */
class JourneysTest {

    private static final float STEP = 1f / 30f;
    private static final int WIDTH = 64;
    private static final int RIVER = 32;
    private static final int WEST = 0;
    private static final int EAST = 1;

    private static World land(boolean river) {
        World world = new World(WIDTH, 40, 5L);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < WIDTH; x++) {
                world.setTile(x, y, y >= 37 ? TileType.SHALLOW_WATER : river && x == RIVER ? TileType.RIVER
                        : TileType.GRASSLAND);
                world.setElevation(x, y, 0.7f - 0.003f * y + (x == RIVER ? 0f : 0.02f));
            }
        }
        return world;
    }

    private static void people(Simulation sim, int kingdom, int amount, int x, int y) {
        for (int i = 0; i < amount; i++) {
            Creature c = sim.spawnFounder(x + i % 4, y + i / 4, 0f);
            c.age = 30f;
            c.reproductionCooldown = 100_000f;
            c.factionId = kingdom;
            if (i > 0 || sim.factions().memberCountOf(kingdom) > 1) {
                sim.factions().join(kingdom); // o primeiro já foi contado
            }
        }
    }

    /** Um reino de duas vilas, a oeste e a leste, com depósito nas duas e um rio no meio, se pedido. */
    private static Simulation twoVillages(boolean river) {
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        config.maxAnimals = 0;
        config.maxAgeSeconds = 100_000f;
        config.reproductionCooldownSeconds = 100_000f;
        Simulation sim = Calm.of(new Simulation(land(river), config));
        int kingdom = sim.foundKingdom();
        people(sim, kingdom, 12, 14, 18);
        people(sim, kingdom, 12, 46, 18);
        for (int second = 0; second < 300 && !(hasDepot(sim, WEST) && hasDepot(sim, EAST)); second++) {
            run(sim, 1f);
        }
        assertTrue(hasDepot(sim, WEST) && hasDepot(sim, EAST), "faltou depósito");
        return sim;
    }

    private static boolean hasDepot(Simulation sim, int v) {
        return sim.villages().exists(v) && sim.works().depotOf(v) != Villages.NONE;
    }

    private static void run(Simulation sim, float seconds) {
        for (int i = 0; i < Math.round(seconds / STEP); i++) {
            sim.step(STEP);
        }
    }

    private static void stock(Simulation sim, int v, Works.Good good, int amount) {
        sim.works().takeOut(v, good, sim.works().stockOf(v, good));
        if (amount > 0) {
            sim.works().store(v, good, amount);
        }
    }

    /** Sobra a oeste e falta a leste, até alguém sair com a carga. */
    private static Creature sendHelp(Simulation sim) {
        for (int i = 0; i < 30 * 120; i++) {
            if (i % 15 == 0) {
                stock(sim, WEST, Works.Good.MEAL, 60);
                stock(sim, WEST, Works.Good.WOOD, 30);
                stock(sim, EAST, Works.Good.MEAL, 0);
                stock(sim, EAST, Works.Good.GRAIN, 0);
            }
            sim.step(STEP);
            Creature c = traveller(sim);
            if (c != null && sim.journeys().legOf(sim.journeys().of(c)) == Journeys.Leg.GOING && c.cargoAmount > 0) {
                return c;
            }
        }
        throw new AssertionError("ninguém levou comida a quem não tinha");
    }

    private static Creature traveller(Simulation sim) {
        for (int i = 0; i < sim.population(); i++) {
            if (sim.journeys().of(sim.creatures().activeAt(i)) != Journeys.NONE) {
                return sim.creatures().activeAt(i);
            }
        }
        return null;
    }

    private static int count(Simulation sim, Chronicle.Kind kind) {
        int found = 0;
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            found += sim.chronicle().history(i).kind == kind ? 1 : 0;
        }
        return found;
    }

    private static Chronicle.Entry last(Simulation sim, Chronicle.Kind kind) {
        for (int i = 0; i < sim.chronicle().historyCount(); i++) {
            if (sim.chronicle().history(i).kind == kind) {
                return sim.chronicle().history(i);
            }
        }
        return null;
    }

    private static TileType under(Simulation sim, Creature c) {
        return sim.world().tileAt(c.tileX(), c.tileY());
    }

    @Test
    @DisplayName("quem leva comida ergue a ponte com madeira da vila, passa por ela e entrega")
    void aCarrierBridgesTheRiverAndDelivers() {
        Simulation sim = twoVillages(true);
        Creature c = sendHelp(sim);
        int wood = sim.works().stockOf(WEST, Works.Good.WOOD);
        assertTrue(wood <= 30 - Journeys.BRIDGE_WOOD, "a ponte saiu de graça: " + wood);
        long arrived = sim.journeys().arrived();
        for (int i = 0; i < 30 * 120 && sim.journeys().arrived() == arrived; i++) {
            sim.step(STEP);
            boolean wet = under(sim, c) == TileType.RIVER && !sim.trails().isPassage(c.tileY() * WIDTH + c.tileX());
            assertFalse(wet, "entrou na água com a carga");
        }
        assertEquals(arrived + 1, sim.journeys().arrived());
        assertTrue(count(sim, Chronicle.Kind.BRIDGE_BUILT) == 1);
        assertTrue(sim.works().stockOf(EAST, Works.Good.MEAL) + sim.works().stockOf(EAST, Works.Good.GRAIN) > 0);
    }

    @Test
    @DisplayName("ponte derrubada no meio da viagem fecha a passada seguinte, e quem vinha volta com a carga")
    void aBridgeTornDownStopsTheNextStep() {
        Simulation sim = twoVillages(true);
        sendHelp(sim);
        for (int i = 0; i < 30 * 200 && sim.journeys().travellers() > 0; i++) {
            sim.step(STEP);
        }
        int bridge = last(sim, Chronicle.Kind.BRIDGE_BUILT).tile;
        assertTrue(sim.trails().isRoad(bridge));
        Creature c = sendHelp(sim);
        int journey = sim.journeys().of(c);
        while (c.tileX() < RIVER - 3) {
            sim.step(STEP);
        }
        long arrived = sim.journeys().arrived();
        assertTrue(new PlayerPowers(sim).demolishAt(RIVER, bridge / WIDTH, PlayerPowers.Size.ONE) > 0, "não derrubou");
        assertFalse(sim.trails().isPassage(bridge));
        assertEquals(1, count(sim, Chronicle.Kind.BRIDGE_FELL));
        int cargo = c.cargoAmount;
        for (int i = 0; i < 30 * 12; i++) {
            sim.step(STEP);
            assertTrue(c.tileX() < RIVER, "atravessou sem ponte");
        }
        assertEquals(Journeys.Leg.TURNED_BACK, sim.journeys().legOf(journey));
        assertEquals(1, sim.journeys().turnedBack());
        for (int i = 0; i < 30 * 60 && sim.journeys().of(c) != Journeys.NONE; i++) {
            sim.step(STEP);
        }
        assertEquals(arrived, sim.journeys().arrived());
        assertTrue(cargo > 0 && c.cargoAmount == 0, "a carga não voltou ao depósito");
    }

    @Test
    @DisplayName("cercado pelo mar dos dois lados, o civil para em terra firme, espera e não atravessa")
    void withNoWayOutTheCivilianStaysOnLand() {
        Simulation sim = twoVillages(false);
        Creature c = sendHelp(sim);
        while (c.tileX() < 30) {
            sim.step(STEP);
        }
        int journey = sim.journeys().of(c);
        for (int y = 0; y < 40; y++) {
            for (int wide = 0; wide < 2; wide++) {
                sim.world().setTile(25 + wide, y, TileType.DEEP_OCEAN);
                sim.world().setTile(37 + wide, y, TileType.DEEP_OCEAN);
            }
        }
        boolean stranded = false;
        for (int i = 0; i < 30 * 50; i++) {
            sim.step(STEP);
            assertFalse(under(sim, c).isWater(), "entrou no mar");
            stranded |= sim.journeys().of(c) == journey && sim.journeys().legOf(journey) == Journeys.Leg.STRANDED;
        }
        assertTrue(stranded, "não ficou à espera");
        assertTrue(c.tileX() > 26 && c.tileX() < 37);
        // Abre-se uma passagem para casa: a espera acaba.
        for (int y = 10; y < 30; y++) {
            sim.world().setTile(25, y, TileType.GRASSLAND);
            sim.world().setTile(26, y, TileType.GRASSLAND);
        }
        boolean homeward = false;
        for (int i = 0; i < 30 * 8; i++) {
            sim.step(STEP);
            homeward |= sim.journeys().of(c) == journey && sim.journeys().legOf(journey) == Journeys.Leg.TURNED_BACK;
        }
        assertTrue(homeward, "a passagem abriu e ninguém voltou");
    }

    /** Deixa o leste com fome por este tempo, e o oeste com o que se pedir; sem nada, com fome também. */
    private static void starveTheEast(Simulation sim, float seconds, int westMeals) {
        for (int i = 0; i < Math.round(seconds / STEP); i++) {
            stock(sim, EAST, Works.Good.MEAL, 0);
            stock(sim, EAST, Works.Good.GRAIN, 0);
            stock(sim, WEST, Works.Good.MEAL, westMeals);
            stock(sim, WEST, Works.Good.GRAIN, 0);
            stock(sim, WEST, Works.Good.WOOD, 0); // ninguém de lá faz ponte
            int fed = 0;
            for (int k = 0; k < sim.population(); k++) {
                Creature c = sim.creatures().activeAt(k);
                boolean hungry = c.x > RIVER ? sim.journeys().of(c) == Journeys.NONE && ++fed > 4 : westMeals == 0;
                c.hunger = hungry ? 0.62f : 0.1f; // no leste sempre sobram quatro com força para sair
                c.health = 1f;
            }
            sim.step(STEP);
        }
    }

    @Test
    @DisplayName("sem outra vila melhor, ninguém sai: a vila poupa, e o motivo aparece")
    void withNowhereBetterTheVillageSpares() {
        Simulation sim = twoVillages(false);
        starveTheEast(sim, 90f, 0);
        assertEquals(0, sim.journeys().moved());
        assertEquals(Journeys.Hardship.NOWHERE_BETTER, sim.journeys().hardshipOf(EAST));
        assertEquals(sim.villages().nameSeedOf(EAST), last(sim, Chronicle.Kind.VILLAGE_SPARES).village);
        assertEquals(Chronicle.NONE, last(sim, Chronicle.Kind.VILLAGE_SPARES).because, "culpou a água à toa");
    }

    @Test
    @DisplayName("há comida do outro lado, mas nenhum caminho a pé: ninguém sai, e se diz que é o caminho")
    void withNoPathNobodyLeaves() {
        Simulation sim = twoVillages(true);
        starveTheEast(sim, 90f, 60);
        assertEquals(0, sim.journeys().moved());
        assertEquals(Journeys.Hardship.NO_PATH, sim.journeys().hardshipOf(EAST));
        assertEquals(Chronicle.Cause.NO_PATH, last(sim, Chronicle.Kind.VILLAGE_SPARES).cause);
    }

    @Test
    @DisplayName("com caminho e vantagem, uma família se muda, e a vila não se esvazia")
    void aFamilyMovesWhenItPays() {
        Simulation sim = twoVillages(false);
        Creature head = null;
        for (int second = 0; second < 150 && sim.journeys().moved() == 0; second++) {
            starveTheEast(sim, 1f, 60);
            // Nem durante a mudança a vila de onde se sai fica vazia.
            assertTrue(sim.villages().residentsOf(EAST) >= 4, "sobraram " + sim.villages().residentsOf(EAST));
        }
        assertTrue(sim.journeys().moved() >= 1, "ninguém se mudou; " + sim.journeys().hardshipOf(EAST));
        Chronicle.Entry move = last(sim, Chronicle.Kind.FAMILY_MOVED);
        assertNotNull(move);
        assertEquals(sim.villages().nameSeedOf(WEST), move.village);
        assertEquals(sim.villages().nameSeedOf(EAST), move.amount);
        for (int i = 0; i < sim.population(); i++) {
            head = sim.creatures().activeAt(i).id == move.person ? sim.creatures().activeAt(i) : head;
        }
        assertNotNull(head);
        assertEquals(WEST, sim.villages().homeOf(head.factionId, head.x, head.y), "quem saiu mora agora do outro lado");
    }

    @Test
    @DisplayName("na terceira viagem é um acordo; de tanto uso, o caminho vira estrada, e salvar no meio não muda nada")
    void tripsBecomeTradeAndRoad() throws IOException {
        Simulation sim = twoVillages(false);
        for (int trip = 0; trip < 12 && count(sim, Chronicle.Kind.ROAD_MADE) == 0; trip++) {
            sendHelp(sim);
            for (int i = 0; i < 30 * 200 && sim.journeys().travellers() > 0; i++) {
                sim.step(STEP);
            }
        }
        assertEquals(1, count(sim, Chronicle.Kind.TRADE_BEGAN));
        assertTrue(count(sim, Chronicle.Kind.ROAD_MADE) == 1, "tiles de estrada: " + sim.trails().roads());
        assertTrue(sim.trails().roads() > 15);

        Creature c = sendHelp(sim);
        run(sim, 2f);
        assertEquals(CreatureState.TRAVELLING, c.state);
        Simulation again = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        assertArrayEquals(WorldSave.toBytes(sim), WorldSave.toBytes(again));
        int roads = sim.trails().roads();
        // Quem anda dali em diante é o mesmo, com ou sem reabrir.
        Simulation third = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        run(again, 40f);
        run(third, 40f);
        assertArrayEquals(WorldSave.toBytes(again), WorldSave.toBytes(third));
        assertTrue(again.trails().roads() >= roads, "a estrada se desfez");
    }

    @Test
    @DisplayName("o caminho desvia do rio pelo vão, prefere a estrada e não existe através do mar")
    void pathsGoAround() {
        World world = land(true);
        world.setTile(RIVER, 5, TileType.GRASSLAND); // o único vão
        CreatureConfig config = new CreatureConfig();
        config.initialPopulation = 0;
        Simulation sim = Calm.of(new Simulation(world, config));
        Paths paths = sim.journeys().paths();
        int start = 20 * WIDTH + 28;
        int goal = 20 * WIDTH + 36;
        assertTrue(paths.find(start, goal, false));
        boolean gap = false;
        for (int i = 0; i < paths.length(); i++) {
            assertTrue(paths.isOpen(paths.tileAt(i)));
            gap |= paths.tileAt(i) == 5 * WIDTH + RIVER;
        }
        assertTrue(gap || !sim.waters().isWet(4 * WIDTH + RIVER), "passou sem ser pelo vão");
        assertEquals(goal, paths.tileAt(paths.length() - 1));
        for (int y = 0; y < 40; y++) {
            world.setTile(34, y, TileType.DEEP_OCEAN);
        }
        assertFalse(paths.find(start, goal, true));
        assertNotEquals(TileType.DEEP_OCEAN, world.tileAt(33, 20));
        assertNull(traveller(sim));
    }

    @Test
    @DisplayName("em mundos comuns, uma vila com sobra ainda manda comida a outra que tem pouca")
    void plentyStillTravels() {
        int trips = 0;
        for (long seed = 1L; seed <= 3L; seed++) {
            Simulation world = new Simulation(WorldGenerator.generate(WorldConfig.medium(seed)), new CreatureConfig());
            for (int i = 0; i < 20 * 900; i++) {
                world.step(0.05f);
            }
            for (int p = 0; p < world.journeys().pairCount(); p++) {
                trips += world.journeys().tripsOf(p);
            }
        }
        assertTrue(trips >= 6, "só " + trips + " viagens em três mundos: o depósito secou");
    }
}
