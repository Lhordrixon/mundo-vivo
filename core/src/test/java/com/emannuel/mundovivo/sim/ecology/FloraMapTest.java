package com.emannuel.mundovivo.sim.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.Climate;
import com.emannuel.mundovivo.sim.util.Rng;
import com.emannuel.mundovivo.sim.world.TileType;
import com.emannuel.mundovivo.sim.world.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FloraMapTest {

    private static World land(TileType type) {
        World world = new World(64, 64, 21L);
        for (int i = 0; i < world.tileCount(); i++) {
            world.setTile(i % 64, i / 64, type);
        }
        return world;
    }

    private static FloraMap grown(World world) {
        FloraMap flora = new FloraMap(world);
        flora.populate(new Rng(3L));
        return flora;
    }

    private static void run(FloraMap flora, int minutes) {
        Rng rng = new Rng(8L);
        // Um céu parado: chão um pouco seco, sempre no começo da primavera.
        World world = new World(64, 64, 21L);
        Climate climate = new Climate(world, new FoodMap(world));
        for (int i = 0; i < minutes * 60; i++) {
            flora.update(rng, climate);
        }
    }

    private static int first(FloraMap flora, World world, FloraMap.Kind kind) {
        for (int tile = 0; tile < world.tileCount(); tile++) {
            if (flora.kindAt(tile) == kind) {
                return tile;
            }
        }
        throw new AssertionError("não há " + kind);
    }

    @Test
    @DisplayName("mata deixada em paz não some nem toma tudo")
    void theForestKeepsItsShape() {
        World world = land(TileType.FOREST);
        FloraMap flora = grown(world);
        int before = flora.count(FloraMap.Kind.TREE);
        run(flora, 180);
        int after = flora.count(FloraMap.Kind.TREE);
        assertTrue(after > before / 2 && after < before * 2, before + " árvores viraram " + after);
        assertTrue(after < world.tileCount() * 0.6f, "não sobrou clareira: " + after);
    }

    @Test
    @DisplayName("mata derrubada volta, primeiro perto da que ficou de pé")
    void aClearedForestGrowsBackFromItsEdge() {
        World world = land(TileType.FOREST);
        FloraMap flora = grown(world);
        // Cada faixa contra ela mesma antes do corte: umas têm mais chão de mata que outras.
        float nearBefore = trees(flora, world, 20, 24);
        float farBefore = trees(flora, world, 40, 60);
        for (int y = 0; y < 64; y++) {
            for (int x = 20; x < 64; x++) {
                flora.clear(world.index(x, y));
            }
        }
        run(flora, 7);
        float near = trees(flora, world, 20, 24) / nearBefore;
        float far = trees(flora, world, 40, 60) / farBefore;
        assertTrue(near > 1.5f * far, "voltou perto " + near + ", longe " + far);
        run(flora, 60);
        assertTrue(trees(flora, world, 40, 60) > 0.6f * farBefore, "o meio não voltou");
    }

    private static int trees(FloraMap flora, World world, int left, int right) {
        int total = 0;
        for (int y = 0; y < 64; y++) {
            for (int x = left; x < right; x++) {
                total += flora.kindAt(world.index(x, y)) == FloraMap.Kind.TREE ? 1 : 0;
            }
        }
        return total;
    }

    @Test
    @DisplayName("fruta colhida demora e volta; pedra tirada acaba")
    void fruitComesBackAndStoneDoesNot() {
        World world = land(TileType.GRASSLAND);
        FloraMap flora = grown(world);
        int bush = first(flora, world, FloraMap.Kind.BUSH);
        int rock = first(flora, world, FloraMap.Kind.ROCK);
        run(flora, 5);
        assertTrue(flora.isRipe(bush));
        flora.pick(bush);
        assertFalse(flora.isRipe(bush));
        run(flora, 1);
        assertFalse(flora.isRipe(bush));
        run(flora, 2);
        assertTrue(flora.isRipe(bush));

        int rocks = flora.count(FloraMap.Kind.ROCK);
        assertEquals(60, flora.harvest(rock, 60));
        assertEquals(40, flora.harvest(rock, 60));
        assertEquals(0, flora.harvest(rock, 60));
        run(flora, 60);
        assertEquals(rocks - 1, flora.count(FloraMap.Kind.ROCK));
    }

    @Test
    @DisplayName("nada brota em quintal, na água nem no meio da neve do pico")
    void nothingSproutsWhereItCannot() {
        World world = land(TileType.JUNGLE);
        for (int y = 0; y < 64; y++) {
            world.setTile(0, y, TileType.OCEAN);
            world.setTile(1, y, TileType.SNOW_PEAK);
        }
        FloraMap flora = new FloraMap(world);
        for (int y = 0; y < 64; y++) {
            flora.addYard(world.index(5, y));
        }
        run(flora, 60);
        assertTrue(flora.count(FloraMap.Kind.TREE) > 100, "a semente de longe não chegou");
        for (int y = 0; y < 64; y++) {
            for (int x : new int[] {0, 1, 5}) {
                assertEquals(FloraMap.Kind.NONE, flora.kindAt(world.index(x, y)));
            }
        }
    }
}
