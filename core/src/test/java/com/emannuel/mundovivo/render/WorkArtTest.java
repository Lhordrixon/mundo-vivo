package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.emannuel.mundovivo.sim.faction.Works;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

class WorkArtTest {

    @Test
    @DisplayName("cada coisa que se faz tem um balão só dela")
    void everyThoughtLooksDifferent() {
        Set<Integer> seen = new HashSet<>();
        for (String[] thought : WorkArt.THOUGHTS) {
            seen.add(Arrays.hashCode(WorkArt.balloon(thought).pixels));
        }
        assertEquals(WorkArt.THOUGHTS.length, seen.size());
    }

    @Test
    @DisplayName("cada carga tem desenho")
    void everyLoadHasADrawing() {
        for (Works.Good good : Works.Good.VALUES) {
            assertEquals(good != Works.Good.NONE, WorkArt.cargo(good).length > 0, good + "");
        }
    }

    @Test
    @DisplayName("a lavoura muda de cara da terra nua à madura, e as pás do moinho giram")
    void cropsAndSailsChange() {
        Set<Integer> looks = new HashSet<>();
        for (int stage = 0; stage < WorkArt.CROP_STAGES; stage++) {
            looks.add(Arrays.hashCode(WorkArt.crop(stage, 0, 0).pixels));
        }
        assertEquals(WorkArt.CROP_STAGES, looks.size());
        Set<Integer> turns = new HashSet<>();
        for (int turn = 0; turn < WorkArt.MILL_TURNS; turn++) {
            turns.add(Arrays.hashCode(WorkArt.sails(turn).pixels));
        }
        assertTrue(turns.size() == WorkArt.MILL_TURNS);
    }
}
