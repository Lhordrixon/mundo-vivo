package com.emannuel.mundovivo.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.creature.CreatureState;
import com.emannuel.mundovivo.sim.creature.Species;
import com.emannuel.mundovivo.sim.faction.Chronicle;
import com.emannuel.mundovivo.sim.faction.Villages;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * As cenas de vida: barco, cais e farol, ponte, muralha com portão, festa,
 * enterro e cemitério, crianças na praça e o recuo dos feridos. Um mundo
 * novo roda cinco minutos sem ninguém tocar em nada, e o que se viu no
 * caminho fica anotado.
 */
class LifeTest {

    private static final float STEP = 0.05f;
    private static final float SECONDS = 300f;

    private static Simulation sim;
    private static byte[] reloadedEnd;
    private static int gravesHalfway;
    private static int mostDancing;
    private static int mostPlaying;
    private static int mostMourning;
    private static boolean gateRammed;
    private static boolean gateShut;
    private static int landed;
    private static int hurtAboard;
    private static int strayMarchers;

    @BeforeAll
    static void fiveMinutesAlone() throws IOException {
        sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(2117L)), new CreatureConfig());
        Customs customs = sim.customs();
        Boats boats = sim.boats();
        CreaturePool pool = sim.creatures();
        World world = sim.world();
        long[] ridingId = new long[pool.capacity()];
        float[] ridingHealth = new float[pool.capacity()];
        java.util.Arrays.fill(ridingId, -1L);
        Simulation twin = null;
        int steps = Math.round(SECONDS / STEP);
        for (int i = 1; i <= steps; i++) {
            sim.step(STEP);
            if (twin != null) {
                twin.step(STEP);
            }
            if (i == steps * 2 / 3) {
                twin = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
            }
            if (i == steps / 2) {
                gravesHalfway = graves(customs);
            }
            if (i % 10 != 0) {
                continue;
            }
            int dancing = 0;
            int playing = 0;
            int mourning = 0;
            for (int k = 0; k < pool.activeCount(); k++) {
                Creature c = pool.activeAt(k);
                int mood = customs.moodOf(c);
                dancing += mood == Customs.FEASTING ? 1 : 0;
                playing += mood == Customs.PLAYING ? 1 : 0;
                mourning += mood == Customs.MOURNING ? 1 : 0;
                int slot = c.slot();
                if (boats.carries(c)) {
                    if (ridingId[slot] != c.id) {
                        ridingId[slot] = c.id;
                        ridingHealth[slot] = c.health;
                    }
                    // O monstro do mar alcança o barco: isso é dele, não da travessia.
                    hurtAboard += c.health < ridingHealth[slot] - 0.001f && c.lastDamageCause != Creature.CAUSE_MONSTER ? 1 : 0;
                } else if (ridingId[slot] == c.id) {
                    // Acabou de desembarcar: tem de estar em terra firme.
                    ridingId[slot] = -1L;
                    landed += world.tileAt(c.tileX(), c.tileY()).walkable() ? 1 : 0;
                }
            }
            mostDancing = Math.max(mostDancing, dancing);
            mostPlaying = Math.max(mostPlaying, playing);
            mostMourning = Math.max(mostMourning, mourning);
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (customs.isWalled(v)) {
                    gateShut |= customs.gateClosed(v);
                    gateRammed |= customs.gateStrength(v) < Customs.GATE_STRENGTH;
                }
            }
        }
        reloadedEnd = WorldSave.toBytes(twin);
    }

    @Test
    @DisplayName("a casa principal cai e outra toma o lugar dela, mas a muralha fica onde foi erguida, e assim volta do save")
    void wallsStayWhenTheHallFalls() throws java.io.IOException {
        Simulation copy = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        int moved = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!copy.villages().exists(v) || !copy.customs().isWalled(v) || copy.villages().housesOf(v) < 2) {
                continue;
            }
            int around = copy.customs().wallCenter(v);
            int gate = copy.customs().gateTile(v);
            copy.villages().destroyHouse(copy.villages().centerOf(v), Chronicle.Cause.METEOR);
            assertEquals(around, copy.customs().wallCenter(v));
            assertEquals(gate, copy.customs().gateTile(v));
            assertEquals(around, WorldSave.fromBytes(WorldSave.toBytes(copy), new CreatureConfig()).customs().wallCenter(v));
            moved += copy.villages().centerOf(v) != around ? 1 : 0;
        }
        assertTrue(moved > 0, "nenhuma vila murada mudou de centro");
    }

    @Test
    @DisplayName("na vila murada, três em cada quatro passagens são pela porta, e nenhum bicho entra")
    void peopleUseTheDoors() throws IOException {
        Simulation copy = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        Customs customs = copy.customs();
        CreaturePool pool = copy.creatures();
        CreaturePool beasts = copy.wildlife().animals();
        int width = copy.world().width();
        int[] was = new int[pool.capacity()];
        long[] who = new long[pool.capacity()];
        int[] beastRing = new int[beasts.capacity()];
        long[] beastWho = new long[beasts.capacity()];
        int byDoor = 0;
        int overStone = 0;
        int beastsIn = 0;
        for (int i = 0; i < 1200; i++) {
            copy.step(STEP);
            for (int k = 0; k < pool.activeCount(); k++) {
                Creature c = pool.activeAt(k);
                int tile = c.tileY() * width + c.tileX();
                if (!c.soldier && !copy.boats().carries(c) && who[c.slot()] == c.id && was[c.slot()] != tile) {
                    for (int v = 0; v < Villages.CAPACITY; v++) {
                        if (customs.isWalled(v) && ring(customs, v, tile, width) == Customs.WALL_RADIUS) {
                            byDoor += tile == customs.gateTile(v) || customs.isPostern(v, c.tileX(), c.tileY()) ? 1 : 0;
                            overStone += customs.isStone(tile) ? 1 : 0;
                        }
                    }
                }
                who[c.slot()] = c.id;
                was[c.slot()] = tile;
            }
            for (int k = 0; k < beasts.activeCount(); k++) {
                Creature c = beasts.activeAt(k);
                int tile = c.tileY() * width + c.tileX();
                for (int v = 0; v < Villages.CAPACITY && beastWho[c.slot()] == c.id; v++) {
                    beastsIn += customs.isWalled(v) && ring(customs, v, tile, width) <= Customs.WALL_RADIUS
                            && ring(customs, v, beastRing[c.slot()], width) > Customs.WALL_RADIUS ? 1 : 0;
                }
                beastWho[c.slot()] = c.id;
                beastRing[c.slot()] = tile;
            }
        }
        assertEquals(0, beastsIn, "bichos que entraram");
        assertTrue(byDoor >= 20, "pela porta: " + byDoor);
        assertTrue(overStone * 3 <= byDoor, "pela porta " + byDoor + ", por cima do muro " + overStone);
    }

    @Test
    @DisplayName("quem tem fome anda até a comida: não empaca no muro, na margem nem na serra")
    void theHungryDoNotGetStuck() throws IOException {
        Simulation copy = WorldSave.fromBytes(WorldSave.toBytes(sim), new CreatureConfig());
        CreaturePool pool = copy.creatures();
        float[] x = new float[pool.capacity()];
        float[] y = new float[pool.capacity()];
        long[] who = new long[pool.capacity()];
        int[] still = new int[pool.capacity()];
        int hungry = 0;
        int stuck = 0;
        for (int second = 0; second < 120; second++) {
            for (int i = 0; i < Math.round(1f / STEP); i++) {
                copy.step(STEP);
            }
            for (int k = 0; k < pool.activeCount(); k++) {
                Creature c = pool.activeAt(k);
                int slot = c.slot();
                boolean seeks = c.state == CreatureState.SEEKING_FOOD && !copy.isFleeing(c) && !copy.boats().carries(c);
                if (!seeks || who[slot] != c.id || Math.hypot(c.x - x[slot], c.y - y[slot]) > 0.8) {
                    who[slot] = c.id;
                    x[slot] = c.x;
                    y[slot] = c.y;
                    still[slot] = 0;
                } else {
                    still[slot]++;
                }
                hungry += seeks ? 1 : 0;
                stuck += still[slot] >= 5 ? 1 : 0;
            }
        }
        assertTrue(hungry > 100, "pouca gente com fome para medir: " + hungry);
        assertTrue(stuck * 200 <= hungry, "parados " + stuck + " de " + hungry);
    }

    private static int ring(Customs customs, int v, int tile, int width) {
        int c = customs.wallCenter(v);
        return Math.max(Math.abs(tile % width - c % width), Math.abs(tile / width - c / width));
    }

    private static void besiege() throws IOException {
        Simulation war = WorldSave.fromBytes(reloadedEnd, new CreatureConfig());
        PlayerPowers powers = new PlayerPowers(war);
        for (int second = 0; second < 400 && !(gateShut && gateRammed); second++) {
            for (int v = 0; v < Villages.CAPACITY; v++) {
                if (!war.villages().exists(v) || !war.customs().isWalled(v)) {
                    continue;
                }
                for (int other = 0; other < Villages.CAPACITY && second % 60 == 0; other++) {
                    if (war.villages().exists(other) && war.villages().factionOf(other) != war.villages().factionOf(v)) {
                        powers.declareWar(war.villages().factionOf(other), war.villages().factionOf(v));
                    }
                }
                gateShut |= war.customs().gateClosed(v);
                gateRammed |= war.customs().gateStrength(v) < Customs.GATE_STRENGTH;
            }
            for (float t = 0f; t < 1f; t += STEP) {
                war.step(STEP);
            }
        }
    }

    private static int graves(Customs customs) {
        int total = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            total += customs.gravesOf(v);
        }
        return total;
    }

    @Test
    @DisplayName("em cinco minutos de um mundo novo, sem ninguém mandar, há festa, enterro, muralha, ponte, pesca, travessia e farol")
    void everySceneComesByItself() {
        Customs customs = sim.customs();
        Boats boats = sim.boats();
        int walls = 0;
        int bridges = 0;
        int lighthouses = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            walls += customs.isWalled(v) ? 1 : 0;
            bridges += customs.bridgeOf(v) != Customs.NONE && customs.bridgeWork(v) >= 1f ? 1 : 0;
            lighthouses += boats.lighthouse(v) >= 1f ? 1 : 0;
        }
        assertTrue(customs.feasts() >= 6, "festas: " + customs.feasts());
        assertTrue(customs.burials() >= 10, "enterros: " + customs.burials());
        assertTrue(walls >= 2, "muralhas: " + walls);
        assertTrue(bridges >= 3, "pontes: " + bridges);
        assertTrue(boats.caught() >= 30, "peixes: " + boats.caught());
        assertTrue(boats.crossings() >= 2, "travessias: " + boats.crossings());
        assertTrue(lighthouses >= 3, "faróis: " + lighthouses);
        assertTrue(boats.count(Boats.Kind.FISHER) >= 5, "barcos de pesca");
    }

    @Test
    @DisplayName("na festa a vila dança em volta do fogo, no cortejo vai atrás do corpo, e de dia as crianças brincam na praça")
    void peopleAnswerTheCall() {
        assertTrue(mostDancing >= 6, "dançando: " + mostDancing);
        assertTrue(mostMourning >= 2, "no cortejo: " + mostMourning);
        assertTrue(mostPlaying >= 3, "brincando: " + mostPlaying);
    }

    @Test
    @DisplayName("o cemitério só cresce, fica em chão firme e fora da muralha")
    void theGraveyardGrows() {
        Customs customs = sim.customs();
        World world = sim.world();
        int now = graves(customs);
        assertTrue(gravesHalfway > 0 && now > gravesHalfway, gravesHalfway + " -> " + now);
        int plots = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            int plot = customs.plotOf(v);
            if (plot == Customs.NONE) {
                continue;
            }
            plots++;
            assertTrue(world.tileAt(plot % world.width(), plot / world.width()).walkable());
            // O centro da vila pode mudar de casa; cova e muralha ficam onde foram feitas.
            assertTrue(!customs.hasWall(v) || ring(customs, v, plot, world.width()) > Customs.WALL_RADIUS);
        }
        assertTrue(plots >= 10, "cemitérios: " + plots);
    }

    @Test
    @DisplayName("a ponte da vila cruza o rio de margem a margem, e por ela se anda")
    void theBridgeSpansTheRiver() {
        int whole = 0;
        Customs customs = sim.customs();
        World world = sim.world();
        int width = world.width();
        for (int v = 0; v < Villages.CAPACITY; v++) {
            int first = customs.bridgeOf(v);
            if (first == Customs.NONE || customs.bridgeWork(v) < 1f) {
                continue;
            }
            int step = customs.bridgeAxis(v) == 0 ? 1 : width;
            int last = first + customs.bridgeLength(v) * step;
            if (world.tileAt((first - step) % width, (first - step) / width) == TileType.SHALLOW_WATER
                    || world.tileAt(last % width, last / width) == TileType.SHALLOW_WATER) {
                continue; // a maré de um monstro do mar levou a margem depois
            }
            whole++;
            int length = customs.bridgeLength(v);
            assertTrue(length >= 1 && length <= 4);
            for (int k = 0; k < length; k++) {
                int tile = first + k * step;
                assertEquals(TileType.RIVER, world.tileAt(tile % width, tile / width));
                assertTrue(sim.trails().isRoad(tile), "tábua em " + tile);
            }
            for (int end : new int[] {first - step, first + length * step}) {
                TileType type = world.tileAt(end % width, end / width);
                assertTrue(type.walkable() && type != TileType.RIVER, "margem " + type);
            }
        }
        assertTrue(whole >= 2, "pontes inteiras: " + whole);
    }

    @Test
    @DisplayName("a muralha dá a volta na vila, só tem um portão, e é ele que o inimigo tem de bater")
    void theWallHasOneGate() throws IOException {
        Customs customs = sim.customs();
        World world = sim.world();
        int width = world.width();
        int seen = 0;
        int most = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            if (!customs.isWalled(v)) {
                continue;
            }
            seen++;
            int c = customs.wallCenter(v); // a casa principal pode cair e mudar; a muralha fica
            int gate = customs.gateTile(v);
            int stones = 0;
            Set<Integer> places = new HashSet<>();
            for (int dy = -Customs.WALL_RADIUS; dy <= Customs.WALL_RADIUS; dy++) {
                for (int dx = -Customs.WALL_RADIUS; dx <= Customs.WALL_RADIUS; dx++) {
                    int x = c % width + dx;
                    int y = c / width + dy;
                    boolean ring = Math.max(Math.abs(dx), Math.abs(dy)) == Customs.WALL_RADIUS;
                    if (ring) {
                        places.add(Customs.placeOnRing(dx, dy));
                    }
                    if (!world.inBounds(x, y)) {
                        continue;
                    }
                    boolean wall = customs.isWall(v, x, y);
                    assertTrue(ring || !wall, "muralha fora da volta");
                    TileType type = world.tileAt(x, y);
                    if (ring && type.walkable() && type != TileType.RIVER && type != TileType.DAM && world.index(x, y) != gate) {
                        assertTrue(wall, "buraco na muralha em terra firme");
                    }
                    assertEquals(wall, customs.blocks(v, world.index(x, y)));
                    stones += wall ? 1 : 0;
                }
            }
            assertEquals(Customs.PERIMETER, places.size());
            most = Math.max(most, stones); // na beira do mar a água faz parte da volta
            assertFalse(customs.isWall(v, gate % width, gate / width), "o portão não é muro");
            assertFalse(customs.blocks(v, gate));
        }
        assertTrue(most >= 30, "pedaços da maior muralha: " + most);
        assertTrue(seen >= 2);
        if (!gateShut || !gateRammed) {
            besiege(); // neste mundo ninguém atacou vila murada a tempo: manda-se atacar
        }
        assertTrue(gateShut, "nenhum portão se fechou com o inimigo à vista");
        assertTrue(gateRammed, "nenhum portão apanhou");
    }

    @Test
    @DisplayName("quem atravessa de balsa chega vivo a terra firme e não se machuca a bordo")
    void ferryPassengersArrive() {
        assertTrue(landed >= 3, "desembarcaram: " + landed);
        assertEquals(0, hurtAboard);
        CreaturePool pool = sim.creatures();
        for (int k = 0; k < pool.activeCount(); k++) {
            Creature c = pool.activeAt(k);
            TileType under = sim.world().tileAt(c.tileX(), c.tileY());
            if (!sim.boats().carries(c) && c.species != Species.FEATHERED && c.species != Species.GILLED) {
                assertTrue(under != TileType.OCEAN && under != TileType.DEEP_OCEAN, c.species + " largado no mar");
            }
        }
    }

    @Test
    @DisplayName("soldado ferido larga a batalha e volta para casa")
    void theWoundedFallBack() {
        assertTrue(sim.woundedBack() >= 3, "feridos que recuaram: " + sim.woundedBack());
    }

    @Test
    @DisplayName("salvar no meio de tudo isso e reabrir dá o mesmo mundo, cem segundos depois")
    void savingKeepsEveryScene() throws IOException {
        assertArrayEquals(WorldSave.toBytes(sim), reloadedEnd);
    }
}
