package com.emannuel.mundovivo.sim.world;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RiversTest {

    private static int count(World world, TileType type) {
        int count = 0;
        for (byte tile : world.rawTiles()) {
            count += tile == type.ordinal() ? 1 : 0;
        }
        return count;
    }

    @Test
    @DisplayName("todo rio chega ao mar, e a mesma semente dá os mesmos rios")
    void everyRiverReachesTheSea() {
        for (long seed = 1; seed <= 12; seed++) {
            World world = WorldGenerator.generate(WorldConfig.medium(seed));
            assertTrue(count(world, TileType.RIVER) > 60, "semente " + seed + " quase sem rio");
            assertArrayEquals(world.rawTiles(), WorldGenerator.generate(WorldConfig.medium(seed)).rawTiles());

            // Do mar, rio acima: o que sobrar sem ser alcançado não tem foz.
            boolean[] seen = new boolean[world.tileCount()];
            java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
            for (int tile = 0; tile < seen.length; tile++) {
                TileType type = world.tileAt(tile % world.width(), tile / world.width());
                if (type.isWater() && type != TileType.RIVER) {
                    seen[tile] = true;
                    queue.add(tile);
                }
            }
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] step : around) {
                    int x = tile % world.width() + step[0];
                    int y = tile / world.width() + step[1];
                    if (world.inBounds(x, y) && !seen[world.index(x, y)] && world.tileAt(x, y) == TileType.RIVER) {
                        seen[world.index(x, y)] = true;
                        queue.add(world.index(x, y));
                    }
                }
            }
            for (int tile = 0; tile < seen.length; tile++) {
                assertTrue(seen[tile] || world.rawTiles()[tile] != TileType.RIVER.ordinal(),
                        "semente " + seed + ": rio sem foz em " + tile);
            }
        }
    }

    @Test
    @DisplayName("sem bacia não há rio, e o resto do mapa é o mesmo")
    void riversCanBeTurnedOff() {
        WorldConfig config = WorldConfig.medium(7L);
        config.riverBasin = 0f;
        World dry = WorldGenerator.generate(config);
        World wet = WorldGenerator.generate(WorldConfig.medium(7L));
        assertEquals(0, count(dry, TileType.RIVER));
        int changed = 0;
        for (int tile = 0; tile < dry.tileCount(); tile++) {
            if (dry.rawTiles()[tile] != wet.rawTiles()[tile]) {
                changed++;
                assertTrue(dry.tileAt(tile % dry.width(), tile / dry.width()).isLand(), "rio no mar");
            }
        }
        assertTrue(changed < dry.tileCount() / 20, changed + " tiles mudaram");
    }
}
