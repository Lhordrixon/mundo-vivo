package com.emannuel.mundovivo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameSpeedTest {

    @Test
    @DisplayName("as velocidades vão de 1 a 5 e voltam ao começo")
    void speedsCycle() {
        GameSpeed speed = new GameSpeed();
        int[] expected = {1, 2, 5, 1};
        for (int steps : expected) {
            assertEquals(steps, speed.stepsPerFrame());
            speed.next();
        }
    }

    @Test
    @DisplayName("pausado, nenhum passo; ao continuar, a velocidade é a mesma")
    void pauseKeepsTheSpeed() {
        GameSpeed speed = new GameSpeed();
        speed.next();

        speed.togglePause();
        assertEquals(0, speed.stepsPerFrame());
        assertEquals(2, speed.multiplier());

        speed.togglePause();
        assertEquals(2, speed.stepsPerFrame());
    }
}
