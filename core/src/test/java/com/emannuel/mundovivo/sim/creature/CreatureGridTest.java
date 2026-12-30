package com.emannuel.mundovivo.sim.creature;

import com.emannuel.mundovivo.sim.util.Rng;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreatureGridTest {

    private static final int WIDTH = 50;
    private static final int HEIGHT = 30;

    /** Os slots de um quadrado; falha se a corrente repetir alguém. */
    private static Set<Integer> cell(CreatureGrid grid, int column, int row) {
        Set<Integer> found = new HashSet<>();
        for (int s = grid.firstIn(column, row); s != CreatureGrid.NONE; s = grid.after(s)) {
            assertTrue(found.add(s), "slot repetido: " + s);
        }
        return found;
    }

    @Test
    @DisplayName("depois de nascer, andar e morrer muita gente, cada um está só no próprio quadrado")
    void everyoneIsExactlyWhereTheyAre() {
        Rng rng = new Rng(3L);
        CreaturePool pool = new CreaturePool(200);
        CreatureGrid grid = new CreatureGrid(WIDTH, HEIGHT, 200);
        for (int turn = 0; turn < 20_000; turn++) {
            int count = pool.activeCount();
            Creature c = count == 0 ? null : pool.activeAt(rng.nextInt(count));
            if (c == null || rng.chance(0.2f)) {
                Creature born = pool.spawn(rng.nextInt(WIDTH), rng.nextInt(HEIGHT), 0f, 0f);
                if (born != null) {
                    grid.place(born);
                }
            } else if (rng.chance(0.2f)) {
                grid.remove(c);
                pool.despawn(c);
            } else {
                // Às vezes para fora do mapa: a grade não pode quebrar por isso.
                c.x = rng.nextInt(WIDTH + 10) - 5;
                c.y = rng.nextInt(HEIGHT + 10) - 5;
                grid.place(c);
            }
            if (turn % 500 == 0) {
                check(pool, grid);
            }
        }
        grid.rebuild(pool);
        check(pool, grid);
    }

    private static void check(CreaturePool pool, CreatureGrid grid) {
        int total = 0;
        for (int row = 0; row <= grid.rowOf(HEIGHT); row++) {
            for (int column = 0; column <= grid.columnOf(WIDTH); column++) {
                total += cell(grid, column, row).size();
            }
        }
        assertEquals(pool.activeCount(), total);
        for (int i = 0; i < pool.activeCount(); i++) {
            Creature c = pool.activeAt(i);
            assertTrue(cell(grid, grid.columnOf(c.x), grid.rowOf(c.y)).contains(c.slot()));
        }
    }
}
