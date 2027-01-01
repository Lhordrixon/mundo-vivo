package com.emannuel.mundovivo.sim.faction;

import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerritoryTest {

    static World flatLand(int width, int height) {
        World world = new World(width, height, 1L);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        return world;
    }

    private static int[] owners(World world, Territory territory) {
        int[] owners = new int[world.tileCount()];
        for (int i = 0; i < owners.length; i++) {
            owners[i] = territory.ownerAt(i);
        }
        return owners;
    }

    @Test
    @DisplayName("sem vila nenhuma, a terra não tem dono")
    void noVillagesNoOwners() {
        World world = flatLand(12, 12);
        Territory territory = new Territory(world, new Chronicle());
        territory.update(new Villages(world, new Chronicle(), new Relations()));

        for (int owner : owners(world, territory)) {
            assertEquals(Territory.UNCLAIMED, owner);
        }
    }

    @Test
    @DisplayName("a vila segura a terra em volta, e só até o alcance dela")
    void villageHoldsLandAround() {
        World world = flatLand(60, 60);
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(2, world.index(30, 30), 0f);
        territory.update(villages);

        assertEquals(2, territory.ownerAt(30, 30));
        assertEquals(2, territory.ownerAt(34, 30));
        assertEquals(Territory.UNCLAIMED, territory.ownerAt(40, 30));
        assertTrue(territory.tileCountOf(2) > 60);
    }

    @Test
    @DisplayName("quando o meio da vila é uma palafita, a terra encostada continua dela")
    void stiltsHoldTheShore() {
        World world = flatLand(60, 60);
        for (int y = 0; y < 60; y++) {
            for (int x = 30; x < 60; x++) {
                world.setTile(x, y, TileType.SHALLOW_WATER);
            }
        }
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(2, world.index(31, 30), 0f);
        territory.update(villages);

        assertEquals(2, territory.ownerAt(28, 30));
        assertTrue(territory.tileCountOf(2) > 20, "terra: " + territory.tileCountOf(2));
    }

    @Test
    @DisplayName("quem está logo atrás de uma casa some da vista; ao lado e na frente, não")
    void aHouseHidesWhoStandsBehind() {
        World world = flatLand(60, 60);
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        villages.found(2, world.index(30, 30), 0f);

        assertTrue(villages.isHidden(world.index(30, 29)));
        assertTrue(villages.isHidden(world.index(31, 28)));
        assertEquals(false, villages.isHidden(world.index(30, 31)));
        assertEquals(false, villages.isHidden(world.index(32, 30)));
        assertEquals(false, villages.isHidden(world.index(30, 27)));
    }

    @Test
    @DisplayName("sem mudar vila nenhuma, a divisa não anda um tile")
    void bordersStandStillWithoutACause() {
        World world = flatLand(60, 30);
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(0, world.index(20, 15), 0f);
        villages.found(1, world.index(28, 15), 0f);
        territory.update(villages);
        int[] before = owners(world, territory);

        for (int i = 0; i < 100; i++) {
            territory.update(villages);
        }

        org.junit.jupiter.api.Assertions.assertArrayEquals(before, owners(world, territory));
    }

    @Test
    @DisplayName("vila nova não tira terra de quem já estava lá")
    void newVillageTakesNothingFromTheOldOne() {
        World world = flatLand(60, 30);
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(0, world.index(20, 15), 0f);
        territory.update(villages);
        int[] before = owners(world, territory);

        villages.found(1, world.index(28, 15), 0f);
        territory.update(villages);

        for (int i = 0; i < before.length; i++) {
            if (before[i] == 0) {
                assertEquals(0, territory.ownerAt(i));
            }
        }
        assertEquals(1, territory.ownerAt(28, 15));
    }

    @Test
    @DisplayName("a vila que acaba solta a terra, e a vizinha herda o que alcança")
    void fallenVillageLetsGo() {
        World world = flatLand(60, 30);
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(0, world.index(20, 15), 0f);
        territory.update(villages);
        villages.found(1, world.index(28, 15), 0f);
        territory.update(villages);
        assertEquals(0, territory.ownerAt(24, 15));

        villages.destroyHouse(world.index(20, 15), Chronicle.Cause.LIGHTNING);
        territory.update(villages);

        assertEquals(0, territory.tileCountOf(0));
        assertEquals(1, territory.ownerAt(24, 15));
        assertEquals(Territory.UNCLAIMED, territory.ownerAt(15, 15));
    }

    @Test
    @DisplayName("a posse não atravessa a água, nem a água tem dono")
    void waterStopsTheClaim() {
        World world = flatLand(40, 20);
        for (int y = 0; y < 20; y++) {
            world.setTile(22, y, TileType.OCEAN);
        }
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        Territory territory = new Territory(world, new Chronicle());
        villages.found(0, world.index(20, 10), 0f);
        territory.update(villages);

        assertEquals(0, territory.ownerAt(21, 10));
        assertEquals(Territory.UNCLAIMED, territory.ownerAt(22, 10));
        assertEquals(Territory.UNCLAIMED, territory.ownerAt(23, 10));
    }

    @Test
    @DisplayName("o nome do reino cai em terra dele, mesmo com o meio na água")
    void centralTileIsAlwaysOwned() {
        World world = flatLand(9, 9);
        for (int y = 2; y <= 6; y++) {
            for (int x = 2; x <= 6; x++) {
                world.setTile(x, y, TileType.OCEAN);
            }
        }
        Villages villages = new Villages(world, new Chronicle(), new Relations());
        villages.found(3, world.index(0, 0), 0f);
        villages.found(3, world.index(8, 8), 0f);
        Territory territory = new Territory(world, new Chronicle());
        territory.update(villages);

        assertEquals(3, territory.ownerAt(territory.centralTileOf(3)));
    }

    @Test
    @DisplayName("reino sem terra não tem lugar para o nome")
    void landlessKingdomHasNoCentralTile() {
        assertEquals(-1, new Territory(flatLand(4, 4), new Chronicle()).centralTileOf(0));
    }

    @Test
    @DisplayName("a versão muda a cada atualização, e só nela")
    void versionChangesOnUpdate() {
        World world = flatLand(4, 4);
        Territory territory = new Territory(world, new Chronicle());
        int before = territory.version();
        territory.tileCountOf(0);
        assertEquals(before, territory.version());

        territory.update(new Villages(world, new Chronicle(), new Relations()));
        assertNotEquals(before, territory.version());
    }
}
