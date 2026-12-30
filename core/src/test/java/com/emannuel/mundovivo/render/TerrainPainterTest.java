package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import com.emannuel.mundovivo.sim.world.WorldConfig;
import com.emannuel.mundovivo.sim.world.WorldGenerator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TerrainPainterTest {

    private static final int P = TerrainPainter.PIXELS;

    private static World world() {
        return WorldGenerator.generate(WorldConfig.small(7L));
    }

    private static int[] paintAll(World world) {
        int[] out = new int[world.tileCount() * P * P];
        new TerrainPainter(world).paint(0, 0, world.width(), world.height(), out);
        return out;
    }

    @Test
    @DisplayName("por mais que a borda ondule, o meio do tile é do tipo dele")
    void middleOfATileShowsItsOwnType() {
        World world = world();
        TerrainPainter painter = new TerrainPainter(world);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                for (int middle = P / 2 - 1; middle <= P / 2; middle++) {
                    assertEquals(world.tileAt(x, y), painter.groundAt(x * P + middle, y * P + middle));
                }
            }
        }
    }

    @Test
    @DisplayName("pintar por faixas dá os mesmos pixels que pintar tudo")
    void stripsMatchTheWhole() {
        World world = world();
        int[] whole = paintAll(world);
        TerrainPainter painter = new TerrainPainter(world);
        int[] strip = new int[world.width() * 5 * P * P];
        for (int top = 0; top + 5 <= world.height(); top += 5) {
            painter.paint(0, top, world.width(), 5, strip);
            int from = top * P * world.width() * P;
            assertArrayEquals(java.util.Arrays.copyOfRange(whole, from, from + strip.length), strip);
        }
    }

    @Test
    @DisplayName("mudar um tile só muda pixels na vizinhança que o jogo repinta")
    void aChangedTileOnlyTouchesItsNeighbourhood() {
        World world = world();
        int columns = world.width() * P;
        int changed = 0;
        for (TileType type : TileType.VALUES) {
            int x = 20 + type.ordinal() * 5;
            int y = 48;
            int[] before = paintAll(world);
            world.setTile(x, y, type);
            int[] after = paintAll(world);
            for (int i = 0; i < before.length; i++) {
                if (before[i] == after[i]) {
                    continue;
                }
                changed++;
                int tileX = i % columns / P;
                int tileY = i / columns / P;
                assertTrue(Math.abs(tileX - x) <= TerrainPainter.REACH_SIDE
                                && tileY >= y - TerrainPainter.REACH_UP && tileY <= y + TerrainPainter.REACH_DOWN,
                        type + " em (" + x + "," + y + ") mexeu em (" + tileX + "," + tileY + ")");
            }
        }
        assertTrue(changed > 0, "nenhum tile mudou de cara");
    }

    @Test
    @DisplayName("a volta do mapa termina em mar fundo, mesmo com terra na beirada")
    void theRimEndsInDeepSea() {
        World world = new World(12, 10, 3L);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                world.setTile(x, y, TileType.GRASSLAND);
            }
        }
        TerrainPainter painter = new TerrainPainter(world);
        int rim = TerrainPainter.RIM * P;
        for (int px = -rim; px < world.width() * P + rim; px++) {
            assertEquals(TileType.DEEP_OCEAN, painter.groundAt(px, -rim));
            assertEquals(TileType.DEEP_OCEAN, painter.groundAt(px, world.height() * P + rim - 1));
        }
        for (int py = -rim; py < world.height() * P + rim; py++) {
            assertEquals(TileType.DEEP_OCEAN, painter.groundAt(-rim, py));
            assertEquals(TileType.DEEP_OCEAN, painter.groundAt(world.width() * P + rim - 1, py));
        }
    }

    @Test
    @DisplayName("a mata tem clareira e miolo, árvores de tamanhos diferentes, e não nasce em quintal")
    void theForestIsNotAPattern() {
        World world = new World(96, 96, 11L);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                world.setTile(x, y, TileType.FOREST);
            }
        }
        TerrainPainter painter = new TerrainPainter(world, tile -> tile % world.width() < 8);
        java.util.Set<Integer> looks = new java.util.HashSet<>();
        int fewest = Integer.MAX_VALUE;
        int most = 0;
        for (int blockY = 0; blockY < 96; blockY += 8) {
            for (int blockX = 0; blockX < 96; blockX += 8) {
                int trees = 0;
                for (int i = 0; i < 64; i++) {
                    int thing = painter.thingIndexAt(blockX + i % 8, blockY + i / 8);
                    if (thing >= 0) {
                        trees++;
                        looks.add(thing);
                    }
                }
                if (blockX == 0) {
                    assertEquals(0, trees, "árvore no quintal");
                } else {
                    fewest = Math.min(fewest, trees);
                    most = Math.max(most, trees);
                }
            }
        }
        assertTrue(fewest <= 12 && most >= 32, "mata uniforme demais: de " + fewest + " a " + most);
        assertTrue(looks.size() >= 12, "só " + looks.size() + " desenhos diferentes");
    }
}
