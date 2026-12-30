package com.emannuel.mundovivo.sim.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.world.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrailMapTest {

    @Test
    @DisplayName("onde passa muita gente nasce caminho; onde passa pouca, não; e o mato volta")
    void trailsComeFromUse() {
        TrailMap trails = new TrailMap(new World(10, 10, 1L));
        for (int second = 0; second < 300; second++) {
            trails.tread(11);
            if (second % 60 == 0) {
                trails.tread(55);
            }
            trails.update();
        }
        assertEquals(2, trails.levelAt(11));
        assertEquals(0, trails.levelAt(55));
        assertEquals(0, trails.levelAt(12));
        for (int second = 0; second < 900; second++) {
            trails.update();
        }
        assertEquals(0, trails.levelAt(11));
    }

    @Test
    @DisplayName("por mais que passem, o gasto tem teto")
    void wearHasALimit() {
        TrailMap trails = new TrailMap(new World(4, 4, 1L));
        for (int i = 0; i < 1000; i++) {
            trails.tread(3);
        }
        assertTrue(trails.wearAt(3) == TrailMap.MOST);
    }
}
