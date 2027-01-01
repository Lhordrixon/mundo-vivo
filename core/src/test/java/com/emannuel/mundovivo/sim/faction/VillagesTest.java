package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.creature.Creature;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
import com.emannuel.mundovivo.sim.creature.CreaturePool;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagesTest {

    private final World world = TerritoryTest.flatLand(80, 80);
    private final CreaturePool pool = new CreaturePool(200);
    private final CreatureConfig config = new CreatureConfig();
    private final Chronicle chronicle = new Chronicle();
    private final Villages villages = new Villages(world, chronicle, new Relations());
    private final Territory territory = new Territory(world, chronicle);
    private float now;

    private void people(int faction, int howMany, float x, float y) {
        for (int i = 0; i < howMany; i++) {
            Creature c = pool.spawn(x + 0.1f * (i % 5), y, 0f, 0f);
            c.factionId = faction;
            c.age = 1_000f;
            c.maxAgeSeconds = 100_000f;
        }
    }

    /** Se há sempre alguém a trabalhar na casa nova. */
    private boolean manned = true;

    private void wait(int seconds) {
        for (int i = 0; i < seconds; i++) {
            chronicle.setTime(now);
            for (int v = 0; v < Villages.CAPACITY && manned; v++) {
                if (villages.exists(v) && villages.siteOf(v, 0) != Villages.NONE) {
                    villages.lendHand(villages.siteOf(v, 0));
                }
            }
            villages.update(pool, config, territory, now++);
            territory.update(villages);
        }
    }

    private int total() {
        int total = 0;
        for (int v = 0; v < Villages.CAPACITY; v++) {
            total += villages.exists(v) ? 1 : 0;
        }
        return total;
    }

    @Test
    @DisplayName("gente do mesmo reino junta funda uma vila só")
    void gatheringFoundsOneVillage() {
        people(0, Villages.FOUNDERS, 40f, 40f);
        wait(5);

        assertEquals(1, total());
        assertEquals(1, villages.countOf(0));
        assertEquals(0, territory.ownerAt(40, 40));
        assertEquals(1, chronicle.historyCount());
        Chronicle.Entry entry = chronicle.history(0);
        assertEquals(Chronicle.Kind.VILLAGE_FOUNDED, entry.kind);
        assertEquals(Chronicle.Cause.GATHERING, entry.cause);
        assertEquals(Villages.FOUNDERS, entry.amount);
    }

    @Test
    @DisplayName("a tenda que um desastre derruba se ergue de novo no mesmo lugar; a abandonada, não")
    void aFallenTentRisesAgain() {
        people(0, 24, 40f, 40f);
        wait(200);
        int tent = Villages.NONE;
        int empty = Villages.NONE;
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (villages.villageAt(tile) != Villages.NONE && villages.levelOf(tile) == Villages.TENT
                    && tile != villages.centerOf(villages.villageAt(tile))) {
                empty = tent;
                tent = tile;
            }
        }
        assertTrue(tent != Villages.NONE && empty != Villages.NONE, "faltou tenda para derrubar");
        villages.destroyHouse(empty, Chronicle.Cause.EMPTINESS);
        assertEquals(0, villages.ruins().levelAt(empty), "casa abandonada não marca lugar");
        villages.destroyHouse(tent, Chronicle.Cause.METEOR);
        assertTrue(villages.ruins().levelAt(tent) != 0, "a tenda caída some sem deixar onde erguer");
        wait(30);
        assertTrue(villages.villageAt(tent) != Villages.NONE, "a tenda não voltou");
    }

    @Test
    @DisplayName("quem anda sozinho não funda vila")
    void lonersFoundNothing() {
        people(0, 1, 10f, 10f);
        people(0, 1, 40f, 40f);
        people(1, 1, 41f, 40f);
        wait(60);

        assertEquals(0, total());
    }

    @Test
    @DisplayName("ninguém funda vila na terra dos outros")
    void nobodyFoundsOnForeignLand() {
        // Longe do centro o bastante para caber, mas ainda na terra do vizinho.
        people(0, 40, 40f, 40f);
        wait(300);
        int x = 40 + Villages.SPACING_TILES;
        while (territory.ownerAt(x, 40) != 0 && x > 40) {
            x--;
        }
        people(1, 10, x + 0.2f, 40.5f);
        wait(3);

        assertEquals(0, villages.countOf(1));
    }

    @Test
    @DisplayName("a vila cresce com os moradores, uma casa de cada vez, até o limite")
    void villageGrowsWithPeople() {
        people(0, 6, 40f, 40f);
        wait(2);
        int v = villages.nearestOf(0, 40f, 40f);
        assertEquals(1, villages.housesOf(v));
        assertEquals(0, villages.stageOf(v));
        int land = territory.tileCountOf(0);

        wait(Villages.BUILD_SECONDS);
        assertEquals(2, villages.housesOf(v));
        wait(Villages.BUILD_SECONDS * 20);
        assertEquals(1 + 6 / Villages.RESIDENTS_PER_HOUSE, villages.housesOf(v));
        assertTrue(territory.tileCountOf(0) > land, "casa nova devia alargar a terra");

        people(0, 100, 40f, 40f);
        wait(Villages.BUILD_SECONDS * 40);
        assertEquals(Villages.MAX_HOUSES, villages.housesOf(v));
        assertEquals(Villages.TENT, villages.stageOf(v), "sem trabalho, tenda não vira casa");
    }

    @Test
    @DisplayName("casa nova sem ninguém na obra quase não anda")
    void nobodyAtWorkHardlyBuilds() {
        people(0, 6, 40f, 40f);
        wait(2);
        int v = villages.nearestOf(0, 40f, 40f);
        manned = false;
        wait(Villages.BUILD_SECONDS * 2);
        assertEquals(1, villages.housesOf(v));
        manned = true;
        wait(Villages.BUILD_SECONDS);
        assertEquals(2, villages.housesOf(v));
    }

    @Test
    @DisplayName("casas ficam em terra do reino e não encostam uma na outra")
    void housesKeepRoom() {
        for (int y = 0; y < 80; y++) {
            world.setTile(42, y, TileType.OCEAN);
        }
        people(0, 60, 40f, 40f);
        wait(Villages.BUILD_SECONDS * 30);

        int houses = 0;
        for (int y = 1; y < 79; y++) {
            for (int x = 1; x < 79; x++) {
                if (villages.villageAt(world.index(x, y)) == Villages.NONE) {
                    continue;
                }
                houses++;
                assertTrue(world.tileAt(x, y).walkable());
                assertEquals(0, territory.ownerAt(x, y));
                assertEquals(Villages.NONE, villages.villageAt(world.index(x + 1, y)));
                assertEquals(Villages.NONE, villages.villageAt(world.index(x, y + 1)));
            }
        }
        assertTrue(houses > 5, "só " + houses + " casas");
    }

    @Test
    @DisplayName("sem morador, a vila some casa por casa e a terra fica livre")
    void emptyVillageFades() {
        people(0, 6, 40f, 40f);
        wait(100);
        int v = villages.nearestOf(0, 40f, 40f);
        int houses = villages.housesOf(v);
        assertTrue(houses > 1);
        while (pool.activeCount() > 0) {
            pool.despawn(pool.activeAt(0));
        }

        wait(Villages.DECLINE_SECONDS);
        assertEquals(houses - 1, villages.housesOf(v));
        wait(Villages.DECLINE_SECONDS * houses);
        assertFalse(villages.exists(v));
        assertEquals(0, territory.tileCountOf(0));
        assertEquals(Chronicle.Kind.VILLAGE_ENDED, chronicle.history(0).kind);
        assertEquals(Chronicle.Cause.EMPTINESS, chronicle.history(0).cause);
    }

    @Test
    @DisplayName("terra que passa a outro reino vai para a crônica com a causa")
    void landTakenIsWritten() {
        villages.found(0, world.index(40, 40), 0f);
        territory.update(villages);
        villages.found(1, world.index(50, 40), 0f);
        territory.update(villages);
        assertEquals(0, chronicle.historyCount());
        int before = territory.tileCountOf(1);

        villages.destroyHouse(world.index(40, 40), Chronicle.Cause.LIGHTNING);
        territory.update(villages);

        Chronicle.Entry entry = chronicle.history(0);
        assertEquals(Chronicle.Kind.LAND_TAKEN, entry.kind);
        assertEquals(Chronicle.Cause.LIGHTNING, entry.cause);
        assertEquals(1, entry.kingdom);
        assertEquals(0, entry.other);
        assertEquals(territory.tileCountOf(1) - before, entry.amount);
        assertTrue(entry.amount > 0);
    }

    @Test
    @DisplayName("cercada e sem defesa, a vila e a terra mudam de reino")
    void undefendedVillageIsTaken() {
        int v = villages.found(0, world.index(40, 40), 0f);
        territory.update(villages);
        String name = villages.nameOf(v);
        int land = territory.tileCountOf(0);
        people(1, Villages.BESIEGERS, 41f, 40f);

        wait(Villages.SIEGE_SECONDS - 1);
        assertEquals(0, villages.factionOf(v));
        assertTrue(villages.isUnderSiege(v));
        wait(1);
        assertEquals(1, villages.factionOf(v));
        assertEquals(name, villages.nameOf(v));
        assertEquals(land, territory.tileCountOf(1));
        assertEquals(0, territory.tileCountOf(0));

        // Uma linha só: quem, de quem, por quê e quanta terra foi junto.
        Chronicle.Entry entry = chronicle.history(0);
        assertEquals(1, chronicle.historyCount());
        assertEquals(Chronicle.Kind.VILLAGE_TAKEN, entry.kind);
        assertEquals(Chronicle.Cause.SIEGE, entry.cause);
        assertEquals(1, entry.kingdom);
        assertEquals(0, entry.other);
        assertEquals(land, entry.amount);
        assertEquals(name, FactionRegistry.villageName(entry.village));
    }

    @Test
    @DisplayName("defensores em número parecido seguram a vila, e um inimigo só não a toma")
    void siegeNeedsNumbersAndNoDefence() {
        int defended = villages.found(0, world.index(20, 20), 0f);
        people(0, 4, 20f, 20f);
        people(1, 5, 21f, 20f);
        int visited = villages.found(0, world.index(60, 60), 0f);
        people(1, 1, 60f, 60f);

        wait(Villages.SIEGE_SECONDS * 2);

        assertEquals(0, villages.factionOf(defended));
        assertNotEquals(1, villages.factionOf(visited));
    }

    @Test
    @DisplayName("vários reinos no cerco: toma o mais numeroso")
    void largestBesiegerWins() {
        int v = villages.found(0, world.index(40, 40), 0f);
        people(1, 1, 41f, 40f);
        people(2, 4, 41f, 40f);
        wait(Villages.SIEGE_SECONDS);

        assertEquals(2, villages.factionOf(v));
    }

    @Test
    @DisplayName("sem a casa principal, outra toma o lugar; sem a última, a vila acaba")
    void losingHouses() {
        people(0, 6, 40f, 40f);
        wait(100);
        int v = villages.nearestOf(0, 40f, 40f);
        int center = villages.centerOf(v);
        assertTrue(villages.destroyHouse(center, Chronicle.Cause.LIGHTNING));
        assertFalse(villages.destroyHouse(center, Chronicle.Cause.LIGHTNING));
        assertNotEquals(center, villages.centerOf(v));
        assertEquals(v, villages.villageAt(villages.centerOf(v)));

        while (villages.exists(v)) {
            villages.destroyHouse(villages.centerOf(v), Chronicle.Cause.LIGHTNING);
        }
        assertEquals(0, villages.countOf(0));
    }

    @Test
    @DisplayName("casa alagada cai no segundo seguinte")
    void floodedHouseFalls() {
        int v = villages.found(0, world.index(40, 40), 0f);
        world.setTile(40, 40, TileType.OCEAN);
        wait(1);

        assertFalse(villages.exists(v));
    }

    @Test
    @DisplayName("mundo cheio de vilas não quebra nem passa do limite")
    void capacityIsRespected() {
        for (int i = 0; i < Villages.CAPACITY; i++) {
            assertNotEquals(Villages.NONE, villages.found(0, i * 2, 0f));
        }
        assertEquals(Villages.NONE, villages.found(0, 4_000, 0f));
        people(1, 10, 40f, 70f);
        wait(3);

        assertEquals(0, villages.countOf(1));
    }
}
