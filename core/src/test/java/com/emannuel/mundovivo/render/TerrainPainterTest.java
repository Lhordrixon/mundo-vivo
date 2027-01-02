package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.ecology.FloraMap;
import com.emannuel.mundovivo.sim.ecology.FoodMap;
import com.emannuel.mundovivo.sim.ecology.TrailMap;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.PlayerPowers;
import com.emannuel.mundovivo.sim.Simulation;
import com.emannuel.mundovivo.sim.Waters;
import com.emannuel.mundovivo.sim.creature.CreatureConfig;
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

    private static FloraMap flora(World world) {
        FloraMap flora = new FloraMap(world);
        flora.populate(new Rng(9L));
        return flora;
    }

    private static int[] paintAll(World world, FloraMap flora) {
        int[] out = new int[world.tileCount() * P * P];
        new TerrainPainter(world, flora, null, null).paint(0, 0, world.width(), world.height(), out);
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
        int[] whole = paintAll(world, flora(world));
        TerrainPainter painter = new TerrainPainter(world, flora(world), null, null);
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
        FloraMap flora = flora(world);
        Rng rng = new Rng(4L);
        int columns = world.width() * P;
        int changed = 0;
        for (TileType type : TileType.VALUES) {
            int x = 20 + type.ordinal() * 5;
            int y = 48;
            int[] before = paintAll(world, flora);
            world.setTile(x, y, type);
            flora.retile(world.index(x, y), rng);
            int[] after = paintAll(world, flora);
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
        FloraMap flora = flora(world);
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (tile % world.width() < 8) {
                flora.addYard(tile);
            }
        }
        TerrainPainter painter = new TerrainPainter(world, flora, null, null);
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
        assertTrue(fewest <= 12 && most >= 28, "mata uniforme demais: de " + fewest + " a " + most);
        assertTrue(looks.size() >= 12, "só " + looks.size() + " desenhos diferentes");
    }

    @Test
    @DisplayName("broto, muda, árvore e fruta madura têm desenhos diferentes")
    void agesLookDifferent() {
        World world = new World(8, 8, 3L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 8, i / 8, TileType.JUNGLE);
        }
        FloraMap flora = new FloraMap(world);
        TerrainPainter painter = new TerrainPainter(world, flora, null, null);
        java.util.Map<FloraMap.Kind, java.util.Set<Integer>> looks = new java.util.EnumMap<>(FloraMap.Kind.class);
        Rng rng = new Rng(1L);
        Climate climate = new Climate(world, new FoodMap(world));
        for (int second = 0; second < 6000; second++) {
            flora.update(rng, climate);
            for (int tile = 0; tile < world.tileCount(); tile++) {
                looks.computeIfAbsent(flora.kindAt(tile), k -> new java.util.TreeSet<>())
                        .add(painter.thingIndexAt(tile % 8, tile / 8));
            }
        }
        assertEquals(java.util.Set.of(-1), looks.get(FloraMap.Kind.NONE));
        assertTrue(looks.get(FloraMap.Kind.TREE).size() >= 4, "broto, muda e adultas: " + looks);
        assertTrue(looks.get(FloraMap.Kind.BUSH).size() >= 3, "broto, arbusto e fruta: " + looks);
    }

    @Test
    @DisplayName("a árvore que queimou deixa um tronco preto de pé, que some com a cinza")
    void aBurntTreeLeavesATrunk() {
        Simulation sim = new Simulation(
                WorldGenerator.generate(WorldConfig.small(4L)),
                new CreatureConfig());
        World world = sim.world();
        TerrainPainter painter = new TerrainPainter(world, sim.flora(), null, sim.fire());
        PlayerPowers powers = new PlayerPowers(sim);
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (sim.flora().kindAt(tile) == FloraMap.Kind.TREE && sim.flora().growthAt(tile) >= FloraMap.GROWN) {
                powers.igniteAt(tile % world.width(), tile / world.width());
            }
        }
        boolean[] trunk = new boolean[world.tileCount()];
        int trunks = 0;
        for (int second = 0; second < 60; second++) {
            for (int i = 0; i < 20; i++) {
                sim.step(0.05f);
            }
            for (int tile = 0; tile < world.tileCount(); tile++) {
                painter.lookOf(tile % world.width(), tile / world.width());
                int thing = painter.thingIndexAt(tile % world.width(), tile / world.width());
                if (!trunk[tile] && thing >= FloraArt.adult(FloraArt.Kind.CHARRED, 0)
                        && thing <= FloraArt.adult(FloraArt.Kind.CHARRED, FloraArt.VARIANTS - 1)) {
                    trunk[tile] = true;
                    trunks++;
                    assertTrue(sim.fire().ashAt(tile) > 0, "tronco queimado sem cinza");
                }
            }
        }
        assertTrue(trunks >= 1, "nada ficou da mata queimada");
    }

    @Test
    @DisplayName("o leito que secou não se parece com o rio que corre, e quem repinta sabe a diferença")
    void aDryBedLooksDry() {
        Simulation sim = new Simulation(WorldGenerator.generate(WorldConfig.medium(205L)), new CreatureConfig());
        TerrainPainter painter = new TerrainPainter(sim.world(), sim.flora(), null, null);
        painter.follow(sim.waters());
        int dam = Waters.NONE;
        int dry = Waters.NONE;
        for (int tile = 0; tile < sim.world().tileCount() && dry == Waters.NONE; tile++) {
            if (sim.waters().flowAt(tile) >= 40 && sim.waters().plan(tile).dryCount > 5) {
                dam = sim.waters().plan(tile).tile;
                dry = sim.waters().plan(tile).dry[2];
            }
        }
        int width = sim.world().width();
        int height = sim.world().height();
        int[] bed = java.util.Arrays.copyOf(sim.waters().plan(dam).dry, sim.waters().plan(dam).dryCount);
        int[] wet = new int[sim.world().tileCount() * P * P];
        painter.paint(0, 0, width, height, wet);
        assertTrue(!painter.isPaintedDry(painter.lookOf(dry % width, dry / width)));
        assertTrue(new PlayerPowers(sim).raiseDamAt(dam % width, dam / width));
        for (int i = 0; i < 30 * 40 && !sim.waters().isDry(dry); i++) {
            sim.step(1f / 30f);
        }
        assertTrue(sim.waters().isDry(dry), "o rio não secou");
        assertTrue(painter.isPaintedDry(painter.lookOf(dry % width, dry / width)));
        for (int tile : bed) {
            painter.lookOf(tile % width, tile / width); // quem repinta pergunta antes, tile por tile
        }
        int[] now = new int[wet.length];
        painter.paint(0, 0, width, height, now);
        int changed = 0;
        for (int tile : bed) {
            for (int i = 0; i < P * P; i++) {
                int at = (tile / width * P + i / P) * width * P + tile % width * P + i % P;
                changed += now[at] != wet[at] ? 1 : 0;
            }
        }
        // Árvore e barranco tapam uma parte: o que se vê do leito é que muda.
        assertTrue(changed > bed.length * P * P / 2, changed + " pixels em " + bed.length + " tiles");
    }

    @Test
    @DisplayName("a estrada é uma faixa só, mesmo na diagonal, e no rio é uma ponte")
    void aRoadIsOneUnbrokenBand() {
        World world = new World(20, 20, 3L);
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 20; x++) {
                world.setTile(x, y, x == 10 ? TileType.RIVER : TileType.GRASSLAND);
            }
        }
        TrailMap trails = new TrailMap(world);
        TerrainPainter painter = new TerrainPainter(world, new FloraMap(world), trails, null);
        int[] before = new int[world.tileCount() * P * P];
        painter.paint(0, 0, 20, 20, before);
        for (int i = 4; i <= 14; i++) {
            trails.layRoad(world.index(i, i));
            painter.lookOf(i, i);
        }
        int[] after = new int[before.length];
        painter.paint(0, 0, 20, 20, after);
        for (int at = 4 * P + P / 2; at < 14 * P + P / 2; at++) {
            int pixel = at * 20 * P + at;
            boolean bank = Math.abs(at - 10 * P) <= 1 || Math.abs(at - 11 * P) <= 1; // o barranco se pinta por cima
            assertTrue(bank || before[pixel] != after[pixel], "falha na estrada em " + at / (float) P);
        }
        // Longe dela nada muda.
        assertEquals(before[2 * P * 20 * P + 16 * P], after[2 * P * 20 * P + 16 * P]);
    }
}
