package com.emannuel.mundovivo.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WorldPlateTest {

    @Test
    @DisplayName("pouca gente se conta uma a uma; muita, por alto, e sem ir e voltar")
    void manyAreSaidRoughly() {
        assertEquals(0, WorldPlate.about(0, 0));
        assertEquals(37, WorldPlate.about(37, 36));
        assertEquals(600, WorldPlate.about(608, 0));
        assertEquals(600, WorldPlate.about(638, 600));
        assertEquals(650, WorldPlate.about(645, 600));
        assertEquals(650, WorldPlate.about(612, 650));
        assertEquals(99, WorldPlate.about(99, 100));
    }
}
